package io.github.uveshm003.anchor.core.data.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.uveshm003.anchor.core.model.WifiNames
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The Wi-Fi network the phone is connected to; [bssid] identifies the access point. */
data class WifiConnection(val ssid: String, val bssid: String?)

/** The current Wi-Fi network, for choosing a Wi-Fi trigger in the editor. */
fun interface WifiNetworks {
    /** Null when not on Wi-Fi or when the name is hidden (no precise location permission). */
    fun current(): Flow<WifiConnection?>
}

/**
 * `getNetworkCapabilities()` always redacts SSID/BSSID on Android 12+; a callback with `FLAG_INCLUDE_LOCATION_INFO`
 * gets them when location is granted and on (ADR 0011).
 */
internal class AndroidWifiNetworks @Inject constructor(@ApplicationContext private val context: Context) :
    WifiNetworks {
    override fun current(): Flow<WifiConnection?> = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        if (manager == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val info = capabilities.transportInfo as? WifiInfo
                trySend(WifiNames.ssid(info?.ssid)?.let { WifiConnection(it, WifiNames.bssid(info?.bssid)) })
            }

            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        trySend(null)
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        manager.registerNetworkCallback(request, callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
