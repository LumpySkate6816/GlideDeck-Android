package com.lumpyskate.glidedeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.data.PreferencesStore
import com.lumpyskate.glidedeck.model.AppTab
import com.lumpyskate.glidedeck.model.DeckLayout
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

class MainActivity : ComponentActivity() {
    private val socketClient = RemoteSocketClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        socketClient.attachContext(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        val store = PreferencesStore(this)

        setContent {
            var theme by remember { mutableStateOf(store.loadTheme()) }
            var trackpad by remember { mutableStateOf(store.loadTrackpad()) }
            var layouts by remember { mutableStateOf(store.loadLayouts()) }
            var activeLayoutId by remember { mutableStateOf(layouts.firstOrNull()?.id ?: "default") }
            var serverUrl by remember { mutableStateOf(store.loadServerUrl()) }
            var roomCode by remember { mutableStateOf(store.loadRoomCode()) }

            GlideDeckTheme(config = theme) {
                GlideDeckApp(
                    socketClient = socketClient,
                    theme = theme,
                    trackpad = trackpad,
                    layouts = layouts,
                    activeLayoutId = activeLayoutId,
                    serverUrl = serverUrl,
                    roomCode = roomCode,
                    onChangeTheme = {
                        theme = it
                        store.saveTheme(it)
                    },
                    onChangeTrackpad = {
                        trackpad = it
                        store.saveTrackpad(it)
                    },
                    onSelectLayout = { activeLayoutId = it },
                    onUpdateLayouts = {
                        layouts = it
                        store.saveLayouts(it)
                    },
                    onConnect = { url, code ->
                        serverUrl = url
                        roomCode = code
                        store.saveServerUrl(url)
                        store.saveRoomCode(code)
                        socketClient.connect(url, code)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        socketClient.disconnect()
    }
}

@Composable
private fun GlideDeckApp(
    socketClient: RemoteSocketClient,
    theme: com.lumpyskate.glidedeck.model.ThemeConfig,
    trackpad: com.lumpyskate.glidedeck.model.TrackpadConfig,
    layouts: List<DeckLayout>,
    activeLayoutId: String,
    serverUrl: String,
    roomCode: String,
    onChangeTheme: (com.lumpyskate.glidedeck.model.ThemeConfig) -> Unit,
    onChangeTrackpad: (com.lumpyskate.glidedeck.model.TrackpadConfig) -> Unit,
    onSelectLayout: (String) -> Unit,
    onUpdateLayouts: (List<DeckLayout>) -> Unit,
    onConnect: (String, String) -> Unit
) {
    val tokens = LocalDeckTokens.current
    val socketState by socketClient.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(AppTab.TRACKPAD) }
    var showPairing by remember { mutableStateOf(false) }
    var showQuickType by remember { mutableStateOf(false) }
    var quickTypeFocusSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(trackpad.autoKeyboardOnFocus) {
        socketClient.hostFocusEvents.collect {
            if (trackpad.autoKeyboardOnFocus) {
                currentTab = AppTab.TRACKPAD
                showQuickType = true
                quickTypeFocusSignal++
            }
        }
    }

    val activeLayout = layouts.firstOrNull { it.id == activeLayoutId } ?: layouts.first()
    val isConnected = socketState.status == ConnectionStatus.CONNECTED

    fun toast(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = tokens.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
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
                        text = if (isConnected) socketState.roomCode else "Pair",
                        color = if (isConnected) tokens.accent else Color(0xFF050507),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = if (isConnected) FontFamily.Monospace else FontFamily.Default
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = tokens.bg,
                modifier = Modifier
                    .border(0.5.dp, tokens.border)
                    .navigationBarsPadding()
            ) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.TRACKPAD -> Icons.Rounded.TouchApp
                        AppTab.KEYBOARD -> Icons.Rounded.Keyboard
                        AppTab.MACROS -> Icons.Rounded.Apps
                        AppTab.SETTINGS -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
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
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                            showQuickType = true
                            quickTypeFocusSignal++
                        },
                        onDismissQuickType = { showQuickType = false },
                        onToggleAutoKeyboard = {
                            onChangeTrackpad(trackpad.copy(autoKeyboardOnFocus = !trackpad.autoKeyboardOnFocus))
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

    if (showPairing) {
        PairingDialog(
            initialUrl = serverUrl,
            initialCode = roomCode,
            socketState = socketState,
            onDismiss = { showPairing = false },
            onConnect = { url, code ->
                onConnect(url, code)
                toast("Connecting to room $code")
            },
            onDisconnect = {
                socketClient.disconnect()
                toast("Disconnected")
            }
        )
    }
}
