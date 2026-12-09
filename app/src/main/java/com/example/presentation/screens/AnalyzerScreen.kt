package com.example.presentation.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.database.MeasurementEntity
import com.example.domain.CellMeasurement
import com.example.domain.ValueOrigin
import com.example.presentation.Routes
import com.example.presentation.components.LiveSignalLineChart
import com.example.presentation.components.OriginBadge
import com.example.presentation.components.RsrpSemicircleGauge
import com.example.rf_engine.CellularSignalReader
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalyzerScreen(
    liveReading: CellMeasurement?,
    signalSeries: List<Int>,
    history: List<MeasurementEntity>,
    onRefreshSignal: (save: Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshSignal(false)
    }

    LaunchedEffect(Unit) {
        onRefreshSignal(false)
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
                Text(copy.moduleAnalyzer, style = MaterialTheme.typography.titleLarge)
            }
            OriginBadge(ValueOrigin.MEASURED)
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("En Tiempo Real") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Historial (${history.size})") })
        }

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!CellularSignalReader.hasRequiredPermissions(context)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberWarn.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberWarn)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Android requiere permiso de Ubicación y Estado Telefónico para leer CellInfo real (RSRP, RSRQ, SINR, Banda, PCI, Cell ID).",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    permLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.READ_PHONE_STATE
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("grant_cell_perm_button")
                            ) {
                                Text("Conceder Permisos Celulares")
                            }
                        }
                    }
                }

                val rsrp = liveReading?.rsrpDbm
                val qualityText = when {
                    rsrp == null -> "Sin Lectura Hardware"
                    rsrp >= -85 -> "Excelente Señal"
                    rsrp >= -95 -> "Buena Señal"
                    rsrp >= -108 -> "Señal Regular"
                    else -> "Señal Débil"
                }

                RsrpSemicircleGauge(rsrpDbm = rsrp, qualityLabel = qualityText)

                // Honest hardware telemetry notice
                Text(
                    text = liveReading?.statusNote ?: "Pulse Medir para consultar TelephonyManager.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (liveReading?.isRealDeviceReading == true) SignalGreen else AmberWarn
                )

                // 3x2 Metric Cards matching reference UI
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryMiniCard("RSRQ", liveReading?.rsrqDb?.let { "$it dB" } ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("SINR", liveReading?.sinrDb?.let { "$it dB" } ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("Banda", liveReading?.band ?: "N/D", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryMiniCard("Frecuencia", liveReading?.frequencyMHz?.let { "${it.toInt()} MHz" } ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("PCI", liveReading?.pci?.toString() ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("Cell ID", liveReading?.cellId ?: "N/D", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryMiniCard("Tecnología", liveReading?.technology ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("RSSI", liveReading?.rssiDbm?.let { "$it dBm" } ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("Estado", liveReading?.networkRegistrationState ?: "N/D", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryMiniCard("MCC", liveReading?.mcc?.toString() ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("MNC", liveReading?.mnc?.toString() ?: "N/D", Modifier.weight(1f))
                    TelemetryMiniCard("LAC / TAC", liveReading?.lacOrTac?.toString() ?: "N/D", Modifier.weight(1f))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Señal en Tiempo Real (dBm reales)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (signalSeries.size >= 2) {
                            LiveSignalLineChart(
                                values = signalSeries,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                        } else {
                            Text(
                                "Se requieren al menos 2 lecturas reales con RSRP válido para trazar la curva temporal.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onRefreshSignal(true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("measure_signal_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Medir y Guardar", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                }
            }
        } else {
            // History tab + quick comparison
            if (history.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Sensors, contentDescription = null, tint = TechCyan, modifier = Modifier.height(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Sin mediciones registradas aún", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Realice una medición en 'En Tiempo Real' para almacenar registros reales en Room SQLite.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history) { item ->
                        val dateStr = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date(item.timestamp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${item.technology} · ${item.band}", style = MaterialTheme.typography.titleMedium)
                                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "RSRP: ${item.rsrpDbm ?: "N/D"} dBm  |  RSRQ: ${item.rsrqDb ?: "N/D"} dB  |  SINR: ${item.sinrDb ?: "N/D"} dB  |  PCI: ${item.pci ?: "N/D"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TechCyan
                                )
                                Text(item.statusNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sub-Bar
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
                TextButton(onClick = { onRefreshSignal(true) }) {
                    Icon(Icons.Filled.Sensors, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Medir")
                }
                TextButton(
                    onClick = { onNavigate(Routes.CELL_TOWER_MAP) },
                    modifier = Modifier.testTag("analyzer_open_map_button")
                ) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = SignalGreen)
                    Spacer(Modifier.width(4.dp))
                    Text("Mapa")
                }
                TextButton(onClick = { onNavigate(Routes.ALIGNMENT) }) {
                    Icon(Icons.Filled.Explore, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Alinear")
                }
                TextButton(onClick = { onNavigate(Routes.DIAGNOSTICS) }) {
                    Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = TechCyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Diagnóstico")
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(3.dp))
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
