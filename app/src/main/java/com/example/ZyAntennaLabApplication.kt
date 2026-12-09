package com.example

import android.app.Application
import com.example.core.AppLogger
import com.example.data.ZyLabRepository
import com.example.network.NetworkConnectivityManager
import com.example.security.TrialActivationManager
import org.maplibre.android.MapLibre

class ZyAntennaLabApplication : Application() {
    lateinit var repository: ZyLabRepository
        private set

    lateinit var connectivityManager: NetworkConnectivityManager
        private set

    lateinit var activationManager: TrialActivationManager
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { MapLibre.getInstance(this) }
            .onFailure { AppLogger.warn("MapLibre", "Inicialización diferida MapLibre: ${it.message}") }
        activationManager = TrialActivationManager(this).also { it.evaluateStatus() }
        connectivityManager = NetworkConnectivityManager(this)
        repository = ZyLabRepository(this)
        AppLogger.info("App", "ZY ANTENNA LAB inicializado (modo dual Online/Offline)")
    }
}
