package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppLanguage
import com.example.core.AppLogger
import com.example.database.AntennaProjectEntity
import com.example.database.CableProfileEntity
import com.example.database.CellTowerEntity
import com.example.database.DeviceProfileEntity
import com.example.database.DiagnosticReportEntity
import com.example.database.FrequencyRecordEntity
import com.example.database.LteBandEntity
import com.example.database.MaterialEntity
import com.example.database.MeasurementEntity
import com.example.database.NrBandEntity
import com.example.database.ProjectVersionEntity
import com.example.database.RfInstrumentEntity
import com.example.database.SimulationResultEntity
import com.example.database.TowerMeasurementEntity
import com.example.database.TowerSearchHistoryEntity
import com.example.database.ZyAntennaDatabase
import com.example.domain.AntennaDesignSpec
import com.example.domain.CellMeasurement
import com.example.domain.CoaxialCableSpec
import com.example.domain.SimulationResultModel
import com.example.network.CellTowerDataSources
import com.example.network.MapTileProvider
import com.example.network.TowerDataSourceMode
import com.example.network.TowerQueryResult
import com.example.rf_engine.DeviceLocationProvider
import com.example.rf_engine.GeoPoint
import com.example.security.LocalCryptoManager
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore by preferencesDataStore(name = "zy_antenna_lab_prefs")

data class AppSettingsState(
    val language: AppLanguage = AppLanguage.SPANISH,
    val darkTheme: Boolean = true,
    val desktopHost: String = "192.168.1.100",
    val desktopPort: Int = 9480,
    val desktopPassphrase: String = "zy-lab-local",
    val internetEnabled: Boolean = true,
    val mapProviderId: String = MapTileProvider.OSM_DARK.id,
    val towerSourceId: String = TowerDataSourceMode.OPENCELLID_AND_OSM.id,
    val openCellIdApiKey: String = "",
    val openCellIdDailyCount: Int = 0,
    val openCellIdQuotaDate: String = "",
    val cacheTtlHours: Int = 24
)

class ZyLabRepository(private val context: Context) {
    private val db = ZyAntennaDatabase.getInstance(context)
    private val projectDao = db.projectDao()
    private val measurementDao = db.measurementDao()
    private val catalogDao = db.catalogDao()
    private val labOpsDao = db.labOperationsDao()
    private val towerDao = db.towerDao()

    private val localKeySecret: String
        get() = "zy-vault-${context.packageName}-ocid-v1"

    companion object {
        private val KEY_LANG = stringPreferencesKey("language")
        private val KEY_DARK = booleanPreferencesKey("dark_theme")
        private val KEY_DESKTOP_HOST = stringPreferencesKey("desktop_host")
        private val KEY_DESKTOP_PORT = intPreferencesKey("desktop_port")
        private val KEY_DESKTOP_PASS = stringPreferencesKey("desktop_passphrase")
        private val KEY_INTERNET_ENABLED = booleanPreferencesKey("internet_enabled")
        private val KEY_MAP_PROVIDER = stringPreferencesKey("map_provider_id")
        private val KEY_TOWER_SOURCE = stringPreferencesKey("tower_source_id")
        private val KEY_OCID_KEY_ENC = stringPreferencesKey("ocid_api_key_enc")
        private val KEY_OCID_DAILY_COUNT = intPreferencesKey("ocid_daily_count")
        private val KEY_OCID_QUOTA_DATE = stringPreferencesKey("ocid_quota_date")
        private val KEY_CACHE_TTL_HOURS = intPreferencesKey("cache_ttl_hours")
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun encryptKey(plain: String): String {
        if (plain.isBlank()) return ""
        val bytes = LocalCryptoManager.encrypt(plain.trim().toByteArray(Charsets.UTF_8), localKeySecret)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun decryptKey(encoded: String): String {
        if (encoded.isBlank()) return ""
        return runCatching {
            val raw = Base64.decode(encoded, Base64.NO_WRAP)
            String(LocalCryptoManager.decrypt(raw, localKeySecret), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun mapPrefsToState(prefs: androidx.datastore.preferences.core.Preferences): AppSettingsState {
        val langCode = prefs[KEY_LANG] ?: AppLanguage.SPANISH.code
        val today = todayDateKey()
        val storedDate = prefs[KEY_OCID_QUOTA_DATE] ?: today
        val count = if (storedDate == today) (prefs[KEY_OCID_DAILY_COUNT] ?: 0) else 0
        return AppSettingsState(
            language = if (langCode == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.SPANISH,
            darkTheme = prefs[KEY_DARK] ?: true,
            desktopHost = prefs[KEY_DESKTOP_HOST] ?: "192.168.1.100",
            desktopPort = prefs[KEY_DESKTOP_PORT] ?: 9480,
            desktopPassphrase = prefs[KEY_DESKTOP_PASS] ?: "zy-lab-local",
            internetEnabled = prefs[KEY_INTERNET_ENABLED] ?: true,
            mapProviderId = prefs[KEY_MAP_PROVIDER] ?: MapTileProvider.OSM_DARK.id,
            towerSourceId = prefs[KEY_TOWER_SOURCE] ?: TowerDataSourceMode.OPENCELLID_AND_OSM.id,
            openCellIdApiKey = decryptKey(prefs[KEY_OCID_KEY_ENC].orEmpty()),
            openCellIdDailyCount = count,
            openCellIdQuotaDate = storedDate,
            cacheTtlHours = prefs[KEY_CACHE_TTL_HOURS] ?: 24
        )
    }

    val settingsFlow: Flow<AppSettingsState> = context.settingsDataStore.data.map { prefs ->
        mapPrefsToState(prefs)
    }

    suspend fun updateSettings(transform: (AppSettingsState) -> AppSettingsState) {
        context.settingsDataStore.edit { prefs ->
            val current = mapPrefsToState(prefs)
            val next = transform(current)
            prefs[KEY_LANG] = next.language.code
            prefs[KEY_DARK] = next.darkTheme
            prefs[KEY_DESKTOP_HOST] = next.desktopHost
            prefs[KEY_DESKTOP_PORT] = next.desktopPort
            prefs[KEY_DESKTOP_PASS] = next.desktopPassphrase
            prefs[KEY_INTERNET_ENABLED] = next.internetEnabled
            prefs[KEY_MAP_PROVIDER] = next.mapProviderId
            prefs[KEY_TOWER_SOURCE] = next.towerSourceId
            if (next.openCellIdApiKey != current.openCellIdApiKey) {
                prefs[KEY_OCID_KEY_ENC] = encryptKey(next.openCellIdApiKey)
            }
            prefs[KEY_OCID_DAILY_COUNT] = next.openCellIdDailyCount
            prefs[KEY_OCID_QUOTA_DATE] = next.openCellIdQuotaDate
            prefs[KEY_CACHE_TTL_HOURS] = next.cacheTtlHours
        }
    }

    val projectsFlow: Flow<List<AntennaProjectEntity>> = projectDao.observeAllProjects()
    val measurementsFlow: Flow<List<MeasurementEntity>> = measurementDao.observeMeasurements()
    val materialsFlow: Flow<List<MaterialEntity>> = catalogDao.observeMaterials()
    val lteBandsFlow: Flow<List<LteBandEntity>> = catalogDao.observeLteBands()
    val nrBandsFlow: Flow<List<NrBandEntity>> = catalogDao.observeNrBands()
    val cablesFlow: Flow<List<CoaxialCableSpec>> = catalogDao.observeCableProfiles().map { list ->
        list.map {
            CoaxialCableSpec(
                id = it.id,
                name = it.name,
                manufacturer = it.manufacturer,
                impedanceOhm = it.impedanceOhm,
                velocityFactor = it.velocityFactor,
                attenuationDbPer100mAt100MHz = it.att100,
                attenuationDbPer100mAt900MHz = it.att900,
                attenuationDbPer100mAt1800MHz = it.att1800,
                attenuationDbPer100mAt2600MHz = it.att2600,
                attenuationDbPer100mAt3500MHz = it.att3500,
                outerDiameterMm = it.outerDiameterMm,
                isCustom = it.isCustom
            )
        }
    }
    val rfInstrumentsFlow: Flow<List<RfInstrumentEntity>> = labOpsDao.observeRfInstruments()
    val deviceProfilesFlow: Flow<List<DeviceProfileEntity>> = labOpsDao.observeDeviceProfiles()
    val simulationsFlow: Flow<List<SimulationResultEntity>> = labOpsDao.observeSimulations()
    val diagnosticsFlow: Flow<List<DiagnosticReportEntity>> = labOpsDao.observeDiagnosticReports()

    val allTowersFlow: Flow<List<CellTowerEntity>> = towerDao.observeAllTowers()
    val favoriteTowersFlow: Flow<List<CellTowerEntity>> = towerDao.observeFavoriteTowers()
    val towerSearchHistoryFlow: Flow<List<TowerSearchHistoryEntity>> = towerDao.observeSearchHistory()
    val towerMeasurementsFlow: Flow<List<TowerMeasurementEntity>> = towerDao.observeTowerMeasurements()

    suspend fun saveProjectFromDesign(spec: AntennaDesignSpec, versionTag: String = "v1.0"): Long {
        val entity = AntennaProjectEntity(
            name = spec.input.modelName,
            antennaTypeName = spec.input.antennaType.name,
            targetFreqMHz = spec.input.targetFreqMHz,
            bandLabel = spec.input.bandLabel,
            estimatedGainDbi = spec.estimatedGainDbi,
            totalLengthMm = spec.totalLengthMm,
            materialName = spec.input.material.name,
            conductorDiameterMm = spec.input.conductorDiameterMm,
            elementCount = spec.input.elementCount,
            polarizationName = spec.polarization.name,
            isSampleExample = false
        )
        val projectId = projectDao.upsertProject(entity)
        projectDao.insertVersion(
            ProjectVersionEntity(
                projectId = projectId,
                versionTag = versionTag,
                targetFreqMHz = spec.input.targetFreqMHz,
                elementCount = spec.input.elementCount,
                estimatedGainDbi = spec.estimatedGainDbi,
                totalLengthMm = spec.totalLengthMm,
                changelog = "Guardado desde Diseñador (${spec.input.antennaType.displayNameEs})"
            )
        )
        return projectId
    }

    suspend fun deleteProject(id: Long) = projectDao.deleteProjectById(id)

    fun observeProjectVersions(projectId: Long): Flow<List<ProjectVersionEntity>> =
        projectDao.observeVersionsForProject(projectId)

    suspend fun saveMeasurement(m: CellMeasurement, projectId: Long? = null): Long {
        return measurementDao.insertMeasurement(
            MeasurementEntity(
                projectId = projectId,
                timestamp = m.timestamp,
                rsrpDbm = m.rsrpDbm,
                rsrqDb = m.rsrqDb,
                rssiDbm = m.rssiDbm,
                sinrDb = m.sinrDb,
                band = m.band,
                frequencyMHz = m.frequencyMHz,
                pci = m.pci,
                cellId = m.cellId,
                technology = m.technology,
                registrationState = m.networkRegistrationState,
                operatorName = m.operatorName,
                azimuthDeg = m.azimuthDeg,
                latitude = m.latitude,
                longitude = m.longitude,
                isRealDeviceReading = m.isRealDeviceReading,
                statusNote = m.statusNote
            )
        )
    }

    suspend fun clearMeasurements() = measurementDao.clearMeasurements()

    suspend fun saveCustomCable(cable: CoaxialCableSpec): Long {
        return catalogDao.insertCableProfile(
            CableProfileEntity(
                name = cable.name,
                manufacturer = cable.manufacturer,
                impedanceOhm = cable.impedanceOhm,
                velocityFactor = cable.velocityFactor,
                att100 = cable.attenuationDbPer100mAt100MHz,
                att900 = cable.attenuationDbPer100mAt900MHz,
                att1800 = cable.attenuationDbPer100mAt1800MHz,
                att2600 = cable.attenuationDbPer100mAt2600MHz,
                att3500 = cable.attenuationDbPer100mAt3500MHz,
                outerDiameterMm = cable.outerDiameterMm,
                isCustom = true
            )
        )
    }

    suspend fun saveMaterial(material: MaterialEntity): Long = catalogDao.insertMaterial(material)

    suspend fun saveFrequencyRecord(label: String, freqMHz: Double, bwMHz: Double, wavelengthMm: Double) {
        catalogDao.insertFrequency(
            FrequencyRecordEntity(label = label, freqMHz = freqMHz, bandwidthMHz = bwMHz, wavelengthMm = wavelengthMm)
        )
    }

    suspend fun saveSimulation(sim: SimulationResultModel, projectId: Long = 0L): Long {
        val sweepArr = JSONArray().apply {
            sim.sweepPoints.forEach { pt ->
                put(JSONObject().apply {
                    put("f", pt.frequencyMHz)
                    put("vswr", pt.vswr)
                    put("rl", pt.returnLossDb)
                })
            }
        }
        return labOpsDao.insertSimulation(
            SimulationResultEntity(
                projectId = projectId,
                solverName = sim.solverName,
                resonantFreqMHz = sim.resonantFreqMHz,
                minVswr = sim.minVswr,
                minS11Db = sim.minS11Db,
                bandwidthVswr2MHz = sim.bandwidthVswr2MHz,
                maxGainDbi = sim.maxGainDbi,
                frontToBackDb = sim.frontToBackDb,
                beamwidthDeg = sim.beamwidthDeg,
                efficiencyPct = sim.radiationEfficiencyPct,
                isLocalSimplified = sim.isLocalSimplified,
                sweepJson = sweepArr.toString()
            )
        )
    }

    suspend fun saveDiagnosticReport(projectId: Long?, status: String, primary: String, details: String, confidence: Int) {
        labOpsDao.insertDiagnosticReport(
            DiagnosticReportEntity(
                projectId = projectId,
                overallStatus = status,
                primaryDiagnosis = primary,
                detailsJson = details,
                confidencePct = confidence
            )
        )
    }

    suspend fun saveDeviceProfile(name: String, category: String, transport: String, address: String, caps: String) {
        labOpsDao.upsertDeviceProfile(
            DeviceProfileEntity(
                deviceName = name,
                category = category,
                transport = transport,
                addressOrId = address,
                capabilities = caps
            )
        )
    }

    /** Creates a local encrypted backup file (.zylab) of all user projects & measurements */
    suspend fun createLocalBackup(passphrase: String): File {
        val projects = projectDao.getAllProjectsOnce()
        val measurements = measurementDao.getAllMeasurementsOnce()
        val root = JSONObject().apply {
            put("app", "ZY_ANTENNA_LAB")
            put("backupVersion", 1)
            put("createdAt", System.currentTimeMillis())
            put("projects", JSONArray().apply {
                projects.forEach { p ->
                    put(JSONObject().apply {
                        put("name", p.name)
                        put("antennaTypeName", p.antennaTypeName)
                        put("targetFreqMHz", p.targetFreqMHz)
                        put("bandLabel", p.bandLabel)
                        put("estimatedGainDbi", p.estimatedGainDbi)
                        put("totalLengthMm", p.totalLengthMm)
                        put("materialName", p.materialName)
                        put("conductorDiameterMm", p.conductorDiameterMm)
                        put("elementCount", p.elementCount)
                        put("polarizationName", p.polarizationName)
                        put("notes", p.notes)
                        put("isSampleExample", p.isSampleExample)
                    })
                }
            })
            put("measurementsCount", measurements.size)
        }
        val raw = root.toString().toByteArray(Charsets.UTF_8)
        val payload = if (passphrase.isNotBlank()) LocalCryptoManager.encrypt(raw, passphrase) else raw
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "zy_backup_${System.currentTimeMillis()}.zylab")
        file.writeBytes(payload)
        return file
    }

    suspend fun restoreLatestLocalBackup(passphrase: String): Int {
        val dir = File(context.filesDir, "backups")
        val latest = dir.listFiles()?.maxByOrNull { it.lastModified() } ?: return 0
        val bytes = latest.readBytes()
        val jsonStr = runCatching {
            if (passphrase.isNotBlank()) String(LocalCryptoManager.decrypt(bytes, passphrase), Charsets.UTF_8)
            else String(bytes, Charsets.UTF_8)
        }.getOrElse { String(bytes, Charsets.UTF_8) }

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("projects")
        var restored = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            projectDao.upsertProject(
                AntennaProjectEntity(
                    name = o.getString("name"),
                    antennaTypeName = o.getString("antennaTypeName"),
                    targetFreqMHz = o.getDouble("targetFreqMHz"),
                    bandLabel = o.getString("bandLabel"),
                    estimatedGainDbi = o.optDouble("estimatedGainDbi").takeIf { !it.isNaN() },
                    totalLengthMm = o.getDouble("totalLengthMm"),
                    materialName = o.getString("materialName"),
                    conductorDiameterMm = o.getDouble("conductorDiameterMm"),
                    elementCount = o.getInt("elementCount"),
                    polarizationName = o.getString("polarizationName"),
                    notes = o.optString("notes"),
                    isSampleExample = o.optBoolean("isSampleExample", false)
                )
            )
            restored++
        }
        return restored
    }

    suspend fun geocodeLocation(query: String, isSystemInternetAvailable: Boolean): Result<Pair<GeoPoint, String>> {
        val direct = DeviceLocationProvider.parseDirectCoordinates(query)
        if (direct != null) {
            return Result.success(direct to String.format(Locale.US, "%.5f, %.5f", direct.latitude, direct.longitude))
        }
        val currentSettings = settingsFlow.first()
        if (!currentSettings.internetEnabled) {
            return Result.failure(IllegalStateException("Internet desactivado en Configuración. Ingrese coordenadas 'lat, lon' o active Online."))
        }
        if (!isSystemInternetAvailable) {
            return Result.failure(IllegalStateException("Sin conexión de red del sistema. Ingrese coordenadas 'lat, lon' para buscar en caché."))
        }
        return CellTowerDataSources.geocodeAddressOrCity(query)
    }

    suspend fun searchTowers(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int,
        queryLabel: String,
        forceRefresh: Boolean,
        isSystemInternetAvailable: Boolean
    ): TowerQueryResult {
        val currentSettings = settingsFlow.first()
        val safeRadius = radiusMeters.coerceIn(500, 25_000)
        val latDelta = (safeRadius / 1000.0) / 111.32
        val lonDelta = (safeRadius / 1000.0) / (111.32 * cos(Math.toRadians(centerLat)).coerceAtLeast(0.2))

        val cachedInBox = towerDao.getCachedTowersInBounds(
            minLat = centerLat - latDelta,
            maxLat = centerLat + latDelta,
            minLon = centerLon - lonDelta,
            maxLon = centerLon + lonDelta
        ).filter {
            DeviceLocationProvider.distanceMeters(centerLat, centerLon, it.latitude, it.longitude) <= safeRadius * 1.15
        }

        val effectiveOnline = currentSettings.internetEnabled && isSystemInternetAvailable
        val ttlMs = currentSettings.cacheTtlHours.coerceAtLeast(1) * 3_600_000L
        val now = System.currentTimeMillis()
        val hasFreshCache = cachedInBox.any { (now - it.cachedAtMs) < ttlMs }

        if (!effectiveOnline) {
            val reason = if (!currentSettings.internetEnabled) {
                "Modo Offline activo: mostrando caché local / CSV (${cachedInBox.size} torres)"
            } else {
                "Sin conexión de red: mostrando caché local (${cachedInBox.size} torres)"
            }
            return TowerQueryResult(
                towers = cachedInBox,
                sourceSummary = reason,
                fromCache = true,
                openCellIdCallMade = false,
                warnings = if (cachedInBox.isEmpty()) listOf("Sin torres en caché local para esta zona. Conéctese o importe un CSV OpenCelliD.") else emptyList()
            )
        }

        if (!forceRefresh && hasFreshCache && cachedInBox.isNotEmpty()) {
            return TowerQueryResult(
                towers = cachedInBox,
                sourceSummary = "Caché local vigente (${cachedInBox.size} torres; pulse Actualizar para consultar fuentes online)",
                fromCache = true,
                openCellIdCallMade = false
            )
        }

        val sourceMode = TowerDataSourceMode.fromId(currentSettings.towerSourceId)
        val collected = mutableListOf<CellTowerEntity>()
        val warnings = mutableListOf<String>()
        val sourcesUsed = mutableListOf<String>()
        var ocidCalled = false
        var lastError: String? = null

        val wantsOcid = sourceMode == TowerDataSourceMode.OPENCELLID_AND_OSM || sourceMode == TowerDataSourceMode.OPENCELLID_ONLY
        val wantsOsm = sourceMode == TowerDataSourceMode.OPENCELLID_AND_OSM || sourceMode == TowerDataSourceMode.OSM_OVERPASS_ONLY

        if (wantsOcid) {
            when {
                currentSettings.openCellIdApiKey.isBlank() -> {
                    warnings += "OpenCelliD requiere clave API gratuita (configúrela en Ajustes -> Internet y Fuentes)."
                }
                currentSettings.openCellIdDailyCount >= 980 -> {
                    warnings += "Cuota diaria estimada de OpenCelliD alcanzada (${currentSettings.openCellIdDailyCount}/1000). Usando caché local y OSM."
                }
                else -> {
                    if (safeRadius > 1500) {
                        warnings += "Nota OpenCelliD gratuito: la caja de consulta se limita a ~4 km² alrededor del centro."
                    }
                    ocidCalled = true
                    val ocidRes = CellTowerDataSources.fetchFromOpenCellId(
                        apiKey = currentSettings.openCellIdApiKey,
                        centerLat = centerLat,
                        centerLon = centerLon,
                        requestedRadiusMeters = safeRadius
                    )
                    incrementOpenCellIdQuota()
                    ocidRes.onSuccess { list ->
                        collected += list
                        sourcesUsed += "OpenCelliD (${list.size})"
                    }.onFailure { err ->
                        lastError = err.message
                        warnings += "OpenCelliD: ${err.message}"
                    }
                }
            }
        }

        if (wantsOsm) {
            val osmRes = CellTowerDataSources.fetchFromOsmOverpass(
                centerLat = centerLat,
                centerLon = centerLon,
                radiusMeters = safeRadius
            )
            osmRes.onSuccess { list ->
                collected += list
                sourcesUsed += "OSM Overpass (${list.size})"
            }.onFailure { err ->
                lastError = lastError ?: err.message
                warnings += "OSM Overpass: ${err.message}"
            }
        }

        val favKeys = towerDao.observeFavoriteTowers().first().map { it.towerKey }.toSet()
        val merged = if (collected.isNotEmpty()) {
            val normalized = collected.distinctBy { it.towerKey }.map { tower ->
                if (tower.towerKey in favKeys) tower.copy(isFavorite = true) else tower
            }
            towerDao.upsertTowers(normalized)
            val combined = (normalized + cachedInBox).distinctBy { it.towerKey }
            towerDao.insertSearchHistory(
                TowerSearchHistoryEntity(
                    queryLabel = queryLabel.ifBlank { String.format(Locale.US, "%.4f, %.4f", centerLat, centerLon) },
                    latitude = centerLat,
                    longitude = centerLon,
                    radiusMeters = safeRadius,
                    sourceUsed = sourcesUsed.joinToString(" + ").ifBlank { "Online" },
                    resultCount = combined.size
                )
            )
            combined
        } else {
            cachedInBox
        }

        val summary = if (sourcesUsed.isNotEmpty()) {
            "Fuentes online: ${sourcesUsed.joinToString(" · ")}"
        } else {
            "Caché local (${merged.size} torres)"
        }
        AppLogger.info("TowerMap", "Búsqueda '$queryLabel' ($safeRadius m): $summary")

        return TowerQueryResult(
            towers = merged,
            sourceSummary = summary,
            fromCache = collected.isEmpty(),
            openCellIdCallMade = ocidCalled,
            warnings = warnings,
            error = if (collected.isEmpty()) lastError else null
        )
    }

    private suspend fun incrementOpenCellIdQuota() {
        val today = todayDateKey()
        updateSettings { cur ->
            val nextCount = if (cur.openCellIdQuotaDate == today) cur.openCellIdDailyCount + 1 else 1
            cur.copy(openCellIdDailyCount = nextCount, openCellIdQuotaDate = today)
        }
    }

    suspend fun toggleTowerFavorite(tower: CellTowerEntity) {
        towerDao.upsertTowers(listOf(tower.copy(isFavorite = !tower.isFavorite)))
    }

    suspend fun clearTowerCache() {
        towerDao.clearNonFavoriteCache()
    }

    suspend fun clearTowerHistory() {
        towerDao.clearSearchHistory()
    }

    suspend fun importOpenCellIdCsv(inputStream: InputStream): Int {
        val parsed = CellTowerDataSources.parseOpenCellIdCsvStream(inputStream)
        if (parsed.isNotEmpty()) {
            val favKeys = towerDao.observeFavoriteTowers().first().map { it.towerKey }.toSet()
            towerDao.upsertTowers(
                parsed.map { if (it.towerKey in favKeys) it.copy(isFavorite = true) else it }
            )
        }
        return parsed.size
    }

    suspend fun saveTowerMeasurement(item: TowerMeasurementEntity): Long =
        towerDao.insertTowerMeasurement(item)
}

