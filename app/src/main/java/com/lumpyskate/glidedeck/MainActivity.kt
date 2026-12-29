package com.lumpyskate.glidedeck

import android.app.Application
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import com.lumpyskate.glidedeck.data.PreferencesStore
import com.lumpyskate.glidedeck.model.AppTab
import com.lumpyskate.glidedeck.model.DeckLayout
import com.lumpyskate.glidedeck.model.ThemeConfig
import com.lumpyskate.glidedeck.model.TrackpadConfig
import com.lumpyskate.glidedeck.network.ConnectionStatus
import com.lumpyskate.glidedeck.network.RemoteSocketClient
import com.lumpyskate.glidedeck.ui.components.PairingDialog
import com.lumpyskate.glidedeck.ui.screens.KeyboardScreen
import com.lumpyskate.glidedeck.ui.screens.MacrosScreen
import com.lumpyskate.glidedeck.ui.screens.SettingsScreen
import com.lumpyskate.glidedeck.ui.screens.TrackpadScreen
import com.lumpyskate.glidedeck.ui.theme.GlideDeckTheme
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

class DeckViewModel(application: Application) : AndroidViewModel(application) {
    private val store = PreferencesStore(application)
    val socketClient = RemoteSocketClient().apply {
        attachContext(application)
    }

    var theme by mutableStateOf(store.loadTheme())
        private set
    var trackpad by mutableStateOf(store.loadTrackpad())
        private set
    var layouts by mutableStateOf(store.loadLayouts())
        private set
    var activeLayoutId by mutableStateOf(layouts.firstOrNull()?.id ?: "default")
        private set
    var serverUrl by mutableStateOf(store.loadServerUrl())
        private set
    var roomCode by mutableStateOf(store.loadRoomCode())
        private set

    init {
        if (trackpad.autoConnect && serverUrl.startsWith("ws://")) {
            socketClient.connect(serverUrl, roomCode)
        }
    }

    fun updateTheme(next: ThemeConfig) {
        theme = next
        store.saveTheme(next)
    }

    fun updateTrackpad(next: TrackpadConfig) {
        trackpad = next
        store.saveTrackpad(next)
    }

    fun selectLayout(id: String) {
        activeLayoutId = id
    }

    fun updateLayouts(next: List<DeckLayout>) {
        layouts = next
        store.saveLayouts(next)
    }

    fun connect(url: String, code: String) {
        serverUrl = url
        roomCode = code
        store.saveServerUrl(url)
        store.saveRoomCode(code)
        socketClient.connect(url, code)
    }

    override fun onCleared() {
        super.onCleared()
        socketClient.disconnect()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        val viewModel = ViewModelProvider(this)[DeckViewModel::class.java]

        setContent {
            DisposableEffect(viewModel.trackpad.keepScreenOn) {
                if (viewModel.trackpad.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose { }
            }

            GlideDeckTheme(config = viewModel.theme) {
                GlideDeckApp(
                    socketClient = viewModel.socketClient,
                    theme = viewModel.theme,
                    trackpad = viewModel.trackpad,
                    layouts = viewModel.layouts,
                    activeLayoutId = viewModel.activeLayoutId,
                    serverUrl = viewModel.serverUrl,
                    roomCode = viewModel.roomCode,
                    onChangeTheme = viewModel::updateTheme,
                    onChangeTrackpad = viewModel::updateTrackpad,
                    onSelectLayout = viewModel::selectLayout,
                    onUpdateLayouts = viewModel::updateLayouts,
                    onConnect = viewModel::connect
                )
            }
        }
    }
}

@Composable
private fun GlideDeckApp(
    socketClient: RemoteSocketClient,
    theme: ThemeConfig,
    trackpad: TrackpadConfig,
    layouts: List<DeckLayout>,
    activeLayoutId: String,
    serverUrl: String,
    roomCode: String,
    onChangeTheme: (ThemeConfig) -> Unit,
    onChangeTrackpad: (TrackpadConfig) -> Unit,
    onSelectLayout: (String) -> Unit,
    onUpdateLayouts: (List<DeckLayout>) -> Unit,
    onConnect: (String, String) -> Unit
) {
    val tokens = LocalDeckTokens.current
    val socketState by socketClient.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var currentTab by rememberSaveable { mutableStateOf(AppTab.TRACKPAD) }
    var showPairing by rememberSaveable { mutableStateOf(false) }
    var showQuickType by rememberSaveable { mutableStateOf(false) }
    var quickTypeFocusSignal by remember { mutableIntStateOf(0) }
    var suppressAutoFocusUntilMs by remember { mutableLongStateOf(0L) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    fun dismissQuickTypeNow() {
        showQuickType = false
        suppressAutoFocusUntilMs = System.currentTimeMillis() + 5000L
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    LaunchedEffect(currentTab) {
        if (currentTab != AppTab.TRACKPAD) {
            showQuickType = false
        }
        if (currentTab == AppTab.MACROS || currentTab == AppTab.SETTINGS) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    LaunchedEffect(trackpad.autoKeyboardOnFocus) {
        socketClient.hostFocusEvents.collect {
            if (trackpad.autoKeyboardOnFocus && System.currentTimeMillis() >= suppressAutoFocusUntilMs) {
                currentTab = AppTab.TRACKPAD
                showQuickType = true
                quickTypeFocusSignal++
            }
        }
    }

    PredictiveBackHandler(enabled = currentTab != AppTab.TRACKPAD) { progress ->
        try {
            progress.collect { backEvent ->
                backProgress = backEvent.progress
                backSwipeEdge = backEvent.swipeEdge
            }
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            currentTab = AppTab.TRACKPAD
        } catch (_: CancellationException) {
            // User cancelled system back gesture
        } finally {
            backProgress = 0f
        }
    }

    PredictiveBackHandler(enabled = currentTab == AppTab.TRACKPAD && showQuickType) { progress ->
        try {
            progress.collect { backEvent ->
                backProgress = backEvent.progress
                backSwipeEdge = backEvent.swipeEdge
            }
            dismissQuickTypeNow()
        } catch (_: CancellationException) {
            // User cancelled system back gesture
        } finally {
            backProgress = 0f
        }
    }

    val activeLayout = layouts.firstOrNull { it.id == activeLayoutId } ?: layouts.first()
    val isConnected = socketState.status == ConnectionStatus.CONNECTED
    val connectedPillText = remember(isConnected, socketState.roomCode, socketState.latencyMs) {
        if (!isConnected) {
            "Pair"
        } else {
            val base = socketState.roomCode.ifBlank { "LAN" }
            val ping = socketState.latencyMs?.let { " · ${it}ms" } ?: ""
            "$base$ping"
        }
    }

    fun toast(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun tabIcon(tab: AppTab) = when (tab) {
        AppTab.TRACKPAD -> Icons.Rounded.TouchApp
        AppTab.KEYBOARD -> Icons.Rounded.Keyboard
        AppTab.MACROS -> Icons.Rounded.Apps
        AppTab.SETTINGS -> Icons.Rounded.Settings
    }

    @Composable
    fun MainDeckContent(modifier: Modifier) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    if (backProgress > 0f) {
                        val s = 1f - (backProgress * 0.08f)
                        scaleX = s
                        scaleY = s
                        alpha = 1f - (backProgress * 0.14f)
                        val dir = if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        translationX = dir * backProgress * 28f
                    }
                }
                .clip(RoundedCornerShape((backProgress * 28f).dp))
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 18 }) togetherWith fadeOut(tween(140))
                },
                label = "tab_transition"
            ) { tab ->
                when (tab) {
                    AppTab.TRACKPAD -> TrackpadScreen(
                        config = trackpad,
                        isConnected = isConnected,
                        showQuickType = showQuickType,
                        quickTypeFocusSignal = quickTypeFocusSignal,
                        onOpenQuickType = {
                            suppressAutoFocusUntilMs = 0L
                            showQuickType = true
                            quickTypeFocusSignal++
                        },
                        onDismissQuickType = { dismissQuickTypeNow() },
                        onToggleAutoKeyboard = {
                            val nextAuto = !trackpad.autoKeyboardOnFocus
                            onChangeTrackpad(trackpad.copy(autoKeyboardOnFocus = nextAuto))
                            if (!nextAuto) {
                                dismissQuickTypeNow()
                            }
                        },
                        onMove = socketClient::sendMove,
                        onClick = socketClient::sendClick,
                        onScroll = socketClient::sendScroll,
                        onZoom = socketClient::sendZoom,
                        onSendText = socketClient::sendText,
                        onKey = socketClient::sendKey,
                        onOpenPair = { showPairing = true }
                    )

                    AppTab.KEYBOARD -> KeyboardScreen(
                        layout = activeLayout,
                        onKey = socketClient::sendKey,
                        onSendText = socketClient::sendText,
                        onRunMacro = { macro ->
                            socketClient.sendMacro(macro)
                            toast("Sent: ${macro.label}")
                        },
                        onToggleFunctionRow = {
                            onUpdateLayouts(layouts.map {
                                if (it.id == activeLayout.id) it.copy(showFunctionRow = !it.showFunctionRow) else it
                            })
                        },
                        onToggleNavCluster = {
                            onUpdateLayouts(layouts.map {
                                if (it.id == activeLayout.id) it.copy(showNavCluster = !it.showNavCluster) else it
                            })
                        }
                    )

                    AppTab.MACROS -> MacrosScreen(
                        layouts = layouts,
                        activeLayout = activeLayout,
                        onSelectLayout = onSelectLayout,
                        onCreateLayout = { name ->
                            val newLayout = DeckLayout(
                                id = "layout_${UUID.randomUUID().toString().take(8)}",
                                name = name,
                                macros = emptyList()
                            )
                            onUpdateLayouts(layouts + newLayout)
                            onSelectLayout(newLayout.id)
                            toast("Created \"$name\"")
                        },
                        onUpdateLayout = { updated ->
                            onUpdateLayouts(layouts.map { if (it.id == updated.id) updated else it })
                        },
                        onDeleteLayout = { id ->
                            if (layouts.size > 1) {
                                val next = layouts.filterNot { it.id == id }
                                onUpdateLayouts(next)
                                onSelectLayout(next.first().id)
                                toast("Layout deleted")
                            }
                        },
                        onRunMacro = { macro ->
                            socketClient.sendMacro(macro)
                            toast("Sent: ${macro.label}")
                        }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        theme = theme,
                        trackpad = trackpad,
                        onChangeTheme = onChangeTheme,
                        onChangeTrackpad = onChangeTrackpad
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = tokens.bg,
        contentWindowInsets = if (isLandscape) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.bg)
                        .statusBarsPadding()
                        .height(54.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "GlideDeck",
                        color = tokens.text,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isConnected) tokens.accent.copy(alpha = 0.16f) else tokens.accent)
                            .border(1.dp, if (isConnected) tokens.accent.copy(alpha = 0.5f) else tokens.accent, RoundedCornerShape(12.dp))
                            .clickable { showPairing = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Pair",
                            tint = if (isConnected) tokens.accent else Color(0xFF050507),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = connectedPillText,
                            color = if (isConnected) tokens.accent else Color(0xFF050507),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (isConnected) FontFamily.Monospace else FontFamily.Default
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (!isLandscape) {
                Column(modifier = Modifier.background(tokens.bg)) {
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    NavigationBar(containerColor = tokens.bg) {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tokens.accent,
                                    selectedTextColor = tokens.accent,
                                    unselectedIconColor = tokens.textMuted,
                                    unselectedTextColor = tokens.textMuted,
                                    indicatorColor = tokens.accent.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    val railStatusText = if (!isConnected) {
                        "Pair"
                    } else {
                        socketState.latencyMs?.let { "${it}ms" } ?: socketState.roomCode.ifBlank { "LAN" }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isConnected) tokens.accent.copy(alpha = 0.16f) else tokens.accent)
                            .border(
                                1.dp,
                                if (isConnected) tokens.accent.copy(alpha = 0.5f) else tokens.accent,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { showPairing = true }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Pair",
                            tint = if (isConnected) tokens.accent else Color(0xFF050507),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = railStatusText,
                            color = if (isConnected) tokens.accent else Color(0xFF050507),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (isConnected) FontFamily.Monospace else FontFamily.Default,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { currentTab = tab }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) tokens.accent.copy(alpha = 0.16f) else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tab.label,
                                        tint = if (selected) tokens.accent else tokens.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = tab.label,
                                    color = if (selected) tokens.accent else tokens.textMuted,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }

                VerticalDivider(
                    thickness = 0.5.dp,
                    color = tokens.border
                )

                MainDeckContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            MainDeckContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }

    if (showPairing) {
        PairingDialog(
            initialUrl = serverUrl,
            initialCode = roomCode,
            socketState = socketState,
            onDismiss = { showPairing = false },
            onConnect = { url, code ->
                onConnect(url, code)
                toast(if (code.isBlank()) "Connecting to PC…" else "Connecting to room $code")
            },
            onDisconnect = {
                socketClient.disconnect()
                toast("Disconnected")
            }
        )
    }
}
