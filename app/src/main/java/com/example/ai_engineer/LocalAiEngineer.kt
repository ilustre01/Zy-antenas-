package com.example.ai_engineer

import com.example.antenna_engine.AntennaPhysicsEngine
import com.example.antenna_engine.FrequencyBandCatalog
import com.example.core.PhysicsConstants.round1
import com.example.core.PhysicsConstants.round2
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaType
import com.example.domain.CellMeasurement
import com.example.domain.CoaxialLossResult
import com.example.domain.ConductorMaterial
import com.example.domain.SimulationResultModel

data class AiEngineeringResponse(
    val query: String,
    val summary: String,
    val datosUtilizados: List<String>,
    val calculos: List<String>,
    val suposiciones: List<String>,
    val resultadoEsperado: String,
    val nivelConfianzaPct: Int,
    val metodoVerificacion: String,
    val recommendedDesign: AntennaDesignSpec? = null
)

data class DiagnosticCheckItem(
    val categoryEs: String,
    val categoryEn: String,
    val status: DiagnosticStatus,
    val findingEs: String,
    val findingEn: String
)

enum class DiagnosticStatus { OPTIMAL, WARNING, CRITICAL, UNKNOWN }

data class InstallationDiagnosticReport(
    val overallStatus: DiagnosticStatus,
    val headlineEs: String,
    val headlineEn: String,
    val rootCauseCategoryEs: String,
    val rootCauseCategoryEn: String,
    val checks: List<DiagnosticCheckItem>,
    val stepByStepActionsEs: List<String>,
    val stepByStepActionsEn: List<String>
)

data class OptimizationResult(
    val baselineSpec: AntennaDesignSpec,
    val optimizedSpec: AntennaDesignSpec,
    val baselineVswr: Double,
    val optimizedVswr: Double,
    val baselineGainDbi: Double,
    val optimizedGainDbi: Double,
    val rationaleEs: String,
    val rationaleEn: String
)

/**
 * 100% Offline Engineering AI & Optimization Engine.
 * Combines AntennaPhysicsEngine, ElectromagneticSolver, RF rules, and measured telemetry.
 * Never claims signal improvement without backing calculations/measurements.
 */
object LocalAiEngineer {

    fun answerEngineeringQuery(
        query: String,
        activeSpec: AntennaDesignSpec,
        lastMeasurement: CellMeasurement?,
        coaxLoss: CoaxialLossResult?,
        sim: SimulationResultModel?
    ): AiEngineeringResponse {
        val q = query.lowercase()
        val freq = extractFrequencyFromText(q) ?: activeSpec.input.targetFreqMHz

        // Intent 1: Rural / weak signal / antenna selection
        if (q.contains("rural") || q.contains("lejos") || q.contains("torre") || q.contains("mejorar") || q.contains("weak") || q.contains("improve")) {
            val recommendedType = if (freq < 2200.0) AntennaType.YAGI_UDA else AntennaType.DISH_PARABOLIC
            val recInput = activeSpec.input.copy(
                modelName = if (recommendedType == AntennaType.YAGI_UDA) "Yagi-Uda 11 el. (${freq.toInt()} MHz)" else "Disco Parabólico (${freq.toInt()} MHz)",
                antennaType = recommendedType,
                targetFreqMHz = freq,
                elementCount = if (recommendedType == AntennaType.YAGI_UDA) 11 else 7,
                material = ConductorMaterial.ALUMINUM_6063
            )
            val recSpec = AntennaPhysicsEngine.calculateDesign(recInput)
            val rsrpInfo = lastMeasurement?.rsrpDbm?.let { "$it dBm" } ?: "Sin lectura RSRP real capturada aún"
            val coaxPenalty = coaxLoss?.totalLossDb ?: 0.0
            val netGain = round1((recSpec.estimatedGainDbi ?: 12.0) - coaxPenalty)

            return AiEngineeringResponse(
                query = query,
                summary = "Para enlaces rurales o de larga distancia en ${freq.toInt()} MHz, se propone evaluar ${recSpec.input.modelName} con ganancia calculada de ${recSpec.estimatedGainDbi} dBi y cable de baja pérdida.",
                datosUtilizados = listOf(
                    "Frecuencia objetivo: ${freq.toInt()} MHz (λ = ${recSpec.wavelengthMm} mm)",
                    "Lectura celular actual: $rsrpInfo",
                    "Pérdida de cable coaxial registrada: ${round2(coaxPenalty)} dB"
                ),
                calculos = listOf(
                    "Ganancia teórica calculada (${recSpec.input.antennaType.displayNameEs}): ${recSpec.estimatedGainDbi} dBi",
                    "Ganancia neta en conector módem = ${recSpec.estimatedGainDbi} dBi - ${round2(coaxPenalty)} dB = $netGain dBi",
                    "Longitud total estimada: ${round1(recSpec.totalLengthMm / 10.0)} cm"
                ),
                suposiciones = listOf(
                    "Se asume línea de vista parcial o despejada hacia la celda servidora y polarización coincidente (${recSpec.polarization.labelEs}).",
                    "Si la pérdida del cable supera 4 dB, el beneficio de la antena se reduce proporcionalmente."
                ),
                resultadoEsperado = if (lastMeasurement?.rsrpDbm != null) {
                    "Balance de enlace neto calculado de +$netGain dBi respecto a antena isotrópica; requiere prueba de barrido azimutal en sitio para confirmar mejora de RSRP/SINR."
                } else {
                    "Sin medición RSRP previa no es posible garantizar mejora de dBm; capture una lectura base en el Analizador LTE/5G antes de instalar."
                },
                nivelConfianzaPct = if (lastMeasurement?.isRealDeviceReading == true) 86 else 72,
                metodoVerificacion = "1) Medir S11/ROE con VNA en ${freq.toInt()} MHz (objetivo ROE < 1.5:1). 2) Usar Alineador Direccional girando cada 10° y comparando RSRP y SINR.",
                recommendedDesign = recSpec
            )
        }

        // Intent 2: Cable loss / Coaxial
        if (q.contains("cable") || q.contains("coax") || q.contains("pérdida") || q.contains("loss") || q.contains("lmr")) {
            val cInfo = coaxLoss
            return AiEngineeringResponse(
                query = query,
                summary = if (cInfo != null) {
                    "Análisis coaxial (${cInfo.cable.name} a ${cInfo.frequencyMHz.toInt()} MHz, ${cInfo.lengthMeters} m): pérdida total calculada de ${cInfo.totalLossDb} dB (${cInfo.powerEfficiencyPct}% eficiencia)."
                } else {
                    "A frecuencias 4G/5G (1800–3500 MHz), el cable RG-58 pierde ~0.78–1.18 dB/m; use LMR-400 o instale el módem en caja estanca cerca de la antena."
                },
                datosUtilizados = listOfNotNull(
                    cInfo?.let { "Cable: ${it.cable.name} (${it.cable.impedanceOhm} Ω), ${it.lengthMeters} m, ${it.connectorCount} conectores" },
                    "Frecuencia evaluada: ${(cInfo?.frequencyMHz ?: freq).toInt()} MHz"
                ),
                calculos = listOf(
                    "Atenuación cable: ${cInfo?.cableLossDb ?: "N/D"} dB + Conectores/Adaptadores: ${cInfo?.connectorLossDb ?: "N/D"} dB",
                    "Margen de mejora al pasar de RG-58 a LMR-400 en 10 m a 1800 MHz: ~5.8 dB recuperados"
                ),
                suposiciones = listOf(
                    "Conectores crimpados/soldados correctamente sin humedad ni agua en el dieléctrico."
                ),
                resultadoEsperado = cInfo?.rxImpactNoteEs ?: "Reducir la tirada coaxial a < 5 m o migrar a LMR-400 minimiza pérdidas de inserción.",
                nivelConfianzaPct = 94,
                metodoVerificacion = "Medir pérdida de inserción S21 con VNA o comparar RSRP directo con pigtail corto frente a bajada larga."
            )
        }

        // Intent 3: Multiband / 5G / LTE bands
        if (q.contains("banda") || q.contains("multibanda") || q.contains("5g") || q.contains("n78") || q.contains("band")) {
            val lpda = AntennaPhysicsEngine.calculateDesign(
                AntennaDesignInput(
                    modelName = "LPDA Multibanda 700–2700 MHz",
                    antennaType = AntennaType.LOG_PERIODIC,
                    targetFreqMHz = 700.0,
                    upperFreqMHz = 2700.0,
                    conductorDiameterMm = 6.0,
                    material = ConductorMaterial.ALUMINUM_6063
                )
            )
            val bands = FrequencyBandCatalog.evaluateMultibandCoverage(
                activeSpec.input.targetFreqMHz,
                activeSpec.estimatedBandwidthMHz,
                FrequencyBandCatalog.defaultBands.filter { it.id in listOf("LTE_B28", "LTE_B3", "LTE_B7", "NR_n78") }
            )
            return AiEngineeringResponse(
                query = query,
                summary = "Su diseño actual (${activeSpec.input.modelName}) cubre aprox. ${bands.antennaPassbandMHz.start.toInt()}–${bands.antennaPassbandMHz.endInclusive.toInt()} MHz. ${bands.summaryEs}",
                datosUtilizados = listOf(
                    "Diseño activo: ${activeSpec.input.antennaType.displayNameEs} @ ${activeSpec.input.targetFreqMHz.toInt()} MHz",
                    "Ancho de banda calculado: ${activeSpec.estimatedBandwidthMHz} MHz"
                ),
                calculos = listOf(
                    "Una Yagi/Biquad resonante cubre 6–14% de ancho de banda relativo.",
                    "Para cubrir 700–2700 MHz simultáneamente se requiere Log-Periódica (LPDA, τ=0.88, ${lpda.directorDimensionsMm.size + 1} elementos)."
                ),
                suposiciones = listOf(
                    "La banda 5G n78 (3500 MHz) requiere elementos más cortos y precisión milimétrica (±0.5 mm)."
                ),
                resultadoEsperado = "Evitar desadaptación de impedancia (ROE > 3:1) fuera de banda utilizando LPDA o antenas separadas por rango.",
                nivelConfianzaPct = 91,
                metodoVerificacion = "Barrer S11 en todo el rango de bandas objetivo y verificar que VSWR < 2.0:1 en cada banda UL y DL.",
                recommendedDesign = lpda
            )
        }

        // Default engineering audit of current design + simulation
        val simInfo = sim?.let { "Resonancia simulada ${it.resonantFreqMHz} MHz, min ROE ${it.minVswr}:1, S11 ${it.minS11Db} dB" }
            ?: "Sin barrido simulado aún"
        return AiEngineeringResponse(
            query = query,
            summary = "Auditoría técnica de '${activeSpec.input.modelName}' (${activeSpec.input.antennaType.displayNameEs} @ ${activeSpec.input.targetFreqMHz.toInt()} MHz): ganancia calculada ${activeSpec.estimatedGainDbi ?: "N/D"} dBi, longitud ${round1(activeSpec.totalLengthMm / 10.0)} cm.",
            datosUtilizados = listOf(
                "Geometría: ${activeSpec.input.antennaType.displayNameEs}, ${activeSpec.input.elementCount} elementos, material ${activeSpec.input.material.displayNameEs}",
                "Diámetro conductor: ${activeSpec.input.conductorDiameterMm} mm (factor acortamiento k=${activeSpec.endEffectFactor})",
                "Simulación local: $simInfo"
            ),
            calculos = activeSpec.formulaNotesEs,
            suposiciones = listOf(
                "Cálculo en espacio libre; estructuras metálicas a menos de 1λ (${activeSpec.wavelengthMm} mm) desvían la impedancia.",
                "Los valores marcados CALCULADO/SIMULADO deben validarse con medición física."
            ),
            resultadoEsperado = "Impedancia en alimentación ~${activeSpec.feedImpedanceOhm} Ω y relación F/B estimada ${activeSpec.frontToBackDb} dB.",
            nivelConfianzaPct = 88,
            metodoVerificacion = "Revisar plano de cortes en Build Lab y verificar ROE/S11 real tras construir."
        )
    }

    /** Parameter optimizer sweeping candidate element counts & diameters to maximize gain/VSWR figure of merit */
    fun optimizeDesign(baseInput: AntennaDesignInput): OptimizationResult {
        val baseSpec = AntennaPhysicsEngine.calculateDesign(baseInput)
        val baseSim = com.example.simulation_engine.ElectromagneticSolver.runLocalSimulation(baseSpec)

        var bestSpec = baseSpec
        var bestSim = baseSim
        var bestScore = scoreCandidate(baseSpec, baseSim)

        val candidateElements = listOf(
            baseInput.elementCount,
            (baseInput.elementCount + 2).coerceAtMost(14),
            (baseInput.elementCount + 4).coerceAtMost(16)
        ).distinct()
        val candidateDiameters = listOf(baseInput.conductorDiameterMm, 6.0, 8.0, 10.0).distinct()
        val candidateMaterials = listOf(baseInput.material, ConductorMaterial.ALUMINUM_6063, ConductorMaterial.COPPER).distinct()

        for (els in candidateElements) {
            for (diam in candidateDiameters) {
                for (mat in candidateMaterials) {
                    val candInput = baseInput.copy(elementCount = els, conductorDiameterMm = diam, material = mat)
                    val candSpec = AntennaPhysicsEngine.calculateDesign(candInput)
                    val candSim = com.example.simulation_engine.ElectromagneticSolver.runLocalSimulation(candSpec)
                    val score = scoreCandidate(candSpec, candSim)
                    if (score > bestScore) {
                        bestScore = score
                        bestSpec = candSpec
                        bestSim = candSim
                    }
                }
            }
        }

        return OptimizationResult(
            baselineSpec = baseSpec,
            optimizedSpec = bestSpec,
            baselineVswr = baseSim.minVswr,
            optimizedVswr = bestSim.minVswr,
            baselineGainDbi = baseSpec.estimatedGainDbi ?: 0.0,
            optimizedGainDbi = bestSpec.estimatedGainDbi ?: 0.0,
            rationaleEs = "Se evaluaron combinaciones de elementos (${candidateElements.joinToString()}), diámetros (${candidateDiameters.joinToString()} mm) y conductividad de material. El candidato óptimo eleva la eficiencia de radiación a ${bestSim.radiationEfficiencyPct}% y mejora el ancho de banda a ${bestSim.bandwidthVswr2MHz} MHz.",
            rationaleEn = "Evaluated candidate element counts, conductor diameters, and materials. Selected configuration raises radiation efficiency to ${bestSim.radiationEfficiencyPct}% and VSWR<2 bandwidth to ${bestSim.bandwidthVswr2MHz} MHz."
        )
    }

    private fun scoreCandidate(spec: AntennaDesignSpec, sim: SimulationResultModel): Double {
        val gain = spec.estimatedGainDbi ?: 2.0
        val vswrPenalty = (sim.minVswr - 1.0) * 3.0
        val effBonus = sim.radiationEfficiencyPct * 0.05
        return gain + effBonus - vswrPenalty
    }

    fun runDiagnostics(
        measurement: CellMeasurement?,
        coaxLoss: CoaxialLossResult?,
        activeSpec: AntennaDesignSpec,
        isMimoConfigured: Boolean,
        dlMbps: Double?,
        ulMbps: Double?
    ): InstallationDiagnosticReport {
        val checks = mutableListOf<DiagnosticCheckItem>()

        // 1. Signal Quality (RSRP / RSRQ)
        val rsrp = measurement?.rsrpDbm
        val rsrq = measurement?.rsrqDb
        val sinr = measurement?.sinrDb
        val sigStatus = when {
            rsrp == null -> DiagnosticStatus.UNKNOWN
            rsrp >= -90 -> DiagnosticStatus.OPTIMAL
            rsrp >= -105 -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.CRITICAL
        }
        checks += DiagnosticCheckItem(
            "Calidad de señal (RSRP/RSRQ)",
            "Signal Quality (RSRP/RSRQ)",
            sigStatus,
            if (rsrp != null) "RSRP: $rsrp dBm, RSRQ: ${rsrq ?: "N/D"} dB (${measurement.technology} ${measurement.band})"
            else "Sin lectura celular real disponible (${measurement?.statusNote ?: "conceder permisos"})",
            if (rsrp != null) "RSRP: $rsrp dBm, RSRQ: ${rsrq ?: "N/A"} dB"
            else "No real cellular reading available"
        )

        // 2. Interference / SINR
        val intStatus = when {
            sinr == null -> DiagnosticStatus.UNKNOWN
            sinr >= 13 -> DiagnosticStatus.OPTIMAL
            sinr >= 3 -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.CRITICAL
        }
        checks += DiagnosticCheckItem(
            "Interferencias / SINR",
            "Interference / SINR",
            intStatus,
            when {
                sinr == null -> "SINR no reportado por el módem/sistema."
                sinr < 3 && (rsrp ?: -120) > -95 -> "RSRP fuerte ($rsrp dBm) pero SINR bajo ($sinr dB): indica interferencia cocanal o desalineación hacia celda vecina."
                else -> "SINR medido: $sinr dB."
            },
            if (sinr != null) "Measured SINR: $sinr dB" else "SINR not exposed by modem"
        )

        // 3. Coaxial Cable Loss
        val lossDb = coaxLoss?.totalLossDb
        val cableStatus = when {
            lossDb == null -> DiagnosticStatus.UNKNOWN
            lossDb <= 3.0 -> DiagnosticStatus.OPTIMAL
            lossDb <= 5.5 -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.CRITICAL
        }
        checks += DiagnosticCheckItem(
            "Pérdidas del cable coaxial",
            "Coaxial Cable Losses",
            cableStatus,
            if (coaxLoss != null) "${coaxLoss.cable.name} (${coaxLoss.lengthMeters} m): pérdida total ${coaxLoss.totalLossDb} dB."
            else "Sin perfil coaxial calculado.",
            if (coaxLoss != null) "${coaxLoss.cable.name}: ${coaxLoss.totalLossDb} dB loss" else "No cable profile calculated"
        )

        // 4. Alignment & Band match
        val bandCovered = measurement?.frequencyMHz?.let { mFreq ->
            val halfBw = activeSpec.estimatedBandwidthMHz / 2.0
            mFreq in (activeSpec.input.targetFreqMHz - halfBw)..(activeSpec.input.targetFreqMHz + halfBw)
        }
        val bandStatus = when (bandCovered) {
            true -> DiagnosticStatus.OPTIMAL
            false -> DiagnosticStatus.CRITICAL
            null -> DiagnosticStatus.WARNING
        }
        checks += DiagnosticCheckItem(
            "Banda y orientación de antena",
            "Band & Antenna Alignment",
            bandStatus,
            when (bandCovered) {
                true -> "Antena sintonizada a ${activeSpec.input.targetFreqMHz.toInt()} MHz coincide con celda medida (${measurement?.frequencyMHz} MHz)."
                false -> "Desajuste de banda: antena diseñada para ${activeSpec.input.targetFreqMHz.toInt()} MHz, celda medida en ${measurement?.frequencyMHz} MHz."
                null -> "Orientación actual: ${measurement?.azimuthDeg?.toInt() ?: "N/D"}° (use Alineador Direccional)."
            },
            if (bandCovered == false) "Band mismatch between antenna and measured cell" else "Band / alignment check"
        )

        // 5. MIMO Configuration
        checks += DiagnosticCheckItem(
            "Configuración MIMO",
            "MIMO Configuration",
            if (isMimoConfigured) DiagnosticStatus.OPTIMAL else DiagnosticStatus.WARNING,
            if (isMimoConfigured) "MIMO habilitado (diversidad espacial o polarización cruzada ±45°)."
            else "Operando en SISO (1 antena); MIMO 2×2 o 4×4 mejora capacidad y SINR.",
            if (isMimoConfigured) "MIMO enabled" else "SISO single-port setup"
        )

        // Root cause classification (Antenna vs Interference vs Congestion vs Operator)
        val (rootEs, rootEn) = when {
            bandCovered == false -> "Problema de antena / desajuste de banda" to "Antenna / Band Mismatch"
            lossDb != null && lossDb > 5.5 -> "Pérdidas excesivas en cable coaxial / conectores" to "Excessive Coaxial / Connector Loss"
            rsrp != null && rsrp > -90 && sinr != null && sinr < 3 -> "Interferencia RF cocanal o celda vecina (PCI)" to "RF Interference / Pilot Pollution"
            rsrp != null && rsrp > -88 && sinr != null && sinr > 12 && dlMbps != null && dlMbps < 8.0 ->
                "Congestión de celda o límite de plan del operador" to "Cell Congestion or Carrier Throttling"
            rsrp != null && rsrp < -105 -> "Señal débil (requiere mayor ganancia/altura de antena)" to "Weak Coverage (Needs Higher Gain/Elevation)"
            else -> "Instalación estable / verificación recomendada" to "Installation Nominal / Verification Recommended"
        }

        val overall = when {
            checks.any { it.status == DiagnosticStatus.CRITICAL } -> DiagnosticStatus.CRITICAL
            checks.any { it.status == DiagnosticStatus.WARNING } -> DiagnosticStatus.WARNING
            checks.all { it.status == DiagnosticStatus.UNKNOWN } -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.OPTIMAL
        }

        val headlineEs = when (overall) {
            DiagnosticStatus.OPTIMAL -> "Instalación Óptima"
            DiagnosticStatus.WARNING -> "Requiere Ajustes"
            DiagnosticStatus.CRITICAL -> "Falla Crítica Detectada"
            DiagnosticStatus.UNKNOWN -> "Datos Incompletos"
        }
        val headlineEn = when (overall) {
            DiagnosticStatus.OPTIMAL -> "Optimal Installation"
            DiagnosticStatus.WARNING -> "Tuning Recommended"
            DiagnosticStatus.CRITICAL -> "Critical Issue Detected"
            DiagnosticStatus.UNKNOWN -> "Insufficient Telemetry"
        }

        val stepsEs = listOf(
            "Paso 1: Verifique que la frecuencia de la antena (${activeSpec.input.targetFreqMHz.toInt()} MHz) coincida con la banda activa de la torre.",
            "Paso 2: Inspeccione conectores y pérdidas del coaxial (mantener < 3 dB totales).",
            "Paso 3: Realice un barrido de 360° en pasos de 15° con el Alineador Direccional maximizando SINR y RSRP.",
            "Paso 4: Si RSRP > -85 dBm y SINR > 12 dB pero la descarga (${dlMbps ?: "N/D"} Mbps) es baja, el cuello de botella es congestión de torre o configuración del módem."
        )
        val stepsEn = listOf(
            "Step 1: Verify antenna center frequency (${activeSpec.input.targetFreqMHz.toInt()} MHz) matches the serving cell band.",
            "Step 2: Inspect coax connectors and keep total feeder loss < 3 dB.",
            "Step 3: Sweep 360° in 15° steps with Antenna Alignment maximizing SINR and RSRP.",
            "Step 4: If RSRP > -85 dBm and SINR > 12 dB yet throughput is low, the bottleneck is tower congestion or carrier policy."
        )

        return InstallationDiagnosticReport(
            overallStatus = overall,
            headlineEs = headlineEs,
            headlineEn = headlineEn,
            rootCauseCategoryEs = rootEs,
            rootCauseCategoryEn = rootEn,
            checks = checks,
            stepByStepActionsEs = stepsEs,
            stepByStepActionsEn = stepsEn
        )
    }

    private fun extractFrequencyFromText(text: String): Double? {
        val mhzMatch = Regex("""(\d{3,4})\s*mhz""").find(text)
        if (mhzMatch != null) return mhzMatch.groupValues[1].toDoubleOrNull()
        val ghzMatch = Regex("""(\d(\.\d+)?)\s*ghz""").find(text)
        if (ghzMatch != null) return ghzMatch.groupValues[1].toDoubleOrNull()?.times(1000.0)
        return when {
            text.contains("b28") || text.contains("700") -> 750.0
            text.contains("b3") || text.contains("1800") -> 1800.0
            text.contains("b7") || text.contains("2600") -> 2600.0
            text.contains("n78") || text.contains("3500") -> 3500.0
            else -> null
        }
    }
}
