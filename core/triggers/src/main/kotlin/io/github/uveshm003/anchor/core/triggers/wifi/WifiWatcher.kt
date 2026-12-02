package io.github.uveshm003.anchor.core.triggers.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.uveshm003.anchor.core.common.dispatchers.ApplicationScope
import io.github.uveshm003.anchor.core.engine.Input
import io.github.uveshm003.anchor.core.engine.ProcessWatcher
import io.github.uveshm003.anchor.core.engine.SessionInputs
import io.github.uveshm003.anchor.core.engine.TriggerKey
import io.github.uveshm003.anchor.core.model.WifiNames
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * "Connected to this Wi-Fi network / access point" (ADR 0011). A context-registered `NetworkCallback` with
 * `FLAG_INCLUDE_LOCATION_INFO` is the only way to read SSID/BSSID on Android 12+, and only with location
 * permission ("Allow all the time" while Anchor isn't on screen). Runs while the blocker service runs (ADR 0010).
 */
@Singleton
internal class WifiWatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inputs: SessionInputs,
    @ApplicationScope private val scope: CoroutineScope,
) : ProcessWatcher {
    private val tracker = WifiTracker()
    private var callback: ConnectivityManager.NetworkCallback? = null

    @Synchronized
    override fun start() {
        if (callback != null) return
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        val next = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val info = capabilities.transportInfo as? WifiInfo
                submit { tracker.connected(WifiNames.ssid(info?.ssid), WifiNames.bssid(info?.bssid)) }
            }

            override fun onLost(network: Network) = submit { tracker.lost() }
        }
        manager.registerNetworkCallback(request, next)
        callback = next
    }

    @Synchronized
    override fun stop() {
        val registered = callback ?: return
        callback = null
        context.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(registered)
        submit { tracker.lost() }
    }

    @Synchronized
    override fun refresh() {
        if (callback == null) return
        stop()
        start()
    }

    private fun submit(change: () -> List<Input>) {
        val inputs = synchronized(tracker) { change() }
        if (inputs.isNotEmpty()) scope.launch { inputs.forEach { this@WifiWatcher.inputs.submit(it) } }
    }
}

/**
 * Turns connection updates into trigger inputs. When the phone roams to another access point, the new one starts
 * before the old one ends, so a session of the same mode carries on (engine handover).
 */
internal class WifiTracker {
    private var current: TriggerKey.Wifi? = null

    fun connected(ssid: String?, bssid: String?): List<Input> {
        val next = ssid?.let { TriggerKey.Wifi(it, bssid) }
        if (next == current) return emptyList()
        val previous = current
        current = next
        return listOfNotNull(next?.let { Input.TriggerStarted(it) }, previous?.let { Input.TriggerEnded(it) })
    }

    fun lost(): List<Input> = connected(ssid = null, bssid = null)
}
