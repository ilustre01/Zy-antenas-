package com.example.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

object PhysicsConstants {
    /** Speed of light in vacuum (m/s) */
    const val SPEED_OF_LIGHT_MPS = 299_792_458.0

    /** Characteristic impedance of free space (Ohms) */
    const val FREE_SPACE_IMPEDANCE_OHM = 376.730313668

    /** Boltzmann constant (J/K) */
    const val BOLTZMANN_J_PER_K = 1.380649e-23

    /** Permeability of free space (H/m) */
    const val MU_0 = 4.0 * PI * 1e-7

    fun wavelengthMeters(frequencyMHz: Double): Double {
        if (frequencyMHz <= 0.0) return 0.0
        return SPEED_OF_LIGHT_MPS / (frequencyMHz * 1_000_000.0)
    }

    fun wavelengthMm(frequencyMHz: Double): Double = wavelengthMeters(frequencyMHz) * 1000.0

    fun wavelengthCm(frequencyMHz: Double): Double = wavelengthMeters(frequencyMHz) * 100.0

    fun mhzToGhz(frequencyMHz: Double): Double = frequencyMHz / 1000.0

    fun ghzToMhz(frequencyGHz: Double): Double = frequencyGHz * 1000.0

    fun dbiToDbd(dbi: Double): Double = dbi - 2.15

    fun dbdToDbi(dbd: Double): Double = dbd + 2.15

    fun dbmToMilliwatts(dbm: Double): Double = 10.0.pow(dbm / 10.0)

    fun milliwattsToDbm(mw: Double): Double = if (mw > 0.0) 10.0 * log10(mw) else -140.0

    fun reflectionCoefficientMagnitude(rOhm: Double, xOhm: Double, z0Ohm: Double = 50.0): Double {
        val numRe = rOhm - z0Ohm
        val denRe = rOhm + z0Ohm
        val numMagSq = numRe * numRe + xOhm * xOhm
        val denMagSq = denRe * denRe + xOhm * xOhm
        if (denMagSq <= 1e-12) return 1.0
        return sqrt(numMagSq / denMagSq).coerceIn(0.0, 0.9999)
    }

    fun vswrFromGamma(gamma: Double): Double {
        val g = gamma.coerceIn(0.0, 0.999)
        return (1.0 + g) / (1.0 - g)
    }

    fun returnLossDbFromGamma(gamma: Double): Double {
        val g = gamma.coerceIn(1e-6, 1.0)
        return -20.0 * log10(g)
    }

    fun mismatchLossDb(gamma: Double): Double {
        val g = gamma.coerceIn(0.0, 0.999)
        val transmitted = (1.0 - g * g).coerceAtLeast(1e-6)
        return -10.0 * log10(transmitted)
    }

    /** Free-space path loss in dB for distance in km and frequency in MHz */
    fun freeSpacePathLossDb(distanceKm: Double, frequencyMHz: Double): Double {
        if (distanceKm <= 0.0 || frequencyMHz <= 0.0) return 0.0
        return 32.44 + 20.0 * log10(distanceKm) + 20.0 * log10(frequencyMHz)
    }

    /** Skin depth in meters for frequencyMHz and conductivity (S/m) */
    fun skinDepthMeters(frequencyMHz: Double, conductivitySm: Double): Double {
        if (frequencyMHz <= 0.0 || conductivitySm <= 0.0) return 0.0
        val omega = 2.0 * PI * frequencyMHz * 1e6
        return sqrt(2.0 / (omega * MU_0 * conductivitySm))
    }

    /** Thin-wire end-effect shortening factor (Schelkunoff / King approximation) */
    fun thinWireShorteningFactor(wavelengthMm: Double, conductorDiameterMm: Double): Double {
        val d = conductorDiameterMm.coerceIn(0.4, wavelengthMm * 0.08)
        val halfWave = wavelengthMm * 0.5
        val ratio = (2.0 * halfWave / d).coerceAtLeast(10.0)
        val omegaParam = 2.0 * ln(ratio)
        // Typical practical dipole K factor lies in [0.91, 0.975]
        val k = 1.0 - (0.42 / omegaParam)
        return k.coerceIn(0.89, 0.98)
    }

    fun round2(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0
    fun round1(value: Double): Double = kotlin.math.round(value * 10.0) / 10.0
    fun absDiff(a: Double, b: Double): Double = abs(a - b)
}
