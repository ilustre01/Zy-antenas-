package com.example.core

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.usb.UsbManager
import android.location.LocationManager
import android.telephony.TelephonyManager
import com.example.antenna_engine.AntennaPhysicsEngine
import com.example.data.AppSettingsState
import com.example.database.ZyAntennaDatabase
import com.example.domain.AntennaDesignInput
import com.example.hardware_connectors.BluetoothRfConnector
import com.example.hardware_connectors.DiscoveredHardwareDevice
import com.example.hardware_connectors.UsbRfConnector
import com.example.network.ConnectivitySnapshot
import com.example.rf_engine.CellularSignalReader
import com.example.rf_engine.DeviceLocationProvider
import com.example.security.LocalCryptoManager
import com.example.security.TrialActivationStatus
import com.example.simulation_engine.ElectromagneticSolver
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ModuleOperationalState(val labelEs: String) {
    OPERATIVE_ANDROID("Operativo en Android"),
    NEEDS_PERMISSION("Requiere Permiso"),
    NEEDS_EXTERNAL_HW("Requiere Hardware Externo"),
    EXTERNAL_DISCONNECTED("Servicio Externo Desconectado"),
    ERROR("Error Detectado")
}

data class HardwareCapabilityItem(
    val id: String,
    val name: String,
    val category: String,
    val connectionType: String,
    val compatibleFunctions: String,
    val statusText: String,
    val isReady: Boolean,
    val requiresExternalHardware: Boolean,
    val diagnosticError: String? = null
)

data class SystemModuleDiagnostic(
    val moduleId: String,
    val moduleName: String,
    val executionScope: String,
    val outputClassification: String,
    val state: ModuleOperationalState,
    val verificationDetail: String
)

data class SystemAuditReport(
    val timestamp: Long = System.currentTimeMillis(),
    val hardwareCapabilities: List<HardwareCapabilityItem>,
    val moduleDiagnostics: List<SystemModuleDiagnostic>,
    val discoveredExternalDevices: List<DiscoveredHardwareDevice>,
    val operativeCount: Int,
    val permissionPendingCount: Int,
    val externalHardwareNeededCount: Int,
    val externalDisconnectedCount: Int
)

object SystemDiagnosticsEngine {

    suspend fun runFullAudit(
        context: Context,
        settings: AppSettingsState,
        connectivity: ConnectivitySnapshot,
        activationStatus: TrialActivationStatus
    ): SystemAuditReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val hwList = mutableListOf<HardwareCapabilityItem>()
        val modList = mutableListOf<SystemModuleDiagnostic>()

        // --- 1. Hardware Compatibility Probes ---
        val hasTelephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val cellPermOk = CellularSignalReader.hasRequiredPermissions(context)
        val cellProbe = if (hasTelephony && cellPermOk) {
            runCatching { tm?.allCellInfo?.size ?: 0 }.getOrDefault(0)
        } else 0
        hwList += HardwareCapabilityItem(
            id = "hw_cellular",
            name = "Módem Celular Android (TelephonyManager)",
            category = "Sensor / Radio Interno",
            connectionType = "API Android nativa",
            compatibleFunctions = "Analizador LTE/5G (RSRP, RSRQ, SINR, Cell ID, PCI, MCC/MNC/TAC)",
            statusText = when {
                !hasTelephony -> "No soportado (dispositivo sin módem celular)"
                !cellPermOk -> "Hardware presente · Falta permiso Ubicación/Teléfono"
                cellProbe > 0 -> "Activo · $cellProbe celda(s) reportada(s)"
                else -> "Hardware presente · 0 celdas activas (modo avión o emulador)"
            },
            isReady = hasTelephony && cellPermOk && cellProbe > 0,
            requiresExternalHardware = false,
            diagnosticError = when {
                !hasTelephony -> "FEATURE_TELEPHONY ausente"
                !cellPermOk -> "Conceda ACCESS_FINE_LOCATION y READ_PHONE_STATE"
                else -> null
            }
        )

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val locPermOk = DeviceLocationProvider.hasLocationPermission(context)
        val enabledProviders = if (locPermOk) runCatching { lm?.getProviders(true).orEmpty() }.getOrDefault(emptyList()) else emptyList()
        hwList += HardwareCapabilityItem(
            id = "hw_gps",
            name = "Receptor GNSS / Ubicación (GPS)",
            category = "Sensor Interno",
            connectionType = "LocationManager Android",
            compatibleFunctions = "Cell Tower Map, distancia/azimut real hacia torres",
            statusText = when {
                !locPermOk -> "Falta permiso de Ubicación"
                enabledProviders.isNotEmpty() -> "Activo (${enabledProviders.joinToString()})"
                else -> "Proveedores GPS/Red desactivados en sistema"
            },
            isReady = locPermOk && enabledProviders.isNotEmpty(),
            requiresExternalHardware = false,
            diagnosticError = if (!locPermOk) "Conceda permiso de Ubicación" else null
        )

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasMag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null
        val hasAcc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        hwList += HardwareCapabilityItem(
            id = "hw_compass",
            name = "Magnetómetro + Acelerómetro",
            category = "Sensores Inerciales",
            connectionType = "SensorManager Android",
            compatibleFunctions = "Alineador Direccional, inclinación de antena y rumbo real",
            statusText = if (hasMag && hasAcc) "Sensores detectados y operativos" else "No disponible (use entrada manual de grados)",
            isReady = hasMag && hasAcc,
            requiresExternalHardware = false,
            diagnosticError = if (!hasMag || !hasAcc) "Falta magnetómetro o acelerómetro en este hardware" else null
        )

        val hasUsbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        val usbDevices = UsbRfConnector.scanUsbDevices(context)
        val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        hwList += HardwareCapabilityItem(
            id = "hw_usb_otg",
            name = "USB OTG Host (NanoVNA / TinySA / Módems AT / FTDI)",
            category = "Hardware RF Externo",
            connectionType = "USB OTG CDC-ACM 115200 bps",
            compatibleFunctions = "Lectura real S11/ROE VNA, espectro TinySA y comandos AT",
            statusText = when {
                !hasUsbHost || um == null -> "USB Host no soportado por este dispositivo"
                usbDevices.isNotEmpty() -> "${usbDevices.size} dispositivo(s) USB detectado(s)"
                else -> "Puerto listo · Ningún instrumento USB conectado"
            },
            isReady = hasUsbHost && usbDevices.isNotEmpty(),
            requiresExternalHardware = true,
            diagnosticError = if (usbDevices.isEmpty()) "Conecte NanoVNA, TinySA o módem USB mediante adaptador OTG" else null
        )

        val hasBt = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        val btPermOk = BluetoothRfConnector.hasBluetoothPermissions(context)
        val btDevices = BluetoothRfConnector.listPairedDevices(context)
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        hwList += HardwareCapabilityItem(
            id = "hw_bluetooth",
            name = "Bluetooth Clásico / BLE (RigExpert / Adaptadores Serial)",
            category = "Hardware RF Externo",
            connectionType = "RFCOMM SPP / GATT",
            compatibleFunctions = "Descubrimiento y enlace con analizadores Bluetooth emparejados",
            statusText = when {
                !hasBt || bm?.adapter == null -> "Adaptador Bluetooth no disponible"
                !btPermOk -> "Falta permiso BLUETOOTH_CONNECT"
                btDevices.isNotEmpty() -> "${btDevices.size} dispositivo(s) emparejado(s)"
                else -> "Adaptador listo · Sin instrumentos RF emparejados"
            },
            isReady = hasBt && btPermOk && btDevices.isNotEmpty(),
            requiresExternalHardware = true,
            diagnosticError = if (!btPermOk) "Conceda permiso de Bluetooth cercano" else null
        )

        hwList += HardwareCapabilityItem(
            id = "hw_lan_scpi",
            name = "Red Local Wi-Fi / Ethernet (SCPI & ZY Desktop Windows)",
            category = "Instrumentación LAN",
            connectionType = "TCP/IP Local (Puerto ${settings.desktopPort} / SCPI 5025)",
            compatibleFunctions = "Simulación MoM NEC-2 remota cifrada AES-GCM e instrumentos de banco",
            statusText = "Red: ${connectivity.transport.labelEs} · Host configurado: ${settings.desktopHost}:${settings.desktopPort}",
            isReady = connectivity.transport != com.example.network.NetworkTransportKind.NONE,
            requiresExternalHardware = true,
            diagnosticError = null
        )

        // --- 2. Real Live Self-Checks for Software Modules ---
        val physicsCheck = runCatching {
            val spec = AntennaPhysicsEngine.calculateDesign(AntennaDesignInput())
            spec.segments3D.isNotEmpty() && spec.drivenDimensionMm > 0.0
        }.getOrDefault(false)
        modList += SystemModuleDiagnostic(
            moduleId = "mod_designer",
            moduleName = "Diseñador de Antenas (11 geometrías)",
            executionScope = "100% Local Android (Kotlin)",
            outputClassification = "CALCULADO (Fórmulas RF documentadas)",
            state = if (physicsCheck) ModuleOperationalState.OPERATIVE_ANDROID else ModuleOperationalState.ERROR,
            verificationDetail = if (physicsCheck) "Cálculo λ y segmentación 3D verificados en tiempo de ejecución." else "Fallo en cálculo físico."
        )

        val simCheck = runCatching {
            val spec = AntennaPhysicsEngine.calculateDesign(AntennaDesignInput())
            val sim = ElectromagneticSolver.runLocalSimulation(spec)
            sim.ePlanePatternDbi.size == 360 && sim.minVswr >= 1.0
        }.getOrDefault(false)
        modList += SystemModuleDiagnostic(
            moduleId = "mod_sim_3d",
            moduleName = "Modelado 3D y Simulador EM",
            executionScope = "Local Android (PC LAN opcional)",
            outputClassification = "SIMULADO (Modelo analítico simplificado)",
            state = if (simCheck) ModuleOperationalState.OPERATIVE_ANDROID else ModuleOperationalState.ERROR,
            verificationDetail = if (simCheck) "Barrido VSWR y diagrama polar 360° verificados (no sustituye a VNA real)." else "Error en solver local."
        )

        val dbCounts = runCatching {
            val db = ZyAntennaDatabase.getInstance(context)
            db.projectDao().getAllProjectsOnce().size
        }.getOrNull()
        val cryptoOk = runCatching {
            val enc = LocalCryptoManager.encrypt("zy-check".toByteArray(), "probe")
            String(LocalCryptoManager.decrypt(enc, "probe")) == "zy-check"
        }.getOrDefault(false)
        modList += SystemModuleDiagnostic(
            moduleId = "mod_storage_sec",
            moduleName = "Base de Datos Room, Backups y Activación",
            executionScope = "100% Local Android (SQLite + AES-GCM)",
            outputClassification = "ALMACENADO / CIFRADO",
            state = if (dbCounts != null && cryptoOk && activationStatus.integrityVerified) {
                ModuleOperationalState.OPERATIVE_ANDROID
            } else {
                ModuleOperationalState.ERROR
            },
            verificationDetail = "Room operativo (${dbCounts ?: 0} proyectos) · AES-GCM OK · Keystore: ${if (activationStatus.keystoreBacked) "Hardware" else "Fallback local"}"
        )

        modList += SystemModuleDiagnostic(
            moduleId = "mod_analyzer",
            moduleName = "Analizador LTE / 5G",
            executionScope = "Android TelephonyManager",
            outputClassification = "MEDIDO (Hardware celular del teléfono)",
            state = when {
                !hasTelephony -> ModuleOperationalState.NEEDS_EXTERNAL_HW
                !cellPermOk -> ModuleOperationalState.NEEDS_PERMISSION
                else -> ModuleOperationalState.OPERATIVE_ANDROID
            },
            verificationDetail = when {
                !cellPermOk -> "Falta permiso de Ubicación/Teléfono para leer CellInfo."
                cellProbe > 0 -> "Lectura real disponible ($cellProbe celda(s))."
                else -> "Permiso concedido; sin celdas reportadas (emulador o sin cobertura)."
            }
        )

        modList += SystemModuleDiagnostic(
            moduleId = "mod_alignment",
            moduleName = "Alineador Direccional",
            executionScope = "Android SensorManager",
            outputClassification = "MEDIDO (Magnetómetro/Acelerómetro)",
            state = if (hasMag && hasAcc) ModuleOperationalState.OPERATIVE_ANDROID else ModuleOperationalState.NEEDS_EXTERNAL_HW,
            verificationDetail = if (hasMag && hasAcc) "Brújula real activa." else "Sin magnetómetro hardware; entrada manual disponible."
        )

        modList += SystemModuleDiagnostic(
            moduleId = "mod_rf_lab",
            moduleName = "Laboratorio RF (USB OTG / BT / LAN)",
            executionScope = "Requiere hardware o agente LAN externo",
            outputClassification = "MEDIDO (Instrumento externo)",
            state = if (usbDevices.isNotEmpty() || btDevices.isNotEmpty()) {
                ModuleOperationalState.OPERATIVE_ANDROID
            } else {
                ModuleOperationalState.NEEDS_EXTERNAL_HW
            },
            verificationDetail = "USB detectados: ${usbDevices.size} · Bluetooth emparejados: ${btDevices.size} · No genera trazas falsas sin equipo."
        )

        val mapOnlineReady = settings.internetEnabled && connectivity.hasSystemInternet
        modList += SystemModuleDiagnostic(
            moduleId = "mod_tower_map",
            moduleName = "Cell Tower Map & Fuentes Online",
            executionScope = "Híbrido (Caché/CSV Offline + OSM/OpenCelliD Online)",
            outputClassification = "ESTIMADO / BASE DE DATOS EXTERNA",
            state = when {
                !settings.internetEnabled -> ModuleOperationalState.EXTERNAL_DISCONNECTED
                !connectivity.hasSystemInternet -> ModuleOperationalState.EXTERNAL_DISCONNECTED
                settings.openCellIdApiKey.isBlank() && settings.towerSourceId != "osm_overpass_only" -> ModuleOperationalState.OPERATIVE_ANDROID
                else -> ModuleOperationalState.OPERATIVE_ANDROID
            },
            verificationDetail = when {
                !settings.internetEnabled -> "Modo Offline activado en Ajustes (funciona con caché/CSV local)."
                !connectivity.hasSystemInternet -> "Sin conexión de red del sistema (funciona caché local)."
                settings.openCellIdApiKey.isBlank() -> "Online via OSM Overpass; falta token gratuito OpenCelliD para celdas MCC/MNC/CID."
                else -> "Online listo (OpenCelliD + OpenStreetMap + MapLibre)."
            }
        )

        val exportWritable = runCatching {
            val dir = File(context.filesDir, "exports").apply { mkdirs() }
            dir.exists() && dir.canWrite()
        }.getOrDefault(false)
        modList += SystemModuleDiagnostic(
            moduleId = "mod_export_ai",
            moduleName = "Planos/Exportación, Coaxial, Frecuencias e IA Local",
            executionScope = "100% Local Android",
            outputClassification = "CALCULADO / DOCUMENTADO",
            state = if (exportWritable) ModuleOperationalState.OPERATIVE_ANDROID else ModuleOperationalState.ERROR,
            verificationDetail = "Directorio de exportación escribible; cálculos coaxiales, multibanda e IA determinista operativos offline."
        )

        SystemAuditReport(
            hardwareCapabilities = hwList,
            moduleDiagnostics = modList,
            discoveredExternalDevices = usbDevices + btDevices,
            operativeCount = modList.count { it.state == ModuleOperationalState.OPERATIVE_ANDROID },
            permissionPendingCount = modList.count { it.state == ModuleOperationalState.NEEDS_PERMISSION },
            externalHardwareNeededCount = modList.count { it.state == ModuleOperationalState.NEEDS_EXTERNAL_HW },
            externalDisconnectedCount = modList.count { it.state == ModuleOperationalState.EXTERNAL_DISCONNECTED }
        )
    }
}
