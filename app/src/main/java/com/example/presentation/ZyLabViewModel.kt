package com.example.presentation

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZyAntennaLabApplication
import com.example.ai_engineer.AiEngineeringResponse
import com.example.ai_engineer.InstallationDiagnosticReport
import com.example.ai_engineer.LocalAiEngineer
import com.example.ai_engineer.OptimizationResult
import com.example.antenna_engine.AntennaPhysicsEngine
import com.example.antenna_engine.BuildLabGenerator
import com.example.antenna_engine.FrequencyBandCatalog
import com.example.core.AppLanguage
import com.example.core.AppLogger
import com.example.core.LogEntry
import com.example.core.SystemAuditReport
import com.example.core.SystemDiagnosticsEngine
import com.example.data.AppSettingsState
import com.example.database.AntennaProjectEntity
import com.example.database.CellTowerEntity
import com.example.database.DeviceProfileEntity
import com.example.database.LteBandEntity
import com.example.database.MaterialEntity
import com.example.database.MeasurementEntity
import com.example.database.NrBandEntity
import com.example.database.ProjectVersionEntity
import com.example.database.RfInstrumentEntity
import com.example.database.TowerMeasurementEntity
import com.example.database.TowerSearchHistoryEntity
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaType
import com.example.domain.BuildPlan
import com.example.domain.CellMeasurement
import com.example.domain.CoaxialCableSpec
import com.example.domain.CoaxialLossResult
import com.example.domain.ConductorMaterial
import com.example.domain.PolarizationType
import com.example.domain.SimulationResultModel
import com.example.export_engine.ExportArtifact
import com.example.export_engine.TechnicalExportEngine
import com.example.hardware_connectors.BluetoothRfConnector
import com.example.hardware_connectors.DiscoveredHardwareDevice
import com.example.hardware_connectors.InstrumentCommandResult
import com.example.hardware_connectors.LocalLanClient
import com.example.hardware_connectors.UsbRfConnector
import com.example.network.ConnectivitySnapshot
import com.example.network.TowerQueryResult
import com.example.rf_engine.CellularSignalReader
import com.example.rf_engine.CoaxialLossCalculator
import com.example.rf_engine.CompassAlignmentEngine
import com.example.rf_engine.CompassOrientation
import com.example.rf_engine.DeviceLocationProvider
import com.example.rf_engine.GeoPoint
import com.example.security.InputValidator
import com.example.security.TrialActivationStatus
import com.example.security.UnlockAttemptResult
import com.example.security.ValidationResult
import com.example.simulation_engine.ElectromagneticSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AlignmentTestSample(
    val azimuthDeg: Float,
    val rsrpDbm: Int?,
    val sinrDb: Int?,
    val band: String,
    val timestamp: Long = System.currentTimeMillis()
)

class ZyLabViewModel(application: Application) : AndroidViewModel(application) {
    private val appInstance = application as ZyAntennaLabApplication
    private val repo = appInstance.repository
    private val connectivityManager = appInstance.connectivityManager
    private val activationManager = appInstance.activationManager
    private val appContext: Context get() = getApplication<Application>().applicationContext

    private val _activationStatus = MutableStateFlow(activationManager.evaluateStatus())
    val activationStatus: StateFlow<TrialActivationStatus> = _activationStatus.asStateFlow()

    private val _activationError = MutableStateFlow<String?>(null)
    val activationError: StateFlow<String?> = _activationError.asStateFlow()

    private val _systemAudit = MutableStateFlow<SystemAuditReport?>(null)
    val systemAudit: StateFlow<SystemAuditReport?> = _systemAudit.asStateFlow()

    private val _isAuditingSystem = MutableStateFlow(false)
    val isAuditingSystem: StateFlow<Boolean> = _isAuditingSystem.asStateFlow()

    init {
        viewModelScope.launch {
            while (!_activationStatus.value.isPermanentlyUnlocked) {
                delay(30_000L)
                _activationStatus.value = activationManager.evaluateStatus()
            }
        }
    }

    val settings: StateFlow<AppSettingsState> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsState())

    val connectivitySnapshot: StateFlow<ConnectivitySnapshot> = connectivityManager.snapshot

    val isAppOnline: StateFlow<Boolean> = combine(settings, connectivitySnapshot) { s, net ->
        s.internetEnabled && net.hasSystemInternet
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val projects: StateFlow<List<AntennaProjectEntity>> = repo.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val measurements: StateFlow<List<MeasurementEntity>> = repo.measurementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val materials: StateFlow<List<MaterialEntity>> = repo.materialsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lteBands: StateFlow<List<LteBandEntity>> = repo.lteBandsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nrBands: StateFlow<List<NrBandEntity>> = repo.nrBandsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cables: StateFlow<List<CoaxialCableSpec>> = repo.cablesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CoaxialLossCalculator.defaultCables)

    val rfInstruments: StateFlow<List<RfInstrumentEntity>> = repo.rfInstrumentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deviceProfiles: StateFlow<List<DeviceProfileEntity>> = repo.deviceProfilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTowers: StateFlow<List<CellTowerEntity>> = repo.allTowersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTowers: StateFlow<List<CellTowerEntity>> = repo.favoriteTowersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val towerHistory: StateFlow<List<TowerSearchHistoryEntity>> = repo.towerSearchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val towerMeasurements: StateFlow<List<TowerMeasurementEntity>> = repo.towerMeasurementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<LogEntry>> = AppLogger.logs

    // Cell Tower Map & Alignment Target State
    private val _userLocation = MutableStateFlow<GeoPoint?>(null)
    val userLocation: StateFlow<GeoPoint?> = _userLocation.asStateFlow()

    private val _mapCenter = MutableStateFlow(GeoPoint(40.4168, -3.7038, providerName = "Referencia mapa", isRealFix = false))
    val mapCenter: StateFlow<GeoPoint> = _mapCenter.asStateFlow()

    private val _towerQueryResult = MutableStateFlow<TowerQueryResult?>(null)
    val towerQueryResult: StateFlow<TowerQueryResult?> = _towerQueryResult.asStateFlow()

    private val _isSearchingTowers = MutableStateFlow(false)
    val isSearchingTowers: StateFlow<Boolean> = _isSearchingTowers.asStateFlow()

    private val _selectedTower = MutableStateFlow<CellTowerEntity?>(null)
    val selectedTower: StateFlow<CellTowerEntity?> = _selectedTower.asStateFlow()

    private val _alignmentTargetAzimuth = MutableStateFlow<Float?>(null)
    val alignmentTargetAzimuth: StateFlow<Float?> = _alignmentTargetAzimuth.asStateFlow()

    private val _alignmentTargetLabel = MutableStateFlow<String?>(null)
    val alignmentTargetLabel: StateFlow<String?> = _alignmentTargetLabel.asStateFlow()

    private val _networkErrors = MutableStateFlow<List<String>>(emptyList())
    val networkErrors: StateFlow<List<String>> = _networkErrors.asStateFlow()

    // Active Antenna Design & Simulation State
    private val _designInput = MutableStateFlow(AntennaDesignInput())
    val designInput: StateFlow<AntennaDesignInput> = _designInput.asStateFlow()

    private val _activeSpec = MutableStateFlow(AntennaPhysicsEngine.calculateDesign(_designInput.value))
    val activeSpec: StateFlow<AntennaDesignSpec> = _activeSpec.asStateFlow()

    private val _compareSpec = MutableStateFlow<AntennaDesignSpec?>(null)
    val compareSpec: StateFlow<AntennaDesignSpec?> = _compareSpec.asStateFlow()

    private val _activeBuildPlan = MutableStateFlow(BuildLabGenerator.generateBuildPlan(_activeSpec.value))
    val activeBuildPlan: StateFlow<BuildPlan> = _activeBuildPlan.asStateFlow()

    private val _simulationResult = MutableStateFlow<SimulationResultModel?>(
        ElectromagneticSolver.runLocalSimulation(_activeSpec.value)
    )
    val simulationResult: StateFlow<SimulationResultModel?> = _simulationResult.asStateFlow()

    private val _designError = MutableStateFlow<String?>(null)
    val designError: StateFlow<String?> = _designError.asStateFlow()

    // Cellular Analyzer & Alignment State
    private val _liveCellReading = MutableStateFlow<CellMeasurement?>(null)
    val liveCellReading: StateFlow<CellMeasurement?> = _liveCellReading.asStateFlow()

    private val _liveSignalSeries = MutableStateFlow<List<Int>>(emptyList())
    val liveSignalSeries: StateFlow<List<Int>> = _liveSignalSeries.asStateFlow()

    val compassOrientation: StateFlow<CompassOrientation> = CompassAlignmentEngine
        .observeOrientation(appContext)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            CompassOrientation(0f, 0f, 0f, sensorAvailable = false, "N")
        )

    private val _alignmentSamples = MutableStateFlow<List<AlignmentTestSample>>(emptyList())
    val alignmentSamples: StateFlow<List<AlignmentTestSample>> = _alignmentSamples.asStateFlow()

    // Coaxial Calculator State
    private val _coaxResult = MutableStateFlow(
        CoaxialLossCalculator.calculateLoss(CoaxialLossCalculator.defaultCables[3], 1800.0, 10.0, 2, 0)
    )
    val coaxResult: StateFlow<CoaxialLossResult> = _coaxResult.asStateFlow()

    // AI Engineer & Diagnostics State
    private val _aiMessages = MutableStateFlow<List<AiEngineeringResponse>>(
        listOf(
            LocalAiEngineer.answerEngineeringQuery(
                "¿Cómo mejorar la señal en una zona rural?",
                _activeSpec.value,
                null,
                _coaxResult.value,
                _simulationResult.value
            )
        )
    )
    val aiMessages: StateFlow<List<AiEngineeringResponse>> = _aiMessages.asStateFlow()

    private val _optimizationResult = MutableStateFlow<OptimizationResult?>(null)
    val optimizationResult: StateFlow<OptimizationResult?> = _optimizationResult.asStateFlow()

    private val _diagnosticReport = MutableStateFlow(
        LocalAiEngineer.runDiagnostics(null, _coaxResult.value, _activeSpec.value, isMimoConfigured = false, dlMbps = null, ulMbps = null)
    )
    val diagnosticReport: StateFlow<InstallationDiagnosticReport> = _diagnosticReport.asStateFlow()

    // Hardware & Desktop LAN State
    private val _discoveredHardware = MutableStateFlow<List<DiscoveredHardwareDevice>>(emptyList())
    val discoveredHardware: StateFlow<List<DiscoveredHardwareDevice>> = _discoveredHardware.asStateFlow()

    private val _hardwareConsoleOutput = MutableStateFlow<String>("")
    val hardwareConsoleOutput: StateFlow<String> = _hardwareConsoleOutput.asStateFlow()

    // Export Feedback
    private val _lastExport = MutableStateFlow<ExportArtifact?>(null)
    val lastExport: StateFlow<ExportArtifact?> = _lastExport.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun refreshActivationState() {
        _activationStatus.value = activationManager.evaluateStatus()
    }

    fun submitActivationPin(candidatePin: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                activationManager.attemptUnlock(candidatePin)
            }
            val latest = activationManager.evaluateStatus()
            _activationStatus.value = latest
            when (result) {
                UnlockAttemptResult.Success -> {
                    _activationError.value = null
                    _statusBanner.value = "ZY ANTENNA LAB desbloqueado permanentemente"
                }
                is UnlockAttemptResult.InvalidPin -> {
                    _activationError.value = if (result.lockoutSeconds > 0L) {
                        "PIN incorrecto. Espera ${result.lockoutSeconds}s antes de volver a intentar."
                    } else {
                        "PIN incorrecto. Verifica tu código e inténtalo de nuevo."
                    }
                }
                is UnlockAttemptResult.LockedOut -> {
                    _activationError.value = "Demasiados intentos incorrectos. Espera ${result.remainingSeconds}s."
                }
            }
        }
    }

    fun runSystemAudit() {
        viewModelScope.launch {
            _isAuditingSystem.value = true
            val net = connectivityManager.refresh()
            val report = SystemDiagnosticsEngine.runFullAudit(
                context = appContext,
                settings = settings.value,
                connectivity = net,
                activationStatus = _activationStatus.value
            )
            _systemAudit.value = report
            _isAuditingSystem.value = false
        }
    }

    fun updateDesignInput(transform: (AntennaDesignInput) -> AntennaDesignInput) {
        val next = transform(_designInput.value)
        _designInput.value = next
        recalculateDesign(next)
    }

    fun recalculateDesign(input: AntennaDesignInput = _designInput.value, stockNotes: String = "") {
        when (val fRes = InputValidator.validateFrequency(input.targetFreqMHz)) {
            is ValidationResult.Invalid -> {
                _designError.value = fRes.reasonEs
                return
            }
            ValidationResult.Valid -> Unit
        }
        when (val dRes = InputValidator.validateConductorDiameter(input.conductorDiameterMm)) {
            is ValidationResult.Invalid -> {
                _designError.value = dRes.reasonEs
                return
            }
            ValidationResult.Valid -> Unit
        }
        _designError.value = null
        val spec = AntennaPhysicsEngine.calculateDesign(input)
        _activeSpec.value = spec
        _activeBuildPlan.value = BuildLabGenerator.generateBuildPlan(spec, stockNotes)
        _simulationResult.value = ElectromagneticSolver.runLocalSimulation(spec)
        refreshDiagnostics()
    }

    fun setComparisonToCurrent() {
        _compareSpec.value = _activeSpec.value
        _statusBanner.value = "Modelo fijado para comparación en 3D: ${_activeSpec.value.input.modelName}"
    }

    fun clearComparison() {
        _compareSpec.value = null
    }

    fun loadProjectIntoDesigner(project: AntennaProjectEntity) {
        val type = runCatching { AntennaType.valueOf(project.antennaTypeName) }.getOrDefault(AntennaType.YAGI_UDA)
        val mat = runCatching { ConductorMaterial.valueOf(project.materialName) }.getOrDefault(ConductorMaterial.ALUMINUM_6063)
        val pol = runCatching { PolarizationType.valueOf(project.polarizationName) }.getOrDefault(PolarizationType.VERTICAL)
        val input = AntennaDesignInput(
            modelName = project.name,
            antennaType = type,
            targetFreqMHz = project.targetFreqMHz,
            bandLabel = project.bandLabel,
            conductorDiameterMm = project.conductorDiameterMm,
            material = mat,
            elementCount = project.elementCount,
            polarization = pol
        )
        _designInput.value = input
        recalculateDesign(input)
        _statusBanner.value = "Proyecto cargado: ${project.name}"
    }

    fun saveCurrentDesignAsProject(customName: String? = null, versionTag: String = "v1.0") {
        viewModelScope.launch {
            val sanitized = customName?.let { InputValidator.sanitizeProjectName(it) }?.takeIf { it.isNotBlank() }
            val spec = if (sanitized != null) {
                val updated = _activeSpec.value.input.copy(modelName = sanitized)
                _designInput.value = updated
                AntennaPhysicsEngine.calculateDesign(updated)
            } else {
                _activeSpec.value
            }
            val pid = repo.saveProjectFromDesign(spec, versionTag)
            _simulationResult.value?.let { repo.saveSimulation(it, pid) }
            _statusBanner.value = "Proyecto guardado localmente (${spec.input.modelName})"
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch {
            repo.deleteProject(id)
            _statusBanner.value = "Proyecto eliminado"
        }
    }

    fun observeVersions(projectId: Long) = repo.observeProjectVersions(projectId)

    fun refreshCellularSignal(saveToHistory: Boolean = false) {
        val azimuth = compassOrientation.value.takeIf { it.sensorAvailable }?.azimuthDeg
        val reading = CellularSignalReader.readCurrentCellMeasurement(appContext, azimuth)
        _liveCellReading.value = reading
        reading.rsrpDbm?.let { rsrp ->
            _liveSignalSeries.value = (_liveSignalSeries.value + rsrp).takeLast(30)
        }
        if (saveToHistory) {
            viewModelScope.launch {
                repo.saveMeasurement(reading)
                _statusBanner.value = if (reading.isRealDeviceReading) {
                    "Medición celular guardada (${reading.rsrpDbm ?: "N/D"} dBm)"
                } else {
                    "Registro guardado (sin métrica RSRP activa en este dispositivo)"
                }
            }
        }
        refreshDiagnostics()
    }

    fun recordAlignmentPosition(manualAzimuthDeg: Float? = null) {
        val currentOrient = compassOrientation.value
        val az = manualAzimuthDeg ?: currentOrient.azimuthDeg
        val reading = CellularSignalReader.readCurrentCellMeasurement(appContext, az)
        _liveCellReading.value = reading
        val sample = AlignmentTestSample(
            azimuthDeg = az,
            rsrpDbm = reading.rsrpDbm,
            sinrDb = reading.sinrDb,
            band = reading.band
        )
        _alignmentSamples.value = (_alignmentSamples.value + sample).takeLast(36)
        viewModelScope.launch { repo.saveMeasurement(reading) }
    }

    fun clearAlignmentSamples() {
        _alignmentSamples.value = emptyList()
    }

    fun calculateCoaxLoss(
        cable: CoaxialCableSpec,
        freqMHz: Double,
        lengthMeters: Double,
        connectors: Int,
        adapters: Int
    ) {
        if (InputValidator.validateLengthOrReport(lengthMeters)) {
            val result = CoaxialLossCalculator.calculateLoss(cable, freqMHz, lengthMeters, connectors, adapters)
            _coaxResult.value = result
            refreshDiagnostics()
        }
    }

    private fun InputValidator.validateLengthOrReport(len: Double): Boolean {
        return when (val r = validateCableLength(len)) {
            is ValidationResult.Valid -> true
            is ValidationResult.Invalid -> {
                _statusBanner.value = r.reasonEs
                false
            }
        }
    }

    fun addCustomCable(name: String, manufacturer: String, impedance: Double, att1800: Double) {
        viewModelScope.launch {
            val cleanName = InputValidator.sanitizeProjectName(name).ifBlank { "Cable Personalizado" }
            val cable = CoaxialCableSpec(
                name = cleanName,
                manufacturer = manufacturer.ifBlank { "Usuario" },
                impedanceOhm = impedance.coerceIn(25.0, 150.0),
                velocityFactor = 0.80,
                attenuationDbPer100mAt100MHz = att1800 * 0.23,
                attenuationDbPer100mAt900MHz = att1800 * 0.68,
                attenuationDbPer100mAt1800MHz = att1800.coerceIn(2.0, 250.0),
                attenuationDbPer100mAt2600MHz = att1800 * 1.24,
                attenuationDbPer100mAt3500MHz = att1800 * 1.48,
                outerDiameterMm = 6.0,
                isCustom = true
            )
            repo.saveCustomCable(cable)
            _statusBanner.value = "Cable '$cleanName' añadido a la biblioteca local"
        }
    }

    fun addMaterialToInventory(name: String, category: String, spec: String, qty: Int) {
        viewModelScope.launch {
            repo.saveMaterial(
                MaterialEntity(
                    name = InputValidator.sanitizeProjectName(name).ifBlank { "Material RF" },
                    category = category,
                    conductivitySm = 3.3e7,
                    velocityFactor = 0.995,
                    dimensionsSpec = spec,
                    quantityAvailable = qty.coerceAtLeast(1)
                )
            )
            _statusBanner.value = "Material guardado en inventario"
        }
    }

    fun askAiEngineer(query: String) {
        if (query.isBlank()) return
        val response = LocalAiEngineer.answerEngineeringQuery(
            query = query.trim(),
            activeSpec = _activeSpec.value,
            lastMeasurement = _liveCellReading.value,
            coaxLoss = _coaxResult.value,
            sim = _simulationResult.value
        )
        _aiMessages.value = _aiMessages.value + response
    }

    fun runParameterOptimization() {
        val result = LocalAiEngineer.optimizeDesign(_designInput.value)
        _optimizationResult.value = result
        _statusBanner.value = "Optimización completada: ganancia ${result.optimizedGainDbi} dBi, ROE ${result.optimizedVswr}:1"
    }

    fun applyOptimizedDesign(spec: AntennaDesignSpec) {
        _designInput.value = spec.input
        recalculateDesign(spec.input)
        _statusBanner.value = "Diseño aplicado: ${spec.input.modelName}"
    }

    fun refreshDiagnostics(
        isMimo: Boolean = _designInput.value.antennaType == AntennaType.MIMO_2X2 || _designInput.value.antennaType == AntennaType.MIMO_4X4,
        dlMbps: Double? = null,
        ulMbps: Double? = null
    ) {
        val report = LocalAiEngineer.runDiagnostics(
            measurement = _liveCellReading.value,
            coaxLoss = _coaxResult.value,
            activeSpec = _activeSpec.value,
            isMimoConfigured = isMimo,
            dlMbps = dlMbps,
            ulMbps = ulMbps
        )
        _diagnosticReport.value = report
    }

    fun scanAllHardware() {
        val usb = UsbRfConnector.scanUsbDevices(appContext)
        val bt = BluetoothRfConnector.listPairedDevices(appContext)
        val s = settings.value
        val lanProfile = DiscoveredHardwareDevice(
            id = "lan_desktop",
            name = "ZY ANTENNA LAB DESKTOP (Windows)",
            transport = "LAN TCP/IP",
            vendorOrMac = "${s.desktopHost}:${s.desktopPort}",
            category = "Agente Simulación PC",
            protocolHint = "TCP cifrado AES-GCM",
            hasPermission = true,
            isConnected = false
        )
        _discoveredHardware.value = usb + bt + lanProfile
        _hardwareConsoleOutput.value =
            "Escaneo completado: ${usb.size} USB OTG, ${bt.size} Bluetooth emparejados, 1 perfil LAN configurado."
    }

    fun requestUsbAccess(deviceIdStr: String) {
        val id = deviceIdStr.removePrefix("usb_").toIntOrNull() ?: return
        UsbRfConnector.requestUsbPermission(appContext, id)
    }

    fun sendUsbCommand(deviceIdStr: String, command: String) {
        val id = deviceIdStr.removePrefix("usb_").toIntOrNull() ?: return
        viewModelScope.launch {
            val res = UsbRfConnector.sendCdcCommand(appContext, id, command)
            _hardwareConsoleOutput.value = if (res.success) {
                "USB RX: ${res.rawResponse.ifBlank { "(sin respuesta ASCII)" }}"
            } else {
                "Error USB: ${res.errorNote}"
            }
        }
    }

    fun pingDesktopAgent() {
        viewModelScope.launch {
            val s = settings.value
            val res: InstrumentCommandResult = LocalLanClient.pingDesktopAgent(s.desktopHost, s.desktopPort, s.desktopPassphrase)
            _hardwareConsoleOutput.value = if (res.success) {
                "Agente Windows conectado: ${res.rawResponse}"
            } else {
                res.errorNote ?: "Sin respuesta del agente Windows"
            }
        }
    }

    fun dispatchSimulationToDesktop() {
        viewModelScope.launch {
            val s = settings.value
            val deck = ElectromagneticSolver.generateNec2Deck(_activeSpec.value)
            val res = LocalLanClient.sendNec2JobToDesktop(s.desktopHost, s.desktopPort, deck, s.desktopPassphrase)
            _hardwareConsoleOutput.value = if (res.success) {
                "Simulación PC recibida: ${res.rawResponse}"
            } else {
                res.errorNote ?: "No se pudo conectar con ZY ANTENNA LAB DESKTOP"
            }
            _statusBanner.value = _hardwareConsoleOutput.value
        }
    }

    fun exportArtifact(format: String) {
        viewModelScope.launch {
            val spec = _activeSpec.value
            val sim = _simulationResult.value
            val artifact = when (format) {
                "PDF" -> TechnicalExportEngine.exportTechnicalPdf(appContext, spec, sim)
                "DXF" -> TechnicalExportEngine.exportDxf2D(appContext, spec)
                "STL" -> TechnicalExportEngine.exportStl3D(appContext, spec)
                "JSON" -> TechnicalExportEngine.exportProjectJson(appContext, spec, sim)
                "CSV" -> {
                    val meas = measurements.value.map {
                        CellMeasurement(
                            id = it.id, timestamp = it.timestamp, rsrpDbm = it.rsrpDbm,
                            rsrqDb = it.rsrqDb, rssiDbm = it.rssiDbm, sinrDb = it.sinrDb,
                            band = it.band, frequencyMHz = it.frequencyMHz, pci = it.pci,
                            cellId = it.cellId, technology = it.technology,
                            networkRegistrationState = it.registrationState,
                            operatorName = it.operatorName, azimuthDeg = it.azimuthDeg,
                            latitude = it.latitude, longitude = it.longitude,
                            isRealDeviceReading = it.isRealDeviceReading, statusNote = it.statusNote
                        )
                    }
                    TechnicalExportEngine.exportMeasurementsCsv(appContext, meas)
                }
                else -> TechnicalExportEngine.exportProjectJson(appContext, spec, sim)
            }
            _lastExport.value = artifact
            _statusBanner.value = "Exportado ${artifact.formatName}: ${artifact.file.name}"
        }
    }

    fun createEncryptedBackup() {
        viewModelScope.launch {
            val f = repo.createLocalBackup(settings.value.desktopPassphrase)
            _statusBanner.value = "Copia de seguridad local cifrada: ${f.name}"
        }
    }

    fun restoreEncryptedBackup() {
        viewModelScope.launch {
            val count = repo.restoreLatestLocalBackup(settings.value.desktopPassphrase)
            _statusBanner.value = if (count > 0) "Restaurados $count proyectos locales" else "No se encontró copia de seguridad previa"
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { repo.updateSettings { it.copy(language = lang) } }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { repo.updateSettings { it.copy(darkTheme = dark) } }
    }

    fun updateDesktopConfig(host: String, port: Int, pass: String) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(desktopHost = host, desktopPort = port, desktopPassphrase = pass) }
            _statusBanner.value = "Configuración de agente local actualizada"
        }
    }

    fun evaluateMultiband(selectedBandIds: Set<String>): FrequencyBandCatalog.MultibandCoverageReport {
        val bands = FrequencyBandCatalog.defaultBands.filter { it.id in selectedBandIds }
        val spec = _activeSpec.value
        return FrequencyBandCatalog.evaluateMultibandCoverage(
            spec.input.targetFreqMHz,
            spec.estimatedBandwidthMHz,
            bands
        )
    }

    // --- Cell Tower Map & Internet Data Sources ---

    fun refreshConnectivity() {
        connectivityManager.refresh()
    }

    fun refreshUserLocation(searchRadiusMeters: Int? = null) {
        val loc = DeviceLocationProvider.getBestLastKnownLocation(appContext)
        _userLocation.value = loc
        if (loc != null) {
            _mapCenter.value = loc
            if (searchRadiusMeters != null) {
                searchTowersAtPoint(loc.latitude, loc.longitude, searchRadiusMeters, "Mi ubicación GPS", forceRefresh = false)
            }
        }
    }

    fun searchTowersNearby(radiusMeters: Int, forceRefresh: Boolean = true) {
        val loc = DeviceLocationProvider.getBestLastKnownLocation(appContext)
        if (loc != null) {
            _userLocation.value = loc
            _mapCenter.value = loc
            searchTowersAtPoint(loc.latitude, loc.longitude, radiusMeters, "Mi ubicación GPS", forceRefresh)
        } else {
            val c = _mapCenter.value
            searchTowersAtPoint(c.latitude, c.longitude, radiusMeters, "Centro del mapa", forceRefresh)
        }
    }

    fun searchTowersAtPoint(
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        label: String,
        forceRefresh: Boolean = true
    ) {
        _mapCenter.value = GeoPoint(lat, lon, providerName = label, isRealFix = false)
        viewModelScope.launch {
            _isSearchingTowers.value = true
            val net = connectivityManager.refresh()
            val res = repo.searchTowers(
                centerLat = lat,
                centerLon = lon,
                radiusMeters = radiusMeters,
                queryLabel = label,
                forceRefresh = forceRefresh,
                isSystemInternetAvailable = net.hasSystemInternet
            )
            _towerQueryResult.value = res
            res.error?.let { recordNetworkError(it) }
            if (res.warnings.isNotEmpty() && res.error == null) {
                _statusBanner.value = res.warnings.first()
            } else if (res.error != null) {
                _statusBanner.value = res.error
            }
            _isSearchingTowers.value = false
        }
    }

    fun searchTowersByQuery(query: String, radiusMeters: Int) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearchingTowers.value = true
            val net = connectivityManager.refresh()
            val geoRes = repo.geocodeLocation(query, net.hasSystemInternet)
            geoRes.onSuccess { (pt, resolvedLabel) ->
                _isSearchingTowers.value = false
                searchTowersAtPoint(pt.latitude, pt.longitude, radiusMeters, resolvedLabel, forceRefresh = true)
            }.onFailure { err ->
                _isSearchingTowers.value = false
                val msg = err.message ?: "No se pudo localizar '$query'"
                recordNetworkError(msg)
                _statusBanner.value = msg
            }
        }
    }

    fun selectTower(tower: CellTowerEntity?) {
        _selectedTower.value = tower
    }

    fun toggleTowerFavorite(tower: CellTowerEntity) {
        viewModelScope.launch {
            repo.toggleTowerFavorite(tower)
            if (_selectedTower.value?.towerKey == tower.towerKey) {
                _selectedTower.value = tower.copy(isFavorite = !tower.isFavorite)
            }
            _statusBanner.value = if (!tower.isFavorite) "Torre guardada en Favoritos" else "Torre eliminada de Favoritos"
        }
    }

    fun saveMeasurementForTower(tower: CellTowerEntity) {
        viewModelScope.launch {
            val az = compassOrientation.value.takeIf { it.sensorAvailable }?.azimuthDeg
            val reading = CellularSignalReader.readCurrentCellMeasurement(appContext, az)
            _liveCellReading.value = reading
            val loc = _userLocation.value
            val dist = loc?.let { DeviceLocationProvider.distanceMeters(it.latitude, it.longitude, tower.latitude, tower.longitude) }
            val bearing = loc?.let { DeviceLocationProvider.bearingDegrees(it.latitude, it.longitude, tower.latitude, tower.longitude) }

            val cellMatches = reading.cellId != "N/D" && tower.cellId != "N/D" && reading.cellId == tower.cellId
            val pciMatches = reading.pci != null && tower.pci != null && reading.pci == tower.pci
            val exactMatch = cellMatches || pciMatches

            val note = buildString {
                if (exactMatch) append("Coincidencia exacta de identificador con celda servidora. ")
                else append("Comparación de campo: sin coincidencia confirmada de Cell ID/PCI (la celda en mapa es referencia de base de datos). ")
                append(reading.statusNote)
            }

            repo.saveTowerMeasurement(
                TowerMeasurementEntity(
                    towerKey = tower.towerKey,
                    towerLabel = "${tower.operatorName} · ${tower.technology} (CID ${tower.cellId})",
                    rsrpDbm = reading.rsrpDbm,
                    rsrqDb = reading.rsrqDb,
                    sinrDb = reading.sinrDb,
                    bandDetected = reading.band,
                    technologyDetected = reading.technology,
                    cellIdDetected = reading.cellId,
                    pciDetected = reading.pci,
                    azimuthToTowerDeg = bearing,
                    distanceMeters = dist,
                    isExactIdMatch = exactMatch,
                    notes = note
                )
            )
            _statusBanner.value = if (exactMatch) {
                "Medición vinculada con coincidencia exacta de Cell ID/PCI"
            } else {
                "Medición guardada junto a la torre seleccionada"
            }
        }
    }

    fun setAlignmentTarget(azimuthDeg: Float?, label: String?) {
        _alignmentTargetAzimuth.value = azimuthDeg
        _alignmentTargetLabel.value = label
    }

    fun importOpenCellIdCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    repo.importOpenCellIdCsv(stream)
                } ?: 0
            }.onSuccess { count ->
                _statusBanner.value = "CSV OpenCelliD importado: $count celdas guardadas offline"
            }.onFailure { err ->
                val msg = "Error importando CSV: ${err.message}"
                recordNetworkError(msg)
                _statusBanner.value = msg
            }
        }
    }

    fun clearTowerCache() {
        viewModelScope.launch {
            repo.clearTowerCache()
            _statusBanner.value = "Caché de torres limpiada (se conservan favoritas)"
        }
    }

    fun clearTowerHistory() {
        viewModelScope.launch {
            repo.clearTowerHistory()
            _statusBanner.value = "Historial de búsquedas limpiado"
        }
    }

    fun setInternetEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(internetEnabled = enabled) }
            _statusBanner.value = if (enabled) "Acceso a Internet habilitado" else "Modo 100% Offline activado"
        }
    }

    fun setMapTileProvider(providerId: String) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(mapProviderId = providerId) }
        }
    }

    fun setTowerDataSource(sourceId: String) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(towerSourceId = sourceId) }
        }
    }

    fun saveOpenCellIdApiKey(key: String) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(openCellIdApiKey = key.trim()) }
            _statusBanner.value = if (key.isBlank()) {
                "Clave OpenCelliD eliminada"
            } else {
                "Clave OpenCelliD cifrada y guardada localmente"
            }
        }
    }

    private fun recordNetworkError(msg: String) {
        _networkErrors.value = (listOf(msg) + _networkErrors.value).take(15)
    }
}
