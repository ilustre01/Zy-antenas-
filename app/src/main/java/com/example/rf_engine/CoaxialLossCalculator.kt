package com.example.rf_engine

import com.example.core.PhysicsConstants.round2
import com.example.domain.CoaxialCableSpec
import com.example.domain.CoaxialLossResult
import kotlin.math.ln
import kotlin.math.pow

object CoaxialLossCalculator {

    val defaultCables: List<CoaxialCableSpec> = listOf(
        CoaxialCableSpec(1, "RG-58 C/U", "Genérico", 50.0, 0.66, 15.8, 52.0, 78.0, 96.0, 118.0, 4.95),
        CoaxialCableSpec(2, "RG-213/U", "Belden / Genérico", 50.0, 0.66, 6.9, 24.5, 37.0, 46.5, 57.0, 10.3),
        CoaxialCableSpec(3, "LMR-195", "Times Microwave", 50.0, 0.80, 11.6, 36.5, 53.0, 64.5, 76.0, 4.95),
        CoaxialCableSpec(4, "LMR-240", "Times Microwave", 50.0, 0.84, 7.9, 25.0, 36.8, 44.5, 52.5, 6.1),
        CoaxialCableSpec(5, "H155 PE", "Belden", 50.0, 0.81, 9.2, 29.6, 43.2, 52.8, 62.4, 5.4),
        CoaxialCableSpec(6, "LMR-400", "Times Microwave", 50.0, 0.85, 4.1, 13.0, 19.2, 23.6, 28.0, 10.29),
        CoaxialCableSpec(7, "LMR-600", "Times Microwave", 50.0, 0.87, 2.6, 8.2, 12.1, 15.0, 17.9, 14.99),
        CoaxialCableSpec(8, "RG-6/U (75 Ω)", "CommScope", 75.0, 0.82, 6.7, 20.3, 29.5, 36.0, 43.0, 6.9)
    )

    fun interpolateAttenuationDbPer100m(cable: CoaxialCableSpec, frequencyMHz: Double): Double {
        val points = listOf(
            100.0 to cable.attenuationDbPer100mAt100MHz,
            900.0 to cable.attenuationDbPer100mAt900MHz,
            1800.0 to cable.attenuationDbPer100mAt1800MHz,
            2600.0 to cable.attenuationDbPer100mAt2600MHz,
            3500.0 to cable.attenuationDbPer100mAt3500MHz
        )
        if (frequencyMHz <= 100.0) {
            return cable.attenuationDbPer100mAt100MHz * kotlin.math.sqrt(frequencyMHz / 100.0)
        }
        if (frequencyMHz >= 3500.0) {
            return cable.attenuationDbPer100mAt3500MHz * kotlin.math.sqrt(frequencyMHz / 3500.0)
        }
        for (i in 0 until points.size - 1) {
            val (f1, a1) = points[i]
            val (f2, a2) = points[i + 1]
            if (frequencyMHz in f1..f2) {
                val t = (ln(frequencyMHz) - ln(f1)) / (ln(f2) - ln(f1))
                return a1 + t * (a2 - a1)
            }
        }
        return cable.attenuationDbPer100mAt1800MHz
    }

    fun calculateLoss(
        cable: CoaxialCableSpec,
        frequencyMHz: Double,
        lengthMeters: Double,
        connectorCount: Int = 2,
        adapterCount: Int = 0
    ): CoaxialLossResult {
        val att100 = interpolateAttenuationDbPer100m(cable, frequencyMHz)
        val attPerMeter = att100 / 100.0
        val cableLoss = attPerMeter * lengthMeters
        val perConnector = if (frequencyMHz > 2500.0) 0.25 else 0.15
        val perAdapter = if (frequencyMHz > 2500.0) 0.45 else 0.30
        val connLoss = connectorCount * perConnector + adapterCount * perAdapter
        // Include 75->50 Ohm mismatch reflection note (~0.18 dB theoretical)
        val impedancePenalty = if (kotlin.math.abs(cable.impedanceOhm - 50.0) > 10.0) 0.2 else 0.0
        val total = cableLoss + connLoss + impedancePenalty
        val efficiencyPct = (10.0.pow(-total / 10.0) * 100.0).coerceIn(0.1, 100.0)

        val noteEs = when {
            total >= 6.0 -> "Pérdida crítica (${round2(total)} dB): pierde >75% de la potencia. Acorte el cable o migre a LMR-400 / router exterior PoE."
            total >= 3.0 -> "Pérdida moderada-alta (${round2(total)} dB): equivale a reducir la ganancia de antena a la mitad."
            else -> "Pérdida aceptable (${round2(total)} dB): conserva el ${round2(efficiencyPct)}% de la señal captada."
        }
        val noteEn = when {
            total >= 6.0 -> "Critical loss (${round2(total)} dB): >75% signal power lost. Shorten run or switch to LMR-400 / outdoor PoE CPE."
            total >= 3.0 -> "Moderate-high loss (${round2(total)} dB): halves effective antenna power."
            else -> "Acceptable loss (${round2(total)} dB): preserves ${round2(efficiencyPct)}% of captured signal."
        }

        return CoaxialLossResult(
            cable = cable,
            frequencyMHz = frequencyMHz,
            lengthMeters = lengthMeters,
            connectorCount = connectorCount,
            adapterCount = adapterCount,
            cableLossDb = round2(cableLoss),
            connectorLossDb = round2(connLoss + impedancePenalty),
            totalLossDb = round2(total),
            attenuationDbPerMeter = round2(attPerMeter),
            powerEfficiencyPct = round2(efficiencyPct),
            rxImpactNoteEs = noteEs,
            rxImpactNoteEn = noteEn
        )
    }
}
