package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.core.PhysicsConstants.round1
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaDesignSpec
import com.example.domain.AntennaType
import com.example.domain.ConductorMaterial
import com.example.domain.PolarizationType
import com.example.domain.ValueOrigin
import com.example.presentation.Routes
import com.example.presentation.components.InteractiveAntenna3DViewport
import com.example.presentation.components.OriginBadge
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.TechCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignerScreen(
    designInput: AntennaDesignInput,
    activeSpec: AntennaDesignSpec,
    designError: String?,
    onUpdateInput: ((AntennaDesignInput) -> AntennaDesignInput) -> Unit,
    onCalculate: () -> Unit,
    onSaveProject: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var yaw by remember { mutableFloatStateOf(32f) }
    var pitch by remember { mutableFloatStateOf(20f) }
    var showHelp by remember { mutableStateOf(false) }

    var freqText by remember(designInput.targetFreqMHz) { mutableStateOf(designInput.targetFreqMHz.toInt().toString()) }
    var upperFreqText by remember(designInput.upperFreqMHz) { mutableStateOf(designInput.upperFreqMHz.toInt().toString()) }
    var elemCountText by remember(designInput.elementCount) { mutableStateOf(designInput.elementCount.toString()) }
    var diamText by remember(designInput.conductorDiameterMm) { mutableStateOf(designInput.conductorDiameterMm.toString()) }
    var modelNameText by remember(designInput.modelName) { mutableStateOf(designInput.modelName) }

    var matMenuExpanded by remember { mutableStateOf(false) }
    var polMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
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
                Text(copy.moduleDesigner, style = MaterialTheme.typography.titleLarge)
            }
            Row {
                IconButton(onClick = onSaveProject, modifier = Modifier.testTag("save_design_button")) {
                    Icon(Icons.Filled.Save, contentDescription = "Guardar proyecto", tint = TechCyan)
                }
                IconButton(onClick = { showHelp = true }) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = "Fórmulas físicas")
                }
            }
        }

        // Scrollable body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Antenna Type Selector Strip (all 11 geometries)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AntennaType.entries.forEach { type ->
                    val selected = designInput.antennaType == type
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onUpdateInput {
                                it.copy(
                                    antennaType = type,
                                    modelName = "${type.shortLabel} ${it.targetFreqMHz.toInt()} MHz"
                                )
                            }
                        },
                        label = { Text(type.shortLabel, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TechCyan,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("chip_type_${type.name}")
                    )
                }
            }

            // Live 3D Interactive Preview
            InteractiveAntenna3DViewport(
                spec = activeSpec,
                yawDeg = yaw,
                pitchDeg = pitch,
                zoom = 1.0f,
                onRotateDelta = { dx, dy ->
                    yaw += dx
                    pitch = (pitch + dy).coerceIn(-80f, 80f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            )

            // Parameters Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Parámetros de Ingeniería", style = MaterialTheme.typography.titleMedium)
                        OriginBadge(ValueOrigin.CALCULATED)
                    }

                    OutlinedTextField(
                        value = modelNameText,
                        onValueChange = { modelNameText = it },
                        label = { Text("Nombre del modelo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = freqText,
                            onValueChange = { freqText = it },
                            label = { Text(if (designInput.antennaType == AntennaType.LOG_PERIODIC) "Frec. mín (MHz)" else "Frec. objetivo (MHz)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("designer_freq_input")
                        )
                        if (designInput.antennaType == AntennaType.LOG_PERIODIC) {
                            OutlinedTextField(
                                value = upperFreqText,
                                onValueChange = { upperFreqText = it },
                                label = { Text("Frec. máx (MHz)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            OutlinedTextField(
                                value = elemCountText,
                                onValueChange = { elemCountText = it },
                                label = { Text(if (designInput.antennaType == AntennaType.HELICAL) "Espiras" else "Elementos") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Preset cellular band quick buttons
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "700 B28" to 750.0,
                            "850 B5" to 850.0,
                            "1800 B3" to 1800.0,
                            "2100 B1" to 2100.0,
                            "2600 B7" to 2600.0,
                            "3500 n78" to 3500.0
                        ).forEach { (label, f) ->
                            FilterChip(
                                selected = kotlin.math.abs(designInput.targetFreqMHz - f) < 5.0,
                                onClick = {
                                    freqText = f.toInt().toString()
                                    onUpdateInput { it.copy(targetFreqMHz = f, bandLabel = label) }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = diamText,
                            onValueChange = { diamText = it },
                            label = { Text("Diámetro (mm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        ExposedDropdownMenuBox(
                            expanded = matMenuExpanded,
                            onExpandedChange = { matMenuExpanded = !matMenuExpanded },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            OutlinedTextField(
                                value = designInput.material.displayNameEs,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Material") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = matMenuExpanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = matMenuExpanded, onDismissRequest = { matMenuExpanded = false }) {
                                ConductorMaterial.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.displayNameEs} (k=${m.velocityCorrection})") },
                                        onClick = {
                                            matMenuExpanded = false
                                            onUpdateInput { it.copy(material = m) }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = polMenuExpanded,
                        onExpandedChange = { polMenuExpanded = !polMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = designInput.polarization.labelEs,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Polarización") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = polMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(expanded = polMenuExpanded, onDismissRequest = { polMenuExpanded = false }) {
                            PolarizationType.entries.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.labelEs) },
                                    onClick = {
                                        polMenuExpanded = false
                                        onUpdateInput { it.copy(polarization = p) }
                                    }
                                )
                            }
                        }
                    }

                    if (designError != null) {
                        Text(designError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = {
                            val f = freqText.toDoubleOrNull() ?: designInput.targetFreqMHz
                            val uf = upperFreqText.toDoubleOrNull() ?: designInput.upperFreqMHz
                            val els = elemCountText.toIntOrNull() ?: designInput.elementCount
                            val d = diamText.toDoubleOrNull() ?: designInput.conductorDiameterMm
                            onUpdateInput {
                                it.copy(
                                    modelName = modelNameText.ifBlank { it.modelName },
                                    targetFreqMHz = f,
                                    upperFreqMHz = uf,
                                    elementCount = els,
                                    conductorDiameterMm = d
                                )
                            }
                            onCalculate()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("designer_calculate_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Calculate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Calcular Dimensiones", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Calculated Output Summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Resultados Físicos", style = MaterialTheme.typography.titleMedium)
                        OriginBadge(ValueOrigin.CALCULATED)
                    }
                    MetricPairRow("Longitud de onda (λ)", "${activeSpec.wavelengthMm} mm (${activeSpec.wavelengthCm} cm)")
                    MetricPairRow("Ganancia estimada", "${activeSpec.estimatedGainDbi ?: "N/D"} dBi")
                    MetricPairRow("Longitud total", "${round1(activeSpec.totalLengthMm / 10.0)} cm (${activeSpec.totalLengthMm} mm)")
                    MetricPairRow("Ancho / Reflector", "${round1(activeSpec.totalWidthMm / 10.0)} cm (${activeSpec.reflectorDimensionMm} mm)")
                    MetricPairRow("Elemento excitado", "${activeSpec.drivenDimensionMm} mm")
                    MetricPairRow("Impedancia natural", "${activeSpec.feedImpedanceOhm} Ω")
                    MetricPairRow("Ancho de banda est.", "${activeSpec.estimatedBandwidthMHz} MHz")
                    MetricPairRow("Alimentación", activeSpec.feedPointDescription)

                    if (activeSpec.directorDimensionsMm.isNotEmpty()) {
                        Text(
                            text = "Directores (mm): ${activeSpec.directorDimensionsMm.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TechCyan
                        )
                    }
                    if (activeSpec.elementSpacingsMm.isNotEmpty()) {
                        Text(
                            text = "Separaciones (mm): ${activeSpec.elementSpacingsMm.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    activeSpec.warningsEs.forEach { warn ->
                        Text("⚠ $warn", style = MaterialTheme.typography.bodyMedium, color = AmberWarn)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Bottom Sub-Bar (Plano | 3D | Simular) matching reference screen
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = { onNavigate(Routes.BUILDER) }, modifier = Modifier.testTag("designer_sub_plan")) {
                    Icon(Icons.Filled.Build, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Plano")
                }
                TextButton(onClick = { onNavigate(Routes.MODEL_3D) }, modifier = Modifier.testTag("designer_sub_3d")) {
                    Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("3D")
                }
                TextButton(onClick = { onNavigate(Routes.MODEL_3D) }, modifier = Modifier.testTag("designer_sub_sim")) {
                    Icon(Icons.Filled.Waves, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Simular")
                }
            }
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Fórmulas y Correcciones Aplicadas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeSpec.formulaNotesEs.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Nota: Todos los valores mostrados aquí son CALCULADOS mediante modelos electromagnéticos analíticos para la geometría seleccionada.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TechCyan
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
fun MetricPairRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}
