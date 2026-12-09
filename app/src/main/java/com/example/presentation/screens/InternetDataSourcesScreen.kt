package com.example.presentation.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.data.AppSettingsState
import com.example.network.ConnectivitySnapshot
import com.example.network.MapTileProvider
import com.example.network.TowerDataSourceMode
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan

@Composable
fun InternetDataSourcesScreen(
    settings: AppSettingsState,
    connectivity: ConnectivitySnapshot,
    isAppOnline: Boolean,
    cachedTowerCount: Int,
    favoriteTowerCount: Int,
    networkErrors: List<String>,
    onToggleInternet: (Boolean) -> Unit,
    onRefreshConnectivity: () -> Unit,
    onSelectMapProvider: (String) -> Unit,
    onSelectTowerSource: (String) -> Unit,
    onSaveOpenCellIdKey: (String) -> Unit,
    onImportCsv: (Uri) -> Unit,
    onClearTowerCache: () -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var apiKeyDraft by remember(settings.openCellIdApiKey) { mutableStateOf(settings.openCellIdApiKey) }
    var revealKey by remember { mutableStateOf(false) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCsv(uri)
        }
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
            Text(copy.moduleInternetSources, style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Master Internet Switch + Live Network Diagnostics
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isAppOnline) SignalGreen.copy(alpha = 0.6f) else AmberWarn.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (isAppOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = if (isAppOnline) SignalGreen else AmberWarn
                            )
                            Column {
                                Text("Acceso a Internet en ZY Lab", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (settings.internetEnabled) {
                                        "Modo dual: Online para mapas/torres + Offline local completo"
                                    } else {
                                        "Modo 100% Offline forzado (sin consultas externas)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.internetEnabled,
                            onCheckedChange = onToggleInternet,
                            modifier = Modifier.testTag("internet_master_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Red del sistema: ${connectivity.transport.labelEs}${if (connectivity.isMetered) " (Medida)" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (connectivity.hasSystemInternet) SignalGreen else AmberWarn
                            )
                            Text(
                                text = "Estado efectivo app: ${if (isAppOnline) "ONLINE" else "OFFLINE"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onRefreshConnectivity) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Verificar")
                        }
                    }
                }
            }

            // OpenCelliD Free API Key & Quota
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = TechCyan)
                        Text("Clave API Gratuita OpenCelliD", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Registro gratuito en opencellid.org (sin suscripción de pago). La clave se cifra con AES-256-GCM en almacenamiento local.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("Token API OpenCelliD") },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { revealKey = !revealKey }) {
                                Icon(
                                    if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Mostrar clave"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opencellid_key_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveOpenCellIdKey(apiKeyDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_opencellid_key_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                        ) {
                            Text("Guardar Clave", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                apiKeyDraft = ""
                                onSaveOpenCellIdKey("")
                            }
                        ) {
                            Text("Borrar")
                        }
                    }

                    // Daily Quota Bar
                    val quotaRatio = (settings.openCellIdDailyCount / 1000f).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Consultas hoy (límite estimado gratuito)", style = MaterialTheme.typography.labelSmall)
                            Text("${settings.openCellIdDailyCount} / 1000", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                        }
                        LinearProgressIndicator(
                            progress = { quotaRatio },
                            color = if (quotaRatio > 0.85f) AmberWarn else TechCyan,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Límites gratuitos: máx. ~4 km² por consulta; resultados cacheados ${settings.cacheTtlHours}h en Room para ahorrar cuota.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Tower Data Source Priority
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = TechCyan)
                        Text("Fuentes de Torres Celulares (Gratuitas)", style = MaterialTheme.typography.titleMedium)
                    }
                    TowerDataSourceMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTowerSource(mode.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            RadioButton(
                                selected = settings.towerSourceId == mode.id,
                                onClick = { onSelectTowerSource(mode.id) }
                            )
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                Text(mode.displayNameEs, style = MaterialTheme.typography.titleSmall)
                                Text(mode.quotaDescriptionEs, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Map Tile Provider Selector (MapLibre + Free OSM)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Map, contentDescription = null, tint = TechCyan)
                        Text("Proveedor de Mapa (MapLibre + OpenStreetMap)", style = MaterialTheme.typography.titleMedium)
                    }
                    MapTileProvider.entries.forEach { provider ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMapProvider(provider.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.mapProviderId == provider.id,
                                onClick = { onSelectMapProvider(provider.id) }
                            )
                            Column {
                                Text(provider.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(provider.attribution, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Cache & Offline CSV Import
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = TechCyan)
                        Text("Caché Local y Base Offline CSV", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Torres en caché: $cachedTowerCount · Favoritas protegidas: $favoriteTowerCount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TechCyan
                    )
                    Button(
                        onClick = { csvPickerLauncher.launch(arrayOf("text/*", "text/csv", "application/octet-stream", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Importar CSV OpenCelliD Local")
                    }
                    OutlinedButton(
                        onClick = onClearTowerCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Limpiar Caché (Conserva Favoritas)")
                    }
                }
            }

            // Connection Errors Log
            if (networkErrors.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralCritical.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CoralCritical.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Últimos Errores de Red / API", style = MaterialTheme.typography.titleMedium, color = CoralCritical)
                        networkErrors.take(5).forEach { err ->
                            Text("• $err", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
