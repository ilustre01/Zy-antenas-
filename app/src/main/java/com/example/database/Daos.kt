package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AntennaProjectDao {
    @Query("SELECT * FROM antenna_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<AntennaProjectEntity>>

    @Query("SELECT * FROM antenna_projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsOnce(): List<AntennaProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: AntennaProjectEntity): Long

    @Query("DELETE FROM antenna_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModel(model: AntennaModelEntity): Long

    @Query("SELECT * FROM project_versions WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeVersionsForProject(projectId: Long): Flow<List<ProjectVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: ProjectVersionEntity): Long

    @Query("SELECT * FROM build_instructions WHERE projectId = :projectId ORDER BY stepIndex ASC")
    fun observeBuildInstructions(projectId: Long): Flow<List<BuildInstructionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildInstructions(items: List<BuildInstructionEntity>)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY timestamp DESC LIMIT 200")
    fun observeMeasurements(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements ORDER BY timestamp DESC")
    suspend fun getAllMeasurementsOnce(): List<MeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(m: MeasurementEntity): Long

    @Query("DELETE FROM measurements")
    suspend fun clearMeasurements()
}

@Dao
interface CatalogDao {
    @Query("SELECT * FROM materials ORDER BY name ASC")
    fun observeMaterials(): Flow<List<MaterialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterials(items: List<MaterialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterial(item: MaterialEntity): Long

    @Query("SELECT * FROM lte_bands ORDER BY dlStartMHz ASC")
    fun observeLteBands(): Flow<List<LteBandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLteBands(items: List<LteBandEntity>)

    @Query("SELECT * FROM nr_bands ORDER BY dlStartMHz ASC")
    fun observeNrBands(): Flow<List<NrBandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNrBands(items: List<NrBandEntity>)

    @Query("SELECT * FROM cable_profiles ORDER BY id ASC")
    fun observeCableProfiles(): Flow<List<CableProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCableProfiles(items: List<CableProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCableProfile(item: CableProfileEntity): Long

    @Query("SELECT * FROM frequencies ORDER BY createdAt DESC")
    fun observeFrequencies(): Flow<List<FrequencyRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFrequency(item: FrequencyRecordEntity): Long
}

@Dao
interface LabOperationsDao {
    @Query("SELECT * FROM rf_instruments ORDER BY manufacturer ASC")
    fun observeRfInstruments(): Flow<List<RfInstrumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRfInstruments(items: List<RfInstrumentEntity>)

    @Query("SELECT * FROM device_profiles ORDER BY lastSeenAt DESC")
    fun observeDeviceProfiles(): Flow<List<DeviceProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceProfile(profile: DeviceProfileEntity): Long

    @Query("SELECT * FROM simulation_results ORDER BY timestamp DESC LIMIT 50")
    fun observeSimulations(): Flow<List<SimulationResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSimulation(sim: SimulationResultEntity): Long

    @Query("SELECT * FROM diagnostic_reports ORDER BY timestamp DESC LIMIT 50")
    fun observeDiagnosticReports(): Flow<List<DiagnosticReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosticReport(report: DiagnosticReportEntity): Long
}
