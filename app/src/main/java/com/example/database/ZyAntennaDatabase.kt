package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.antenna_engine.FrequencyBandCatalog
import com.example.rf_engine.CoaxialLossCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AntennaProjectEntity::class,
        AntennaModelEntity::class,
        MaterialEntity::class,
        FrequencyRecordEntity::class,
        LteBandEntity::class,
        NrBandEntity::class,
        MeasurementEntity::class,
        RfInstrumentEntity::class,
        CableProfileEntity::class,
        SimulationResultEntity::class,
        BuildInstructionEntity::class,
        DeviceProfileEntity::class,
        DiagnosticReportEntity::class,
        ProjectVersionEntity::class,
        CellTowerEntity::class,
        TowerSearchHistoryEntity::class,
        TowerMeasurementEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ZyAntennaDatabase : RoomDatabase() {
    abstract fun projectDao(): AntennaProjectDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun catalogDao(): CatalogDao
    abstract fun labOperationsDao(): LabOperationsDao
    abstract fun towerDao(): TowerDao

    companion object {
        @Volatile
        private var INSTANCE: ZyAntennaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cell_towers` (
                        `towerKey` TEXT NOT NULL PRIMARY KEY,
                        `cellId` TEXT NOT NULL,
                        `mcc` INTEGER,
                        `mnc` INTEGER,
                        `lacOrTac` INTEGER,
                        `pci` INTEGER,
                        `technology` TEXT NOT NULL,
                        `band` TEXT NOT NULL,
                        `frequencyMHz` REAL,
                        `operatorName` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `rangeMeters` INTEGER,
                        `samples` INTEGER,
                        `sourceName` TEXT NOT NULL,
                        `updatedAtText` TEXT NOT NULL,
                        `confidenceLabel` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `cachedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tower_search_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `queryLabel` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `radiusMeters` INTEGER NOT NULL,
                        `sourceUsed` TEXT NOT NULL,
                        `resultCount` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tower_measurements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `towerKey` TEXT NOT NULL,
                        `towerLabel` TEXT NOT NULL,
                        `rsrpDbm` INTEGER,
                        `rsrqDb` INTEGER,
                        `sinrDb` INTEGER,
                        `bandDetected` TEXT NOT NULL,
                        `technologyDetected` TEXT NOT NULL,
                        `cellIdDetected` TEXT NOT NULL,
                        `pciDetected` INTEGER,
                        `azimuthToTowerDeg` REAL,
                        `distanceMeters` REAL,
                        `isExactIdMatch` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ZyAntennaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZyAntennaDatabase::class.java,
                    "zy_antenna_lab.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { db ->
                    INSTANCE = db
                    CoroutineScope(Dispatchers.IO).launch {
                        seedIfEmpty(db)
                    }
                }
            }
        }

        suspend fun seedIfEmpty(db: ZyAntennaDatabase) {
            val existingProjects = db.projectDao().getAllProjectsOnce()
            if (existingProjects.isNotEmpty()) return

            // Seed LTE & NR bands
            val lte = FrequencyBandCatalog.defaultBands
                .filter { it.generation == "4G LTE" }
                .map {
                    LteBandEntity(
                        bandId = it.id,
                        bandName = it.bandName,
                        ulStartMHz = it.uplinkMHz.start,
                        ulEndMHz = it.uplinkMHz.endInclusive,
                        dlStartMHz = it.downlinkMHz.start,
                        dlEndMHz = it.downlinkMHz.endInclusive,
                        duplexMode = it.duplexMode,
                        notes = it.typicalUseEs
                    )
                }
            val nr = FrequencyBandCatalog.defaultBands
                .filter { it.generation == "5G NR" }
                .map {
                    NrBandEntity(
                        bandId = it.id,
                        bandName = it.bandName,
                        ulStartMHz = it.uplinkMHz.start,
                        ulEndMHz = it.uplinkMHz.endInclusive,
                        dlStartMHz = it.downlinkMHz.start,
                        dlEndMHz = it.downlinkMHz.endInclusive,
                        duplexMode = it.duplexMode,
                        notes = it.typicalUseEs
                    )
                }
            db.catalogDao().insertLteBands(lte)
            db.catalogDao().insertNrBands(nr)

            // Seed Coaxial Cable Library
            db.catalogDao().insertCableProfiles(
                CoaxialLossCalculator.defaultCables.map {
                    CableProfileEntity(
                        id = it.id,
                        name = it.name,
                        manufacturer = it.manufacturer,
                        impedanceOhm = it.impedanceOhm,
                        velocityFactor = it.velocityFactor,
                        att100 = it.attenuationDbPer100mAt100MHz,
                        att900 = it.attenuationDbPer100mAt900MHz,
                        att1800 = it.attenuationDbPer100mAt1800MHz,
                        att2600 = it.attenuationDbPer100mAt2600MHz,
                        att3500 = it.attenuationDbPer100mAt3500MHz,
                        outerDiameterMm = it.outerDiameterMm,
                        isCustom = false
                    )
                }
            )

            // Seed Material Catalog
            db.catalogDao().insertMaterials(
                listOf(
                    MaterialEntity(name = "Varilla Aluminio 6063-T5 Ø6 mm", category = "Varilla", conductivitySm = 3.3e7, velocityFactor = 0.995, dimensionsSpec = "6 mm × 2000 mm", quantityAvailable = 6),
                    MaterialEntity(name = "Varilla Aluminio 6063-T5 Ø8 mm", category = "Varilla", conductivitySm = 3.3e7, velocityFactor = 0.995, dimensionsSpec = "8 mm × 2000 mm", quantityAvailable = 4),
                    MaterialEntity(name = "Lámina Aluminio Reflector 1.5 mm", category = "Lámina", conductivitySm = 3.3e7, velocityFactor = 0.995, dimensionsSpec = "400×400×1.5 mm", quantityAvailable = 2),
                    MaterialEntity(name = "Alambre Cobre Esmaltado/Desnudo Ø2.5 mm", category = "Cobre", conductivitySm = 5.96e7, velocityFactor = 0.998, dimensionsSpec = "AWG 10 (2.58 mm)", quantityAvailable = 10),
                    MaterialEntity(name = "Perfil Cuadrado Aluminio 18×18 mm", category = "Boom", conductivitySm = 3.3e7, velocityFactor = 0.995, dimensionsSpec = "18×18×1500 mm", quantityAvailable = 2),
                    MaterialEntity(name = "Separadores PTFE / Policarbonato UV", category = "Aislante", conductivitySm = 0.0, velocityFactor = 1.0, dimensionsSpec = "M4 / 20 mm", quantityAvailable = 24)
                )
            )

            // Seed documented RF Instrument Profiles
            db.labOperationsDao().insertRfInstruments(
                listOf(
                    RfInstrumentEntity(
                        manufacturer = "NanoVNA / Hugen",
                        model = "NanoVNA-H4 / V2 Plus4",
                        transportType = "USB_SERIAL",
                        protocolSpec = "CDC-ACM 115200 bps · Comandos ASCII: 'scan <f1> <f2> <pts>', 'data 0', 'frequencies'",
                        baudRate = 115200,
                        defaultPort = 0,
                        notes = "VNA vectorial portátil 50 kHz – 1.5/4.4 GHz para S11, ROE e impedancia R+jX"
                    ),
                    RfInstrumentEntity(
                        manufacturer = "TinySA",
                        model = "TinySA Ultra (ZS-405)",
                        transportType = "USB_SERIAL",
                        protocolSpec = "CDC-ACM 115200 bps · Comandos ASCII: 'scanraw <f1> <f2> <pts>', 'marker', 'version'",
                        baudRate = 115200,
                        defaultPort = 0,
                        notes = "Analizador de espectro portátil 100 kHz – 5.3 GHz"
                    ),
                    RfInstrumentEntity(
                        manufacturer = "RigExpert",
                        model = "AA-230 ZOOM / Stick Pro",
                        transportType = "BLUETOOTH_CLASSIC",
                        protocolSpec = "SPP RFCOMM / USB-HID · Comandos: 'VER', 'FRQ<Hz>', 'SW<step>', 'FQX'",
                        baudRate = 38400,
                        defaultPort = 0,
                        notes = "Analizador de antenas y cables"
                    ),
                    RfInstrumentEntity(
                        manufacturer = "Keysight / Siglent / Rigol",
                        model = "RSA / FieldFox / SVA1032X",
                        transportType = "LAN_TCP",
                        protocolSpec = "SCPI IEEE 488.2 sobre TCP/5025 · '*IDN?', ':CALC:MEAS:DATA:FDATA?'",
                        baudRate = 0,
                        defaultPort = 5025,
                        notes = "Instrumentos de laboratorio vía Ethernet/Wi-Fi local"
                    ),
                    RfInstrumentEntity(
                        manufacturer = "ZY Antenna Lab",
                        model = "ZY ANTENNA LAB DESKTOP (Windows)",
                        transportType = "LAN_TCP",
                        protocolSpec = "TCP/9480 cifrado AES-GCM · JSON NEC-2 job dispatch & instrument bridge",
                        baudRate = 0,
                        defaultPort = 9480,
                        notes = "Agente local Windows para simulación MoM avanzada"
                    )
                )
            )

            // Seed clearly labeled sample engineering projects (matching reference UI!)
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            val samples = listOf(
                AntennaProjectEntity(
                    name = "[Ejemplo] Antena Rural 4G (Yagi B3)",
                    antennaTypeName = "YAGI_UDA",
                    targetFreqMHz = 1800.0,
                    bandLabel = "LTE B3 (1800 MHz)",
                    estimatedGainDbi = 14.2,
                    totalLengthMm = 725.0,
                    materialName = "ALUMINUM_6063",
                    conductorDiameterMm = 8.0,
                    elementCount = 9,
                    polarizationName = "VERTICAL",
                    notes = "Proyecto de ejemplo precalculado para zona rural en Banda 3.",
                    isSampleExample = true,
                    createdAt = now - 5 * dayMs,
                    updatedAt = now - 5 * dayMs
                ),
                AntennaProjectEntity(
                    name = "[Ejemplo] Antena MIMO 2x2 B28/B3",
                    antennaTypeName = "MIMO_2X2",
                    targetFreqMHz = 1800.0,
                    bandLabel = "LTE B3 / MIMO ±45°",
                    estimatedGainDbi = 7.8,
                    totalLengthMm = 36.6,
                    materialName = "COPPER",
                    conductorDiameterMm = 4.0,
                    elementCount = 2,
                    polarizationName = "SLANT_45",
                    notes = "Proyecto de ejemplo X-Pol ±45° para router LTE.",
                    isSampleExample = true,
                    createdAt = now - 9 * dayMs,
                    updatedAt = now - 9 * dayMs
                ),
                AntennaProjectEntity(
                    name = "[Ejemplo] Panel 5G n78 (3.5 GHz)",
                    antennaTypeName = "PANEL",
                    targetFreqMHz = 3500.0,
                    bandLabel = "5G NR n78 (3500 MHz)",
                    estimatedGainDbi = 14.5,
                    totalLengthMm = 112.0,
                    materialName = "COPPER",
                    conductorDiameterMm = 2.5,
                    elementCount = 4,
                    polarizationName = "VERTICAL",
                    notes = "Proyecto de ejemplo arreglo panel 4 parches para C-Band 5G.",
                    isSampleExample = true,
                    createdAt = now - 11 * dayMs,
                    updatedAt = now - 11 * dayMs
                ),
                AntennaProjectEntity(
                    name = "[Ejemplo] Doble Biquad 2600 MHz",
                    antennaTypeName = "DOUBLE_BIQUAD",
                    targetFreqMHz = 2600.0,
                    bandLabel = "LTE B7 (2600 MHz)",
                    estimatedGainDbi = 13.6,
                    totalLengthMm = 247.9,
                    materialName = "COPPER",
                    conductorDiameterMm = 2.5,
                    elementCount = 4,
                    polarizationName = "VERTICAL",
                    notes = "Proyecto de ejemplo Doble Biquad con reflector de aluminio.",
                    isSampleExample = true,
                    createdAt = now - 14 * dayMs,
                    updatedAt = now - 14 * dayMs
                )
            )
            samples.forEach { sample ->
                val pid = db.projectDao().upsertProject(sample)
                db.projectDao().insertVersion(
                    ProjectVersionEntity(
                        projectId = pid,
                        versionTag = "v1.0 (Ejemplo)",
                        targetFreqMHz = sample.targetFreqMHz,
                        elementCount = sample.elementCount,
                        estimatedGainDbi = sample.estimatedGainDbi,
                        totalLengthMm = sample.totalLengthMm,
                        changelog = "Cálculo físico inicial de referencia"
                    )
                )
            }
        }
    }
}
