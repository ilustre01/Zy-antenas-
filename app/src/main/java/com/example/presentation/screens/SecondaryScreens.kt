package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai_engineer.DiagnosticStatus
import com.example.ai_engineer.InstallationDiagnosticReport
import com.example.antenna_engine.FrequencyBandCatalog
import com.example.core.AppLanguage
import com.example.core.LocalAppCopy
import com.example.core.LogEntry
import com.example.core.PhysicsConstants
import com.example.core.PhysicsConstants.round1
import com.example.core.PhysicsConstants.round2
import com.example.data.AppSettingsState
import com.example.database.AntennaProjectEntity
import com.example.database.LteBandEntity
import com.example.database.NrBandEntity
import com.example.domain.CoaxialCableSpec
import com.example.domain.CoaxialLossResult
import com.example.presentation.AlignmentTestSample
import com.example.presentation.Routes
import com.example.rf_engine.CompassOrientation
import com.example.security.TrialActivationManager
import com.example.security.TrialActivationStatus
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProjectsScreen(
    projects: List<AntennaProjectEntity>,
    onSelectProject: (AntennaProjectEntity) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onCreateNewProject: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = projects.filter {
        search.isBlank() || it.name.contains(search, ignoreCase = true) || it.bandLabel.contains(search, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Text("Mis Proyectos", style = MaterialTheme.typography.titleLarge)
            }
            Row {
                IconButton(onClick = onBackup) {
                    Icon(Icons.Filled.Backup, contentDescription = "Respaldo cifrado", tint = TechCyan)
                }
                IconButton(onClick = onRestore) {
                    Icon(Icons.Filled.Restore, contentDescription = "Restaurar respaldo")
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Buscar por nombre o banda...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { proj ->
                val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(proj.updatedAt))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectProject(proj) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TechCyan.copy(alpha = 0.14f),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.SettingsInputAntenna, contentDescription = null, tint = TechCyan)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${proj.targetFreqMHz.toInt()} MHz · ${proj.estimatedGainDbi ?: "N/D"} dBi · ${round1(proj.totalLengthMm / 10.0)} cm",
                                style = MaterialTheme.typography.labelSmall,
                                color = TechCyan
                            )
                            Text(
                                "$dateStr  ${if (proj.isSampleExample) "· Ejemplo de referencia" else "· Guardado local"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Local", tint = SignalGreen, modifier = Modifier.size(20.dp))
                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Button(
            onClick = onCreateNewProject,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(48.dp)
                .testTag("new_project_button"),
            colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Nuevo Proyecto", fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Add, contentDescription = null)
        }
    }
}

@Composable
fun ToolsHubScreen(
    onNavigate: (String) -> Unit
) {
    val copy = LocalAppCopy.current
    val tools = listOf(
        Triple(Routes.CELL_TOWER_MAP, copy.moduleCellTowerMap, "Mapa interactivo OpenStreetMap + OpenCelliD de estaciones base" to Icons.Filled.Map),
        Triple(Routes.FREQ_CALC, copy.moduleFreqCalc, "Longitudes λ, LTE/5G NR y cobertura multibanda" to Icons.Filled.Tune),
        Triple(Routes.COAX_CALC, copy.moduleCoaxial, "Pérdidas dB, conectores y biblioteca coaxial" to Icons.Filled.Cable),
        Triple(Routes.ALIGNMENT, copy.moduleAlignment, "Brújula real, inclinación y mejor orientación SINR" to Icons.Filled.Explore),
        Triple(Routes.DIAGNOSTICS, copy.moduleDiagnostics, "Auditoría de antena, interferencias y congestión" to Icons.Filled.HealthAndSafety),
        Triple(Routes.RF_LAB, copy.moduleDevices, "USB OTG, Bluetooth, Módems y PC Windows LAN" to Icons.Filled.Devices),
        Triple(Routes.HARDWARE_COMPATIBILITY, "Hardware Compatibility", "Sensores Android verificados, USB OTG, BT y equipos compatibles" to Icons.Filled.Memory),
        Triple(Routes.SYSTEM_DIAGNOSTICS, "System Diagnostics", "Estado verificable por módulo, permisos y servicios externos" to Icons.Filled.VerifiedUser)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Herramientas de Ingeniería RF", style = MaterialTheme.typography.headlineMedium)
        Text("Módulos especializados 100% offline para cálculo, cableado y campo.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        tools.forEach { (route, title, meta) ->
            val (desc, icon) = meta
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_card_$route")
                    .clickable { onNavigate(route) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(icon, contentDescription = title, tint = TechCyan, modifier = Modifier.size(32.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    report: InstallationDiagnosticReport,
    onRunDiagnostics: (isMimo: Boolean, dlMbps: Double?, ulMbps: Double?) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var showRecs by remember { mutableStateOf(false) }
    var dlText by remember { mutableStateOf("") }
    var ulText by remember { mutableStateOf("") }
    var mimoEnabled by remember { mutableStateOf(true) }

    val statusColor = when (report.overallStatus) {
        DiagnosticStatus.OPTIMAL -> SignalGreen
        DiagnosticStatus.WARNING -> AmberWarn
        DiagnosticStatus.CRITICAL -> CoralCritical
        DiagnosticStatus.UNKNOWN -> MetallicSilver
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(copy.moduleDiagnostics, style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Glowing Status Ring matching reference image
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(136.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(statusColor.copy(alpha = 0.14f))
                    drawCircle(statusColor, style = Stroke(width = 6.dp.toPx()))
                }
                Icon(
                    imageVector = when (report.overallStatus) {
                        DiagnosticStatus.OPTIMAL -> Icons.Filled.CheckCircle
                        DiagnosticStatus.WARNING -> Icons.Filled.Warning
                        else -> Icons.Filled.Error
                    },
                    contentDescription = report.headlineEs,
                    tint = statusColor,
                    modifier = Modifier.size(64.dp)
                )
            }

            Text(report.headlineEs, style = MaterialTheme.typography.headlineMedium, color = statusColor)
            Text(
                "Causa raíz evaluada: ${report.rootCauseCategoryEs}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Checklist Items
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.checks.forEach { item ->
                        val c = when (item.status) {
                            DiagnosticStatus.OPTIMAL -> SignalGreen
                            DiagnosticStatus.WARNING -> AmberWarn
                            DiagnosticStatus.CRITICAL -> CoralCritical
                            DiagnosticStatus.UNKNOWN -> MetallicSilver
                        }
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c, modifier = Modifier.size(20.dp))
                            Column {
                                Text(item.categoryEs, style = MaterialTheme.typography.titleMedium)
                                Text(item.findingEs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Speed & MIMO Audit Inputs
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Datos de Prueba Adicionales (Opcional)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dlText,
                            onValueChange = { dlText = it },
                            label = { Text("Bajada (Mbps)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ulText,
                            onValueChange = { ulText = it },
                            label = { Text("Subida (Mbps)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Antena / Router MIMO 2×2 o 4×4", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = mimoEnabled, onCheckedChange = { mimoEnabled = it })
                    }
                    Button(
                        onClick = { onRunDiagnostics(mimoEnabled, dlText.toDoubleOrNull(), ulText.toDoubleOrNull()) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) {
                        Text("Recalcular Diagnóstico", fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedButton(
                onClick = { showRecs = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = TechCyan)
                Spacer(Modifier.width(8.dp))
                Text("Ver Recomendaciones Paso a Paso")
            }
        }
    }

    if (showRecs) {
        AlertDialog(
            onDismissRequest = { showRecs = false },
            title = { Text("Procedimiento de Diagnóstico") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.stepByStepActionsEs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = { TextButton(onClick = { showRecs = false }) { Text("Entendido") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoaxialCalculatorScreen(
    cables: List<CoaxialCableSpec>,
    result: CoaxialLossResult,
    onCalculate: (CoaxialCableSpec, Double, Double, Int, Int) -> Unit,
    onAddCustomCable: (name: String, mfr: String, imp: Double, att1800: Double) -> Unit,
    onBack: () -> Unit
) {
    var selectedCable by remember(cables) { mutableStateOf(result.cable) }
    var cableDropdown by remember { mutableStateOf(false) }
    var freqText by remember { mutableStateOf(result.frequencyMHz.toInt().toString()) }
    var lenText by remember { mutableStateOf(result.lengthMeters.toString()) }
    var connText by remember { mutableStateOf(result.connectorCount.toString()) }
    var adapText by remember { mutableStateOf(result.adapterCount.toString()) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                Text("Calculadora Coaxial", style = MaterialTheme.typography.titleLarge)
            }
            TextButton(onClick = { showAddDialog = true }) { Text("+ Cable") }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(expanded = cableDropdown, onExpandedChange = { cableDropdown = !cableDropdown }) {
                        OutlinedTextField(
                            value = "${selectedCable.name} (${selectedCable.impedanceOhm.toInt()} Ω)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tipo de cable coaxial") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cableDropdown) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(expanded = cableDropdown, onDismissRequest = { cableDropdown = false }) {
                            cables.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} · ${c.manufacturer} (${c.impedanceOhm.toInt()} Ω)") },
                                    onClick = { selectedCable = c; cableDropdown = false }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = freqText, onValueChange = { freqText = it },
                            label = { Text("Frecuencia (MHz)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lenText, onValueChange = { lenText = it },
                            label = { Text("Longitud (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = connText, onValueChange = { connText = it },
                            label = { Text("Conectores") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = adapText, onValueChange = { adapText = it },
                            label = { Text("Adaptadores") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            onCalculate(
                                selectedCable,
                                freqText.toDoubleOrNull() ?: 1800.0,
                                lenText.toDoubleOrNull() ?: 10.0,
                                connText.toIntOrNull() ?: 2,
                                adapText.toIntOrNull() ?: 0
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("coax_calculate_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) {
                        Text("Calcular Pérdidas", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Resultado de Atenuación (CALCULADO)", style = MaterialTheme.typography.titleMedium, color = TechCyan)
                    MetricPairRow("Pérdida en cable", "${result.cableLossDb} dB (${result.attenuationDbPerMeter} dB/m)")
                    MetricPairRow("Pérdida en conectores/adapt.", "${result.connectorLossDb} dB")
                    MetricPairRow("Pérdida TOTAL estimada", "${result.totalLossDb} dB")
                    MetricPairRow("Eficiencia de potencia", "${result.powerEfficiencyPct}%")
                    Text(result.rxImpactNoteEs, style = MaterialTheme.typography.bodyMedium, color = AmberWarn)
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var mfr by remember { mutableStateOf("") }
        var imp by remember { mutableStateOf("50") }
        var att by remember { mutableStateOf("30") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Añadir Cable Coaxial") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Modelo (ej. CNT-400)") })
                    OutlinedTextField(value = mfr, onValueChange = { mfr = it }, label = { Text("Fabricante") })
                    OutlinedTextField(value = imp, onValueChange = { imp = it }, label = { Text("Impedancia (Ω)") })
                    OutlinedTextField(value = att, onValueChange = { att = it }, label = { Text("Atenuación 1800 MHz (dB/100m)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddCustomCable(name, mfr, imp.toDoubleOrNull() ?: 50.0, att.toDoubleOrNull() ?: 30.0)
                    showAddDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun AlignmentScreen(
    orientation: CompassOrientation,
    samples: List<AlignmentTestSample>,
    targetAzimuthDeg: Float? = null,
    targetLabel: String? = null,
    onClearTarget: () -> Unit = {},
    onRecordPosition: (Float?) -> Unit,
    onClearSamples: () -> Unit,
    onBack: () -> Unit
) {
    var manualAzText by remember { mutableStateOf("0") }
    val bestSample = samples.filter { it.rsrpDbm != null }
        .maxWithOrNull(compareBy<AlignmentTestSample> { it.rsrpDbm ?: -200 }.thenBy { it.sinrDb ?: -50 })

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                Text("Alineador Direccional", style = MaterialTheme.typography.titleLarge)
            }
            TextButton(onClick = onClearSamples) { Text("Limpiar") }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (targetAzimuthDeg != null) {
                val rawDelta = ((targetAzimuthDeg - orientation.azimuthDeg + 540f) % 360f) - 180f
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberWarn.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarn),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Objetivo: ${targetLabel ?: "Torre seleccionada"}", style = MaterialTheme.typography.titleSmall, color = AmberWarn)
                            Text(
                                "Rumbo objetivo: ${targetAzimuthDeg.toInt()}° · Ajuste recomendado: ${if (rawDelta >= 0) "+${rawDelta.toInt()}°" else "${rawDelta.toInt()}°"}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        TextButton(onClick = onClearTarget) { Text("Quitar") }
                    }
                }
            }

            // Compass Dial Canvas
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.44f
                    drawCircle(Color(0xFF1A2D45), radius = r, center = Offset(cx, cy), style = Stroke(width = 8f))
                    if (targetAzimuthDeg != null) {
                        val tRad = Math.toRadians(targetAzimuthDeg.toDouble())
                        val tTip = Offset(cx + (r * 0.92f * sin(tRad)).toFloat(), cy - (r * 0.92f * cos(tRad)).toFloat())
                        drawLine(AmberWarn, Offset(cx, cy), tTip, strokeWidth = 4f)
                        drawCircle(AmberWarn, radius = 9f, center = tTip)
                    }
                    val rad = Math.toRadians(orientation.azimuthDeg.toDouble())
                    val tip = Offset(cx + (r * 0.85f * sin(rad)).toFloat(), cy - (r * 0.85f * cos(rad)).toFloat())
                    drawLine(TechCyan, Offset(cx, cy), tip, strokeWidth = 5f)
                    drawCircle(TechCyan, radius = 8f, center = tip)
                    drawCircle(ElectricBlue, radius = 6f, center = Offset(cx, cy))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${orientation.azimuthDeg.toInt()}° ${orientation.cardinalLabel}", style = MaterialTheme.typography.headlineMedium, color = TechCyan)
                    Text("Inclinación: ${orientation.pitchDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (!orientation.sensorAvailable) {
                Text(
                    "Magnetómetro no disponible en este dispositivo/emulador; use entrada manual de grados.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarn
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manualAzText,
                    onValueChange = { manualAzText = it },
                    label = { Text("Azimut manual (°)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val manual = if (orientation.sensorAvailable) null else manualAzText.toFloatOrNull()?.mod(360f)
                        onRecordPosition(manual)
                    },
                    modifier = Modifier.height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("Registrar Posición", fontWeight = FontWeight.Bold)
                }
            }

            if (bestSample != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SignalGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Mejor Orientación Observada", style = MaterialTheme.typography.titleMedium, color = SignalGreen)
                        Text(
                            "Azimut ${bestSample.azimuthDeg.toInt()}° → RSRP ${bestSample.rsrpDbm} dBm · SINR ${bestSample.sinrDb ?: "N/D"} dB (${bestSample.band})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Text("Comparación de Posiciones (${samples.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            samples.reversed().forEach { s ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.azimuthDeg.toInt()}°", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                        Text("RSRP: ${s.rsrpDbm ?: "N/D"} dBm", style = MaterialTheme.typography.labelMedium)
                        Text("SINR: ${s.sinrDb ?: "N/D"} dB", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun FrequencyCalculatorScreen(
    lteBands: List<LteBandEntity>,
    nrBands: List<NrBandEntity>,
    onEvaluateMultiband: (Set<String>) -> FrequencyBandCatalog.MultibandCoverageReport,
    onBack: () -> Unit
) {
    var freqMhzText by remember { mutableStateOf("1800") }
    var selectedBandIds by remember { mutableStateOf(setOf("LTE_B3", "LTE_B7")) }
    val freq = (freqMhzText.toDoubleOrNull() ?: 1800.0).coerceIn(50.0, 6000.0)
    val lambdaMm = PhysicsConstants.wavelengthMm(freq)
    val report = remember(freq, selectedBandIds) { onEvaluateMultiband(selectedBandIds) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Calculadora de Frecuencias", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = freqMhzText,
                onValueChange = { freqMhzText = it },
                label = { Text("Frecuencia central (MHz)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Conversiones y Medidas Base (CALCULADO)", style = MaterialTheme.typography.titleMedium, color = TechCyan)
                    MetricPairRow("Frecuencia", "${round1(freq)} MHz  /  ${round2(freq / 1000.0)} GHz")
                    MetricPairRow("Longitud de onda (λ)", "${round1(lambdaMm)} mm  /  ${round2(lambdaMm / 10.0)} cm")
                    MetricPairRow("Dipolo λ/2 inicial (×0.95)", "${round1(lambdaMm * 0.475)} mm")
                    MetricPairRow("Lado Biquad (λ/4)", "${round1(lambdaMm * 0.25)} mm")
                    MetricPairRow("Separación reflector (λ/8)", "${round1(lambdaMm * 0.125)} mm")
                    MetricPairRow("Separación Yagi ref→drv (0.20λ)", "${round1(lambdaMm * 0.20)} mm")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verificador Multibanda Real", style = MaterialTheme.typography.titleMedium)
                    Text(report.summaryEs, style = MaterialTheme.typography.bodyMedium, color = AmberWarn)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LTE_B28" to "B28", "LTE_B3" to "B3", "LTE_B7" to "B7", "NR_n78" to "n78").forEach { (id, lbl) ->
                            val sel = id in selectedBandIds
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    selectedBandIds = if (sel) selectedBandIds - id else selectedBandIds + id
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }

            Text("Base de Datos Local LTE (${lteBands.size}) & 5G NR (${nrBands.size})", style = MaterialTheme.typography.titleMedium)
            (lteBands.map { "${it.bandName}: UL ${it.ulStartMHz.toInt()}-${it.ulEndMHz.toInt()} / DL ${it.dlStartMHz.toInt()}-${it.dlEndMHz.toInt()} MHz (${it.duplexMode})" } +
                nrBands.map { "5G ${it.bandName}: ${it.dlStartMHz.toInt()}-${it.dlEndMHz.toInt()} MHz (${it.duplexMode})" })
                .forEach { row ->
                    Text("• $row", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    logs: List<LogEntry>,
    activationStatus: TrialActivationStatus? = null,
    isAppOnline: Boolean = false,
    transportLabel: String = "Sin Red",
    onOpenInternetSources: () -> Unit = {},
    onOpenHardwareCompat: () -> Unit = {},
    onOpenSystemDiagnostics: () -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onUpdateDesktop: (String, Int, String) -> Unit,
    onPingDesktop: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val copy = LocalAppCopy.current
    var host by remember(settings.desktopHost) { mutableStateOf(settings.desktopHost) }
    var port by remember(settings.desktopPort) { mutableStateOf(settings.desktopPort.toString()) }
    var pass by remember(settings.desktopPassphrase) { mutableStateOf(settings.desktopPassphrase) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(copy.navSettings, style = MaterialTheme.typography.headlineMedium)

        // Discreet License & Trial Status (never displays PIN)
        if (activationStatus != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (activationStatus.isPermanentlyUnlocked) SignalGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_license_status_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (activationStatus.isPermanentlyUnlocked) Icons.Filled.LockOpen else Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (activationStatus.isPermanentlyUnlocked) SignalGreen else TechCyan,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activationStatus.isPermanentlyUnlocked) {
                                "Licencia: Desbloqueado Permanentemente"
                            } else {
                                "Período de Prueba Gratuito (24h)"
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (activationStatus.isPermanentlyUnlocked) {
                                "Activación permanente verificada · Acceso completo offline y online."
                            } else {
                                "Tiempo restante: ${TrialActivationManager.formatRemainingTime(activationStatus.remainingTrialMs)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activationStatus.isPermanentlyUnlocked) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_trial_remaining_text")
                        )
                    }
                }
            }
        }

        // Internet & Data Sources Section Entry
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, if (isAppOnline) TechCyan.copy(alpha = 0.6f) else AmberWarn.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_internet_sources_card")
                .clickable { onOpenInternetSources() }
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isAppOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = if (isAppOnline) SignalGreen else AmberWarn,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(copy.moduleInternetSources, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isAppOnline) {
                            "ONLINE ($transportLabel) · OpenCelliD / OpenStreetMap"
                        } else if (!settings.internetEnabled) {
                            "OFFLINE (Desactivado en ajustes · Modo local completo)"
                        } else {
                            "OFFLINE ($transportLabel) · Caché local activa"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAppOnline) SignalGreen else AmberWarn
                    )
                }
                Icon(Icons.Filled.Public, contentDescription = null, tint = TechCyan)
            }
        }

        // Hardware Compatibility & System Diagnostics Quick Entries
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_hw_compat_card")
                    .clickable { onOpenHardwareCompat() }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Memory, contentDescription = null, tint = TechCyan)
                    Text("Hardware Compatibility", style = MaterialTheme.typography.titleSmall)
                    Text("Sensores e instrumentos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_sys_diag_card")
                    .clickable { onOpenSystemDiagnostics() }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = SignalGreen)
                    Text("System Diagnostics", style = MaterialTheme.typography.titleSmall)
                    Text("Auditoría real de módulos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Idioma y Apariencia", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Modo Oscuro Grafito", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = settings.darkTheme, onCheckedChange = onDarkThemeChange)
                }
            }
        }

        // Windows Desktop Agent Config (LAN Local Encrypted)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZY ANTENNA LAB DESKTOP (Windows LAN)", style = MaterialTheme.typography.titleMedium)
                Text("Comunicación cifrada AES-256-GCM exclusivamente en red local.", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("IP local PC Windows") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Puerto") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Clave local") }, singleLine = true, modifier = Modifier.weight(1.3f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onUpdateDesktop(host, port.toIntOrNull() ?: 9480, pass) }) { Text("Guardar LAN") }
                    OutlinedButton(onClick = onPingDesktop) { Text("Probar Ping") }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Copia de Seguridad Local Cifrada", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onBackup, modifier = Modifier.weight(1f)) { Text("Crear Backup") }
                    OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f)) { Text("Restaurar") }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = AmberWarn.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, AmberWarn)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(copy.safetyWarningTitle, style = MaterialTheme.typography.titleMedium, color = AmberWarn)
                Text(copy.safetyWarningBody, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = TechCyan)
                    Text("Registro Técnico Local (${logs.size})", style = MaterialTheme.typography.titleMedium)
                }
                logs.take(6).forEach { log ->
                    Text("[${log.formattedTime()}] ${log.module}: ${log.message}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
