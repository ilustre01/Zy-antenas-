package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "antenna_projects")
data class AntennaProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val antennaTypeName: String,
    val targetFreqMHz: Double,
    val bandLabel: String,
    val estimatedGainDbi: Double?,
    val totalLengthMm: Double,
    val materialName: String,
    val conductorDiameterMm: Double,
    val elementCount: Int,
    val polarizationName: String,
    val notes: String = "",
    val isSampleExample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "antenna_models")
data class AntennaModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val modelType: String,
    val wavelengthMm: Double,
    val reflectorMm: Double,
    val drivenMm: Double,
    val directorsJson: String,
    val spacingsJson: String,
    val feedImpedanceOhm: Double
)

@Entity(tableName = "materials")
data class MaterialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val conductivitySm: Double,
    val velocityFactor: Double,
    val dimensionsSpec: String,
    val quantityAvailable: Int
)

@Entity(tableName = "frequencies")
data class FrequencyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val freqMHz: Double,
    val bandwidthMHz: Double,
    val wavelengthMm: Double,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lte_bands")
data class LteBandEntity(
    @PrimaryKey val bandId: String,
    val bandName: String,
    val ulStartMHz: Double,
    val ulEndMHz: Double,
    val dlStartMHz: Double,
    val dlEndMHz: Double,
    val duplexMode: String,
    val notes: String
)

@Entity(tableName = "nr_bands")
data class NrBandEntity(
    @PrimaryKey val bandId: String,
    val bandName: String,
    val ulStartMHz: Double,
    val ulEndMHz: Double,
    val dlStartMHz: Double,
    val dlEndMHz: Double,
    val duplexMode: String,
    val notes: String
)

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long?,
    val timestamp: Long,
    val rsrpDbm: Int?,
    val rsrqDb: Int?,
    val rssiDbm: Int?,
    val sinrDb: Int?,
    val band: String,
    val frequencyMHz: Double?,
    val pci: Int?,
    val cellId: String,
    val technology: String,
    val registrationState: String,
    val operatorName: String,
    val azimuthDeg: Float?,
    val latitude: Double?,
    val longitude: Double?,
    val isRealDeviceReading: Boolean,
    val statusNote: String
)

@Entity(tableName = "rf_instruments")
data class RfInstrumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val manufacturer: String,
    val model: String,
    val transportType: String, // USB_SERIAL, BLUETOOTH_LE, BLUETOOTH_CLASSIC, LAN_TCP
    val protocolSpec: String,
    val baudRate: Int,
    val defaultPort: Int,
    val notes: String
)

@Entity(tableName = "cable_profiles")
data class CableProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val manufacturer: String,
    val impedanceOhm: Double,
    val velocityFactor: Double,
    val att100: Double,
    val att900: Double,
    val att1800: Double,
    val att2600: Double,
    val att3500: Double,
    val outerDiameterMm: Double,
    val isCustom: Boolean = false
)

@Entity(tableName = "simulation_results")
data class SimulationResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val solverName: String,
    val resonantFreqMHz: Double,
    val minVswr: Double,
    val minS11Db: Double,
    val bandwidthVswr2MHz: Double,
    val maxGainDbi: Double,
    val frontToBackDb: Double,
    val beamwidthDeg: Double,
    val efficiencyPct: Double,
    val isLocalSimplified: Boolean,
    val sweepJson: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "build_instructions")
data class BuildInstructionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val stepIndex: Int,
    val instructionText: String,
    val completed: Boolean = false
)

@Entity(tableName = "device_profiles")
data class DeviceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceName: String,
    val category: String, // ANDROID_PHONE, USB_MODEM, LTE_ROUTER, 5G_ROUTER, WINDOWS_PC, VNA, SPECTRUM_ANALYZER
    val transport: String,
    val addressOrId: String,
    val capabilities: String,
    val lastSeenAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_reports")
data class DiagnosticReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long?,
    val overallStatus: String,
    val primaryDiagnosis: String,
    val detailsJson: String,
    val confidencePct: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "project_versions")
data class ProjectVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val versionTag: String,
    val targetFreqMHz: Double,
    val elementCount: Int,
    val estimatedGainDbi: Double?,
    val totalLengthMm: Double,
    val changelog: String,
    val createdAt: Long = System.currentTimeMillis()
)
