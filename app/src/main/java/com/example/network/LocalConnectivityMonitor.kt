package com.example.network

import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.example.model.LocalConnectivityInfo
import java.net.Inet4Address
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocalConnectivityMonitor(private val context: Context) {

  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  private val wifiManager =
    context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
  private val bluetoothManager =
    context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

  private val _info = MutableStateFlow(readSnapshot())
  val info: StateFlow<LocalConnectivityInfo> = _info.asStateFlow()

  private var started = false

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) = refresh()
      override fun onLost(network: Network) = refresh()
      override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
        refresh()
    }

  private val stateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        refresh()
      }
    }

  fun start() {
    if (started) return
    started = true
    runCatching {
      val req =
        NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
      connectivityManager.registerNetworkCallback(req, networkCallback)
    }
    runCatching {
      val filter =
        IntentFilter().apply {
          addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
          addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
          addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
        }
      context.registerReceiver(stateReceiver, filter)
    }
    refresh()
  }

  fun stop() {
    if (!started) return
    started = false
    runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
    runCatching { context.unregisterReceiver(stateReceiver) }
  }

  fun refresh() {
    _info.value = readSnapshot()
  }

  @Suppress("DEPRECATION")
  private fun readSnapshot(): LocalConnectivityInfo {
    val wifiEnabled = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)
    val btEnabled = runCatching { bluetoothManager?.adapter?.isEnabled == true }.getOrDefault(false)

    val activeNet = connectivityManager.activeNetwork
    val activeCaps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
    val hasWifiTransport = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val hasInternet = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    // Query LinkProperties via ConnectivityManager Binder IPC (requires only ACCESS_NETWORK_STATE,
    // avoiding libc getifaddrs() AF_INET sockets when INTERNET permission is absent).
    var localIpHint = ""
    var hotspotLikely = false
    var wifiNetworkFound = hasWifiTransport

    runCatching {
      val networks = connectivityManager.allNetworks.ifEmpty {
        listOfNotNull(activeNet).toTypedArray()
      }
      for (net in networks) {
        val caps = connectivityManager.getNetworkCapabilities(net) ?: continue
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue
        wifiNetworkFound = true
        val lp = connectivityManager.getLinkProperties(net) ?: continue
        val ifaceName = lp.interfaceName?.lowercase().orEmpty()
        val ipv4 =
          lp.linkAddresses
            .mapNotNull { it.address as? Inet4Address }
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
        if (ifaceName.startsWith("ap") || ifaceName.startsWith("swlan") || ifaceName.contains("softap")) {
          hotspotLikely = true
          localIpHint = if (ipv4 != null) "Hotspot ($ipv4)" else "Hotspot Active"
        } else if (localIpHint.isBlank() && ipv4 != null) {
          localIpHint = "Local Wi-Fi ($ipv4)"
        }
      }
    }

    val statusLabel =
      when {
        hotspotLikely -> localIpHint
        wifiNetworkFound && localIpHint.isNotBlank() -> localIpHint
        wifiNetworkFound -> "Local Wi-Fi Active"
        wifiEnabled -> "Wi-Fi Ready"
        else -> "Wi-Fi Off"
      }

    return LocalConnectivityInfo(
      isWifiEnabled = wifiEnabled,
      isConnectedToLocalWifi = wifiNetworkFound,
      wifiSsidOrHint = statusLabel,
      isHotspotLikelyActive = hotspotLikely,
      isBluetoothEnabled = btEnabled,
      hasInternet = hasInternet,
    )
  }
}
