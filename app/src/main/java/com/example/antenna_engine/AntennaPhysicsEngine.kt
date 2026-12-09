package com.example.antenna_engine

import com.example.core.PhysicsConstants
import com.example.core.PhysicsConstants.round1
import com.example.core.PhysicsConstants.round2
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaSegment3D
import com.example.domain.AntennaType
import com.example.domain.ConductorMaterial
import com.example.domain.ElementRole
import com.example.domain.PolarizationType
import com.example.domain.ValueOrigin
import com.example.domain.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object AntennaPhysicsEngine {

    fun calculateDesign(input: AntennaDesignInput): AntennaDesignSpec {
        val freq = input.targetFreqMHz.coerceIn(input.antennaType.minFreqMhz, input.antennaType.maxFreqMhz)
        val lambdaMm = PhysicsConstants.wavelengthMm(freq)
        val lambdaCm = lambdaMm / 10.0
        val kEnd = PhysicsConstants.thinWireShorteningFactor(lambdaMm, input.conductorDiameterMm)
        val kMaterial = input.material.velocityCorrection
        val kEnv = input.environmentFactor.coerceIn(0.92, 1.02)
        val kTotal = kEnd * kMaterial * kEnv

        return when (input.antennaType) {
            AntennaType.YAGI_UDA -> designYagiUda(input, freq, lambdaMm, lambdaCm, kTotal)
            AntennaType.DIPOLE -> designDipole(input, freq, lambdaMm, lambdaCm, kTotal)
            AntennaType.MONOPOLE -> designMonopole(input, freq, lambdaMm, lambdaCm, kTotal)
            AntennaType.BIQUAD -> designBiquad(input, freq, lambdaMm, lambdaCm, kMaterial, isDouble = false)
            AntennaType.DOUBLE_BIQUAD -> designBiquad(input, freq, lambdaMm, lambdaCm, kMaterial, isDouble = true)
            AntennaType.PANEL -> designPanel(input, freq, lambdaMm, lambdaCm, kMaterial)
            AntennaType.LOG_PERIODIC -> designLogPeriodic(input, freq, lambdaMm, lambdaCm, kTotal)
            AntennaType.DISH_PARABOLIC -> designParabolicDish(input, freq, lambdaMm, lambdaCm)
            AntennaType.HELICAL -> designHelical(input, freq, lambdaMm, lambdaCm, kMaterial)
            AntennaType.MIMO_2X2 -> designMimo(input, freq, lambdaMm, lambdaCm, kTotal, ports = 2)
            AntennaType.MIMO_4X4 -> designMimo(input, freq, lambdaMm, lambdaCm, kTotal, ports = 4)
        }
    }

    private fun designYagiUda(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kTotal: Double
    ): AntennaDesignSpec {
        val nElements = input.elementCount.coerceIn(3, 18)
        val nDirectors = nElements - 2

        val reflectorLen = lambdaMm * 0.495 * kTotal
        val drivenLen = lambdaMm * 0.473 * kTotal

        val directors = (0 until nDirectors).map { idx ->
            // Progressive DL6WU director taper
            val factor = (0.442 - idx * 0.0055).coerceAtLeast(0.398)
            round1(lambdaMm * factor * kTotal)
        }

        val spacings = buildList {
            add(round1(lambdaMm * 0.20)) // Reflector -> Driven
            if (nDirectors >= 1) add(round1(lambdaMm * 0.125)) // Driven -> D1
            for (i in 1 until nDirectors) {
                val factor = (0.18 + i * 0.025).coerceAtMost(0.34)
                add(round1(lambdaMm * factor))
            }
        }

        val totalBoomMm = spacings.sum()
        val boomLambda = totalBoomMm / lambdaMm
        // Realistic NBS / DL6WU gain correlation: G(dBi) ~ 10*log10(boomLambda * 7.5 + 2.5) + 2.15
        val gainDbi = round1((10.0 * log10((boomLambda * 6.8 + 1.8).coerceAtLeast(1.5)) + 2.15).coerceIn(6.5, 19.5))
        val beamwidth = round1((58.0 / sqrt(boomLambda.coerceAtLeast(0.35))).coerceIn(18.0, 68.0))
        val frontToBack = round1((13.0 + nDirectors * 1.4).coerceIn(14.0, 26.0))
        val bwPct = (0.065 + (input.conductorDiameterMm / lambdaMm) * 1.2).coerceIn(0.04, 0.14)
        val bwMhz = round1(freq * bwPct)

        // Feed impedance drops as directors are added; folded dipole + balun or gamma match brings to 50 Ohm
        val rawDrivenImpedance = (73.0 / (1.0 + 0.19 * nDirectors)).coerceIn(18.0, 55.0)
        val segments = mutableListOf<AntennaSegment3D>()
        val isVertical = input.polarization == PolarizationType.VERTICAL

        var zPos = -totalBoomMm.toFloat() / 2f
        // Boom along Z axis
        segments += AntennaSegment3D(
            id = "boom",
            start = Vec3(0f, 0f, zPos - 20f),
            end = Vec3(0f, 0f, zPos + totalBoomMm.toFloat() + 20f),
            diameterMm = 18f,
            role = ElementRole.BOOM,
            label = "Boom soporte (${round1(totalBoomMm)} mm)",
            lengthMm = totalBoomMm + 40.0
        )

        fun addElement(id: String, z: Float, lenMm: Double, role: ElementRole, label: String) {
            val half = (lenMm / 2.0).toFloat()
            val start = if (isVertical) Vec3(0f, -half, z) else Vec3(-half, 0f, z)
            val end = if (isVertical) Vec3(0f, half, z) else Vec3(half, 0f, z)
            segments += AntennaSegment3D(
                id = id,
                start = start,
                end = end,
                diameterMm = input.conductorDiameterMm.toFloat(),
                role = role,
                label = label,
                lengthMm = lenMm,
                positionMm = (z + totalBoomMm / 2.0)
            )
        }

        addElement("ref", zPos, reflectorLen, ElementRole.REFLECTOR, "Reflector (${round1(reflectorLen)} mm)")
        zPos += spacings[0].toFloat()
        addElement("drv", zPos, drivenLen, ElementRole.DRIVEN, "Excitado (${round1(drivenLen)} mm)")
        segments += AntennaSegment3D(
            id = "feed",
            start = Vec3(-6f, -6f, zPos),
            end = Vec3(6f, 6f, zPos),
            diameterMm = 10f,
            role = ElementRole.FEED_POINT,
            label = "Punto de alimentación",
            lengthMm = 10.0,
            positionMm = spacings[0]
        )

        directors.forEachIndexed { i, dLen ->
            zPos += spacings[i + 1].toFloat()
            addElement("dir_${i + 1}", zPos, dLen, ElementRole.DIRECTOR, "Director ${i + 1} (${round1(dLen)} mm)")
        }

        val warningsEs = mutableListOf<String>()
        val warningsEn = mutableListOf<String>()
        if (input.material == ConductorMaterial.STAINLESS_STEEL || input.material == ConductorMaterial.GALVANIZED_STEEL) {
            warningsEs += "El acero presenta mayor pérdida óhmica por efecto piel a ${freq.toInt()} MHz; se recomienda aluminio 6063 o cobre."
            warningsEn += "Steel exhibits higher RF skin-depth ohmic loss at ${freq.toInt()} MHz; aluminum 6063 or copper is recommended."
        }
        if (rawDrivenImpedance < 32.0) {
            warningsEs += "Impedancia natural del dipolo (~${round1(rawDrivenImpedance)} Ω) requiere dipolo doblado (folded dipole + balun 4:1) o Gamma Match para acoplar a 50 Ω."
            warningsEn += "Natural driven impedance (~${round1(rawDrivenImpedance)} Ω) requires a folded dipole with 4:1 balun or Gamma Match to match 50 Ω."
        }

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kTotal),
            reflectorDimensionMm = round1(reflectorLen),
            drivenDimensionMm = round1(drivenLen),
            directorDimensionsMm = directors,
            elementSpacingsMm = spacings,
            totalLengthMm = round1(totalBoomMm),
            totalWidthMm = round1(reflectorLen),
            feedPointDescription = "Dipolo doblado + Balun coaxial 4:1 (o Gamma Match ajustado a 50 Ω)",
            feedImpedanceOhm = round1(rawDrivenImpedance),
            estimatedGainDbi = gainDbi,
            estimatedBandwidthMHz = bwMhz,
            estimatedBeamwidthDeg = beamwidth,
            frontToBackDb = frontToBack,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "λ = c / f = ${round1(lambdaMm)} mm (${round2(lambdaCm)} cm)",
                "Factor corrección diámetro/material (k_total) = ${round2(kTotal)} (diámetro ${input.conductorDiameterMm} mm, ${input.material.displayNameEs})",
                "Reflector = 0.495 · λ · k = ${round1(reflectorLen)} mm",
                "Excitado = 0.473 · λ · k = ${round1(drivenLen)} mm",
                "Directores progresivos (0.442λ → 0.398λ) según criterio DL6WU/NBS"
            ),
            formulaNotesEn = listOf(
                "λ = c / f = ${round1(lambdaMm)} mm (${round2(lambdaCm)} cm)",
                "Diameter & material shortening factor (k_total) = ${round2(kTotal)}",
                "Reflector = 0.495 · λ · k = ${round1(reflectorLen)} mm",
                "Driven = 0.473 · λ · k = ${round1(drivenLen)} mm",
                "Tapered directors (0.442λ → 0.398λ) per DL6WU/NBS criteria"
            ),
            warningsEs = warningsEs,
            warningsEn = warningsEn
        )
    }

    private fun designDipole(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kTotal: Double
    ): AntennaDesignSpec {
        val totalLen = round1(lambdaMm * 0.5 * kTotal)
        val armLen = round1((totalLen - 8.0) / 2.0)
        val half = (totalLen / 2.0).toFloat()
        val isVertical = input.polarization == PolarizationType.VERTICAL
        val segments = listOf(
            AntennaSegment3D(
                id = "arm_1",
                start = if (isVertical) Vec3(0f, 4f, 0f) else Vec3(4f, 0f, 0f),
                end = if (isVertical) Vec3(0f, half, 0f) else Vec3(half, 0f, 0f),
                diameterMm = input.conductorDiameterMm.toFloat(),
                role = ElementRole.DRIVEN,
                label = "Brazo + (${armLen} mm)",
                lengthMm = armLen
            ),
            AntennaSegment3D(
                id = "arm_2",
                start = if (isVertical) Vec3(0f, -4f, 0f) else Vec3(-4f, 0f, 0f),
                end = if (isVertical) Vec3(0f, -half, 0f) else Vec3(-half, 0f, 0f),
                diameterMm = input.conductorDiameterMm.toFloat(),
                role = ElementRole.DRIVEN,
                label = "Brazo - (${armLen} mm)",
                lengthMm = armLen
            ),
            AntennaSegment3D(
                id = "feed",
                start = Vec3(-5f, -4f, 0f),
                end = Vec3(5f, 4f, 0f),
                diameterMm = 10f,
                role = ElementRole.FEED_POINT,
                label = "Alimentación central (Balun 1:1)",
                lengthMm = 8.0
            )
        )
        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kTotal),
            reflectorDimensionMm = 0.0,
            drivenDimensionMm = totalLen,
            directorDimensionsMm = emptyList(),
            elementSpacingsMm = emptyList(),
            totalLengthMm = if (isVertical) input.conductorDiameterMm else totalLen,
            totalWidthMm = totalLen,
            feedPointDescription = "Alimentación central equilibrada + Balun de corriente 1:1 (choke RF)",
            feedImpedanceOhm = 73.0,
            estimatedGainDbi = 2.15,
            estimatedBandwidthMHz = round1(freq * 0.085),
            estimatedBeamwidthDeg = 78.0,
            frontToBackDb = 0.0,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Longitud total = (λ/2) · k_total = ${totalLen} mm",
                "Cada brazo = ${armLen} mm (separación central 8 mm)",
                "Impedancia teórica en espacio libre: 73.1 Ω (SWR ~1.46:1 en 50 Ω)"
            ),
            formulaNotesEn = listOf(
                "Total length = (λ/2) · k_total = ${totalLen} mm",
                "Each leg = ${armLen} mm (8 mm center feed gap)",
                "Free-space impedance: 73.1 Ω (~1.46:1 VSWR on 50 Ω feed)"
            ),
            warningsEs = listOf("Antena omnidireccional en plano H; requiere balun 1:1 para evitar corrientes en el blindaje coaxial."),
            warningsEn = listOf("Omnidirectional in H-plane; requires a 1:1 choke balun to suppress coax shield currents.")
        )
    }

    private fun designMonopole(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kTotal: Double
    ): AntennaDesignSpec {
        val whipLen = round1(lambdaMm * 0.25 * kTotal)
        val radialLen = round1(lambdaMm * 0.265 * kTotal)
        val segments = mutableListOf(
            AntennaSegment3D(
                id = "whip",
                start = Vec3(0f, 0f, 0f),
                end = Vec3(0f, whipLen.toFloat(), 0f),
                diameterMm = input.conductorDiameterMm.toFloat(),
                role = ElementRole.DRIVEN,
                label = "Radiador λ/4 (${whipLen} mm)",
                lengthMm = whipLen
            ),
            AntennaSegment3D(
                id = "feed",
                start = Vec3(-5f, -4f, -5f),
                end = Vec3(5f, 4f, 5f),
                diameterMm = 10f,
                role = ElementRole.FEED_POINT,
                label = "Conector base (N/SMA)",
                lengthMm = 10.0
            )
        )
        // 4 ground-plane radials drooped 45 deg to match 50 Ohm
        val droopY = -(radialLen * 0.7071).toFloat()
        val horizR = (radialLen * 0.7071).toFloat()
        val radialVectors = listOf(
            Vec3(horizR, droopY, 0f),
            Vec3(-horizR, droopY, 0f),
            Vec3(0f, droopY, horizR),
            Vec3(0f, droopY, -horizR)
        )
        radialVectors.forEachIndexed { idx, endVec ->
            segments += AntennaSegment3D(
                id = "rad_${idx + 1}",
                start = Vec3(0f, 0f, 0f),
                end = endVec,
                diameterMm = (input.conductorDiameterMm * 0.75).toFloat(),
                role = ElementRole.GROUND_PLANE,
                label = "Radial ${idx + 1} (${radialLen} mm a 45°)",
                lengthMm = radialLen
            )
        }

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kTotal),
            reflectorDimensionMm = radialLen,
            drivenDimensionMm = whipLen,
            directorDimensionsMm = emptyList(),
            elementSpacingsMm = listOf(radialLen),
            totalLengthMm = round1(horizR * 2.0),
            totalWidthMm = round1(whipLen - droopY.toDouble()),
            feedPointDescription = "Plano de tierra con 4 radiales inclinados 45° (impedancia ~50 Ω)",
            feedImpedanceOhm = 48.0,
            estimatedGainDbi = 2.4,
            estimatedBandwidthMHz = round1(freq * 0.11),
            estimatedBeamwidthDeg = 72.0,
            frontToBackDb = 0.0,
            polarization = PolarizationType.VERTICAL,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Radiador vertical = (λ/4) · k_total = ${whipLen} mm",
                "4 radiales a 45° de ${radialLen} mm elevan la impedancia de 36.5 Ω a ~48–50 Ω"
            ),
            formulaNotesEn = listOf(
                "Vertical radiator = (λ/4) · k_total = ${whipLen} mm",
                "Four 45°-drooped ${radialLen} mm radials raise impedance from 36.5 Ω to ~48–50 Ω"
            ),
            warningsEs = listOf("Mantener al menos 1λ de despeje respecto a paredes o mástiles metálicos paralelos."),
            warningsEn = listOf("Keep at least 1λ clearance from parallel metallic masts or walls.")
        )
    }

    private fun designBiquad(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kMaterial: Double,
        isDouble: Boolean
    ): AntennaDesignSpec {
        val sideMm = round1(lambdaMm * 0.25 * kMaterial)
        val reflectorDistMm = round1(lambdaMm * 0.125) // ~lambda/8
        val reflectorWidthMm = round1(lambdaMm * 1.15)
        val reflectorHeightMm = round1(lambdaMm * (if (isDouble) 2.15 else 1.15))

        val diag = (sideMm * sqrt(2.0)).toFloat()
        val halfDiag = diag / 2f
        val zQuad = reflectorDistMm.toFloat() / 2f
        val zRef = -reflectorDistMm.toFloat() / 2f

        val segments = mutableListOf<AntennaSegment3D>()
        // Reflector perimeter & mesh bars
        val rw = (reflectorWidthMm / 2.0).toFloat()
        val rh = (reflectorHeightMm / 2.0).toFloat()
        segments += listOf(
            AntennaSegment3D("ref_top", Vec3(-rw, rh, zRef), Vec3(rw, rh, zRef), 4f, ElementRole.REFLECTOR, "Borde reflector (${reflectorWidthMm} mm)", reflectorWidthMm),
            AntennaSegment3D("ref_bot", Vec3(-rw, -rh, zRef), Vec3(rw, -rh, zRef), 4f, ElementRole.REFLECTOR, "Borde reflector", reflectorWidthMm),
            AntennaSegment3D("ref_l", Vec3(-rw, -rh, zRef), Vec3(-rw, rh, zRef), 4f, ElementRole.REFLECTOR, "Alto reflector (${reflectorHeightMm} mm)", reflectorHeightMm),
            AntennaSegment3D("ref_r", Vec3(rw, -rh, zRef), Vec3(rw, rh, zRef), 4f, ElementRole.REFLECTOR, "Alto reflector", reflectorHeightMm),
            AntennaSegment3D("ref_diag1", Vec3(-rw, -rh, zRef), Vec3(rw, rh, zRef), 2f, ElementRole.PATCH_PLATE, "Lámina aluminio", reflectorWidthMm),
            AntennaSegment3D("ref_diag2", Vec3(-rw, rh, zRef), Vec3(rw, -rh, zRef), 2f, ElementRole.PATCH_PLATE, "Lámina aluminio", reflectorWidthMm)
        )

        fun addDiamond(prefix: String, centerY: Float) {
            val top = Vec3(0f, centerY + halfDiag, zQuad)
            val right = Vec3(halfDiag, centerY, zQuad)
            val bot = Vec3(0f, centerY - halfDiag, zQuad)
            val left = Vec3(-halfDiag, centerY, zQuad)
            segments += AntennaSegment3D("${prefix}_1", left, top, input.conductorDiameterMm.toFloat(), ElementRole.DRIVEN, "Lado Biquad ($sideMm mm)", sideMm)
            segments += AntennaSegment3D("${prefix}_2", top, right, input.conductorDiameterMm.toFloat(), ElementRole.DRIVEN, "Lado Biquad ($sideMm mm)", sideMm)
            segments += AntennaSegment3D("${prefix}_3", right, bot, input.conductorDiameterMm.toFloat(), ElementRole.DRIVEN, "Lado Biquad ($sideMm mm)", sideMm)
            segments += AntennaSegment3D("${prefix}_4", bot, left, input.conductorDiameterMm.toFloat(), ElementRole.DRIVEN, "Lado Biquad ($sideMm mm)", sideMm)
        }

        if (isDouble) {
            addDiamond("bq_top", halfDiag)
            addDiamond("bq_bot", -halfDiag)
            addDiamond("bq_top2", halfDiag * 2f)
            addDiamond("bq_bot2", -halfDiag * 2f)
        } else {
            addDiamond("bq_u", halfDiag)
            addDiamond("bq_d", -halfDiag)
        }

        segments += AntennaSegment3D(
            id = "feed",
            start = Vec3(0f, 0f, zRef),
            end = Vec3(0f, 0f, zQuad),
            diameterMm = 6f,
            role = ElementRole.FEED_POINT,
            label = "Coaxial rígido / punto alimentación",
            lengthMm = reflectorDistMm
        )

        val gainDbi = if (isDouble) 13.6 else 10.4
        val wireTotalMm = round1(sideMm * (if (isDouble) 16.0 else 8.0))

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kMaterial),
            reflectorDimensionMm = reflectorWidthMm,
            drivenDimensionMm = sideMm,
            directorDimensionsMm = listOf(reflectorHeightMm, wireTotalMm),
            elementSpacingsMm = listOf(reflectorDistMm),
            totalLengthMm = reflectorHeightMm,
            totalWidthMm = reflectorWidthMm,
            feedPointDescription = "Centro del bucle (separación al reflector λ/8 = ${reflectorDistMm} mm)",
            feedImpedanceOhm = if (isDouble) 52.0 else 55.0,
            estimatedGainDbi = gainDbi,
            estimatedBandwidthMHz = round1(freq * 0.14),
            estimatedBeamwidthDeg = if (isDouble) 38.0 else 58.0,
            frontToBackDb = 18.5,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Lado de cada cuadro = (λ/4) · k_mat = ${sideMm} mm (longitud total alambre: ${wireTotalMm} mm)",
                "Distancia al reflector plano = λ/8 = ${reflectorDistMm} mm",
                "Reflector mínimo = ${reflectorWidthMm} × ${reflectorHeightMm} mm"
            ),
            formulaNotesEn = listOf(
                "Square side = (λ/4) · k_mat = ${sideMm} mm (total wire length: ${wireTotalMm} mm)",
                "Reflector spacing = λ/8 = ${reflectorDistMm} mm",
                "Minimum reflector plate = ${reflectorWidthMm} × ${reflectorHeightMm} mm"
            ),
            warningsEs = listOf("Usar tubo coaxial semirrígido o latón desde el reflector al centro sin lazos sobrantes para mantener 50 Ω."),
            warningsEn = listOf("Route feed coax perpendicular through the reflector plate to preserve ~50 Ω match.")
        )
    }

    private fun designPanel(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kMaterial: Double
    ): AntennaDesignSpec {
        // Air-dielectric / cavity-backed microstrip patch array (e_r ~ 1.06 with foam/standoffs)
        val epsR = 1.06
        val patchW = round1((lambdaMm / 2.0) * sqrt(2.0 / (epsR + 1.0)) * kMaterial)
        val patchL = round1((lambdaMm * 0.478) * kMaterial)
        val spacing = round1(lambdaMm * 0.65)
        val heightOverGround = round1(lambdaMm * 0.085)
        val nPatches = if (input.elementCount >= 4) 4 else if (input.elementCount >= 2) 2 else 1
        val gain = when (nPatches) {
            4 -> 14.5
            2 -> 11.4
            else -> 8.5
        }
        val groundW = round1(if (nPatches == 4) spacing + patchW + lambdaMm * 0.35 else patchW + lambdaMm * 0.4)
        val groundH = round1(if (nPatches >= 2) spacing + patchL + lambdaMm * 0.35 else patchL + lambdaMm * 0.4)

        val segments = mutableListOf<AntennaSegment3D>()
        val gw = (groundW / 2.0).toFloat()
        val gh = (groundH / 2.0).toFloat()
        val zG = -(heightOverGround / 2.0).toFloat()
        val zP = (heightOverGround / 2.0).toFloat()

        segments += listOf(
            AntennaSegment3D("g_1", Vec3(-gw, gh, zG), Vec3(gw, gh, zG), 4f, ElementRole.REFLECTOR, "Plano reflector (${groundW} mm)", groundW),
            AntennaSegment3D("g_2", Vec3(-gw, -gh, zG), Vec3(gw, -gh, zG), 4f, ElementRole.REFLECTOR, "Plano reflector", groundW),
            AntennaSegment3D("g_3", Vec3(-gw, -gh, zG), Vec3(-gw, gh, zG), 4f, ElementRole.REFLECTOR, "Alto reflector (${groundH} mm)", groundH),
            AntennaSegment3D("g_4", Vec3(gw, -gh, zG), Vec3(gw, gh, zG), 4f, ElementRole.REFLECTOR, "Alto reflector", groundH)
        )

        val centers = when (nPatches) {
            4 -> listOf(
                Vec3(-(spacing / 2).toFloat(), (spacing / 2).toFloat(), zP),
                Vec3((spacing / 2).toFloat(), (spacing / 2).toFloat(), zP),
                Vec3(-(spacing / 2).toFloat(), -(spacing / 2).toFloat(), zP),
                Vec3((spacing / 2).toFloat(), -(spacing / 2).toFloat(), zP)
            )
            2 -> listOf(
                Vec3(0f, (spacing / 2).toFloat(), zP),
                Vec3(0f, -(spacing / 2).toFloat(), zP)
            )
            else -> listOf(Vec3(0f, 0f, zP))
        }

        val pw = (patchW / 2.0).toFloat()
        val pl = (patchL / 2.0).toFloat()
        centers.forEachIndexed { i, c ->
            segments += listOf(
                AntennaSegment3D("p${i}_1", Vec3(c.x - pw, c.y + pl, zP), Vec3(c.x + pw, c.y + pl, zP), 3f, ElementRole.DRIVEN, "Parche ${i + 1} (${patchW}×${patchL} mm)", patchW),
                AntennaSegment3D("p${i}_2", Vec3(c.x - pw, c.y - pl, zP), Vec3(c.x + pw, c.y - pl, zP), 3f, ElementRole.DRIVEN, "Parche ${i + 1}", patchW),
                AntennaSegment3D("p${i}_3", Vec3(c.x - pw, c.y - pl, zP), Vec3(c.x - pw, c.y + pl, zP), 3f, ElementRole.DRIVEN, "Parche ${i + 1}", patchL),
                AntennaSegment3D("p${i}_4", Vec3(c.x + pw, c.y - pl, zP), Vec3(c.x + pw, c.y + pl, zP), 3f, ElementRole.DRIVEN, "Parche ${i + 1}", patchL),
                AntennaSegment3D("p${i}_x", Vec3(c.x - pw, c.y - pl, zP), Vec3(c.x + pw, c.y + pl, zP), 2f, ElementRole.PATCH_PLATE, "Placa conductora", patchW)
            )
        }
        segments += AntennaSegment3D("feed", Vec3(0f, 0f, zG), Vec3(0f, 0f, zP), 6f, ElementRole.FEED_POINT, "Sonda coaxial / divisor Wilkinson", heightOverGround)

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kMaterial),
            reflectorDimensionMm = groundW,
            drivenDimensionMm = patchL,
            directorDimensionsMm = listOf(patchW),
            elementSpacingsMm = listOf(heightOverGround, spacing),
            totalLengthMm = groundH,
            totalWidthMm = groundW,
            feedPointDescription = "Sonda coaxial desplazada ~0.3·L desde borde (o red de líneas microstrip para $nPatches parches)",
            feedImpedanceOhm = 50.0,
            estimatedGainDbi = gain,
            estimatedBandwidthMHz = round1(freq * 0.12),
            estimatedBeamwidthDeg = if (nPatches == 4) 36.0 else 64.0,
            frontToBackDb = 21.0,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Parche aéreo (εr≈1.06): Ancho W = ${patchW} mm, Largo resonante L = ${patchL} mm",
                "Separación sobre plano reflector = ${heightOverGround} mm (0.085λ)",
                "Arreglo de $nPatches parche(s), ganancia estimada ${gain} dBi"
            ),
            formulaNotesEn = listOf(
                "Air-dielectric patch (εr≈1.06): Width W = ${patchW} mm, Resonant Length L = ${patchL} mm",
                "Height above ground reflector = ${heightOverGround} mm (0.085λ)",
                "$nPatches-patch array, estimated gain ${gain} dBi"
            ),
            warningsEs = listOf("Use separadores dieléctricos de baja pérdida (PTFE/policarbonato), nunca madera húmeda."),
            warningsEn = listOf("Use low-loss dielectric standoffs (PTFE/polycarbonate), avoid moisture-absorbing materials.")
        )
    }

    private fun designLogPeriodic(
        input: AntennaDesignInput,
        freqLowInput: Double,
        lambdaLowMm: Double,
        lambdaCm: Double,
        kTotal: Double
    ): AntennaDesignSpec {
        val fLow = freqLowInput.coerceAtMost(input.upperFreqMHz - 100.0).coerceAtLeast(400.0)
        val fHigh = input.upperFreqMHz.coerceAtLeast(fLow + 200.0).coerceAtMost(6000.0)
        val tau = 0.88 // Scale factor
        val sigma = 0.16 // Relative spacing factor

        val lambdaMaxMm = PhysicsConstants.wavelengthMm(fLow)
        val lambdaMinMm = PhysicsConstants.wavelengthMm(fHigh)

        val lengths = mutableListOf<Double>()
        var currentHalfWave = (lambdaMaxMm * 0.5 * kTotal) * 1.04 // slight margin below fLow
        val minLen = (lambdaMinMm * 0.5 * kTotal) * 0.82
        while (currentHalfWave >= minLen && lengths.size < 22) {
            lengths += round1(currentHalfWave)
            currentHalfWave *= tau
        }
        if (lengths.size < 4) {
            while (lengths.size < 4) {
                lengths += round1(currentHalfWave)
                currentHalfWave *= tau
            }
        }

        val spacings = (0 until lengths.size - 1).map { i ->
            round1(2.0 * sigma * lengths[i])
        }
        val boomLen = round1(spacings.sum())
        val isVertical = input.polarization == PolarizationType.VERTICAL

        val segments = mutableListOf<AntennaSegment3D>()
        var zPos = (boomLen / 2.0).toFloat()
        segments += AntennaSegment3D("boom_a", Vec3(-6f, 0f, -zPos), Vec3(-6f, 0f, zPos), 12f, ElementRole.BOOM, "Boom alimentación A", boomLen)
        segments += AntennaSegment3D("boom_b", Vec3(6f, 0f, -zPos), Vec3(6f, 0f, zPos), 12f, ElementRole.BOOM, "Boom alimentación B", boomLen)

        lengths.forEachIndexed { idx, lenMm ->
            val half = (lenMm / 2.0).toFloat()
            val start = if (isVertical) Vec3(0f, -half, zPos) else Vec3(-half, 0f, zPos)
            val end = if (isVertical) Vec3(0f, half, zPos) else Vec3(half, 0f, zPos)
            val role = when (idx) {
                0 -> ElementRole.REFLECTOR
                lengths.lastIndex -> ElementRole.DIRECTOR
                else -> ElementRole.DRIVEN
            }
            segments += AntennaSegment3D("lp_$idx", start, end, input.conductorDiameterMm.toFloat(), role, "Dipolo ${idx + 1} (${lenMm} mm)", lenMm)
            if (idx < spacings.size) zPos -= spacings[idx].toFloat()
        }
        segments += AntennaSegment3D("feed", Vec3(-8f, -6f, -(boomLen / 2.0).toFloat()), Vec3(8f, 6f, -(boomLen / 2.0).toFloat()), 10f, ElementRole.FEED_POINT, "Alimentación frontal (elemento menor)", 12.0)

        val bwTotal = round1(fHigh - fLow)
        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = fLow, upperFreqMHz = fHigh),
            wavelengthMm = round1(lambdaLowMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kTotal),
            reflectorDimensionMm = lengths.first(),
            drivenDimensionMm = lengths[lengths.size / 2],
            directorDimensionsMm = lengths.drop(1),
            elementSpacingsMm = spacings,
            totalLengthMm = boomLen,
            totalWidthMm = lengths.first(),
            feedPointDescription = "Alimentación frontal en el elemento más corto con booms paralelos aislados (Z₀ ≈ 50–65 Ω)",
            feedImpedanceOhm = 55.0,
            estimatedGainDbi = 9.2,
            estimatedBandwidthMHz = bwTotal,
            estimatedBeamwidthDeg = 60.0,
            frontToBackDb = 16.0,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Diseño Carrel LPDA: τ = $tau, σ = $sigma para banda ${fLow.toInt()}–${fHigh.toInt()} MHz",
                "${lengths.size} dipolos cruzados de fase alternada (${lengths.first()} mm a ${lengths.last()} mm)",
                "Longitud de doble boom paralelo: ${boomLen} mm"
            ),
            formulaNotesEn = listOf(
                "Carrel LPDA design: τ = $tau, σ = $sigma covering ${fLow.toInt()}–${fHigh.toInt()} MHz",
                "${lengths.size} alternating-phase dipoles (${lengths.first()} mm down to ${lengths.last()} mm)",
                "Twin-boom feeder length: ${boomLen} mm"
            ),
            warningsEs = listOf("Los dos tubos del boom deben estar aislados eléctricamente entre sí y alternar cada semidipolo izquierdo/derecho."),
            warningsEn = listOf("Both feeder booms must remain insulated from each other with alternating left/right half-elements.")
        )
    }

    private fun designParabolicDish(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double
    ): AntennaDesignSpec {
        val diameterMm = input.dishDiameterMm.coerceIn(300.0, 2400.0)
        val fOverD = 0.40
        val focalLengthMm = round1(diameterMm * fOverD)
        val depthMm = round1((diameterMm * diameterMm) / (16.0 * focalLengthMm))
        val efficiency = 0.58
        val ratioPiDLambda = PI * (diameterMm / lambdaMm)
        val gainDbi = round1(10.0 * log10(efficiency * ratioPiDLambda * ratioPiDLambda))
        val beamwidth = round1((70.0 * lambdaMm / diameterMm).coerceIn(2.5, 45.0))

        val segments = mutableListOf<AntennaSegment3D>()
        val radius = (diameterMm / 2.0).toFloat()
        val ringSteps = 16
        for (i in 0 until ringSteps) {
            val a1 = (2.0 * PI * i / ringSteps)
            val a2 = (2.0 * PI * (i + 1) / ringSteps)
            val p1 = Vec3((radius * cos(a1)).toFloat(), (radius * sin(a1)).toFloat(), 0f)
            val p2 = Vec3((radius * cos(a2)).toFloat(), (radius * sin(a2)).toFloat(), 0f)
            segments += AntennaSegment3D("rim_$i", p1, p2, 6f, ElementRole.DISH_SHELL, "Borde parabólico Ø${diameterMm.toInt()} mm", diameterMm)
            if (i % 2 == 0) {
                segments += AntennaSegment3D("rib_$i", Vec3(0f, 0f, -depthMm.toFloat()), p1, 4f, ElementRole.REFLECTOR, "Costilla parabólica", radius.toDouble())
            }
        }
        // Feed struts to focal point
        val fZ = (focalLengthMm - depthMm).toFloat()
        listOf(0.0, 2.0 * PI / 3.0, 4.0 * PI / 3.0).forEachIndexed { i, ang ->
            val rimPt = Vec3((radius * 0.9f * cos(ang)).toFloat(), (radius * 0.9f * sin(ang)).toFloat(), 0f)
            segments += AntennaSegment3D("strut_$i", rimPt, Vec3(0f, 0f, fZ), 6f, ElementRole.BOOM, "Brazo soporte foco", focalLengthMm)
        }
        segments += AntennaSegment3D("feed", Vec3(-12f, -12f, fZ), Vec3(12f, 12f, fZ), 14f, ElementRole.FEED_POINT, "Iluminador focal (F=${focalLengthMm} mm)", focalLengthMm)

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = 1.0,
            reflectorDimensionMm = diameterMm,
            drivenDimensionMm = focalLengthMm,
            directorDimensionsMm = listOf(depthMm),
            elementSpacingsMm = listOf(focalLengthMm),
            totalLengthMm = focalLengthMm,
            totalWidthMm = diameterMm,
            feedPointDescription = "Iluminador Biquad o Bocina en punto focal F = ${focalLengthMm} mm (f/D = 0.40)",
            feedImpedanceOhm = 50.0,
            estimatedGainDbi = gainDbi,
            estimatedBandwidthMHz = round1(freq * 0.16),
            estimatedBeamwidthDeg = beamwidth,
            frontToBackDb = 28.0,
            polarization = input.polarization,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Ganancia G = 10·log₁₀(η · (πD/λ)²) con η=58%, D=${diameterMm.toInt()} mm → ${gainDbi} dBi",
                "Distancia focal F = 0.40 · D = ${focalLengthMm} mm; Profundidad d = D²/(16F) = ${depthMm} mm",
                "Ancho de haz HPBW ≈ 70·λ/D = ${beamwidth}° (requiere alineación fina)"
            ),
            formulaNotesEn = listOf(
                "Gain G = 10·log₁₀(η · (πD/λ)²) with η=58%, D=${diameterMm.toInt()} mm → ${gainDbi} dBi",
                "Focal length F = 0.40 · D = ${focalLengthMm} mm; Depth d = D²/(16F) = ${depthMm} mm",
                "HPBW ≈ 70·λ/D = ${beamwidth}° (requires precision pointing)"
            ),
            warningsEs = listOf("A ${freq.toInt()} MHz, si D < 2.5λ la eficiencia parabólica cae; use un iluminador biquad centrado exactamente en F."),
            warningsEn = listOf("If dish diameter D < 2.5λ, parabolic efficiency drops; align the feed illuminator precisely at F.")
        )
    }

    private fun designHelical(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kMaterial: Double
    ): AntennaDesignSpec {
        val turns = input.elementCount.coerceIn(3, 20)
        val circumferenceMm = round1(lambdaMm * 1.02 * kMaterial)
        val helixDiameterMm = round1(circumferenceMm / PI)
        val pitchAngleDeg = 12.5
        val spacingMm = round1(circumferenceMm * tan(Math.toRadians(pitchAngleDeg)))
        val totalLenMm = round1(turns * spacingMm)
        val groundDiaMm = round1(lambdaMm * 0.85)
        // Kraus axial-mode gain approximation
        val cNorm = circumferenceMm / lambdaMm
        val sNorm = spacingMm / lambdaMm
        val gainDbi = round1((10.0 * log10(15.0 * turns * cNorm * cNorm * sNorm)).coerceIn(7.0, 18.5))
        val hpbw = round1((52.0 / (cNorm * sqrt(turns * sNorm))).coerceIn(18.0, 65.0))

        val segments = mutableListOf<AntennaSegment3D>()
        val gr = (groundDiaMm / 2.0).toFloat()
        segments += AntennaSegment3D("gnd_1", Vec3(-gr, 0f, 0f), Vec3(gr, 0f, 0f), 6f, ElementRole.REFLECTOR, "Placa tierra Ø${groundDiaMm} mm", groundDiaMm)
        segments += AntennaSegment3D("gnd_2", Vec3(0f, -gr, 0f), Vec3(0f, gr, 0f), 6f, ElementRole.REFLECTOR, "Placa tierra", groundDiaMm)

        val r = (helixDiameterMm / 2.0).toFloat()
        val stepsPerTurn = 12
        val totalSteps = turns * stepsPerTurn
        val dirSign = if (input.polarization == PolarizationType.CIRCULAR_LHCP) -1.0 else 1.0
        for (i in 0 until totalSteps) {
            val a1 = dirSign * 2.0 * PI * i / stepsPerTurn
            val a2 = dirSign * 2.0 * PI * (i + 1) / stepsPerTurn
            val z1 = (i.toDouble() / stepsPerTurn * spacingMm).toFloat()
            val z2 = ((i + 1).toDouble() / stepsPerTurn * spacingMm).toFloat()
            segments += AntennaSegment3D(
                id = "hx_$i",
                start = Vec3((r * cos(a1)).toFloat(), (r * sin(a1)).toFloat(), z1),
                end = Vec3((r * cos(a2)).toFloat(), (r * sin(a2)).toFloat(), z2),
                diameterMm = input.conductorDiameterMm.toFloat(),
                role = ElementRole.HELIX_COIL,
                label = "Espira hélice",
                lengthMm = circumferenceMm
            )
        }
        segments += AntennaSegment3D("feed", Vec3(r, 0f, 0f), Vec3(r, 0f, 10f), 8f, ElementRole.FEED_POINT, "Inicio hélice + lámina transformador λ/4", 10.0)

        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq, polarization = if (input.polarization == PolarizationType.CIRCULAR_LHCP) PolarizationType.CIRCULAR_LHCP else PolarizationType.CIRCULAR_RHCP),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kMaterial),
            reflectorDimensionMm = groundDiaMm,
            drivenDimensionMm = helixDiameterMm,
            directorDimensionsMm = listOf(circumferenceMm, spacingMm),
            elementSpacingsMm = listOf(spacingMm),
            totalLengthMm = totalLenMm,
            totalWidthMm = groundDiaMm,
            feedPointDescription = "Impedancia natural ~140 Ω; incorporar lengüeta triangular λ/4 sobre placa tierra para adaptar a 50 Ω",
            feedImpedanceOhm = 140.0,
            estimatedGainDbi = gainDbi,
            estimatedBandwidthMHz = round1(freq * 0.42),
            estimatedBeamwidthDeg = hpbw,
            frontToBackDb = 19.0,
            polarization = if (input.polarization == PolarizationType.CIRCULAR_LHCP) PolarizationType.CIRCULAR_LHCP else PolarizationType.CIRCULAR_RHCP,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Circunferencia C ≈ 1.02λ = ${circumferenceMm} mm (Diámetro hélice = ${helixDiameterMm} mm)",
                "Paso entre espiras S = C·tan(12.5°) = ${spacingMm} mm × $turns espiras = ${totalLenMm} mm",
                "Ganancia Kraus G ≈ 10·log₁₀(15·N·C²·S/λ³) = ${gainDbi} dBi"
            ),
            formulaNotesEn = listOf(
                "Circumference C ≈ 1.02λ = ${circumferenceMm} mm (Helix diameter = ${helixDiameterMm} mm)",
                "Turn spacing S = C·tan(12.5°) = ${spacingMm} mm × $turns turns = ${totalLenMm} mm",
                "Kraus axial-mode gain G ≈ ${gainDbi} dBi"
            ),
            warningsEs = listOf("Polarización circular reduce desvanecimiento por multitrayecto pero pierde 3 dB frente a antenas lineales."),
            warningsEn = listOf("Circular polarization mitigates multipath fading but incurs a 3 dB cross-polarization loss vs linear towers.")
        )
    }

    private fun designMimo(
        input: AntennaDesignInput,
        freq: Double,
        lambdaMm: Double,
        lambdaCm: Double,
        kTotal: Double,
        ports: Int
    ): AntennaDesignSpec {
        // Cross-polarized X-Pol (+45 / -45) dipole-reflector bays separated >= 0.75 lambda for isolation > 20 dB
        val dipoleLen = round1(lambdaMm * 0.475 * kTotal)
        val reflectorDist = round1(lambdaMm * 0.22)
        val portSpacing = round1(lambdaMm * 0.75)
        val pairCount = if (ports == 4) 2 else 1
        val refWidth = round1(if (ports == 4) portSpacing + dipoleLen * 0.95 else dipoleLen * 1.15)
        val refHeight = round1(dipoleLen * 1.15)

        val segments = mutableListOf<AntennaSegment3D>()
        val rw = (refWidth / 2.0).toFloat()
        val rh = (refHeight / 2.0).toFloat()
        val zRef = -(reflectorDist / 2.0).toFloat()
        val zDip = (reflectorDist / 2.0).toFloat()

        segments += listOf(
            AntennaSegment3D("mref_1", Vec3(-rw, rh, zRef), Vec3(rw, rh, zRef), 5f, ElementRole.REFLECTOR, "Reflector MIMO (${refWidth}×${refHeight} mm)", refWidth),
            AntennaSegment3D("mref_2", Vec3(-rw, -rh, zRef), Vec3(rw, -rh, zRef), 5f, ElementRole.REFLECTOR, "Reflector MIMO", refWidth),
            AntennaSegment3D("mref_3", Vec3(-rw, -rh, zRef), Vec3(-rw, rh, zRef), 5f, ElementRole.REFLECTOR, "Reflector MIMO", refHeight),
            AntennaSegment3D("mref_4", Vec3(rw, -rh, zRef), Vec3(rw, rh, zRef), 5f, ElementRole.REFLECTOR, "Reflector MIMO", refHeight)
        )

        val xOffsets = if (pairCount == 2) listOf(-(portSpacing / 2.0).toFloat(), (portSpacing / 2.0).toFloat()) else listOf(0f)
        val diagHalf = (dipoleLen / 2.0 * 0.7071).toFloat()
        xOffsets.forEachIndexed { idx, cx ->
            // +45 deg element
            segments += AntennaSegment3D(
                "xpol_p_${idx}",
                Vec3(cx - diagHalf, -diagHalf, zDip),
                Vec3(cx + diagHalf, diagHalf, zDip),
                input.conductorDiameterMm.toFloat(),
                ElementRole.DRIVEN,
                "Puerto ${idx * 2 + 1} (+45°)",
                dipoleLen
            )
            // -45 deg element slightly offset in Z by 4mm to avoid short
            segments += AntennaSegment3D(
                "xpol_m_${idx}",
                Vec3(cx - diagHalf, diagHalf, zDip + 4f),
                Vec3(cx + diagHalf, -diagHalf, zDip + 4f),
                input.conductorDiameterMm.toFloat(),
                ElementRole.DRIVEN,
                "Puerto ${idx * 2 + 2} (-45°)",
                dipoleLen
            )
            segments += AntennaSegment3D(
                "feed_mimo_${idx}",
                Vec3(cx, 0f, zRef),
                Vec3(cx, 0f, zDip),
                7f,
                ElementRole.FEED_POINT,
                "Puertos alimentación ${idx * 2 + 1}/${idx * 2 + 2}",
                reflectorDist
            )
        }

        val gainPerPort = if (ports == 4) 10.2 else 7.8
        return AntennaDesignSpec(
            input = input.copy(targetFreqMHz = freq, polarization = PolarizationType.SLANT_45),
            wavelengthMm = round1(lambdaMm),
            wavelengthCm = round2(lambdaCm),
            endEffectFactor = round2(kTotal),
            reflectorDimensionMm = refWidth,
            drivenDimensionMm = dipoleLen,
            directorDimensionsMm = listOf(refHeight, portSpacing),
            elementSpacingsMm = listOf(reflectorDist, portSpacing),
            totalLengthMm = reflectorDist,
            totalWidthMm = refWidth,
            feedPointDescription = "$ports cables coaxiales independientes de igual longitud (polarización cruzada ±45°, aislamiento >20 dB)",
            feedImpedanceOhm = 50.0,
            estimatedGainDbi = gainPerPort,
            estimatedBandwidthMHz = round1(freq * 0.16),
            estimatedBeamwidthDeg = 66.0,
            frontToBackDb = 17.5,
            polarization = PolarizationType.SLANT_45,
            segments3D = segments,
            formulaNotesEs = listOf(
                "Elementos X-Pol ±45° de ${dipoleLen} mm a ${reflectorDist} mm sobre reflector plano",
                if (ports == 4) "Separación espacial entre pares = 0.75λ (${portSpacing} mm) para baja correlación ECC < 0.05" else "Par ortogonal ±45° para MIMO 2×2 compacto",
                "Usar $ports líneas coaxiales idénticas hacia el router/módem 4G/5G"
            ),
            formulaNotesEn = listOf(
                "±45° X-Pol elements (${dipoleLen} mm) spaced ${reflectorDist} mm over ground reflector",
                if (ports == 4) "Spatial pair spacing = 0.75λ (${portSpacing} mm) for ECC < 0.05" else "Orthogonal ±45° pair for compact 2×2 MIMO",
                "Use $ports phase-matched coaxial runs to the 4G/5G modem"
            ),
            warningsEs = listOf("No mezcle largos de cable muy dispares entre puertos MIMO; las ramas +45° y -45° deben cruzarse sin contacto eléctrico."),
            warningsEn = listOf("Keep MIMO coax lengths matched and insulate the crossing +45° and -45° elements at the center.")
        )
    }
}
