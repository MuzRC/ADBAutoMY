package com.muzrc.adbautomy.core

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.muzrc.adbautomy.data.AppConstants
import java.net.Inet4Address
import java.net.InetAddress
import java.util.ArrayDeque
import java.util.concurrent.Executors

data class DiscoveredAdbEndpoint(
    val host: String,
    val port: Int,
    val serviceName: String
) {
    val formatted: String get() = "$host:$port"
}

class AdbPortFinder(context: Context) {

    private val appContext = context.applicationContext
    private val nsdManager =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isScanning = false
    private var expectedLocalIp: String? = null
    private var onFoundCallback: ((DiscoveredAdbEndpoint) -> Unit)? = null
    private var onTimeoutOrStopCallback: ((Boolean) -> Unit)? = null
    private var foundMatch = false

    // Simpan callback API 34+ untuk pembersihan selamat
    private val activeInfoCallbacks = mutableListOf<Any>()

    // Baris gilir resolve untuk Android 11-13 (elak FAILURE_ALREADY_ACTIVE)
    private val legacyResolveQueue = ArrayDeque<NsdServiceInfo>()
    private var isLegacyResolving = false

    private val timeoutRunnable = Runnable {
        stopScan(notifyFinished = true)
    }

    @Synchronized
    fun startScan(
        timeoutMs: Long = AppConstants.NSD_SCAN_TIMEOUT_MS,
        onFound: (DiscoveredAdbEndpoint) -> Unit,
        onFinished: (found: Boolean) -> Unit = {}
    ) {
        stopScan(notifyFinished = false)

        val manager = nsdManager
        if (manager == null || !AdbHelper.isWifiConnected(appContext)) {
            mainHandler.post { onFinished(false) }
            return
        }

        expectedLocalIp = AdbHelper.getLocalWifiIpv4(appContext)
        onFoundCallback = onFound
        onTimeoutOrStopCallback = onFinished
        foundMatch = false
        isScanning = true

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                // Imbasan aktif
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!isScanning) return
                if (!serviceInfo.serviceType.contains("_adb-tls-connect")) return
                resolveDiscoveredService(manager, serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                // Tiada tindakan khas diperlukan untuk imbasan sementara
            }

            override fun onDiscoveryStopped(serviceType: String) {
                // Imbasan tamat
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                stopScan(notifyFinished = true)
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                // Diabaikan semasa pembersihan
            }
        }

        discoveryListener = listener
        mainHandler.postDelayed(timeoutRunnable, timeoutMs)

        try {
            manager.discoverServices(
                AppConstants.NSD_ADB_TLS_CONNECT,
                NsdManager.PROTOCOL_DNS_SD,
                listener
            )
        } catch (_: Exception) {
            stopScan(notifyFinished = true)
        }
    }

    @Synchronized
    fun stopScan(notifyFinished: Boolean = false) {
        mainHandler.removeCallbacks(timeoutRunnable)
        val wasScanning = isScanning
        isScanning = false

        val manager = nsdManager
        if (manager != null) {
            discoveryListener?.let { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                unregisterApi34Callbacks(manager)
            }
        }

        discoveryListener = null
        legacyResolveQueue.clear()
        isLegacyResolving = false

        val finishCb = onTimeoutOrStopCallback
        val matched = foundMatch
        if (notifyFinished && wasScanning && finishCb != null) {
            onTimeoutOrStopCallback = null
            onFoundCallback = null
            mainHandler.post { finishCb(matched) }
        } else if (!notifyFinished) {
            onTimeoutOrStopCallback = null
            onFoundCallback = null
        }
    }

    private fun resolveDiscoveredService(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            resolveApi34(manager, serviceInfo)
        } else {
            enqueueLegacyResolve(manager, serviceInfo)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveApi34(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        val cb = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

            override fun onServiceUpdated(updatedInfo: NsdServiceInfo) {
                if (!isScanning) return
                val host = pickBestIpv4(updatedInfo.hostAddresses) ?: return
                val port = updatedInfo.port
                if (port <= 0) return
                handleResolvedEndpoint(host, port, updatedInfo.serviceName)
            }

            override fun onServiceLost() = Unit
            override fun onServiceInfoCallbackUnregistered() = Unit
        }

        synchronized(this) {
            activeInfoCallbacks.add(cb)
        }
        runCatching {
            manager.registerServiceInfoCallback(serviceInfo, callbackExecutor, cb)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregisterApi34Callbacks(manager: NsdManager) {
        for (item in activeInfoCallbacks) {
            val cb = item as? NsdManager.ServiceInfoCallback ?: continue
            runCatching { manager.unregisterServiceInfoCallback(cb) }
        }
        activeInfoCallbacks.clear()
    }

    @Synchronized
    private fun enqueueLegacyResolve(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        legacyResolveQueue.addLast(serviceInfo)
        if (!isLegacyResolving) {
            processNextLegacyResolve(manager)
        }
    }

    @Suppress("DEPRECATION")
    @Synchronized
    private fun processNextLegacyResolve(manager: NsdManager) {
        if (!isScanning || legacyResolveQueue.isEmpty()) {
            isLegacyResolving = false
            return
        }
        isLegacyResolving = true
        val next = legacyResolveQueue.removeFirst()

        runCatching {
            manager.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    synchronized(this@AdbPortFinder) {
                        isLegacyResolving = false
                        processNextLegacyResolve(manager)
                    }
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val host = resolved.host?.hostAddress
                    val port = resolved.port
                    if (!host.isNullOrBlank() && port > 0) {
                        handleResolvedEndpoint(host, port, resolved.serviceName)
                    }
                    synchronized(this@AdbPortFinder) {
                        isLegacyResolving = false
                        if (isScanning) {
                            processNextLegacyResolve(manager)
                        }
                    }
                }
            })
        }.onFailure {
            isLegacyResolving = false
            processNextLegacyResolve(manager)
        }
    }

    private fun pickBestIpv4(addresses: List<InetAddress>): String? {
        val ipv4List = addresses
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }

        val localIp = expectedLocalIp
        if (!localIp.isNullOrBlank() && ipv4List.contains(localIp)) {
            return localIp
        }
        return ipv4List.firstOrNull()
    }

    @Synchronized
    private fun handleResolvedEndpoint(host: String, port: Int, serviceName: String) {
        if (!isScanning) return

        val localIp = expectedLocalIp
        // Pastikan hanya pilih endpoint milik peranti ini jika IP tempatan diketahui
        if (!localIp.isNullOrBlank() && host != localIp) {
            return
        }

        foundMatch = true
        val endpoint = DiscoveredAdbEndpoint(host = host, port = port, serviceName = serviceName)
        val foundCb = onFoundCallback

        mainHandler.post {
            foundCb?.invoke(endpoint)
        }
        stopScan(notifyFinished = true)
    }
}
