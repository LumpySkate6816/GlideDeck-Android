package com.lumpyskate.glidedeck.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.model.ActiveModifiers
import com.lumpyskate.glidedeck.model.DeckLayout
import com.lumpyskate.glidedeck.model.LatchState
import com.lumpyskate.glidedeck.model.MacroItem
import com.lumpyskate.glidedeck.model.ModifierKey
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens

private val ROW_NUM = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val ROW_Q = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val ROW_A = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val ROW_Z = listOf("z", "x", "c", "v", "b", "n", "m")
private val ROW_SYM_1 = listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")")
private val ROW_SYM_2 = listOf("-", "_", "=", "+", "[", "]", "{", "}", "\\", "|")
private val ROW_SYM_3 = listOf(";", ":", "'", "\"", ",", ".", "<", ">", "/")
private val FN_ROW = (1..12).map { "F$it" }

@Composable
fun KeyboardScreen(
    layout: DeckLayout,
    onKey: (String, ActiveModifiers) -> Unit,
    onSendText: (String) -> Unit,
    onRunMacro: (MacroItem) -> Unit,
    onToggleFunctionRow: () -> Unit,
    onToggleNavCluster: () -> Unit
) {
    val tokens = LocalDeckTokens.current
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val textFocusRequester = remember { FocusRequester() }

    val modStates = remember {
        mutableStateMapOf(
            ModifierKey.CTRL to LatchState.OFF,
            ModifierKey.ALT to LatchState.OFF,
            ModifierKey.META to LatchState.OFF,
            ModifierKey.SHIFT to LatchState.OFF
        )
    }
    val lastModTap = remember { mutableStateMapOf<ModifierKey, Long>() }
    var symbolLayer by remember { mutableStateOf(false) }
    var composeText by remember { mutableStateOf("") }
    var lastSent by remember { mutableStateOf("") }

    fun haptic(type: Int = HapticFeedbackConstants.KEYBOARD_TAP) {
        if (tokens.hapticsEnabled) view.performHapticFeedback(type)
    }

    fun submitComposeText() {
        if (composeText.isNotBlank()) {
            haptic(HapticFeedbackConstants.LONG_PRESS)
            onSendText(composeText)
            lastSent = "Sent \"${composeText.take(18)}\""
            composeText = ""
        }
    }

    fun currentModifiers() = ActiveModifiers(
        ctrl = modStates[ModifierKey.CTRL] != LatchState.OFF,
        alt = modStates[ModifierKey.ALT] != LatchState.OFF,
        meta = modStates[ModifierKey.META] != LatchState.OFF,
        shift = modStates[ModifierKey.SHIFT] != LatchState.OFF
    )

    fun toggleModifier(mod: ModifierKey) {
        val now = System.currentTimeMillis()
        val prevTap = lastModTap[mod] ?: 0L
        lastModTap[mod] = now
        val next = when (modStates[mod] ?: LatchState.OFF) {
            LatchState.OFF -> LatchState.ARMED
            LatchState.ARMED -> if (now - prevTap < 360L) LatchState.LOCKED else LatchState.OFF
            LatchState.LOCKED -> LatchState.OFF
        }
        modStates[mod] = next
        haptic(if (next == LatchState.LOCKED) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun emitKey(key: String) {
        val mods = currentModifiers()
        val effective = if (key.length == 1 && mods.shift) key.uppercase() else key
        haptic()
        onKey(effective, mods)
        lastSent = (mods.labels() + (if (effective == " ") "Space" else effective)).joinToString(" + ")

        ModifierKey.entries.forEach { mod ->
            if (modStates[mod] == LatchState.ARMED) {
                modStates[mod] = LatchState.OFF
            }
        }
    }

    val anyModActive = ModifierKey.entries.any { modStates[it] != LatchState.OFF }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Compose input bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(12.dp))
                    .clickable {
                        textFocusRequester.requestFocus()
                        keyboardController?.show()
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (composeText.isEmpty()) {
                    Text("Type or paste text to send…", color = tokens.textMuted, fontSize = 13.sp)
                }
                BasicTextField(
                    value = composeText,
                    onValueChange = { composeText = it },
                    singleLine = true,
                    textStyle = TextStyle(color = tokens.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(tokens.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitComposeText() }),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(textFocusRequester),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            innerTextField()
                        }
                    }
                )
            }
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.accent)
                    .clickable { submitComposeText() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send text", tint = Color(0xFF050507), modifier = Modifier.size(18.dp))
            }
        }

        // Row toggles + status readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TogglePill("F1–F12", layout.showFunctionRow, onToggleFunctionRow)
                TogglePill("Arrows", layout.showNavCluster, onToggleNavCluster)
            }
            Text(
                text = lastSent.ifEmpty { "Tap mod to arm · twice to lock" },
                color = tokens.textMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Quick macro strip
        if (layout.macros.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                layout.macros.take(4).forEach { macro ->
                    KeyCap(
                        modifier = Modifier.weight(1f).height(38.dp),
                        onClick = {
                            haptic(HapticFeedbackConstants.LONG_PRESS)
                            onRunMacro(macro)
                            lastSent = macro.label
                        }
                    ) {
                        Text(macro.label, color = tokens.text, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Stateful Modifier Latch Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ModifierKey.entries.forEach { mod ->
                val state = modStates[mod] ?: LatchState.OFF
                val bg = when (state) {
                    LatchState.LOCKED -> tokens.accent
                    LatchState.ARMED -> tokens.accent.copy(alpha = 0.18f)
                    LatchState.OFF -> tokens.surfaceElevated
                }
                val fg = when (state) {
                    LatchState.LOCKED -> Color(0xFF050507)
                    LatchState.ARMED -> tokens.accent
                    LatchState.OFF -> tokens.text
                }
                val bd = when (state) {
                    LatchState.LOCKED -> tokens.accent
                    LatchState.ARMED -> tokens.accent.copy(alpha = 0.5f)
                    LatchState.OFF -> tokens.keyBorder
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                        .background(bg)
                        .border(1.dp, bd, RoundedCornerShape(tokens.keyRadiusDp.dp))
                        .clickable { toggleModifier(mod) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(mod.label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(state.label, color = fg.copy(alpha = 0.8f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        AnimatedVisibility(visible = anyModActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chord armed: ${currentModifiers().labels().joinToString(" + ")} + …",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Clear",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        ModifierKey.entries.forEach { modStates[it] = LatchState.OFF }
                        haptic()
                    }
                )
            }
        }

        AnimatedVisibility(visible = layout.showFunctionRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FN_ROW.forEach { fn ->
                    KeyCap(
                        modifier = Modifier.width(46.dp).height(38.dp),
                        onClick = { emitKey(fn) }
                    ) {
                        Text(fn, color = tokens.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Bottom)
        ) {
            // Utility row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Escape" to "Esc", "Tab" to "Tab", "Home" to "Home", "End" to "End", "PageUp" to "PgUp", "Delete" to "Del").forEach { (k, label) ->
                    KeyCap(modifier = Modifier.weight(1f).height(38.dp), onClick = { emitKey(k) }) {
                        Text(label, color = tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Number / Sym 1
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (if (symbolLayer) ROW_SYM_1 else ROW_NUM).forEach { k ->
                    KeyCap(modifier = Modifier.weight(1f).height(44.dp), onClick = { emitKey(k) }) {
                        Text(k, color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Row 2
            val shiftOn = modStates[ModifierKey.SHIFT] != LatchState.OFF
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (if (symbolLayer) ROW_SYM_2 else ROW_Q).forEach { k ->
                    KeyCap(modifier = Modifier.weight(1f).height(48.dp), onClick = { emitKey(k) }) {
                        Text(if (!symbolLayer && shiftOn) k.uppercase() else k, color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Row 3
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (if (symbolLayer) ROW_SYM_3 else ROW_A).forEach { k ->
                    KeyCap(modifier = Modifier.weight(1f).height(48.dp), onClick = { emitKey(k) }) {
                        Text(if (!symbolLayer && shiftOn) k.uppercase() else k, color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Row 4
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                KeyCap(modifier = Modifier.weight(1.4f).height(48.dp), onClick = { symbolLayer = !symbolLayer; haptic() }) {
                    Text(if (symbolLayer) "ABC" else "SYM", color = tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                (if (symbolLayer) listOf("`", "~", "/", "?", ".", ",", ";") else ROW_Z).forEach { k ->
                    KeyCap(modifier = Modifier.weight(1f).height(48.dp), onClick = { emitKey(k) }) {
                        Text(if (!symbolLayer && shiftOn) k.uppercase() else k, color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
                KeyCap(modifier = Modifier.weight(1.4f).height(48.dp), onClick = { emitKey("Backspace") }) {
                    Icon(Icons.Rounded.Backspace, contentDescription = "Backspace", tint = tokens.text, modifier = Modifier.size(18.dp))
                }
            }

            // Bottom Space & Enter Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyCap(modifier = Modifier.weight(1f).height(48.dp), onClick = { emitKey(",") }) {
                    Text(",", color = tokens.text, fontSize = 16.sp)
                }
                KeyCap(modifier = Modifier.weight(2.8f).height(48.dp), onClick = { emitKey(" ") }) {
                    Text("Space", color = tokens.textMuted, fontSize = 12.sp)
                }
                KeyCap(modifier = Modifier.weight(1f).height(48.dp), onClick = { emitKey(".") }) {
                    Text(".", color = tokens.text, fontSize = 16.sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                        .background(tokens.accent)
                        .clickable { emitKey("Enter") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.KeyboardReturn, contentDescription = "Enter", tint = Color(0xFF050507), modifier = Modifier.size(20.dp))
                }
            }

            AnimatedVisibility(visible = layout.showNavCluster) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    KeyCap(Modifier.weight(1f).height(42.dp), { emitKey("ArrowLeft") }) {
                        Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Left", tint = tokens.text)
                    }
                    KeyCap(Modifier.weight(1f).height(42.dp), { emitKey("ArrowDown") }) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down", tint = tokens.text)
                    }
                    KeyCap(Modifier.weight(1f).height(42.dp), { emitKey("ArrowUp") }) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up", tint = tokens.text)
                    }
                    KeyCap(Modifier.weight(1f).height(42.dp), { emitKey("ArrowRight") }) {
                        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "Right", tint = tokens.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun TogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val tokens = LocalDeckTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) tokens.accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = if (active) tokens.accent else tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun KeyCap(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val tokens = LocalDeckTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "key_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
            .background(if (pressed) tokens.accent.copy(alpha = 0.18f) else tokens.surfaceElevated)
            .border(1.dp, if (pressed) tokens.accent.copy(alpha = 0.55f) else tokens.keyBorder, RoundedCornerShape(tokens.keyRadiusDp.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
