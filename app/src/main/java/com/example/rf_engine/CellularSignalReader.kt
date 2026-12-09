package com.example.rf_engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.core.AppLogger
import com.example.domain.CellMeasurement

object CellularSignalReader {

    fun hasRequiredPermissions(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun readCurrentCellMeasurement(
        context: Context,
        currentAzimuthDeg: Float? = null
    ): CellMeasurement {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return CellMeasurement(
                rsrpDbm = null, rsrqDb = null, rssiDbm = null, sinrDb = null,
                band = "N/D", frequencyMHz = null, pci = null, cellId = "N/D",
                technology = "Sin módem celular", networkRegistrationState = "No disponible",
                operatorName = "N/D", azimuthDeg = currentAzimuthDeg,
                isRealDeviceReading = false,
                statusNote = "TelephonyManager no disponible en este dispositivo."
            )

        if (!hasRequiredPermissions(context)) {
            return CellMeasurement(
                rsrpDbm = null, rsrqDb = null, rssiDbm = null, sinrDb = null,
                band = "Permiso requerido", frequencyMHz = null, pci = null, cellId = "N/D",
                technology = "Sin permiso de ubicación", networkRegistrationState = "Acceso restringido",
                operatorName = tm.networkOperatorName.ifBlank { "N/D" }, azimuthDeg = currentAzimuthDeg,
                isRealDeviceReading = false,
                statusNote = "Conceda permiso de Ubicación para leer CellInfo real de Android."
            )
        }

        val operator = tm.networkOperatorName.ifBlank { "Operador N/D" }
        val simState = when (tm.simState) {
            TelephonyManager.SIM_STATE_READY -> "Registrado / SIM Lista"
            TelephonyManager.SIM_STATE_ABSENT -> "Sin SIM"
            else -> "Estado SIM: ${tm.simState}"
        }

        return try {
            val allCells = tm.allCellInfo.orEmpty()
            val registered = allCells.firstOrNull { it.isRegistered } ?: allCells.firstOrNull()

            when (registered) {
                is CellInfoLte -> {
                    val id = registered.cellIdentity
                    val sig = registered.cellSignalStrength
                    val rsrp = sig.rsrp.takeIf { it in -145..-40 }
                    val rsrq = sig.rsrq.takeIf { it in -30..0 }
                    val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        sig.rssi.takeIf { it in -120..-25 }
                    } else null
                    val sinr = sig.rssnr.takeIf { it in -20..35 }
                    val earfcn = id.earfcn.takeIf { it in 0..262143 }
                    val bandAndFreq = earfcnToLteBandFreq(earfcn)
                    val pci = id.pci.takeIf { it in 0..503 }
                    val ci = id.ci.takeIf { it != Int.MAX_VALUE && it > 0 }?.toString() ?: "N/D"
                    val mccVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString?.toIntOrNull() else @Suppress("DEPRECATION") id.mcc.takeIf { it in 100..999 }
                    val mncVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString?.toIntOrNull() else @Suppress("DEPRECATION") id.mnc.takeIf { it in 0..999 }
                    val tacVal = id.tac.takeIf { it != Int.MAX_VALUE && it >= 0 }

                    CellMeasurement(
                        rsrpDbm = rsrp,
                        rsrqDb = rsrq,
                        rssiDbm = rssi,
                        sinrDb = sinr,
                        band = bandAndFreq.first,
                        frequencyMHz = bandAndFreq.second,
                        pci = pci,
                        cellId = ci,
                        mcc = mccVal,
                        mnc = mncVal,
                        lacOrTac = tacVal,
                        technology = "4G LTE",
                        networkRegistrationState = if (registered.isRegistered) "Registrado (LTE)" else simState,
                        operatorName = operator,
                        azimuthDeg = currentAzimuthDeg,
                        isRealDeviceReading = true,
                        statusNote = "Lectura directa TelephonyManager (CellInfoLte)"
                    )
                }
                is CellInfoNr -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val id = registered.cellIdentity as? android.telephony.CellIdentityNr
                        val sig = registered.cellSignalStrength as? CellSignalStrengthNr
                        val rsrp = sig?.ssRsrp?.takeIf { it in -145..-40 }
                        val rsrq = sig?.ssRsrq?.takeIf { it in -30..0 }
                        val sinr = sig?.ssSinr?.takeIf { it in -25..40 }
                        val nrarfcn = id?.nrarfcn?.takeIf { it in 0..3279165 }
                        val bandAndFreq = nrarfcnToNrBandFreq(nrarfcn)
                        val pci = id?.pci?.takeIf { it in 0..1007 }
                        val nci = id?.nci?.takeIf { it != Long.MAX_VALUE && it > 0 }?.toString() ?: "N/D"
                        val mccVal = id?.mccString?.toIntOrNull()
                        val mncVal = id?.mncString?.toIntOrNull()
                        val tacVal = id?.tac?.takeIf { it != Int.MAX_VALUE && it >= 0 }
                        CellMeasurement(
                            rsrpDbm = rsrp,
                            rsrqDb = rsrq,
                            rssiDbm = null,
                            sinrDb = sinr,
                            band = bandAndFreq.first,
                            frequencyMHz = bandAndFreq.second,
                            pci = pci,
                            cellId = nci,
                            mcc = mccVal,
                            mnc = mncVal,
                            lacOrTac = tacVal,
                            technology = "5G NR",
                            networkRegistrationState = if (registered.isRegistered) "Registrado (5G NR)" else simState,
                            operatorName = operator,
                            azimuthDeg = currentAzimuthDeg,
                            isRealDeviceReading = true,
                            statusNote = "Lectura directa TelephonyManager (CellInfoNr)"
                        )
                    } else {
                        emptyFallback(operator, simState, currentAzimuthDeg, "CellInfoNr requiere Android 10+")
                    }
                }
                is CellInfoWcdma -> {
                    val sig = registered.cellSignalStrength
                    val id = registered.cellIdentity
                    val rscp = sig.dbm.takeIf { it in -130..-30 }
                    val mccVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString?.toIntOrNull() else @Suppress("DEPRECATION") id.mcc.takeIf { it in 100..999 }
                    val mncVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString?.toIntOrNull() else @Suppress("DEPRECATION") id.mnc.takeIf { it in 0..999 }
                    val lacVal = id.lac.takeIf { it != Int.MAX_VALUE && it >= 0 }
                    CellMeasurement(
                        rsrpDbm = rscp, rsrqDb = null, rssiDbm = rscp, sinrDb = null,
                        band = "UMTS/WCDMA", frequencyMHz = null,
                        pci = id.psc.takeIf { it in 0..511 },
                        cellId = id.cid.takeIf { it != Int.MAX_VALUE }?.toString() ?: "N/D",
                        mcc = mccVal, mnc = mncVal, lacOrTac = lacVal,
                        technology = "3G WCDMA", networkRegistrationState = simState,
                        operatorName = operator, azimuthDeg = currentAzimuthDeg,
                        isRealDeviceReading = true,
                        statusNote = "Lectura directa CellInfoWcdma (RSCP/RSSI)"
                    )
                }
                is CellInfoGsm -> {
                    val sig = registered.cellSignalStrength
                    val id = registered.cellIdentity
                    val rssi = sig.dbm.takeIf { it in -120..-30 }
                    val mccVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString?.toIntOrNull() else @Suppress("DEPRECATION") id.mcc.takeIf { it in 100..999 }
                    val mncVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString?.toIntOrNull() else @Suppress("DEPRECATION") id.mnc.takeIf { it in 0..999 }
                    val lacVal = id.lac.takeIf { it != Int.MAX_VALUE && it >= 0 }
                    CellMeasurement(
                        rsrpDbm = null, rsrqDb = null, rssiDbm = rssi, sinrDb = null,
                        band = "GSM", frequencyMHz = null, pci = null,
                        cellId = id.cid.takeIf { it != Int.MAX_VALUE }?.toString() ?: "N/D",
                        mcc = mccVal, mnc = mncVal, lacOrTac = lacVal,
                        technology = "2G GSM", networkRegistrationState = simState,
                        operatorName = operator, azimuthDeg = currentAzimuthDeg,
                        isRealDeviceReading = true,
                        statusNote = "Lectura directa CellInfoGsm (RSSI)"
                    )
                }
                else -> emptyFallback(
                    operator,
                    simState,
                    currentAzimuthDeg,
                    "El dispositivo no reportó celdas LTE/5G activas (emulador o modo avión)."
                )
            }
        } catch (e: Exception) {
            AppLogger.warn("CellularSignalReader", "Error leyendo CellInfo: ${e.message}")
            emptyFallback(operator, simState, currentAzimuthDeg, "No se pudo leer CellInfo: ${e.message}")
        }
    }

    private fun emptyFallback(
        operator: String,
        simState: String,
        azimuth: Float?,
        note: String
    ) = CellMeasurement(
        rsrpDbm = null,
        rsrqDb = null,
        rssiDbm = null,
        sinrDb = null,
        band = "N/D",
        frequencyMHz = null,
        pci = null,
        cellId = "N/D",
        technology = "Sin señal celular",
        networkRegistrationState = simState,
        operatorName = operator,
        azimuthDeg = azimuth,
        isRealDeviceReading = false,
        statusNote = note
    )

    fun earfcnToLteBandFreq(earfcn: Int?): Pair<String, Double?> {
        if (earfcn == null) return "LTE (Banda N/D)" to null
        return when (earfcn) {
            in 0..599 -> "B1" to (2110.0 + 0.1 * earfcn)
            in 600..1199 -> "B2" to (1930.0 + 0.1 * (earfcn - 600))
            in 1200..1949 -> "B3" to (1805.0 + 0.1 * (earfcn - 1200))
            in 1950..2399 -> "B4" to (2110.0 + 0.1 * (earfcn - 1950))
            in 2400..2649 -> "B5" to (869.0 + 0.1 * (earfcn - 2400))
            in 2750..3449 -> "B7" to (2620.0 + 0.1 * (earfcn - 2750))
            in 3450..3799 -> "B8" to (925.0 + 0.1 * (earfcn - 3450))
            in 6150..6449 -> "B20" to (791.0 + 0.1 * (earfcn - 6150))
            in 9210..9659 -> "B28" to (758.0 + 0.1 * (earfcn - 9210))
            in 37750..38249 -> "B38" to (2570.0 + 0.1 * (earfcn - 37750))
            in 38650..39649 -> "B40" to (2300.0 + 0.1 * (earfcn - 38650))
            in 39650..41589 -> "B41" to (2496.0 + 0.1 * (earfcn - 39650))
            in 66436..67335 -> "B66" to (2110.0 + 0.1 * (earfcn - 66436))
            else -> "EARFCN $earfcn" to null
        }
    }

    fun nrarfcnToNrBandFreq(nrarfcn: Int?): Pair<String, Double?> {
        if (nrarfcn == null) return "5G NR (N/D)" to null
        val freqMHz = when {
            nrarfcn < 600_000 -> nrarfcn * 0.005
            nrarfcn < 2_016_667 -> 3000.0 + (nrarfcn - 600_000) * 0.015
            else -> 24250.08 + (nrarfcn - 2_016_667) * 0.06
        }
        val band = when {
            freqMHz in 703.0..803.0 -> "n28"
            freqMHz in 824.0..894.0 -> "n5"
            freqMHz in 1710.0..1880.0 -> "n3"
            freqMHz in 1920.0..2170.0 -> "n1"
            freqMHz in 2496.0..2690.0 -> "n41/n7"
            freqMHz in 3300.0..3800.0 -> "n78"
            freqMHz in 3800.0..4200.0 -> "n77"
            freqMHz in 4400.0..5000.0 -> "n79"
            else -> "NR"
        }
        return band to (kotlin.math.round(freqMHz * 10.0) / 10.0)
    }
}
