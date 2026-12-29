package com.lumpyskate.glidedeck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.network.ConnectionStatus
import com.lumpyskate.glidedeck.network.SocketUiState
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens

@Composable
fun PairingDialog(
    initialUrl: String,
    initialCode: String,
    socketState: SocketUiState,
    onDismiss: () -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: () -> Unit
) {
    val tokens = LocalDeckTokens.current
    var wsUrl by rememberSaveable { mutableStateOf(initialUrl) }
    var code by rememberSaveable { mutableStateOf(initialCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Pair Computer", color = tokens.text, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (socketState.status == ConnectionStatus.CONNECTED) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(tokens.accent.copy(alpha = 0.14f))
                            .border(1.dp, tokens.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            "Connected · Room ${socketState.roomCode}",
                            color = tokens.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${socketState.hostCount} host(s) · ${socketState.latencyMs?.let { "${it}ms" } ?: "measuring…"}",
                            color = tokens.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                OutlinedTextField(
                    value = wsUrl,
                    onValueChange = { wsUrl = it },
                    label = { Text("Server WebSocket URL") },
                    supportingText = {
                        Text(
                            "Paste ws://<PC-IP>:8765 from GlideDeck Host (same Wi-Fi)",
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Pairing code (optional for Wi-Fi)") },
                    supportingText = {
                        Text(
                            "Leave blank for GlideDeckHost.exe. Only needed for wss:// relay rooms.",
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                socketState.error?.let {
                    Text(it, color = Color(0xFFFB7185), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = wsUrl.trim()
                    val cleanCode = code.filter { it.isDigit() }.take(6)
                    if ((trimmed.startsWith("ws://") || trimmed.startsWith("wss://")) &&
                        (!trimmed.startsWith("wss://") || cleanCode.length == 6)
                    ) {
                        onConnect(trimmed, cleanCode)
                        onDismiss()
                    } else {
                        onConnect(trimmed, cleanCode)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color(0xFF050507))
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            Row {
                if (socketState.status == ConnectionStatus.CONNECTED) {
                    TextButton(onClick = onDisconnect) { Text("Disconnect", color = Color(0xFFFB7185)) }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
