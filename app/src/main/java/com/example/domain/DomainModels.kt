package com.example.domain

enum class AntennaType(
    val displayNameEs: String,
    val displayNameEn: String,
    val shortLabel: String,
    val supportsGainFormula: Boolean,
    val defaultImpedanceOhm: Double,
    val minFreqMhz: Double,
    val maxFreqMhz: Double
) {
    YAGI_UDA("Yagi-Uda", "Yagi-Uda", "Yagi", true, 50.0, 100.0, 2700.0),
    PANEL("Antena Panel", "Panel Patch", "Panel", true, 50.0, 600.0, 6000.0),
    BIQUAD("Biquad", "Biquad", "Biquad", true, 50.0, 400.0, 6000.0),
    DOUBLE_BIQUAD("Doble Biquad", "Double Biquad", "D.Biquad", true, 50.0, 700.0, 6000.0),
    LOG_PERIODIC("Log-Periódica", "Log-Periodic", "LPDA", true, 50.0, 400.0, 6000.0),
    DISH_PARABOLIC("Disco Parabólico", "Parabolic Dish", "Disco", true, 50.0, 800.0, 6000.0),
    DIPOLE("Dipolo λ/2", "Half-Wave Dipole", "Dipolo", true, 73.0, 50.0, 6000.0),
    MONOPOLE("Monopolo λ/4", "Quarter-Wave Monopole", "Monopolo", true, 36.5, 50.0, 6000.0),
    HELICAL("Helicoidal Axial", "Axial Helical", "Helix", true, 140.0, 400.0, 6000.0),
    MIMO_2X2("MIMO 2x2", "2x2 MIMO Array", "MIMO 2x2", true, 50.0, 600.0, 6000.0),
    MIMO_4X4("MIMO 4x4", "4x4 MIMO Array", "MIMO 4x4", true, 50.0, 600.0, 6000.0)
}

enum class ConductorMaterial(
    val displayNameEs: String,
    val displayNameEn: String,
    val conductivitySm: Double,
    val velocityCorrection: Double,
    val corrosionResistance: String
) {
    COPPER("Cobre electrolítico", "Electrolytic Copper", 5.96e7, 0.998, "Media (oxidación superficial)"),
    ALUMINUM_6063("Aluminio 6063-T5", "Aluminum 6063-T5", 3.3e7, 0.995, "Alta (uso exterior)"),
    BRASS("Latón", "Brass", 1.59e7, 0.992, "Alta"),
    GALVANIZED_STEEL("Acero galvanizado", "Galvanized Steel", 6.9e6, 0.978, "Media (pérdida óhmica mayor)"),
    STAINLESS_STEEL("Acero inoxidable 304", "Stainless Steel 304", 1.45e6, 0.968, "Muy alta (menor conductividad RF)")
}

enum class PolarizationType(val labelEs: String, val labelEn: String) {
    VERTICAL("Vertical", "Vertical"),
    HORIZONTAL("Horizontal", "Horizontal"),
    SLANT_45("Doble ±45° (X-Pol)", "Dual ±45° Slant"),
    CIRCULAR_RHCP("Circular RHCP", "Circular RHCP"),
    CIRCULAR_LHCP("Circular LHCP", "Circular LHCP")
}

enum class ValueOrigin {
    CALCULATED,
    SIMULATED,
    MEASURED
}

enum class ElementRole {
    REFLECTOR,
    DRIVEN,
    DIRECTOR,
    BOOM,
    GROUND_PLANE,
    PATCH_PLATE,
    HELIX_COIL,
    DISH_SHELL,
    FEED_POINT
}

data class Vec3(val x: Float, val y: Float, val z: Float)

data class AntennaSegment3D(
    val id: String,
    val start: Vec3,
    val end: Vec3,
    val diameterMm: Float,
    val role: ElementRole,
    val label: String,
    val lengthMm: Double,
    val positionMm: Double = 0.0
)

data class AntennaDesignInput(
    val modelName: String = "Yagi-Uda 1800 MHz",
    val antennaType: AntennaType = AntennaType.YAGI_UDA,
    val targetFreqMHz: Double = 1800.0,
    val upperFreqMHz: Double = 2100.0, // Used for multiband / LPDA
    val bandLabel: String = "LTE B3 (1800 MHz)",
    val conductorDiameterMm: Double = 6.0,
    val material: ConductorMaterial = ConductorMaterial.ALUMINUM_6063,
    val elementCount: Int = 7, // Yagi elements, helical turns, or LPDA elements
    val targetImpedanceOhm: Double = 50.0,
    val polarization: PolarizationType = PolarizationType.VERTICAL,
    val dishDiameterMm: Double = 600.0,
    val environmentFactor: Double = 1.0 // 1.0 free-space, 0.985 PVC radome, 0.97 near mast
)

data class AntennaDesignSpec(
    val input: AntennaDesignInput,
    val wavelengthMm: Double,
    val wavelengthCm: Double,
    val endEffectFactor: Double,
    val reflectorDimensionMm: Double,
    val drivenDimensionMm: Double,
    val directorDimensionsMm: List<Double>,
    val elementSpacingsMm: List<Double>,
    val totalLengthMm: Double,
    val totalWidthMm: Double,
    val feedPointDescription: String,
    val feedImpedanceOhm: Double,
    val estimatedGainDbi: Double?,
    val estimatedBandwidthMHz: Double,
    val estimatedBeamwidthDeg: Double,
    val frontToBackDb: Double,
    val polarization: PolarizationType,
    val segments3D: List<AntennaSegment3D>,
    val formulaNotesEs: List<String>,
    val formulaNotesEn: List<String>,
    val warningsEs: List<String>,
    val warningsEn: List<String>,
    val origin: ValueOrigin = ValueOrigin.CALCULATED
)

data class CellularBand(
    val id: String,
    val generation: String, // "4G LTE" or "5G NR"
    val bandName: String,
    val uplinkMHz: ClosedFloatingPointRange<Double>,
    val downlinkMHz: ClosedFloatingPointRange<Double>,
    val centerFreqMHz: Double,
    val duplexMode: String,
    val typicalUseEs: String
)

data class CoaxialCableSpec(
    val id: Long = 0,
    val name: String,
    val manufacturer: String,
    val impedanceOhm: Double,
    val velocityFactor: Double,
    val attenuationDbPer100mAt100MHz: Double,
    val attenuationDbPer100mAt900MHz: Double,
    val attenuationDbPer100mAt1800MHz: Double,
    val attenuationDbPer100mAt2600MHz: Double,
    val attenuationDbPer100mAt3500MHz: Double,
    val outerDiameterMm: Double,
    val isCustom: Boolean = false
)

data class CoaxialLossResult(
    val cable: CoaxialCableSpec,
    val frequencyMHz: Double,
    val lengthMeters: Double,
    val connectorCount: Int,
    val adapterCount: Int,
    val cableLossDb: Double,
    val connectorLossDb: Double,
    val totalLossDb: Double,
    val attenuationDbPerMeter: Double,
    val powerEfficiencyPct: Double,
    val rxImpactNoteEs: String,
    val rxImpactNoteEn: String
)

data class CellMeasurement(
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val rsrpDbm: Int?, // null if not provided by Android API
    val rsrqDb: Int?,
    val rssiDbm: Int?,
    val sinrDb: Int?,
    val band: String,
    val frequencyMHz: Double?,
    val pci: Int?,
    val cellId: String,
    val mcc: Int? = null,
    val mnc: Int? = null,
    val lacOrTac: Int? = null,
    val technology: String,
    val networkRegistrationState: String,
    val operatorName: String,
    val azimuthDeg: Float? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isRealDeviceReading: Boolean,
    val statusNote: String
)

data class RfSweepPoint(
    val frequencyMHz: Double,
    val resistanceOhm: Double,
    val reactanceOhm: Double,
    val vswr: Double,
    val returnLossDb: Double,
    val s11Magnitude: Double
)

data class SimulationResultModel(
    val projectId: Long = 0,
    val antennaName: String,
    val centerFreqMHz: Double,
    val sweepPoints: List<RfSweepPoint>,
    val ePlanePatternDbi: List<Float>, // 360 entries (0..359 deg)
    val hPlanePatternDbi: List<Float>, // 360 entries (0..359 deg)
    val resonantFreqMHz: Double,
    val minVswr: Double,
    val minS11Db: Double,
    val bandwidthVswr2MHz: Double,
    val maxGainDbi: Double,
    val frontToBackDb: Double,
    val beamwidthDeg: Double,
    val radiationEfficiencyPct: Double,
    val solverName: String,
    val isLocalSimplified: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class BuildMaterialItem(
    val itemNameEs: String,
    val itemNameEn: String,
    val specification: String,
    val cutDimensionMm: Double,
    val quantity: Int,
    val unit: String,
    val stockStatus: String = "Requerido"
)

data class BuildPlan(
    val projectName: String,
    val totalLengthCm: Double,
    val totalWidthCm: Double,
    val materials: List<BuildMaterialItem>,
    val toolsRequiredEs: List<String>,
    val toolsRequiredEn: List<String>,
    val assemblyStepsEs: List<String>,
    val assemblyStepsEn: List<String>,
    val warningsEs: List<String>,
    val warningsEn: List<String>
)
