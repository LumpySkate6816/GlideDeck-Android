package com.lumpyskate.glidedeck.data

import android.content.Context
import com.lumpyskate.glidedeck.model.BorderStyle
import com.lumpyskate.glidedeck.model.DeckLayout
import com.lumpyskate.glidedeck.model.DefaultConfig
import com.lumpyskate.glidedeck.model.ThemeConfig
import com.lumpyskate.glidedeck.model.TrackpadConfig
import com.lumpyskate.glidedeck.model.layoutsFromJson
import com.lumpyskate.glidedeck.model.layoutsToJson

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("glidedeck_prefs", Context.MODE_PRIVATE)

    fun loadTheme(): ThemeConfig {
        val borderName = prefs.getString("theme_border", BorderStyle.HAIRLINE.name) ?: BorderStyle.HAIRLINE.name
        val border = runCatching { BorderStyle.valueOf(borderName) }.getOrDefault(BorderStyle.HAIRLINE)
        return ThemeConfig(
            baseMode = prefs.getString("theme_base", "amoled") ?: "amoled",
            backgroundHex = prefs.getString("theme_bg", "#000000") ?: "#000000",
            surfaceHex = prefs.getString("theme_surface", "#0E0E11") ?: "#0E0E11",
            accentHex = prefs.getString("theme_accent", "#38BDF8") ?: "#38BDF8",
            keyRadiusDp = prefs.getFloat("theme_radius", 12f),
            borderStyle = border,
            keyGlow = prefs.getFloat("theme_glow", 0.3f),
            hapticsEnabled = prefs.getBoolean("theme_haptics", true)
        )
    }

    fun saveTheme(theme: ThemeConfig) {
        prefs.edit()
            .putString("theme_base", theme.baseMode)
            .putString("theme_bg", theme.backgroundHex)
            .putString("theme_surface", theme.surfaceHex)
            .putString("theme_accent", theme.accentHex)
            .putFloat("theme_radius", theme.keyRadiusDp)
            .putString("theme_border", theme.borderStyle.name)
            .putFloat("theme_glow", theme.keyGlow)
            .putBoolean("theme_haptics", theme.hapticsEnabled)
            .apply()
    }

    fun loadTrackpad(): TrackpadConfig = TrackpadConfig(
        sensitivity = prefs.getFloat("tp_sens", 1.6f),
        scrollSpeed = prefs.getFloat("tp_scroll", 1.2f),
        acceleration = prefs.getBoolean("tp_accel", true),
        naturalScroll = prefs.getBoolean("tp_natural", true),
        tapToClick = prefs.getBoolean("tp_tap", true),
        tapHoldDrag = prefs.getBoolean("tp_tap_drag", true),
        autoKeyboardOnFocus = prefs.getBoolean("tp_auto_kbd", true),
        keepScreenOn = prefs.getBoolean("tp_keep_awake", true),
        autoConnect = prefs.getBoolean("tp_auto_connect", true)
    )

    fun saveTrackpad(config: TrackpadConfig) {
        prefs.edit()
            .putFloat("tp_sens", config.sensitivity)
            .putFloat("tp_scroll", config.scrollSpeed)
            .putBoolean("tp_accel", config.acceleration)
            .putBoolean("tp_natural", config.naturalScroll)
            .putBoolean("tp_tap", config.tapToClick)
            .putBoolean("tp_tap_drag", config.tapHoldDrag)
            .putBoolean("tp_auto_kbd", config.autoKeyboardOnFocus)
            .putBoolean("tp_keep_awake", config.keepScreenOn)
            .putBoolean("tp_auto_connect", config.autoConnect)
            .apply()
    }

    fun loadLayouts(): List<DeckLayout> = layoutsFromJson(prefs.getString("layouts_json", null))

    fun saveLayouts(layouts: List<DeckLayout>) {
        prefs.edit().putString("layouts_json", layoutsToJson(layouts)).apply()
    }

    fun loadServerUrl(): String =
        prefs.getString("ws_url", DefaultConfig.DEFAULT_WS_URL) ?: DefaultConfig.DEFAULT_WS_URL

    fun saveServerUrl(url: String) {
        prefs.edit().putString("ws_url", url.trim()).apply()
    }

    fun loadRoomCode(): String =
        prefs.getString("room_code", DefaultConfig.DEFAULT_ROOM_CODE) ?: DefaultConfig.DEFAULT_ROOM_CODE

    fun saveRoomCode(code: String) {
        prefs.edit().putString("room_code", code.filter { it.isDigit() }.take(6)).apply()
    }
}
