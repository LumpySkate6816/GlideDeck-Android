package com.lumpyskate.glidedeck.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.lumpyskate.glidedeck.model.TrackpadConfig
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun TrackpadScreen(
    config: TrackpadConfig,
    isConnected: Boolean,
    showQuickType: Boolean,
    onOpenQuickType: () -> Unit,
    onDismissQuickType: () -> Unit,
    onToggleAutoKeyboard: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onClick: (String, String) -> Unit,
    onScroll: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit,
    onSendText: (String) -> Unit,
    onKey: (String, ActiveModifiers) -> Unit,
    onOpenPair: () -> Unit
) {
    val tokens = LocalDeckTokens.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val quickTypeFocusRequester = remember { FocusRequester() }

    var dragLocked by remember { mutableStateOf(false) }
    var leftHolding by remember { mutableStateOf(false) }
    var lastGesture by remember { mutableStateOf("Slide to move · Two fingers to scroll") }
    var rippleOrigin by remember { mutableStateOf<Offset?>(null) }
    var rippleColor by remember { mutableStateOf(tokens.accent) }
    val rippleProgress = remember { Animatable(1f) }
    var lastTapTime by remember { mutableStateOf(0L) }
    var lastMultiTouchUpAt by remember { mutableStateOf(0L) }
    var quickText by remember { mutableStateOf("") }

    LaunchedEffect(showQuickType) {
        if (showQuickType) {
            delay(60L)
            runCatching { quickTypeFocusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }

    fun triggerRipple(pos: Offset, color: Color = tokens.accent) {
        rippleOrigin = pos
        rippleColor = color
        scope.launch {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, animationSpec = tween(420))
        }
    }

    fun haptic(type: Int = HapticFeedbackConstants.KEYBOARD_TAP) {
        if (tokens.hapticsEnabled) view.performHapticFeedback(type)
    }

    fun submitQuickText() {
        if (quickText.isNotEmpty()) {
            haptic(HapticFeedbackConstants.LONG_PRESS)
            onSendText(quickText)
            lastGesture = "Sent \"${quickText.take(16)}\""
            quickText = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isConnected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                    .clickable { onOpenPair() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Not paired yet — tap to connect your PC",
                    color = tokens.textMuted,
                    fontSize = 12.sp
                )
                Text(
                    text = "Pair",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Quick Type card (toggled via Keyboard button or auto-opened on Windows text field click)
        AnimatedVisibility(visible = showQuickType) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceElevated)
                            .border(1.dp, tokens.keyBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                quickTypeFocusRequester.requestFocus()
                                keyboardController?.show()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (quickText.isEmpty()) {
                            Text("Type text for PC…", color = tokens.textMuted, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = quickText,
                            onValueChange = { quickText = it },
                            singleLine = true,
                            textStyle = TextStyle(color = tokens.text, fontSize = 14.sp),
                            cursorBrush = SolidColor(tokens.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitQuickText() }),
                            modifier = Modifier
                                .fillMaxSize()
                                .focusRequester(quickTypeFocusRequester),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    inner()
                                }
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.accent)
                            .clickable { submitQuickText() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Send text",
                            tint = Color(0xFF050507),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceElevated)
                            .border(1.dp, tokens.keyBorder, RoundedCornerShape(12.dp))
                            .clickable { onDismissQuickType() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close keyboard",
                            tint = tokens.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickKeyChip("Enter", Icons.Rounded.KeyboardReturn, Modifier.weight(1f)) {
                        haptic()
                        onKey("Enter", ActiveModifiers())
                    }
                    QuickKeyChip("Bksp", Icons.Rounded.Backspace, Modifier.weight(1f)) {
                        haptic()
                        onKey("Backspace", ActiveModifiers())
                    }
                    QuickKeyChip("Esc", null, Modifier.weight(0.8f)) {
                        haptic()
                        onKey("Escape", ActiveModifiers())
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (config.autoKeyboardOnFocus) tokens.accent.copy(alpha = 0.16f) else tokens.surfaceElevated)
                            .border(
                                1.dp,
                                if (config.autoKeyboardOnFocus) tokens.accent.copy(alpha = 0.6f) else tokens.keyBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onToggleAutoKeyboard() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (config.autoKeyboardOnFocus) "Auto: On" else "Auto: Off",
                            color = if (config.autoKeyboardOnFocus) tokens.accent else tokens.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Main Trackpad + Edge Scroll Strip
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(tokens.surface)
                    .border(
                        width = if (dragLocked || leftHolding) 1.5.dp else 1.dp,
                        color = if (dragLocked || leftHolding) tokens.accent else tokens.border,
                        shape = RoundedCornerShape(24.dp)
                    )
                    .pointerInput(config) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val startPos = firstDown.position
                            val startTime = System.currentTimeMillis()
                            var activePointerId = firstDown.id
                            var prevPos = startPos
                            var prevTwoMid: Offset? = null
                            var wasMultiTouch = false
                            var totalMoved = 0f
                            var maxPointers = 1

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (wasMultiTouch) {
                                        lastMultiTouchUpAt = System.currentTimeMillis()
                                    }
                                    break
                                }

                                maxPointers = maxOf(maxPointers, pressed.size)
                                if (pressed.size >= 2) {
                                    wasMultiTouch = true
                                    val mid = (pressed[0].position + pressed[1].position) / 2f
                                    val zoom = event.calculateZoom()
                                    if (abs(zoom - 1f) > 0.045f) {
                                        onZoom((zoom - 1f) * 120f)
                                        lastGesture = if (zoom > 1f) "Zoom in" else "Zoom out"
                                    } else {
                                        val lastMid = prevTwoMid
                                        if (lastMid != null) {
                                            val rawDx = mid.x - lastMid.x
                                            val rawDy = mid.y - lastMid.y
                                            val stepDist = hypot(rawDx, rawDy)
                                            totalMoved += stepDist
                                            if (stepDist > 0.4f) {
                                                val dir = if (config.naturalScroll) -1f else 1f
                                                val sx = rawDx * config.scrollSpeed * dir * 0.36f
                                                val sy = rawDy * config.scrollSpeed * dir * 0.36f
                                                onScroll(sx, sy)
                                                lastGesture = "Scrolling"
                                            }
                                        }
                                    }
                                    prevTwoMid = mid
                                    prevPos = pressed[0].position
                                    activePointerId = pressed[0].id
                                    pressed.forEach { it.consume() }
                                } else {
                                    val ch = pressed[0]
                                    prevTwoMid = null
                                    if (wasMultiTouch) {
                                        // Prevent cursor teleport while one finger lingers after 2-finger gesture
                                        prevPos = ch.position
                                        activePointerId = ch.id
                                        ch.consume()
                                    } else {
                                        val inCooldown = (System.currentTimeMillis() - lastMultiTouchUpAt) < 140L
                                        if (ch.id != activePointerId || inCooldown) {
                                            activePointerId = ch.id
                                            prevPos = ch.position
                                            ch.consume()
                                        } else {
                                            val curr = ch.position
                                            val dx = curr.x - prevPos.x
                                            val dy = curr.y - prevPos.y
                                            prevPos = curr
                                            val dist = hypot(dx, dy)
                                            totalMoved += dist
                                            if (dist > 0.3f) {
                                                val accel = if (config.acceleration) (1f + dist * 0.03f).coerceAtMost(2.2f) else 1f
                                                onMove(dx * config.sensitivity * accel * 0.45f, dy * config.sensitivity * accel * 0.45f)
                                            }
                                            ch.consume()
                                        }
                                    }
                                }
                            }

                            val elapsed = System.currentTimeMillis() - startTime
                            if (config.tapToClick && totalMoved < 18f && elapsed < 260L) {
                                if (maxPointers >= 2) {
                                    haptic(HapticFeedbackConstants.LONG_PRESS)
                                    triggerRipple(startPos, Color(0xFFF59E0B))
                                    onClick("right", "click")
                                    lastGesture = "Right click"
                                } else {
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapTime < 280L) {
                                        haptic(HapticFeedbackConstants.LONG_PRESS)
                                        triggerRipple(startPos)
                                        onClick("left", "dblclick")
                                        lastGesture = "Double click"
                                        lastTapTime = 0L
                                    } else {
                                        haptic()
                                        triggerRipple(startPos)
                                        onClick("left", "click")
                                        lastGesture = "Left click"
                                        lastTapTime = now
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Etched OLED dot grid + ripple animation
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx()
                    var y = step
                    while (y < size.height) {
                        var x = step
                        while (x < size.width) {
                            drawCircle(
                                color = tokens.textMuted.copy(alpha = 0.14f),
                                radius = 1.4.dp.toPx(),
                                center = Offset(x, y)
                            )
                            x += step
                        }
                        y += step
                    }

                    val origin = rippleOrigin
                    if (origin != null && rippleProgress.value < 1f) {
                        val p = rippleProgress.value
                        val radius = (18.dp.toPx() + p * 74.dp.toPx())
                        drawCircle(
                            color = rippleColor.copy(alpha = (1f - p) * 0.25f),
                            radius = radius,
                            center = origin
                        )
                        drawCircle(
                            color = rippleColor.copy(alpha = (1f - p) * 0.75f),
                            radius = radius,
                            center = origin,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Top gesture readout + Keyboard & Drag Lock chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = lastGesture,
                        color = tokens.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                                .background(if (showQuickType) tokens.accent else tokens.surfaceElevated)
                                .border(
                                    1.dp,
                                    if (showQuickType) tokens.accent else tokens.keyBorder,
                                    RoundedCornerShape(tokens.keyRadiusDp.dp)
                                )
                                .clickable {
                                    haptic()
                                    if (showQuickType) onDismissQuickType() else onOpenQuickType()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Keyboard,
                                contentDescription = "Keyboard",
                                tint = if (showQuickType) Color(0xFF050507) else tokens.text,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Keys",
                                color = if (showQuickType) Color(0xFF050507) else tokens.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                                .background(if (dragLocked) tokens.accent else tokens.surfaceElevated)
                                .border(
                                    1.dp,
                                    if (dragLocked) tokens.accent else tokens.keyBorder,
                                    RoundedCornerShape(tokens.keyRadiusDp.dp)
                                )
                                .clickable {
                                    dragLocked = !dragLocked
                                    haptic(HapticFeedbackConstants.LONG_PRESS)
                                    onClick("left", if (dragLocked) "down" else "up")
                                    lastGesture = if (dragLocked) "Drag lock on · slide to drag" else "Drag released"
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (dragLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Drag lock",
                                tint = if (dragLocked) Color(0xFF050507) else tokens.text,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (dragLocked) "Dragging" else "Drag lock",
                                color = if (dragLocked) Color(0xFF050507) else tokens.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.OpenWith,
                    contentDescription = null,
                    tint = tokens.textMuted.copy(alpha = 0.28f),
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${"%.1f".format(config.sensitivity)}x speed",
                        color = tokens.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (config.naturalScroll) "Natural scroll" else "Classic scroll",
                        color = tokens.textMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Right-edge thumb scroll strip
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(18.dp))
                    .pointerInput(config) {
                        awaitEachGesture {
                            var lastY = awaitFirstDown().position.y
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.pressed } ?: break
                                val dy = ch.position.y - lastY
                                lastY = ch.position.y
                                val dir = if (config.naturalScroll) -1f else 1f
                                if (abs(dy) > 0.3f) {
                                    onScroll(0f, dy * config.scrollSpeed * dir * 0.65f)
                                    lastGesture = "Edge scroll"
                                }
                                ch.consume()
                            }
                        }
                    }
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.size(6.dp).background(tokens.textMuted.copy(alpha = 0.45f), CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(7) {
                        Box(modifier = Modifier.width(16.dp).height(2.dp).background(tokens.textMuted.copy(alpha = 0.3f), RoundedCornerShape(2.dp)))
                    }
                }
                Box(modifier = Modifier.size(6.dp).background(tokens.textMuted.copy(alpha = 0.45f), CircleShape))
            }
        }

        // Tactile Mouse Buttons Row (Left supports Hold-and-Drag)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                    .background(if (leftHolding) tokens.accent else tokens.surfaceElevated)
                    .border(
                        1.dp,
                        if (leftHolding) tokens.accent else tokens.keyBorder,
                        RoundedCornerShape(tokens.keyRadiusDp.dp)
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var engagedHold = false
                            val holdJob: Job = scope.launch {
                                delay(165L)
                                engagedHold = true
                                leftHolding = true
                                haptic(HapticFeedbackConstants.LONG_PRESS)
                                onClick("left", "down")
                                lastGesture = "Holding Left · slide pad to drag"
                            }
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.none { it.pressed }) break
                                ev.changes.forEach { it.consume() }
                            }
                            holdJob.cancel()
                            if (engagedHold || leftHolding) {
                                leftHolding = false
                                dragLocked = false
                                onClick("left", "up")
                                lastGesture = "Dropped"
                            } else if (dragLocked) {
                                dragLocked = false
                                haptic()
                                onClick("left", "up")
                                lastGesture = "Drag released"
                            } else {
                                haptic()
                                onClick("left", "click")
                                lastGesture = "Left click"
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (leftHolding) "Dragging…" else "Left Click",
                    color = if (leftHolding) Color(0xFF050507) else tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }

            MouseKeyButton("Mid", Modifier.width(68.dp), muted = true) {
                haptic()
                onClick("middle", "click")
                lastGesture = "Middle click"
            }
            MouseKeyButton("Right Click", Modifier.weight(1f)) {
                haptic(HapticFeedbackConstants.LONG_PRESS)
                onClick("right", "click")
                lastGesture = "Right click"
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun QuickKeyChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalDeckTokens.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tokens.surfaceElevated)
            .border(1.dp, tokens.keyBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = tokens.text, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(label, color = tokens.text, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MouseKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onClick: () -> Unit
) {
    val tokens = LocalDeckTokens.current
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
            .background(tokens.surfaceElevated)
            .border(1.dp, tokens.keyBorder, RoundedCornerShape(tokens.keyRadiusDp.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (muted) tokens.textMuted else tokens.text,
            fontSize = if (muted) 12.sp else 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
