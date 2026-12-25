package com.lumpyskate.glidedeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.model.ACCENT_SWATCHES
import com.lumpyskate.glidedeck.model.BorderStyle
import com.lumpyskate.glidedeck.model.THEME_PRESETS
import com.lumpyskate.glidedeck.model.ThemeConfig
import com.lumpyskate.glidedeck.model.TrackpadConfig
import com.lumpyskate.glidedeck.model.parseHexColor
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens

@Composable
fun ThemeScreen(
    theme: ThemeConfig,
    trackpad: TrackpadConfig,
    onChangeTheme: (ThemeConfig) -> Unit,
    onChangeTrackpad: (TrackpadConfig) -> Unit
) {
    val tokens = LocalDeckTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Key Preview
        SectionCard("Live Key Preview") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.bg)
                    .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(theme.keyRadiusDp.dp)).background(tokens.surfaceElevated).border(1.dp, tokens.keyBorder, RoundedCornerShape(theme.keyRadiusDp.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("Default", color = tokens.text, fontSize = 12.sp) }
                Box(
                    Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(theme.keyRadiusDp.dp)).background(tokens.accent.copy(alpha = 0.2f)).border(1.dp, tokens.accent.copy(alpha = 0.6f), RoundedCornerShape(theme.keyRadiusDp.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("Armed", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(theme.keyRadiusDp.dp)).background(tokens.accent),
                    contentAlignment = Alignment.Center
                ) { Text("Locked", color = Color(0xFF050507), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        // AMOLED Presets & Accents
        SectionCard("AMOLED & Palette") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                THEME_PRESETS.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { preset ->
                            val selected = theme.baseMode == preset.id
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) tokens.accent.copy(alpha = 0.14f) else tokens.surfaceElevated)
                                    .border(1.dp, if (selected) tokens.accent else tokens.border, RoundedCornerShape(14.dp))
                                    .clickable {
                                        onChangeTheme(theme.copy(baseMode = preset.id, backgroundHex = preset.backgroundHex, surfaceHex = preset.surfaceHex, accentHex = preset.accentHex))
                                    }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(16.dp).background(parseHexColor(preset.backgroundHex, Color.Black), CircleShape).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                                    Box(Modifier.size(12.dp).background(parseHexColor(preset.accentHex, tokens.accent), CircleShape))
                                }
                                Text(preset.label, color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Text("Accent color", color = tokens.textMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ACCENT_SWATCHES.forEach { hex ->
                        val active = theme.accentHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(parseHexColor(hex, tokens.accent), CircleShape)
                                .border(if (active) 2.5.dp else 0.dp, Color.White, CircleShape)
                                .clickable { onChangeTheme(theme.copy(accentHex = hex, baseMode = "custom")) }
                        )
                    }
                }
            }
        }

        // Key Shape & Haptics
        SectionCard("Keys & Haptics") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SliderRow("Key corner radius", "${theme.keyRadiusDp.toInt()}dp", theme.keyRadiusDp, 0f..24f) {
                    onChangeTheme(theme.copy(keyRadiusDp = it))
                }
                Text("Key border style", color = tokens.textMuted, fontSize = 11.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BorderStyle.entries.forEach { style ->
                        val selected = theme.borderStyle == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) tokens.accent.copy(alpha = 0.2f) else tokens.surfaceElevated)
                                .border(1.dp, if (selected) tokens.accent else tokens.keyBorder, RoundedCornerShape(10.dp))
                                .clickable { onChangeTheme(theme.copy(borderStyle = style)) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(style.label, color = if (selected) tokens.accent else tokens.textMuted, fontSize = 11.sp)
                        }
                    }
                }
                ToggleRow("Haptic vibration", theme.hapticsEnabled) {
                    onChangeTheme(theme.copy(hapticsEnabled = it))
                }
            }
        }

        // Trackpad Tuning
        SectionCard("Trackpad Tuning") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SliderRow("Pointer speed", "${"%.1f".format(trackpad.sensitivity)}x", trackpad.sensitivity, 0.5f..3.5f) {
                    onChangeTrackpad(trackpad.copy(sensitivity = it))
                }
                SliderRow("Scroll speed", "${"%.1f".format(trackpad.scrollSpeed)}x", trackpad.scrollSpeed, 0.5f..3.0f) {
                    onChangeTrackpad(trackpad.copy(scrollSpeed = it))
                }
                ToggleRow("Cursor acceleration", trackpad.acceleration) { onChangeTrackpad(trackpad.copy(acceleration = it)) }
                ToggleRow("Natural scroll", trackpad.naturalScroll) { onChangeTrackpad(trackpad.copy(naturalScroll = it)) }
                ToggleRow("Tap to click", trackpad.tapToClick) { onChangeTrackpad(trackpad.copy(tapToClick = it)) }
                ToggleRow("Auto-open keyboard on PC field", trackpad.autoKeyboardOnFocus) {
                    onChangeTrackpad(trackpad.copy(autoKeyboardOnFocus = it))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    val tokens = LocalDeckTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(tokens.surface)
            .border(1.dp, tokens.border, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun SliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    val tokens = LocalDeckTokens.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = tokens.textMuted, fontSize = 12.sp)
            Text(valueText, color = tokens.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent)
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val tokens = LocalDeckTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = tokens.text, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF050507), checkedTrackColor = tokens.accent)
        )
    }
}
