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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai_engineer.AiEngineeringResponse
import com.example.ai_engineer.OptimizationResult
import com.example.core.LocalAppCopy
import com.example.domain.AntennaDesignSpec
import com.example.presentation.components.InteractiveAntenna3DViewport
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan

@Composable
fun AiEngineerScreen(
    messages: List<AiEngineeringResponse>,
    optimization: OptimizationResult?,
    onAsk: (String) -> Unit,
    onOptimize: () -> Unit,
    onApplyDesign: (AntennaDesignSpec) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var queryText by remember { mutableStateOf("") }
    var detailMessage by remember { mutableStateOf<AiEngineeringResponse?>(null) }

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
                Text(copy.moduleAi, style = MaterialTheme.typography.titleLarge)
            }
            OutlinedButton(
                onClick = onOptimize,
                modifier = Modifier.testTag("ai_optimize_button")
            ) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = TechCyan)
                Spacer(Modifier.width(4.dp))
                Text("Optimizar")
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "¿Cómo mejorar la señal en zona rural?",
                "Analizar pérdidas del cable coaxial",
                "Cobertura multibanda 5G n78 y LTE",
                "Auditar diseño activo"
            ).forEach { prompt ->
                AssistChip(
                    onClick = { onAsk(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (optimization != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalGreen.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, SignalGreen)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Resultado del Optimizador Paramétrico Offline", style = MaterialTheme.typography.titleMedium, color = SignalGreen)
                            Text(
                                "Ganancia: ${optimization.baselineGainDbi} → ${optimization.optimizedGainDbi} dBi | ROE mín: ${optimization.baselineVswr}:1 → ${optimization.optimizedVswr}:1",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(optimization.rationaleEs, style = MaterialTheme.typography.bodyMedium)
                            Button(
                                onClick = { onApplyDesign(optimization.optimizedSpec) },
                                colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) {
                                Text("Aplicar Diseño Optimizado", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(messages) { msg ->
                // User bubble
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElectricBlue.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Text(msg.query, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(6.dp))
                // AI Engineer response bubble matching reference UI
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = TechCyan, modifier = Modifier.padding(top = 6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(msg.summary, style = MaterialTheme.typography.bodyLarge)
                            Text("Confianza técnica: ${msg.nivelConfianzaPct}% (100% Offline)", style = MaterialTheme.typography.labelSmall, color = TechCyan)
                            if (msg.recommendedDesign != null) {
                                InteractiveAntenna3DViewport(
                                    spec = msg.recommendedDesign,
                                    yawDeg = 35f,
                                    pitchDeg = 18f,
                                    zoom = 1.0f,
                                    onRotateDelta = { _, _ -> },
                                    showDimensions = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(115.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { detailMessage = msg }) {
                                    Text("Ver Detalles")
                                }
                                if (msg.recommendedDesign != null) {
                                    Button(
                                        onClick = { onApplyDesign(msg.recommendedDesign) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                                    ) {
                                        Text("Cargar Diseño")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(6.dp)) }
        }

        // Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    placeholder = { Text("Escribe tu consulta técnica...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_query_input")
                )
                IconButton(
                    onClick = {
                        if (queryText.isNotBlank()) {
                            onAsk(queryText)
                            queryText = ""
                        }
                    },
                    modifier = Modifier.testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar consulta", tint = TechCyan)
                }
            }
        }
    }

    detailMessage?.let { d ->
        AlertDialog(
            onDismissRequest = { detailMessage = null },
            title = { Text("Justificación de Ingeniería (Offline)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Datos utilizados:", fontWeight = FontWeight.Bold, color = TechCyan)
                    d.datosUtilizados.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Cálculos:", fontWeight = FontWeight.Bold, color = TechCyan)
                    d.calculos.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Suposiciones:", fontWeight = FontWeight.Bold, color = TechCyan)
                    d.suposiciones.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Resultado esperado:", fontWeight = FontWeight.Bold, color = TechCyan)
                    Text(d.resultadoEsperado, style = MaterialTheme.typography.bodyMedium)
                    Text("Método de verificación:", fontWeight = FontWeight.Bold, color = TechCyan)
                    Text(d.metodoVerificacion, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { detailMessage = null }) { Text("Cerrar") } }
        )
    }
}
