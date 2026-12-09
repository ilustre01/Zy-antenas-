package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.core.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkTransportKind(val labelEs: String, val labelEn: String) {
    WIFI("Wi-Fi", "Wi-Fi"),
    CELLULAR("Datos Móviles", "Cellular Data"),
    ETHERNET("Ethernet", "Ethernet"),
    OTHER("Red Local / VPN", "Network"),
    NONE("Sin Red", "No Network")
}

data class ConnectivitySnapshot(
    val hasSystemInternet: Boolean,
    val transport: NetworkTransportKind,
    val isMetered: Boolean,
    val lastChangedAt: Long = System.currentTimeMillis(),
    val lastError: String? = null
)

class NetworkConnectivityManager(context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _snapshot = MutableStateFlow(readCurrentSnapshot())
    val snapshot: StateFlow<ConnectivitySnapshot> = _snapshot.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val next = readCurrentSnapshot()
            _snapshot.value = next
            AppLogger.info("Network", "Conexión detectada (${next.transport.labelEs})")
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _snapshot.value = readCurrentSnapshot()
        }

        override fun onLost(network: Network) {
            val next = readCurrentSnapshot()
            _snapshot.value = next
            AppLogger.warn("Network", "Conexión perdida -> ${next.transport.labelEs}")
        }
    }

    init {
        runCatching {
            cm?.registerDefaultNetworkCallback(callback)
        }.onFailure { err ->
            AppLogger.warn("Network", "No se pudo registrar callback de red: ${err.message}")
        }
    }

    fun refresh(): ConnectivitySnapshot {
        val next = readCurrentSnapshot()
        _snapshot.value = next
        return next
    }

    private fun readCurrentSnapshot(): ConnectivitySnapshot {
        val manager = cm ?: return ConnectivitySnapshot(false, NetworkTransportKind.NONE, false, lastError = "ConnectivityManager no disponible")
        val active = manager.activeNetwork ?: return ConnectivitySnapshot(false, NetworkTransportKind.NONE, false)
        val caps = manager.getNetworkCapabilities(active) ?: return ConnectivitySnapshot(false, NetworkTransportKind.NONE, false)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val transport = when {
            caps.hasTransport(NetworkTransportKindMapper.WIFI) -> NetworkTransportKind.WIFI
            caps.hasTransport(NetworkTransportKindMapper.CELLULAR) -> NetworkTransportKind.CELLULAR
            caps.hasTransport(NetworkTransportKindMapper.ETHERNET) -> NetworkTransportKind.ETHERNET
            else -> NetworkTransportKind.OTHER
        }
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return ConnectivitySnapshot(
            hasSystemInternet = hasInternet,
            transport = if (hasInternet || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) transport else NetworkTransportKind.NONE,
            isMetered = metered
        )
    }
}

private object NetworkTransportKindMapper {
    const val WIFI = NetworkCapabilities.TRANSPORT_WIFI
    const val CELLULAR = NetworkCapabilities.TRANSPORT_CELLULAR
    const val ETHERNET = NetworkCapabilities.TRANSPORT_ETHERNET
}
