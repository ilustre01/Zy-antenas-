package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaDesignSpec
import com.example.domain.SimulationResultModel
import com.example.domain.ValueOrigin
import com.example.presentation.components.InteractiveAntenna3DViewport
import com.example.presentation.components.OriginBadge
import com.example.presentation.components.RadiationPolarChart
import com.example.presentation.components.VswrSweepChart
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.TechCyan

@Composable
fun Model3DScreen(
    spec: AntennaDesignSpec,
    compareSpec: AntennaDesignSpec?,
    simulation: SimulationResultModel?,
    onSetCompare: () -> Unit,
    onClearCompare: () -> Unit,
    onUpdateInput: ((AntennaDesignInput) -> AntennaDesignInput) -> Unit,
    onDispatchToWindows: () -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var subTab by remember { mutableIntStateOf(0) } // 0 = Vista 3D, 1 = Patrón RF, 2 = Dimensiones
    var yaw by remember { mutableFloatStateOf(36f) }
    var pitch by remember { mutableFloatStateOf(22f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }

    var showReflector by remember { mutableStateOf(true) }
    var showBoom by remember { mutableStateOf(true) }
    var showFeed by remember { mutableStateOf(true) }
    var showDims by remember { mutableStateOf(true) }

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
                Text(copy.module3d, style = MaterialTheme.typography.titleLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (compareSpec == null) onSetCompare() else onClearCompare() }) {
                    Icon(
                        Icons.Filled.Compare,
                        contentDescription = "Comparar dos modelos",
                        tint = if (compareSpec != null) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OriginBadge(if (subTab == 1) ValueOrigin.SIMULATED else ValueOrigin.CALCULATED)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (subTab) {
                0 -> {
                    // Interactive 3D Viewport with +/-/Reset controls matching reference image
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                    ) {
                        InteractiveAntenna3DViewport(
                            spec = spec,
                            compareSpec = compareSpec,
                            yawDeg = yaw,
                            pitchDeg = pitch,
                            zoom = zoom,
                            onRotateDelta = { dx, dy ->
                                yaw += dx
                                pitch = (pitch + dy).coerceIn(-80f, 80f)
                            },
                            showReflector = showReflector,
                            showBoom = showBoom,
                            showFeedPoint = showFeed,
                            showDimensions = showDims,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column {
                                IconButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(2.8f) }) {
                                    Icon(Icons.Filled.Add, contentDescription = "Acercar")
                                }
                                IconButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.5f) }) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Alejar")
                                }
                                IconButton(onClick = { yaw = 36f; pitch = 22f; zoom = 1.0f }) {
                                    Icon(Icons.Filled.RestartAlt, contentDescription = "Restablecer vista")
                                }
                            }
                        }
                    }

                    // Component visibility chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = showReflector, onClick = { showReflector = !showReflector }, label = { Text("Reflector") })
                        FilterChip(selected = showBoom, onClick = { showBoom = !showBoom }, label = { Text("Boom") })
                        FilterChip(selected = showFeed, onClick = { showFeed = !showFeed }, label = { Text("Feed") })
                        FilterChip(selected = showDims, onClick = { showDims = !showDims }, label = { Text("Cotas") })
                    }

                    // Interactive Parameter Tuning Sliders
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Ajuste Interactivo de Geometría", style = MaterialTheme.typography.titleMedium)
                            Text("Elementos / Espiras: ${spec.input.elementCount}", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = spec.input.elementCount.toFloat(),
                                onValueChange = { val n = it.toInt(); onUpdateInput { inp -> inp.copy(elementCount = n) } },
                                valueRange = 3f..16f,
                                steps = 12
                            )
                            Text("Diámetro conductor: ${spec.input.conductorDiameterMm} mm", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = spec.input.conductorDiameterMm.toFloat(),
                                onValueChange = { d -> onUpdateInput { inp -> inp.copy(conductorDiameterMm = kotlin.math.round(d * 2.0) / 2.0) } },
                                valueRange = 1f..16f
                            )
                        }
                    }
                }

                1 -> {
                    // RF Radiation Pattern & EM Simulation Tab (clearly marked SIMULATED)
                    if (simulation != null) {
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
                                    Text("Patrón de Radiación 2D (Plano E / H)", style = MaterialTheme.typography.titleMedium)
                                    OriginBadge(ValueOrigin.SIMULATED)
                                }
                                Text(
                                    "Solver: ${simulation.solverName} (estimación local simplificada, no sustituye cámara anecoica ni MoM completo).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                RadiationPolarChart(
                                    ePlaneDbi = simulation.ePlanePatternDbi,
                                    hPlaneDbi = simulation.hPlanePatternDbi,
                                    maxGainDbi = simulation.maxGainDbi,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text("━ Plano E (Cian)", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                                    Text("━ Plano H (Azul)", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Barrido ROE / VSWR (Línea verde = 2.0:1)", style = MaterialTheme.typography.titleMedium)
                                VswrSweepChart(
                                    sweep = simulation.sweepPoints,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                )
                                MetricPairRow("Resonancia simulada", "${simulation.resonantFreqMHz} MHz")
                                MetricPairRow("ROE mínimo / S11", "${simulation.minVswr}:1  /  ${simulation.minS11Db} dB")
                                MetricPairRow("Ancho banda (ROE≤2)", "${simulation.bandwidthVswr2MHz} MHz")
                                MetricPairRow("Relación Frente/Espalda", "${simulation.frontToBackDb} dB")
                                MetricPairRow("Ancho de haz (-3 dB)", "${simulation.beamwidthDeg}°")
                                MetricPairRow("Eficiencia de radiación", "${simulation.radiationEfficiencyPct}%")
                            }
                        }

                        Button(
                            onClick = onDispatchToWindows,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dispatch_windows_sim_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Icon(Icons.Filled.Computer, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Enviar NEC-2 a ZY Desktop (LAN)")
                        }
                    }
                }

                2 -> {
                    // Exact Element Dimensions Table
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Tabla Geométrica Exacta", style = MaterialTheme.typography.titleMedium)
                            spec.segments3D.forEach { seg ->
                                MetricPairRow(seg.label, "${kotlin.math.round(seg.lengthMm * 10.0) / 10.0} mm  (Ø ${seg.diameterMm} mm)")
                            }
                            if (compareSpec != null) {
                                Spacer(Modifier.height(6.dp))
                                Text("Comparación vs ${compareSpec.input.modelName}", style = MaterialTheme.typography.titleMedium, color = AmberWarn)
                                MetricPairRow("Δ Ganancia", "${(spec.estimatedGainDbi ?: 0.0) - (compareSpec.estimatedGainDbi ?: 0.0)} dBi")
                                MetricPairRow("Δ Longitud", "${kotlin.math.round((spec.totalLengthMm - compareSpec.totalLengthMm) / 10.0)} cm")
                            } else {
                                OutlinedButton(onClick = onSetCompare, modifier = Modifier.fillMaxWidth()) {
                                    Text("Fijar este modelo para comparar")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Bottom 3-tab bar matching reference screen (Vista 3D | Patrón RF | Dimensiones)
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
                TextButton(onClick = { subTab = 0 }) {
                    Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = if (subTab == 0) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text("Vista 3D", color = if (subTab == 0) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { subTab = 1 }, modifier = Modifier.testTag("tab_rf_pattern")) {
                    Icon(Icons.Filled.Waves, contentDescription = null, tint = if (subTab == 1) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text("Patrón RF", color = if (subTab == 1) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { subTab = 2 }) {
                    Icon(Icons.Filled.Straighten, contentDescription = null, tint = if (subTab == 2) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text("Dimensiones", color = if (subTab == 2) TechCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
