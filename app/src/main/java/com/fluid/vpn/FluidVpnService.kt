package com.fluid.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.NameNotFoundException
import android.net.VpnService
import android.os.Build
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

/**
 * Android VPN service. It owns the TUN interface and the sing-box core.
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
    }

    @Volatile
    private var box: BoxService? = null

    private var tunInterface: ParcelFileDescriptor? = null

    @Volatile
    private var running = false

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

        val profile = ProfileStore.load(this)
        if (!profile.isValid) {
            Tunnel.failed("Server dan password belum diisi")
            stopSelf()
            return
        }

        running = true
        Tunnel.connecting()
        startForeground(NOTIFICATION_ID, buildNotification("Menyambungkan…"))

        Thread {
            try {
                val options = SetupOptions()
                options.basePath = filesDir.absolutePath
                options.workingPath = filesDir.absolutePath
                options.tempPath = cacheDir.absolutePath
                options.fixAndroidStack = true
                Libbox.setup(options)

                val service = Libbox.newService(HysteriaConfig.build(profile), this)
                if (!running) {
                    runCatching { service.close() }
                } else {
                    service.start()
                    if (!running) {
                        runCatching { service.close() }
                    } else {
                        box = service
                        Tunnel.connected()
                        updateNotification("Tersambung")
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "failed to start core", t)
                Tunnel.failed(t.message ?: "Gagal menyambung")
                tearDown()
                stopForeground(true)
                stopSelf()
            }
        }.start()
    }

    private fun stopTunnel() {
        tearDown()
        Tunnel.stopped()
        stopForeground(true)
        stopSelf()
    }

    private fun tearDown() {
        runCatching { box?.close() }
        box = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        running = false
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

        val pfd = builder.establish() ?: error("Tidak bisa membuat antarmuka VPN")

        runCatching { tunInterface?.close() }
        tunInterface = pfd
        return pfd.fd
    }

    override fun useProcFS(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        protect(fd)
    }

    override fun writeLog(message: String) {
        Log.i("sing-box", message)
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

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        // auto_detect_interface is off, so the core does not need this monitor.
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        // no-op
    }

    override fun getInterfaces(): NetworkInterfaceIterator = EmptyInterfaces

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

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Fluid VPN")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pending)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private object EmptyInterfaces : NetworkInterfaceIterator {
        override fun hasNext(): Boolean = false
        override fun next(): io.nekohasekai.libbox.NetworkInterface =
            throw NoSuchElementException()
    }

    private object EmptyStrings : StringIterator {
        override fun len(): Int = 0
        override fun hasNext(): Boolean = false
        override fun next(): String = ""
    }
}
