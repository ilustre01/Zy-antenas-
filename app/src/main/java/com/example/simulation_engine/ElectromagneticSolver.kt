package com.example.simulation_engine

import com.example.core.PhysicsConstants
import com.example.core.PhysicsConstants.round1
import com.example.core.PhysicsConstants.round2
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaType
import com.example.domain.RfSweepPoint
import com.example.domain.SimulationResultModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Local NEC-2 compatible analytical & array-factor electromagnetic solver.
 * Clearly marked as a simplified local solver (`isLocalSimplified = true`);
 * full Method-of-Moments (.nec deck) can be exported or dispatched to ZY ANTENNA LAB DESKTOP on Windows.
 */
object ElectromagneticSolver {

    fun runLocalSimulation(spec: AntennaDesignSpec): SimulationResultModel {
        val f0 = spec.input.targetFreqMHz
        val z0 = spec.input.targetImpedanceOhm.coerceIn(25.0, 150.0)
        val bwMHz = spec.estimatedBandwidthMHz.coerceAtLeast(f0 * 0.04)
        val span = (bwMHz * 2.2).coerceAtLeast(f0 * 0.25)
        val fStart = (f0 - span / 2.0).coerceAtLeast(30.0)
        val fEnd = f0 + span / 2.0
        val steps = 41

        val r0 = spec.feedImpedanceOhm
        val conductorRatio = (spec.wavelengthMm / spec.input.conductorDiameterMm.coerceAtLeast(0.5)).coerceAtLeast(15.0)
        // Quality factor Q scales inversely with thickness; LPDA & Helical are wideband (low Q)
        val qFactor = when (spec.input.antennaType) {
            AntennaType.LOG_PERIODIC -> 2.2
            AntennaType.HELICAL -> 2.8
            AntennaType.BIQUAD, AntennaType.DOUBLE_BIQUAD -> 5.5
            AntennaType.YAGI_UDA -> (9.0 + spec.input.elementCount * 0.45) * (60.0 / (60.0 + ln(conductorRatio)))
            AntennaType.PANEL -> 7.5
            else -> 6.5 * (ln(conductorRatio) / 4.5).coerceIn(0.7, 1.8)
        }

        // Skin-depth conductor efficiency
        val skinDepth = PhysicsConstants.skinDepthMeters(f0, spec.input.material.conductivitySm)
        val rLoss = (0.25 / (spec.input.material.conductivitySm / 3.3e7).coerceAtLeast(0.05))
            .coerceIn(0.15, 6.5)
        val radiationEff = ((r0 / (r0 + rLoss)) * 100.0).coerceIn(65.0, 99.4)

        val sweep = (0 until steps).map { idx ->
            val f = fStart + (fEnd - fStart) * idx / (steps - 1)
            val delta = (f / f0) - (f0 / f)
            // Driven-element reactance + radiation resistance curvature
            val x = if (spec.input.antennaType == AntennaType.LOG_PERIODIC) {
                12.0 * sin(delta * 14.0)
            } else {
                r0 * qFactor * delta
            }
            val r = (r0 * (1.0 + 0.35 * delta * delta * qFactor)).coerceIn(8.0, 350.0)
            val matchedR = if (spec.input.antennaType == AntennaType.YAGI_UDA && r0 < 35.0) {
                // Gamma / Folded dipole match transforms natural ~24 Ohm to ~50 Ohm near resonance
                r * (z0 / r0)
            } else r
            val matchedX = if (spec.input.antennaType == AntennaType.YAGI_UDA && r0 < 35.0) {
                x * (z0 / r0)
            } else x

            val gamma = PhysicsConstants.reflectionCoefficientMagnitude(matchedR, matchedX, z0)
            val vswr = PhysicsConstants.vswrFromGamma(gamma)
            val rl = PhysicsConstants.returnLossDbFromGamma(gamma)
            RfSweepPoint(
                frequencyMHz = round1(f),
                resistanceOhm = round2(matchedR),
                reactanceOhm = round2(matchedX),
                vswr = round2(vswr),
                returnLossDb = round2(rl),
                s11Magnitude = round2(gamma)
            )
        }

        val bestPoint = sweep.minByOrNull { it.vswr } ?: sweep[steps / 2]
        val vswr2Points = sweep.filter { it.vswr <= 2.0 }
        val bwVswr2 = if (vswr2Points.size >= 2) {
            round1(vswr2Points.last().frequencyMHz - vswr2Points.first().frequencyMHz)
        } else {
            round1(bwMHz * 0.6)
        }

        // Compute E-plane & H-plane 360-degree radiation patterns (in dBi)
        val maxGain = spec.estimatedGainDbi ?: 2.15
        val ftb = spec.frontToBackDb
        val hpbwRad = Math.toRadians(spec.estimatedBeamwidthDeg.coerceIn(5.0, 140.0))

        val ePlane = (0 until 360).map { deg ->
            computePatternGainDbi(deg, maxGain, ftb, hpbwRad, spec.input.antennaType, isEPlane = true)
        }
        val hPlane = (0 until 360).map { deg ->
            computePatternGainDbi(deg, maxGain, ftb, hpbwRad, spec.input.antennaType, isEPlane = false)
        }

        return SimulationResultModel(
            antennaName = spec.input.modelName,
            centerFreqMHz = f0,
            sweepPoints = sweep,
            ePlanePatternDbi = ePlane,
            hPlanePatternDbi = hPlane,
            resonantFreqMHz = bestPoint.frequencyMHz,
            minVswr = bestPoint.vswr,
            minS11Db = round2(-bestPoint.returnLossDb),
            bandwidthVswr2MHz = bwVswr2,
            maxGainDbi = round1(maxGain),
            frontToBackDb = round1(ftb),
            beamwidthDeg = round1(spec.estimatedBeamwidthDeg),
            radiationEfficiencyPct = round1(radiationEff),
            solverName = "ZY-EM Thin-Wire / Array Solver (NEC-2 Compatible Model)",
            isLocalSimplified = true
        )
    }

    private fun computePatternGainDbi(
        angleDeg: Int,
        maxGainDbi: Double,
        frontToBackDb: Double,
        hpbwRad: Double,
        type: AntennaType,
        isEPlane: Boolean
    ): Float {
        // 0 deg = forward boresight (+Z)
        val rad = Math.toRadians(angleDeg.toDouble())
        return when (type) {
            AntennaType.DIPOLE -> {
                if (isEPlane) {
                    // Figure-8 sin(theta) torus around dipole axis (boresight at 0/180)
                    val factor = abs(cos(rad)).pow(1.25).coerceAtLeast(0.02)
                    (maxGainDbi + 20.0 * log10(factor)).toFloat().coerceAtLeast(-28f)
                } else {
                    maxGainDbi.toFloat() // Omnidirectional H-plane
                }
            }
            AntennaType.MONOPOLE -> {
                if (!isEPlane) {
                    maxGainDbi.toFloat()
                } else {
                    val factor = abs(cos(rad)).pow(1.1).coerceAtLeast(0.03)
                    (maxGainDbi + 20.0 * log10(factor)).toFloat().coerceAtLeast(-26f)
                }
            }
            else -> {
                // Directional main lobe + physical sidelobes + F/B rear lobe
                val normAngle = abs(atan2Normalized(rad))
                val k = 1.665 / (hpbwRad / 2.0).coerceAtLeast(0.05)
                val mainLobe = if (normAngle <= PI / 2.0) {
                    val x = normAngle * k
                    val g = kotlin.math.exp(-0.5 * x * x)
                    val sideLobe = 0.14 * abs(sin(normAngle * 4.5)) * (1.0 - g)
                    (g + sideLobe).coerceIn(0.04, 1.0)
                } else {
                    val backFactor = 10.0.pow(-frontToBackDb / 20.0)
                    val rearMod = 0.65 + 0.35 * abs(cos(normAngle))
                    val sideBlend = 0.12 * abs(sin(normAngle * 3.0))
                    (backFactor * rearMod + sideBlend).coerceIn(0.02, 0.45)
                }
                val hBroadening = if (!isEPlane && type == AntennaType.PANEL) 1.5 else 0.0
                (maxGainDbi + 20.0 * log10(mainLobe) + hBroadening * 0.2).toFloat()
                    .coerceIn(-25f, maxGainDbi.toFloat())
            }
        }
    }

    private fun atan2Normalized(rad: Double): Double {
        var a = rad % (2.0 * PI)
        if (a > PI) a -= 2.0 * PI
        if (a < -PI) a += 2.0 * PI
        return a
    }

    /** Generates standard NEC-2 ASCII deck for export or Windows Desktop agent execution */
    fun generateNec2Deck(spec: AntennaDesignSpec): String = buildString {
        appendLine("CM ZY ANTENNA LAB - NEC-2 INPUT DECK")
        appendLine("CM Model: ${spec.input.modelName} @ ${spec.input.targetFreqMHz} MHz")
        appendLine("CE")
        var tag = 1
        var drivenTag = 1
        spec.segments3D.filter {
            it.role != com.example.domain.ElementRole.FEED_POINT &&
                it.role != com.example.domain.ElementRole.BOOM &&
                it.role != com.example.domain.ElementRole.PATCH_PLATE
        }.forEach { seg ->
            val x1 = seg.start.x / 1000f
            val y1 = seg.start.y / 1000f
            val z1 = seg.start.z / 1000f
            val x2 = seg.end.x / 1000f
            val y2 = seg.end.y / 1000f
            val z2 = seg.end.z / 1000f
            val rM = (seg.diameterMm / 2000f).coerceAtLeast(0.0004f)
            if (seg.role == com.example.domain.ElementRole.DRIVEN && drivenTag == 1) {
                drivenTag = tag
            }
            appendLine(String.format(java.util.Locale.US, "GW %d 9 %.5f %.5f %.5f %.5f %.5f %.5f %.5f", tag, x1, y1, z1, x2, y2, z2, rM))
            tag++
        }
        appendLine("GE 0")
        appendLine("EX 0 $drivenTag 5 0 1.0 0.0")
        appendLine(String.format(java.util.Locale.US, "FR 0 21 0 0 %.2f %.2f", spec.input.targetFreqMHz * 0.9, spec.input.targetFreqMHz * 0.01))
        appendLine("RP 0 37 73 1000 0.0 0.0 5.0 5.0")
        appendLine("EN")
    }
}
