package com.lumpyskate.glidedeck.ui.screens

import android.content.Context
import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.view.inputmethod.InputMethodManager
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.OpenWith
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.model.ActiveModifiers
import com.lumpyskate.glidedeck.model.TrackpadConfig
import com.lumpyskate.glidedeck.ui.components.LiveKeyboardBar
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
    quickTypeFocusSignal: Int,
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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scope = rememberCoroutineScope()

    var tapHoldDragging by remember { mutableStateOf(false) }
    var leftHolding by remember { mutableStateOf(false) }
    var lastGesture by remember(config.tapHoldDrag) {
        mutableStateOf(
            if (config.tapHoldDrag) "Slide to move · Tap-then-hold to drag"
            else "Slide to move · Instant tap to click"
        )
    }
    var rippleOrigin by remember { mutableStateOf<Offset?>(null) }
    var rippleColor by remember { mutableStateOf(tokens.accent) }
    val rippleProgress = remember { Animatable(1f) }
    var lastTapUpAt by remember { mutableStateOf(0L) }
    var pendingTapJob by remember { mutableStateOf<Job?>(null) }
    var lastMultiTouchUpAt by remember { mutableStateOf(0L) }

    fun hideImeImmediately() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    LaunchedEffect(showQuickType) {
        if (!showQuickType) {
            hideImeImmediately()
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

    @Composable
    fun PairBanner() {
        if (!isConnected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                    .clickable { onOpenPair() }
                    .padding(horizontal = 14.dp, vertical = if (isLandscape) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Not paired yet — tap to connect your PC",
                    color = tokens.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Pair",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }

    @Composable
    fun QuickTypeDrawer() {
        AnimatedVisibility(visible = showQuickType) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(if (isLandscape) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiveKeyboardBar(
                        hint = "Type live — every key goes to PC…",
                        focusSignal = quickTypeFocusSignal,
                        autoOpenOnMount = true,
                        visible = showQuickType,
                        onLiveText = { chunk ->
                            onSendText(chunk)
                            lastGesture = "Typed: ${chunk.take(14)}"
                        },
                        onLiveKey = { k ->
                            onKey(k, ActiveModifiers())
                            lastGesture = "Key: $k"
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceElevated)
                            .border(1.dp, tokens.keyBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                hideImeImmediately()
                                onDismissQuickType()
                            },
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
    }

    @Composable
    fun TrackpadSurface(modifier: Modifier) {
        val padCorner = if (isLandscape) 20.dp else 24.dp
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(padCorner))
                .background(tokens.surface)
                .border(
                    width = if (tapHoldDragging || leftHolding) 1.5.dp else 1.dp,
                    color = if (tapHoldDragging || leftHolding) tokens.accent else tokens.border,
                    shape = RoundedCornerShape(padCorner)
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
                        var dragCleanedUp = false

                        val isQuickReTap = config.tapToClick &&
                            config.tapHoldDrag &&
                            !leftHolding &&
                            (startTime - lastTapUpAt) < 125L &&
                            pendingTapJob?.isActive == true
                        val isTapHoldDrag = isQuickReTap
                        if (isTapHoldDrag) {
                            pendingTapJob?.cancel()
                            pendingTapJob = null
                            tapHoldDragging = true
                            haptic(HapticFeedbackConstants.LONG_PRESS)
                            onClick("left", "down")
                            lastGesture = "Dragging…"
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (wasMultiTouch && !isTapHoldDrag) {
                                        lastMultiTouchUpAt = System.currentTimeMillis()
                                    }
                                    break
                                }

                                maxPointers = maxOf(maxPointers, pressed.size)
                                if (pressed.size >= 2 && !isTapHoldDrag) {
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
                                    val ch = pressed.firstOrNull { it.id == activePointerId } ?: pressed[0]
                                    prevTwoMid = null
                                    if (wasMultiTouch && !isTapHoldDrag) {
                                        prevPos = ch.position
                                        activePointerId = ch.id
                                        pressed.forEach { it.consume() }
                                    } else {
                                        val inCooldown = !isTapHoldDrag && (System.currentTimeMillis() - lastMultiTouchUpAt) < 140L
                                        if (ch.id != activePointerId || inCooldown) {
                                            activePointerId = ch.id
                                            prevPos = ch.position
                                            pressed.forEach { it.consume() }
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
                                            pressed.forEach { it.consume() }
                                        }
                                    }
                                }
                            }

                            val now = System.currentTimeMillis()
                            val elapsed = now - startTime
                            if (isTapHoldDrag) {
                                dragCleanedUp = true
                                tapHoldDragging = false
                                if (totalMoved < 16f && elapsed < 210L) {
                                    onClick("left", "up")
                                    haptic(HapticFeedbackConstants.LONG_PRESS)
                                    triggerRipple(startPos)
                                    onClick("left", "click")
                                    lastGesture = "Double click"
                                    lastTapUpAt = 0L
                                } else {
                                    onClick("left", "up")
                                    lastGesture = "Dropped"
                                    lastTapUpAt = 0L
                                }
                            } else if (config.tapToClick && !leftHolding && totalMoved < 18f && elapsed < 260L) {
                                if (maxPointers >= 3) {
                                    pendingTapJob?.cancel()
                                    pendingTapJob = null
                                    haptic(HapticFeedbackConstants.LONG_PRESS)
                                    triggerRipple(startPos, tokens.accent)
                                    onClick("middle", "click")
                                    lastGesture = "Middle click"
                                    lastTapUpAt = 0L
                                } else if (maxPointers == 2) {
                                    pendingTapJob?.cancel()
                                    pendingTapJob = null
                                    haptic(HapticFeedbackConstants.LONG_PRESS)
                                    triggerRipple(startPos, Color(0xFFF59E0B))
                                    onClick("right", "click")
                                    lastGesture = "Right click"
                                    lastTapUpAt = 0L
                                } else if (!config.tapHoldDrag) {
                                    pendingTapJob?.cancel()
                                    pendingTapJob = null
                                    val isDouble = (now - lastTapUpAt) < 340L
                                    lastTapUpAt = if (isDouble) 0L else now
                                    haptic(if (isDouble) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP)
                                    triggerRipple(startPos)
                                    onClick("left", "click")
                                    lastGesture = if (isDouble) "Double click" else "Left click"
                                } else {
                                    val hadRecentFiredTap = (now - lastTapUpAt) < 340L && pendingTapJob?.isActive != true
                                    if (hadRecentFiredTap) {
                                        haptic(HapticFeedbackConstants.LONG_PRESS)
                                        triggerRipple(startPos)
                                        onClick("left", "click")
                                        lastGesture = "Double click"
                                        lastTapUpAt = 0L
                                    } else {
                                        lastTapUpAt = now
                                        pendingTapJob?.cancel()
                                        pendingTapJob = scope.launch {
                                            delay(110L)
                                            haptic()
                                            triggerRipple(startPos)
                                            onClick("left", "click")
                                            lastGesture = "Left click"
                                        }
                                    }
                                }
                            }
                        } finally {
                            if (isTapHoldDrag && !dragCleanedUp) {
                                tapHoldDragging = false
                                onClick("left", "up")
                            }
                        }
                    }
                }
        ) {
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

            // Top gesture readout + Auto-popup + Keyboard toggle chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isLandscape) 12.dp else 14.dp, vertical = if (isLandscape) 10.dp else 14.dp),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                            .background(if (config.autoKeyboardOnFocus) tokens.accent.copy(alpha = 0.16f) else tokens.surfaceElevated)
                            .border(
                                1.dp,
                                if (config.autoKeyboardOnFocus) tokens.accent.copy(alpha = 0.6f) else tokens.keyBorder,
                                RoundedCornerShape(tokens.keyRadiusDp.dp)
                            )
                            .clickable {
                                haptic()
                                onToggleAutoKeyboard()
                            }
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (config.autoKeyboardOnFocus) "Auto" else "Manual",
                            color = if (config.autoKeyboardOnFocus) tokens.accent else tokens.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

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
                                if (showQuickType) {
                                    hideImeImmediately()
                                    onDismissQuickType()
                                } else {
                                    onOpenQuickType()
                                }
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
                    .padding(horizontal = if (isLandscape) 12.dp else 14.dp, vertical = if (isLandscape) 10.dp else 14.dp),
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
    }

    @Composable
    fun LeftHoldButton(modifier: Modifier) {
        Box(
            modifier = modifier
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
                        pendingTapJob?.cancel()
                        pendingTapJob = null
                        val pressTime = System.currentTimeMillis()
                        leftHolding = true
                        haptic()
                        onClick("left", "down")
                        lastGesture = "Holding Left · slide pad to drag"
                        var releasedCleanly = false
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.none { it.pressed }) break
                                ev.changes.forEach { it.consume() }
                            }
                            releasedCleanly = true
                            leftHolding = false
                            onClick("left", "up")
                            val heldMs = System.currentTimeMillis() - pressTime
                            lastGesture = if (heldMs > 120L) "Dropped" else "Left click"
                        } finally {
                            if (!releasedCleanly && leftHolding) {
                                leftHolding = false
                                onClick("left", "up")
                            }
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
    }

    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PairBanner()
                QuickTypeDrawer()
                TrackpadSurface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier
                    .width(108.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeftHoldButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.25f)
                )
                MouseKeyButton(
                    label = "Mid",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.75f),
                    muted = true
                ) {
                    haptic()
                    onClick("middle", "click")
                    lastGesture = "Middle click"
                }
                MouseKeyButton(
                    label = "Right Click",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.1f)
                ) {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    onClick("right", "click")
                    lastGesture = "Right click"
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PairBanner()
            QuickTypeDrawer()
            TrackpadSurface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            // Tactile Mouse Buttons Row (Left supports Hold-and-Drag)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LeftHoldButton(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                MouseKeyButton(
                    label = "Mid",
                    modifier = Modifier
                        .width(68.dp)
                        .fillMaxHeight(),
                    muted = true
                ) {
                    haptic()
                    onClick("middle", "click")
                    lastGesture = "Middle click"
                }
                MouseKeyButton(
                    label = "Right Click",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    onClick("right", "click")
                    lastGesture = "Right click"
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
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
