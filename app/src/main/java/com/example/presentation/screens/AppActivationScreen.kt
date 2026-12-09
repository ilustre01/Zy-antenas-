package com.example.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.presentation.components.ZyLogoMark
import com.example.security.TrialActivationStatus
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import kotlinx.coroutines.delay

@Composable
fun AppActivationScreen(
    activationStatus: TrialActivationStatus,
    errorMessage: String?,
    onAttemptUnlock: (String) -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var localCooldownSec by remember(activationStatus.lockoutRemainingSeconds) {
        mutableLongStateOf(activationStatus.lockoutRemainingSeconds)
    }

    LaunchedEffect(activationStatus.lockoutRemainingSeconds) {
        localCooldownSec = activationStatus.lockoutRemainingSeconds
        while (localCooldownSec > 0L) {
            delay(1000L)
            localCooldownSec = (localCooldownSec - 1L).coerceAtLeast(0L)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "activation_pulse")
    val logoScale by pulseTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GraphiteDeep, Color(0xFF0A1D35), GraphiteDeep)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ZyLogoMark(
                size = 86.dp,
                modifier = Modifier.scale(logoScale)
            )

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append("ZY ANTENNA ")
                    }
                    withStyle(SpanStyle(color = TechCyan, fontWeight = FontWeight.Bold)) {
                        append("LAB")
                    }
                },
                style = MaterialTheme.typography.headlineMedium
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = ElectricBlue.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = TechCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "ACTIVACIÓN PERMANENTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TechCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GraphiteCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Tu período de prueba ha finalizado. Introduce tu PIN para desbloquear ZY ANTENNA LAB permanentemente",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            if (next.length <= 12 && next.all { it.isDigit() }) {
                                pinInput = next
                            }
                        },
                        label = { Text("PIN de desbloqueo") },
                        singleLine = true,
                        visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (localCooldownSec <= 0L && pinInput.isNotBlank()) {
                                    onAttemptUnlock(pinInput)
                                }
                            }
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPin = !showPin },
                                modifier = Modifier.testTag("activation_toggle_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPin) "Ocultar PIN" else "Mostrar PIN",
                                    tint = TechCyan
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TechCyan,
                            unfocusedBorderColor = Color(0xFF28466B),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = TechCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activation_pin_input")
                    )

                    AnimatedVisibility(
                        visible = !errorMessage.isNullOrBlank() || localCooldownSec > 0L,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = (if (localCooldownSec > 0L) AmberWarn else CoralCritical).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (localCooldownSec > 0L) AmberWarn else CoralCritical),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (localCooldownSec > 0L) {
                                    "Demasiados intentos incorrectos. Espere ${localCooldownSec}s antes de volver a intentar."
                                } else {
                                    errorMessage.orEmpty()
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (localCooldownSec > 0L) AmberWarn else CoralCritical,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("activation_error_text")
                            )
                        }
                    }

                    Button(
                        onClick = { onAttemptUnlock(pinInput) },
                        enabled = pinInput.isNotBlank() && localCooldownSec <= 0L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TechCyan,
                            contentColor = GraphiteDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("activation_unlock_button")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (localCooldownSec > 0L) "ESPERE ${localCooldownSec}s" else "DESBLOQUEAR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalGreen.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = SignalGreen, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Tus proyectos, mediciones y configuraciones locales permanecen intactos. Activación 100% offline.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD5E6F5)
                    )
                }
            }

            Text(
                text = "ID de instalación: ${activationStatus.installationId.take(8).uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B85A3)
            )
        }
    }
}
