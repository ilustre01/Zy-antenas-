package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HardwareCapabilityItem
import com.example.core.ModuleOperationalState
import com.example.core.SystemAuditReport
import com.example.presentation.Routes
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HardwareCompatibilityScreen(
    audit: SystemAuditReport?,
    isAuditing: Boolean,
    onRunAudit: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (audit == null) onRunAudit()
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
                Text("Hardware Compatibility", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onRunAudit, modifier = Modifier.testTag("hw_compat_refresh_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Probar hardware", tint = TechCyan)
            }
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
                border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = TechCyan)
                        Text("Verificación Real de Hardware e Interfaces", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Comprueba en tiempo real los sensores internos de Android y los conectores compatibles para instrumentación RF externa (USB OTG, Bluetooth, LAN/SCPI). Sin hardware externo conectado, las lecturas instrumentales muestran estado real sin simular datos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunAudit,
                            enabled = !isAuditing,
                            modifier = Modifier.weight(1f).testTag("hw_compat_scan_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                        ) {
                            if (isAuditing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Probar Hardware", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(onClick = { onNavigate(Routes.RF_LAB) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Abrir Lab RF")
                        }
                    }
                }
            }

            if (audit != null) {
                val androidHw = audit.hardwareCapabilities.filter { !it.requiresExternalHardware }
                val externalHw = audit.hardwareCapabilities.filter { it.requiresExternalHardware }

                Text("1. Hardware Directo de Android", style = MaterialTheme.typography.titleMedium, color = TechCyan)
                androidHw.forEach { item ->
                    HardwareCapabilityCard(item)
                }

                Text("2. Hardware Externo e Instrumentación Compatible", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                externalHw.forEach { item ->
                    HardwareCapabilityCard(item)
                }
            }
        }
    }
}

@Composable
private fun HardwareCapabilityCard(item: HardwareCapabilityItem) {
    val accent = when {
        item.isReady -> SignalGreen
        item.requiresExternalHardware -> AmberWarn
        else -> CoralCritical
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = if (item.isReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text("${item.category} · ${item.connectionType}", style = MaterialTheme.typography.labelSmall, color = TechCyan)
            Text("Funciones: ${item.compatibleFunctions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Estado: ${item.statusText}", style = MaterialTheme.typography.labelMedium, color = accent)
            item.diagnosticError?.let { err ->
                Text("Requisito / Error: $err", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
            }
        }
    }
}

@Composable
fun SystemDiagnosticsScreen(
    audit: SystemAuditReport?,
    isAuditing: Boolean,
    onRunAudit: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (audit == null) onRunAudit()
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
                Text("System Diagnostics", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onRunAudit, modifier = Modifier.testTag("sys_diag_refresh_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Auditar sistema", tint = TechCyan)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onRunAudit,
                enabled = !isAuditing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sys_diag_run_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isAuditing) "Ejecutando auditoría..." else "Auditar Todos los Módulos", fontWeight = FontWeight.Bold)
            }

            if (audit != null) {
                val ts = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(audit.timestamp))
                Text("Última comprobación verificada: $ts", style = MaterialTheme.typography.labelSmall, color = TechCyan)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuditCountTile("Operativos", audit.operativeCount, SignalGreen, Modifier.weight(1f))
                    AuditCountTile("Permisos", audit.permissionPendingCount, AmberWarn, Modifier.weight(1f))
                    AuditCountTile("HW Externo", audit.externalHardwareNeededCount, ElectricBlue, Modifier.weight(1f))
                    AuditCountTile("Offline", audit.externalDisconnectedCount, CoralCritical, Modifier.weight(1f))
                }

                audit.moduleDiagnostics.forEach { mod ->
                    val (stateColor, stateIcon) = when (mod.state) {
                        ModuleOperationalState.OPERATIVE_ANDROID -> SignalGreen to Icons.Filled.CheckCircle
                        ModuleOperationalState.NEEDS_PERMISSION -> AmberWarn to Icons.Filled.Security
                        ModuleOperationalState.NEEDS_EXTERNAL_HW -> ElectricBlue to Icons.Filled.Build
                        ModuleOperationalState.EXTERNAL_DISCONNECTED -> AmberWarn to Icons.Filled.CloudOff
                        ModuleOperationalState.ERROR -> CoralCritical to Icons.Filled.Error
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, stateColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mod.moduleName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(stateIcon, contentDescription = null, tint = stateColor, modifier = Modifier.size(16.dp))
                                    Text(mod.state.labelEs, style = MaterialTheme.typography.labelSmall, color = stateColor, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("Ejecución: ${mod.executionScope}", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                            Text("Origen de datos: ${mod.outputClassification}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(mod.verificationDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Notas de Precisión y Arquitectura Offline", style = MaterialTheme.typography.titleSmall, color = TechCyan)
                        Text(
                            "• CALCULADO: Geometrías de antenas, λ, pérdidas coaxiales y cobertura multibanda provienen de fórmulas físicas documentadas.\n" +
                                "• SIMULADO: Curvas S11/ROE y diagramas polares locales son aproximaciones analíticas; para precisión MoM ejecute NEC-2 en PC o mida con VNA real.\n" +
                                "• MEDIDO: RSRP/RSRQ/SINR provienen exclusivamente de TelephonyManager o hardware externo conectado.\n" +
                                "• ACTIVACIÓN OFFLINE: El estado de prueba y desbloqueo se cifra con AES-GCM / Android Keystore y etiqueta HMAC local; al no usar servidor remoto, desinstalar la app o borrar sus datos reinicia el almacenamiento privado del dispositivo.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditCountTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
