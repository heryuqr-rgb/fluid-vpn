package com.fluid.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.NameNotFoundException
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.nekohasekai.libbox.BoxService
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import java.net.NetworkInterface as JavaNetworkInterface

/**
 * Android VPN service. It owns the TUN interface, the network monitor and the sing-box core.
 */
class FluidVpnService : VpnService(), PlatformInterface {

    companion object {
        private const val TAG = "FluidVpn"
        private const val CHANNEL_ID = "fluid_vpn"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.fluid.vpn.action.START"
        const val ACTION_STOP = "com.fluid.vpn.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, FluidVpnService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FluidVpnService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }

        // Linux interface flags that libbox reads.
        private const val IFF_UP = 0x1
        private const val IFF_LOOPBACK = 0x8
        private const val IFF_POINTOPOINT = 0x10
        private const val IFF_RUNNING = 0x40
        private const val IFF_MULTICAST = 0x1000
    }

    @Volatile
    private var box: BoxService? = null

    private var tunInterface: ParcelFileDescriptor? = null

    @Volatile
    private var running = false

    private val connectivity: ConnectivityManager?
        get() = getSystemService(ConnectivityManager::class.java)

    private val monitorLock = Any()

    @Volatile
    private var monitorListener: InterfaceUpdateListener? = null

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var defaultNetwork: Network? = null

    @Volatile
    private var defaultInterfaceName: String = ""

    @Volatile
    private var trafficRunning = false

    private var trafficThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopTunnel()
            else -> startTunnel()
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        tearDown()
        if (Tunnel.status != Tunnel.Status.ERROR) Tunnel.stopped()
        super.onDestroy()
    }

    private fun startTunnel() {
        if (running) return

        val profile = ProfileStore.active(this)
        if (!profile.isValid) {
            Tunnel.failed("Server dan password belum diisi")
            LogStore.add("error", "Profil belum lengkap")
            stopSelf()
            return
        }

        running = true
        Tunnel.connecting()
        LogStore.add("vpn", "Menyambung ke ${profile.endpoint}")
        startForeground(NOTIFICATION_ID, buildNotification("Menyambungkan…"))

        Thread {
            try {
                val options = SetupOptions()
                options.basePath = filesDir.absolutePath
                options.workingPath = filesDir.absolutePath
                options.tempPath = cacheDir.absolutePath
                options.fixAndroidStack = true
                Libbox.setup(options)

                LogStore.add("vpn", "Menyalakan inti sing-box")
                val service = Libbox.newService(
                    HysteriaConfig.build(profile, DnsSettingsStore.load(this)),
                    this,
                )
                if (!running) {
                    runCatching { service.close() }
                } else {
                    service.start()
                    if (!running) {
                        runCatching { service.close() }
                    } else {
                        box = service
                        Tunnel.connected()
                        LogStore.add("vpn", "Tersambung")
                        updateNotification("Tersambung")
                        startTrafficPoller()
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "failed to start core", t)
                LogStore.add("error", t.message ?: "Gagal menyambung")
                Tunnel.failed(t.message ?: "Gagal menyambung")
                tearDown()
                stopForeground(true)
                stopSelf()
            }
        }.start()
    }

    private fun stopTunnel() {
        LogStore.add("vpn", "Terputus")
        tearDown()
        Tunnel.stopped()
        stopForeground(true)
        stopSelf()
    }

    private fun tearDown() {
        stopTrafficPoller()
        closeInterfaceMonitorInternal()
        runCatching { box?.close() }
        box = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        running = false
    }

    // ---------------------------------------------------------------------
    // Traffic counters
    // ---------------------------------------------------------------------

    private fun startTrafficPoller() {
        if (trafficRunning) return
        trafficRunning = true
        val thread = Thread {
            var lastRx = -1L
            var lastTx = -1L
            var tick = 0
            while (trafficRunning) {
                val sample = TrafficMeter.read()
                if (sample != null) {
                    val rx = sample.first
                    val tx = sample.second
                    if (lastRx < 0 || rx < lastRx || tx < lastTx) {
                        // First sample, or the interface counters restarted.
                        lastRx = rx
                        lastTx = tx
                    } else {
                        Tunnel.addTraffic(rx - lastRx, tx - lastTx)
                        lastRx = rx
                        lastTx = tx
                        tick++
                        if (tick % 2 == 0) updateTrafficNotification()
                    }
                }
                try {
                    Thread.sleep(1000L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
        trafficThread = thread
        thread.start()
    }

    private fun stopTrafficPoller() {
        trafficRunning = false
        trafficThread?.interrupt()
        trafficThread = null
    }

    private fun updateTrafficNotification() {
        updateNotification(
            "Tersambung • ↓ ${TrafficFormat.speed(Tunnel.rxSpeed)} ↑ ${TrafficFormat.speed(Tunnel.txSpeed)}",
        )
    }

    // ---------------------------------------------------------------------
    // PlatformInterface
    // ---------------------------------------------------------------------

    override fun openTun(options: TunOptions): Int {
        if (prepare(this) != null) error("Izin VPN tidak ada")

        val builder = Builder()
            .setSession("Fluid VPN")
            .setMtu(options.getMTU())

        val inet4 = options.getInet4Address()
        while (inet4.hasNext()) {
            val prefix = inet4.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        val inet6 = options.getInet6Address()
        while (inet6.hasNext()) {
            val prefix = inet6.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        if (options.getAutoRoute()) {
            builder.addRoute("0.0.0.0", 0)
            builder.addRoute("::", 0)
        }

        val include = options.getIncludePackage()
        while (include.hasNext()) {
            val name = include.next()
            runCatching { builder.addAllowedApplication(name) }
        }

        val exclude = options.getExcludePackage()
        while (exclude.hasNext()) {
            val name = exclude.next()
            if (name == packageName) continue
            try {
                builder.addDisallowedApplication(name)
            } catch (_: NameNotFoundException) {
                // package is gone, ignore
            }
        }

        builder.addDnsServer("1.1.1.1")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setMetered(false)

        // Tell Android which network sits under the tunnel.
        val underlying = defaultNetwork
        if (underlying != null) {
            runCatching { builder.setUnderlyingNetworks(arrayOf(underlying)) }
        }

        val pfd = builder.establish() ?: error("Tidak bisa membuat antarmuka VPN")

        runCatching { tunInterface?.close() }
        tunInterface = pfd
        LogStore.add("vpn", "Antarmuka TUN siap")
        return pfd.fd
    }

    override fun useProcFS(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        protect(fd)
    }

    override fun writeLog(message: String) {
        Log.i("sing-box", message)
        LogStore.add("core", message)
    }

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
    ): Int = -1

    override fun packageNameByUid(uid: Int): String =
        packageManager.getPackagesForUid(uid)?.firstOrNull() ?: ""

    override fun uidByPackageName(packageName: String): Int =
        try {
            packageManager.getApplicationInfo(packageName, 0).uid
        } catch (e: Exception) {
            -1
        }

    /**
     * Watches the default network with ConnectivityManager and passes it to sing-box.
     */
    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        synchronized(monitorLock) {
            monitorListener = listener
            if (networkCallback != null) return

            val manager = connectivity ?: run {
                LogStore.add("error", "ConnectivityManager tidak tersedia")
                return
            }

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    pushDefaultInterface(network, null)
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    pushDefaultInterface(network, caps)
                }

                override fun onLinkPropertiesChanged(network: Network, props: LinkProperties) {
                    pushDefaultInterface(network, null)
                }

                override fun onLost(network: Network) {
                    if (defaultNetwork == network) {
                        defaultNetwork = null
                        defaultInterfaceName = ""
                        LogStore.add("net", "Jaringan default hilang")
                    }
                }
            }

            networkCallback = callback
            runCatching { manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper())) }
                .onFailure {
                    networkCallback = null
                    LogStore.add("error", "Monitor jaringan gagal: ${it.message}")
                    return
                }

            // Send the current network at once, do not wait for a change.
            runCatching {
                val current = manager.activeNetwork
                if (current != null) pushDefaultInterface(current, manager.getNetworkCapabilities(current))
            }
        }
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        synchronized(monitorLock) {
            if (monitorListener === listener) closeInterfaceMonitorInternal()
        }
    }

    private fun closeInterfaceMonitorInternal() {
        synchronized(monitorLock) {
            val callback = networkCallback ?: return
            networkCallback = null
            monitorListener = null
            runCatching { connectivity?.unregisterNetworkCallback(callback) }
        }
    }

    private fun pushDefaultInterface(network: Network, caps: NetworkCapabilities?) {
        val manager = connectivity ?: return
        val capabilities = caps ?: runCatching { manager.getNetworkCapabilities(network) }.getOrNull() ?: return
        val props = runCatching { manager.getLinkProperties(network) }.getOrNull() ?: return
        val name = props.interfaceName ?: return
        val index = runCatching { JavaNetworkInterface.getByName(name)?.index ?: 0 }.getOrDefault(0)
        if (index <= 0) return

        val metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val constrained = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
        } else {
            false
        }

        defaultNetwork = network
        if (defaultInterfaceName != name) {
            defaultInterfaceName = name
            LogStore.add("net", "Jaringan default: $name (index $index)${if (metered) " • berbayar" else ""}")
        }
        monitorListener?.updateDefaultInterface(name, index, metered, constrained)
    }

    override fun getInterfaces(): NetworkInterfaceIterator {
        val list = ArrayList<io.nekohasekai.libbox.NetworkInterface>()
        runCatching {
            val all = JavaNetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (all.hasMoreElements()) {
                val ni = all.nextElement()
                if (!ni.isUp) continue
                if (ni.name == tunInterfaceName()) continue

                val item = io.nekohasekai.libbox.NetworkInterface()
                item.index = ni.index
                item.name = ni.name
                item.mtu = runCatching { ni.mtu }.getOrDefault(1500)
                item.flags = flagsOf(ni)
                item.type = typeOf(ni.name)
                item.metered = !ni.isLoopback && connectivity?.isActiveNetworkMetered == true
                item.addresses = StringList(addressPrefixes(ni))
                item.dnsServer = StringList(emptyList())
                list.add(item)
            }
        }
        return NetworkInterfaceList(list)
    }

    private fun tunInterfaceName(): String = "tun0"

    private fun flagsOf(ni: JavaNetworkInterface): Int {
        var flags = 0
        if (ni.isUp) flags = flags or IFF_UP or IFF_RUNNING
        if (ni.isLoopback) flags = flags or IFF_LOOPBACK
        if (ni.isPointToPoint) flags = flags or IFF_POINTOPOINT
        if (runCatching { ni.supportsMulticast() }.getOrDefault(false)) flags = flags or IFF_MULTICAST
        return flags
    }

    private fun typeOf(name: String): Int = when {
        name.startsWith("wlan") || name.startsWith("wifi") -> Libbox.InterfaceTypeWIFI
        name.startsWith("rmnet") || name.startsWith("ccmni") ||
            name.startsWith("pdp") || name.startsWith("wwan") -> Libbox.InterfaceTypeCellular
        name.startsWith("eth") -> Libbox.InterfaceTypeEthernet
        else -> Libbox.InterfaceTypeOther
    }

    private fun addressPrefixes(ni: JavaNetworkInterface): List<String> =
        ni.interfaceAddresses.mapNotNull { address ->
            val host = address.address?.hostAddress ?: return@mapNotNull null
            val clean = host.substringBefore('%')
            if (clean.isBlank()) null else "$clean/${address.networkPrefixLength}"
        }

    override fun underNetworkExtension(): Boolean = false

    override fun includeAllNetworks(): Boolean = false

    override fun readWIFIState(): WIFIState? = null

    override fun systemCertificates(): StringIterator = EmptyStrings

    override fun clearDNSCache() {
        // no-op
    }

    override fun localDNSTransport(): LocalDNSTransport? = null

    override fun sendNotification(notification: io.nekohasekai.libbox.Notification) {
        Log.i(TAG, "core notification: ${notification.title}")
        LogStore.add("core", notification.title + if (notification.body.isBlank()) "" else ": ${notification.body}")
    }

    // ---------------------------------------------------------------------
    // Notification
    // ---------------------------------------------------------------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Status VPN",
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String, subText: String? = null): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Fluid VPN")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pending)
        if (!subText.isNullOrBlank()) builder.setSubText(subText)
        return builder.build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val traffic = if (Tunnel.status == Tunnel.Status.CONNECTED) {
            "↓ ${TrafficFormat.bytes(Tunnel.rxBytes)} • ↑ ${TrafficFormat.bytes(Tunnel.txBytes)}"
        } else {
            null
        }
        manager.notify(NOTIFICATION_ID, buildNotification(text, traffic))
    }

    private class NetworkInterfaceList(
        private val items: List<io.nekohasekai.libbox.NetworkInterface>,
    ) : NetworkInterfaceIterator {
        private var index = 0
        override fun hasNext(): Boolean = index < items.size
        override fun next(): io.nekohasekai.libbox.NetworkInterface {
            if (!hasNext()) throw NoSuchElementException()
            return items[index++]
        }
    }

    private class StringList(private val items: List<String>) : StringIterator {
        private var index = 0
        override fun len(): Int = items.size
        override fun hasNext(): Boolean = index < items.size
        override fun next(): String {
            if (!hasNext()) throw NoSuchElementException()
            return items[index++]
        }
    }

    private object EmptyStrings : StringIterator {
        override fun len(): Int = 0
        override fun hasNext(): Boolean = false
        override fun next(): String = ""
    }
}
