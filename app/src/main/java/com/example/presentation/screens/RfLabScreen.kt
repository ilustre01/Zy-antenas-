package com.example.presentation.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.database.RfInstrumentEntity
import com.example.hardware_connectors.DiscoveredHardwareDevice
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan

@Composable
fun RfLabScreen(
    discoveredDevices: List<DiscoveredHardwareDevice>,
    instrumentProfiles: List<RfInstrumentEntity>,
    consoleOutput: String,
    onScanHardware: () -> Unit,
    onRequestUsbPermission: (String) -> Unit,
    onSendUsbCommand: (String, String) -> Unit,
    onPingDesktop: () -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var commandText by remember { mutableStateOf("info") }
    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { onScanHardware() }

    LaunchedEffect(Unit) {
        onScanHardware()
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
                Text(copy.moduleRfLab, style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onScanHardware, modifier = Modifier.testTag("scan_rf_hw_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Escanear hardware", tint = TechCyan)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Honest no-fake-instrument policy banner
            val hasUsbOrBt = discoveredDevices.any { it.transport != "LAN TCP/IP" }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasUsbOrBt) SignalGreen.copy(alpha = 0.12f) else AmberWarn.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, if (hasUsbOrBt) SignalGreen else AmberWarn)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (hasUsbOrBt) "Hardware físico detectado por Android" else copy.noHardwareConnected,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "ZY Antenna Lab nunca fabrica curvas S11/ROE falsas cuando no hay instrumento conectado.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                            } else {
                                onScanHardware()
                            }
                        }) {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Escanear BT/USB")
                        }
                        OutlinedButton(onClick = onPingDesktop) {
                            Icon(Icons.Filled.Lan, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Ping PC LAN")
                        }
                    }
                }
            }

            // Discovered Devices
            Text("Interfaces Detectadas / Configuradas", style = MaterialTheme.typography.titleMedium)
            discoveredDevices.forEach { dev ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = when {
                                    dev.transport.contains("USB") -> Icons.Filled.Usb
                                    dev.transport.contains("Bluetooth") -> Icons.Filled.Bluetooth
                                    else -> Icons.Filled.Lan
                                },
                                contentDescription = null,
                                tint = TechCyan
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text("${dev.transport} · ${dev.vendorOrMac}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(dev.protocolHint, style = MaterialTheme.typography.labelSmall, color = TechCyan)
                        if (dev.transport == "USB OTG") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!dev.hasPermission) {
                                    Button(onClick = { onRequestUsbPermission(dev.id) }) { Text("Autorizar USB") }
                                } else {
                                    Button(
                                        onClick = { onSendUsbCommand(dev.id, commandText) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                                    ) {
                                        Icon(Icons.Filled.Send, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Enviar Comando")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Instrument Command Console
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Consola de Protocolo (ASCII / SCPI / CDC)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        label = { Text("Comando (ej. info, scan 1700M 1900M 101, *IDN?)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = consoleOutput.ifBlank { "En espera de respuesta de hardware..." },
                        style = MaterialTheme.typography.labelMedium,
                        color = TechCyan
                    )
                }
            }

            // Documented Profiles by Manufacturer
            Text("Perfiles y Protocolos Documentados", style = MaterialTheme.typography.titleMedium)
            instrumentProfiles.forEach { prof ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${prof.manufacturer} — ${prof.model}", style = MaterialTheme.typography.titleMedium)
                        Text("Transporte: ${prof.transportType} | Baud: ${prof.baudRate} | Puerto: ${prof.defaultPort}", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                        Text(prof.protocolSpec, style = MaterialTheme.typography.bodyMedium)
                        Text(prof.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
