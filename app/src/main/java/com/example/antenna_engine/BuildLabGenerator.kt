package com.example.antenna_engine

import com.example.core.PhysicsConstants.round1
import com.example.core.PhysicsConstants.round2
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaType
import com.example.domain.BuildMaterialItem
import com.example.domain.BuildPlan

object BuildLabGenerator {

    fun generateBuildPlan(
        spec: AntennaDesignSpec,
        availableStockNotes: String = ""
    ): BuildPlan {
        val mat = spec.input.material
        val dMm = spec.input.conductorDiameterMm
        val items = mutableListOf<BuildMaterialItem>()

        when (spec.input.antennaType) {
            AntennaType.YAGI_UDA -> {
                items += BuildMaterialItem(
                    "Varilla/tubo ${mat.displayNameEs} (Reflector)",
                    "${mat.displayNameEn} rod (Reflector)",
                    "Ø ${dMm} mm",
                    spec.reflectorDimensionMm,
                    1,
                    "ud."
                )
                items += BuildMaterialItem(
                    "Varilla/tubo ${mat.displayNameEs} (Excitado)",
                    "${mat.displayNameEn} rod (Driven)",
                    "Ø ${dMm} mm (cortar +15 mm si es dipolo doblado)",
                    spec.drivenDimensionMm,
                    1,
                    "ud."
                )
                spec.directorDimensionsMm.forEachIndexed { idx, len ->
                    items += BuildMaterialItem(
                        "Varilla ${mat.displayNameEs} (Director ${idx + 1})",
                        "${mat.displayNameEn} rod (Director ${idx + 1})",
                        "Ø ${dMm} mm",
                        len,
                        1,
                        "ud."
                    )
                }
                items += BuildMaterialItem(
                    "Perfil cuadrado aluminio (Boom)",
                    "Square aluminum boom",
                    "18×18 mm",
                    round1(spec.totalLengthMm + 40.0),
                    1,
                    "ud."
                )
            }
            AntennaType.BIQUAD, AntennaType.DOUBLE_BIQUAD -> {
                val wireTotal = spec.directorDimensionsMm.getOrNull(1) ?: (spec.drivenDimensionMm * 8.0)
                val refH = spec.directorDimensionsMm.firstOrNull() ?: spec.reflectorDimensionMm
                items += BuildMaterialItem(
                    "Alambre cobre/aluminio continuo (Lazos)",
                    "Solid wire for loops",
                    "Ø ${dMm} mm (lado ${spec.drivenDimensionMm} mm)",
                    wireTotal,
                    1,
                    "tramo"
                )
                items += BuildMaterialItem(
                    "Lámina aluminio reflector",
                    "Aluminum reflector plate",
                    "Espesor 1.5–2.0 mm (${spec.reflectorDimensionMm}×${refH} mm)",
                    spec.reflectorDimensionMm,
                    1,
                    "lámina"
                )
                items += BuildMaterialItem(
                    "Tubo soporte aislante PTFE/PVC",
                    "PTFE/PVC standoff",
                    "Separación reflector-lazo",
                    spec.elementSpacingsMm.firstOrNull() ?: 20.0,
                    2,
                    "uds."
                )
            }
            AntennaType.LOG_PERIODIC -> {
                items += BuildMaterialItem(
                    "Boom paralelo aluminio (Par A/B)",
                    "Twin aluminum feeder boom",
                    "Tubo 12×12 mm aislado",
                    spec.totalLengthMm,
                    2,
                    "uds."
                )
                items += BuildMaterialItem(
                    "Semidipolos ${mat.displayNameEs}",
                    "${mat.displayNameEn} half-elements",
                    "Ø ${dMm} mm (longitudes de ${spec.reflectorDimensionMm} a ${spec.directorDimensionsMm.lastOrNull() ?: 40.0} mm)",
                    spec.reflectorDimensionMm,
                    (spec.directorDimensionsMm.size + 1) * 2,
                    "pzas."
                )
            }
            else -> {
                items += BuildMaterialItem(
                    "Elemento radiante ${mat.displayNameEs}",
                    "${mat.displayNameEn} radiating element",
                    "Ø ${dMm} mm",
                    spec.drivenDimensionMm,
                    if (spec.input.antennaType == AntennaType.MIMO_4X4) 4 else if (spec.input.antennaType == AntennaType.MIMO_2X2) 2 else 1,
                    "uds."
                )
                if (spec.reflectorDimensionMm > 0.0) {
                    items += BuildMaterialItem(
                        "Reflector / Plano de tierra",
                        "Reflector / Ground plane",
                        "Aluminio 1.5 mm o radiales",
                        spec.reflectorDimensionMm,
                        1,
                        "ud."
                    )
                }
            }
        }

        items += BuildMaterialItem(
            "Conector RF (N-hembra o SMA)",
            "RF Connector (N-Female or SMA)",
            "50 Ω baja pérdida",
            0.0,
            if (spec.input.antennaType == AntennaType.MIMO_4X4) 4 else if (spec.input.antennaType == AntennaType.MIMO_2X2) 2 else 1,
            "uds."
        )
        items += BuildMaterialItem(
            "Cable coaxial 50 Ω (LMR-240/400)",
            "50 Ω Coaxial cable (LMR-240/400)",
            "Con terminaciones selladas",
            5000.0,
            1,
            "tramo 5 m"
        )
        items += BuildMaterialItem(
            "Abrazaderas y soportes aislantes",
            "Mounting U-bolts & insulated clips",
            "Acero inox / Nylon UV",
            0.0,
            4,
            "uds."
        )

        if (availableStockNotes.isNotBlank()) {
            items += BuildMaterialItem(
                "Material disponible indicado",
                "User-provided stock",
                availableStockNotes.take(80),
                0.0,
                1,
                "lote",
                stockStatus = "En inventario"
            )
        }

        val toolsEs = listOf(
            "Calibrador Vernier o flexómetro milimétrico (±0.5 mm)",
            "Sierra para metales o cortatubos",
            "Taladro con brocas para metal (${dMm} mm y M4)",
            "Soldador de estaño ≥ 60 W / pasta flux (para cobre/latón)",
            "Multímetro (continuidad/cortocircuitos) y VNA/SWR para ajuste final"
        )
        val toolsEn = listOf(
            "Vernier caliper or millimeter tape (±0.5 mm)",
            "Hacksaw or tubing cutter",
            "Metal drill & bits (${dMm} mm & M4)",
            "Soldering iron ≥ 60 W + flux (for copper/brass feeds)",
            "Multimeter (continuity check) & VNA/SWR analyzer for final tuning"
        )

        val stepsEs = listOf(
            "1. Verificar tolerancia de corte: a ${spec.input.targetFreqMHz.toInt()} MHz un error de ±2 mm desplaza la resonancia; corte las piezas al tamaño exacto de la tabla.",
            "2. Marcar posiciones sobre el boom o reflector partiendo desde el borde trasero (origen 0.0 mm).",
            "3. Perforar e instalar aisladores pasantes si el boom es metálico, o fijar mediante montaje simétrico en el centro eléctrico.",
            "4. Ensamblar el punto de alimentación (${spec.feedPointDescription}) evitando bucles largos de conductor expuesto.",
            "5. Verificar con multímetro ausencia de cortocircuitos indebidos (nota: un dipolo doblado o Gamma Match sí marca continuidad DC).",
            "6. Sellar el punto de alimentación con silicona neutra o cinta vulcanizable y medir ROE/S11 con VNA antes de montar en mástil."
        )
        val stepsEn = listOf(
            "1. Check cutting tolerances: at ${spec.input.targetFreqMHz.toInt()} MHz a ±2 mm error shifts resonance; cut parts to exact table lengths.",
            "2. Mark element centers along the boom or reflector starting from the rear reference datum (0.0 mm).",
            "3. Drill and install insulating bushings on conductive booms or clamp symmetrically at the RF zero-voltage midpoint.",
            "4. Solder/attach feed assembly (${spec.feedPointDescription}) keeping exposed leads minimal.",
            "5. Check with a multimeter for unintended shorts (note: folded dipoles and gamma matches show DC continuity).",
            "6. Weatherproof the feedpoint with neutral-cure silicone or self-amalgamating tape and sweep VSWR/S11 before mast mounting."
        )

        val warnEs = (spec.warningsEs + listOf(
            "Seguridad: No instalar antenas cerca de líneas eléctricas aéreas (mantener distancia ≥ 2× altura del mástil).",
            "Protección contra rayos: aterrizar el mástil con cable de cobre ≥ 16 mm² y usar descargador gaseoso en el coaxial."
        )).distinct()

        val warnEn = (spec.warningsEn + listOf(
            "Safety: Never install masts near overhead power lines (maintain ≥ 2× mast height clearance).",
            "Lightning protection: Ground the mast with ≥ 16 mm² copper bonding wire and install an inline coaxial surge arrestor."
        )).distinct()

        return BuildPlan(
            projectName = spec.input.modelName,
            totalLengthCm = round2(spec.totalLengthMm / 10.0),
            totalWidthCm = round2(spec.totalWidthMm / 10.0),
            materials = items,
            toolsRequiredEs = toolsEs,
            toolsRequiredEn = toolsEn,
            assemblyStepsEs = stepsEs,
            assemblyStepsEn = stepsEn,
            warningsEs = warnEs,
            warningsEn = warnEn
        )
    }
}
