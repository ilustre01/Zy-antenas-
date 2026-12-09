package com.example.antenna_engine

import com.example.domain.CellularBand

object FrequencyBandCatalog {
    val defaultBands: List<CellularBand> = listOf(
        // 4G LTE Bands
        CellularBand("LTE_B28", "4G LTE", "B28 (APT 700)", 703.0..748.0, 758.0..803.0, 753.0, "FDD", "Cobertura rural y penetración en interiores"),
        CellularBand("LTE_B20", "4G LTE", "B20 (DD 800)", 832.0..862.0, 791.0..821.0, 826.0, "FDD", "Cobertura rural extendida (Europa/LATAM)"),
        CellularBand("LTE_B5", "4G LTE", "B5 (CLR 850)", 824.0..849.0, 869.0..894.0, 859.0, "FDD", "Sub-1 GHz largo alcance"),
        CellularBand("LTE_B8", "4G LTE", "B8 (E-GSM 900)", 880.0..915.0, 925.0..960.0, 920.0, "FDD", "Cobertura suburbana y rural"),
        CellularBand("LTE_B3", "4G LTE", "B3 (DCS 1800)", 1710.0..1785.0, 1805.0..1880.0, 1795.0, "FDD", "Capacidad urbana y rural media distancia"),
        CellularBand("LTE_B4", "4G LTE", "B4 (AWS-1)", 1710.0..1755.0, 2110.0..2155.0, 1932.5, "FDD", "Requiere ancho de banda amplio (UL 1730 / DL 2130 MHz)"),
        CellularBand("LTE_B66", "4G LTE", "B66 (AWS-3)", 1710.0..1780.0, 2110.0..2200.0, 1955.0, "FDD", "Banda dividida 1.7/2.1 GHz (ideal LPDA o panel ancho)"),
        CellularBand("LTE_B1", "4G LTE", "B1 (IMT 2100)", 1920.0..1980.0, 2110.0..2170.0, 2045.0, "FDD", "Alta capacidad LTE"),
        CellularBand("LTE_B7", "4G LTE", "B7 (IMT-E 2600)", 2500.0..2570.0, 2620.0..2690.0, 2595.0, "FDD", "Alta densidad urbana"),
        CellularBand("LTE_B38", "4G LTE", "B38 (TD 2600)", 2570.0..2620.0, 2570.0..2620.0, 2595.0, "TDD", "LTE TDD 2.6 GHz"),
        CellularBand("LTE_B40", "4G LTE", "B40 (TD 2300)", 2300.0..2400.0, 2300.0..2400.0, 2350.0, "TDD", "LTE TDD 2.3 GHz"),
        CellularBand("LTE_B41", "4G LTE", "B41 (BRS 2500)", 2496.0..2690.0, 2496.0..2690.0, 2593.0, "TDD", "Alta capacidad TDD"),

        // 5G NR Bands
        CellularBand("NR_n28", "5G NR", "n28 (700 MHz)", 703.0..748.0, 758.0..803.0, 753.0, "FDD", "5G sub-GHz largo alcance"),
        CellularBand("NR_n5", "5G NR", "n5 (850 MHz)", 824.0..849.0, 869.0..894.0, 859.0, "FDD", "5G DSS / FDD cobertura amplia"),
        CellularBand("NR_n1", "5G NR", "n1 (2100 MHz)", 1920.0..1980.0, 2110.0..2170.0, 2045.0, "FDD", "5G FDD banda media"),
        CellularBand("NR_n3", "5G NR", "n3 (1800 MHz)", 1710.0..1785.0, 1805.0..1880.0, 1795.0, "FDD", "5G DSS / FDD 1800"),
        CellularBand("NR_n7", "5G NR", "n7 (2600 MHz)", 2500.0..2570.0, 2620.0..2690.0, 2595.0, "FDD", "5G FDD 2.6 GHz"),
        CellularBand("NR_n41", "5G NR", "n41 (2.5 GHz)", 2496.0..2690.0, 2496.0..2690.0, 2593.0, "TDD", "5G banda media TDD"),
        CellularBand("NR_n78", "5G NR", "n78 (C-Band 3.5 GHz)", 3300.0..3800.0, 3300.0..3800.0, 3550.0, "TDD", "5G banda principal ultra-capacidad (3.3–3.8 GHz)"),
        CellularBand("NR_n77", "5G NR", "n77 (3.7 GHz)", 3300.0..4200.0, 3300.0..4200.0, 3750.0, "TDD", "5G banda extendida C-Band"),
        CellularBand("NR_n79", "5G NR", "n79 (4.9 GHz)", 4400.0..5000.0, 4400.0..5000.0, 4700.0, "TDD", "5G alta capacidad 4.4–5.0 GHz")
    )

    data class MultibandCoverageReport(
        val coveredBands: List<CellularBand>,
        val partialBands: List<CellularBand>,
        val uncoveredBands: List<CellularBand>,
        val antennaPassbandMHz: ClosedFloatingPointRange<Double>,
        val summaryEs: String,
        val summaryEn: String
    )

    fun evaluateMultibandCoverage(
        centerFreqMHz: Double,
        estimatedBandwidthMHz: Double,
        targetBands: List<CellularBand>
    ): MultibandCoverageReport {
        val halfBw = estimatedBandwidthMHz / 2.0
        val low = (centerFreqMHz - halfBw).coerceAtLeast(10.0)
        val high = centerFreqMHz + halfBw
        val passband = low..high

        val covered = mutableListOf<CellularBand>()
        val partial = mutableListOf<CellularBand>()
        val uncovered = mutableListOf<CellularBand>()

        for (band in targetBands) {
            val ulIn = band.uplinkMHz.start >= low && band.uplinkMHz.endInclusive <= high
            val dlIn = band.downlinkMHz.start >= low && band.downlinkMHz.endInclusive <= high
            val anyOverlap =
                (band.uplinkMHz.endInclusive >= low && band.uplinkMHz.start <= high) ||
                    (band.downlinkMHz.endInclusive >= low && band.downlinkMHz.start <= high)

            when {
                ulIn && dlIn -> covered += band
                anyOverlap -> partial += band
                else -> uncovered += band
            }
        }

        val summaryEs = buildString {
            append("Ancho de banda estimado: ${low.toInt()}–${high.toInt()} MHz. ")
            if (uncovered.isNotEmpty()) {
                append("NO cubre completamente: ${uncovered.joinToString { it.bandName }}. ")
                append("Para multibanda amplia considere Log-Periódica (LPDA) o antenas dedicadas con combinador.")
            } else if (partial.isNotEmpty()) {
                append("Cobertura parcial en: ${partial.joinToString { it.bandName }} (posible SWR elevado en extremos UL/DL).")
            } else {
                append("Cobertura UL/DL dentro del ancho de banda calculado.")
            }
        }

        val summaryEn = buildString {
            append("Estimated passband: ${low.toInt()}–${high.toInt()} MHz. ")
            if (uncovered.isNotEmpty()) {
                append("Does NOT cover: ${uncovered.joinToString { it.bandName }}. ")
                append("Use a Log-Periodic (LPDA) or dedicated antennas for wide multiband operation.")
            } else if (partial.isNotEmpty()) {
                append("Partial overlap on: ${partial.joinToString { it.bandName }} (check UL/DL VSWR edges).")
            } else {
                append("UL/DL ranges fall within the calculated bandwidth.")
            }
        }

        return MultibandCoverageReport(covered, partial, uncovered, passband, summaryEs, summaryEn)
    }
}
