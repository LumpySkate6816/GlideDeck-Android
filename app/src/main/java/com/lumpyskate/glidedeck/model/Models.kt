package com.lumpyskate.glidedeck.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

object DefaultConfig {
    const val DEFAULT_WS_URL = "ws://192.168.1.100:8765"
    const val DEFAULT_ROOM_CODE = "357655"
}

enum class AppTab(val label: String) {
    TRACKPAD("Trackpad"),
    KEYBOARD("Keyboard"),
    MACROS("Macros"),
    SETTINGS("Settings")
}

enum class ModifierKey(val label: String) {
    CTRL("Ctrl"),
    ALT("Alt"),
    META("Cmd"),
    SHIFT("Shift")
}

enum class LatchState(val label: String) {
    OFF("Off"),
    ARMED("Armed"),
    LOCKED("Locked")
}

enum class BorderStyle(val label: String) {
    HAIRLINE("Hairline"),
    CRISP("Crisp"),
    ACCENT("Accent"),
    NONE("None")
}

data class ActiveModifiers(
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ctrl", ctrl)
        put("alt", alt)
        put("meta", meta)
        put("shift", shift)
    }

    fun labels(): List<String> = buildList {
        if (ctrl) add("Ctrl")
        if (alt) add("Alt")
        if (meta) add("Cmd")
        if (shift) add("Shift")
    }
}

data class ThemeConfig(
    val baseMode: String = "amoled",
    val backgroundHex: String = "#000000",
    val surfaceHex: String = "#0E0E11",
    val accentHex: String = "#38BDF8",
    val keyRadiusDp: Float = 12f,
    val borderStyle: BorderStyle = BorderStyle.HAIRLINE,
    val keyGlow: Float = 0.3f,
    val hapticsEnabled: Boolean = true
) {
    val backgroundColor: Color get() = parseHexColor(backgroundHex, Color.Black)
    val surfaceColor: Color get() = parseHexColor(surfaceHex, Color(0xFF0E0E11))
    val accentColor: Color get() = parseHexColor(accentHex, Color(0xFF38BDF8))
    val isLight: Boolean get() {
        val c = backgroundColor
        return (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) > 0.62f
    }
}

data class TrackpadConfig(
    val sensitivity: Float = 1.6f,
    val scrollSpeed: Float = 1.2f,
    val acceleration: Boolean = true,
    val naturalScroll: Boolean = true,
    val tapToClick: Boolean = true,
    val tapHoldDrag: Boolean = true,
    val autoKeyboardOnFocus: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoConnect: Boolean = true
)

data class ThemePreset(
    val id: String,
    val label: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val accentHex: String
)

val THEME_PRESETS = listOf(
    ThemePreset("amoled", "AMOLED Black", "#000000", "#0E0E11", "#38BDF8"),
    ThemePreset("carbon", "Carbon Matte", "#09090B", "#141418", "#F59E0B"),
    ThemePreset("graphite", "Graphite", "#121216", "#1C1C22", "#10B981"),
    ThemePreset("light", "Studio Light", "#F4F5F7", "#FFFFFF", "#0284C7")
)

val ACCENT_SWATCHES = listOf(
    "#38BDF8",
    "#F59E0B",
    "#10B981",
    "#FB7185",
    "#818CF8",
    "#E4E4E7"
)

data class MacroStep(
    val kind: String, // "chord", "key", "text", "delay"
    val key: String = "",
    val value: String = "",
    val modifiers: ActiveModifiers = ActiveModifiers(),
    val delayMs: Int = 120
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("kind", kind)
        if (key.isNotEmpty()) put("key", key)
        if (value.isNotEmpty()) put("value", value)
        if (kind == "chord" || kind == "key") put("modifiers", modifiers.toJson())
        if (kind == "delay") put("delayMs", delayMs)
    }

    fun summary(): String = when (kind) {
        "delay" -> "${delayMs}ms"
        "text" -> "\"${value.take(14)}\""
        else -> (modifiers.labels() + (if (key == " ") "Space" else key.uppercase())).joinToString("+")
    }
}

data class MacroItem(
    val id: String,
    val label: String,
    val accentHex: String = "",
    val steps: List<MacroStep>
) {
    fun summary(): String = steps.take(3).joinToString(" → ") { it.summary() }
}

data class DeckLayout(
    val id: String,
    val name: String,
    val showFunctionRow: Boolean = false,
    val showNavCluster: Boolean = true,
    val macros: List<MacroItem>
)

fun starterLayouts(): List<DeckLayout> = listOf(
    DeckLayout(
        id = "default",
        name = "Everyday",
        showFunctionRow = false,
        showNavCluster = true,
        macros = listOf(
            MacroItem("copy", "Copy", "", listOf(MacroStep("chord", key = "c", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("paste", "Paste", "", listOf(MacroStep("chord", key = "v", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("undo", "Undo", "", listOf(MacroStep("chord", key = "z", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("redo", "Redo", "", listOf(MacroStep("chord", key = "z", modifiers = ActiveModifiers(ctrl = true, shift = true)))),
            MacroItem("select_all", "Select All", "", listOf(MacroStep("chord", key = "a", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("switch_app", "Switch App", "", listOf(MacroStep("chord", key = "Tab", modifiers = ActiveModifiers(alt = true)))),
            MacroItem("screenshot", "Screenshot", "", listOf(MacroStep("chord", key = "s", modifiers = ActiveModifiers(meta = true, shift = true)))),
            MacroItem("lock", "Lock PC", "#FB7185", listOf(MacroStep("chord", key = "l", modifiers = ActiveModifiers(meta = true))))
        )
    ),
    DeckLayout(
        id = "coding",
        name = "Coding",
        showFunctionRow = true,
        showNavCluster = true,
        macros = listOf(
            MacroItem("palette", "Cmd Palette", "#38BDF8", listOf(MacroStep("chord", key = "p", modifiers = ActiveModifiers(ctrl = true, shift = true)))),
            MacroItem("quick_open", "Quick Open", "", listOf(MacroStep("chord", key = "p", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("terminal", "Terminal", "", listOf(MacroStep("chord", key = "`", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("format", "Format", "", listOf(MacroStep("chord", key = "f", modifiers = ActiveModifiers(alt = true, shift = true)))),
            MacroItem("comment", "Comment", "", listOf(MacroStep("chord", key = "/", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem(
                "save_run",
                "Save & Run",
                "#10B981",
                listOf(
                    MacroStep("chord", key = "s", modifiers = ActiveModifiers(ctrl = true)),
                    MacroStep("delay", delayMs = 120),
                    MacroStep("key", key = "F5")
                )
            )
        )
    ),
    DeckLayout(
        id = "media",
        name = "Media",
        showFunctionRow = false,
        showNavCluster = true,
        macros = listOf(
            MacroItem("play", "Play / Pause", "#10B981", listOf(MacroStep("key", key = "Space"))),
            MacroItem("mute", "Mute", "", listOf(MacroStep("key", key = "m"))),
            MacroItem("full", "Fullscreen", "", listOf(MacroStep("key", key = "f"))),
            MacroItem("prev", "Prev Slide", "", listOf(MacroStep("key", key = "ArrowLeft"))),
            MacroItem("next", "Next Slide", "#38BDF8", listOf(MacroStep("key", key = "ArrowRight"))),
            MacroItem("new_tab", "New Tab", "", listOf(MacroStep("chord", key = "t", modifiers = ActiveModifiers(ctrl = true)))),
            MacroItem("close_tab", "Close Tab", "#FB7185", listOf(MacroStep("chord", key = "w", modifiers = ActiveModifiers(ctrl = true))))
        )
    )
)

fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun layoutsToJson(layouts: List<DeckLayout>): String {
    val arr = JSONArray()
    layouts.forEach { layout ->
        val obj = JSONObject()
        obj.put("id", layout.id)
        obj.put("name", layout.name)
        obj.put("showFunctionRow", layout.showFunctionRow)
        obj.put("showNavCluster", layout.showNavCluster)
        val macrosArr = JSONArray()
        layout.macros.forEach { m ->
            val mObj = JSONObject()
            mObj.put("id", m.id)
            mObj.put("label", m.label)
            mObj.put("accentHex", m.accentHex)
            val stepsArr = JSONArray()
            m.steps.forEach { s -> stepsArr.put(s.toJson()) }
            mObj.put("steps", stepsArr)
            macrosArr.put(mObj)
        }
        obj.put("macros", macrosArr)
        arr.put(obj)
    }
    return arr.toString()
}

fun layoutsFromJson(raw: String?): List<DeckLayout> {
    if (raw.isNullOrBlank()) return starterLayouts()
    return try {
        val arr = JSONArray(raw)
        val result = mutableListOf<DeckLayout>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val macrosArr = obj.optJSONArray("macros") ?: JSONArray()
            val macros = mutableListOf<MacroItem>()
            for (j in 0 until macrosArr.length()) {
                val mObj = macrosArr.getJSONObject(j)
                val stepsArr = mObj.optJSONArray("steps") ?: JSONArray()
                val steps = mutableListOf<MacroStep>()
                for (k in 0 until stepsArr.length()) {
                    val sObj = stepsArr.getJSONObject(k)
                    val modObj = sObj.optJSONObject("modifiers")
                    val mods = if (modObj != null) {
                        ActiveModifiers(
                            ctrl = modObj.optBoolean("ctrl"),
                            alt = modObj.optBoolean("alt"),
                            meta = modObj.optBoolean("meta"),
                            shift = modObj.optBoolean("shift")
                        )
                    } else ActiveModifiers()
                    steps.add(
                        MacroStep(
                            kind = sObj.optString("kind", "key"),
                            key = sObj.optString("key", ""),
                            value = sObj.optString("value", ""),
                            modifiers = mods,
                            delayMs = sObj.optInt("delayMs", 120)
                        )
                    )
                }
                macros.add(
                    MacroItem(
                        id = mObj.optString("id", "m_$j"),
                        label = mObj.optString("label", "Macro"),
                        accentHex = mObj.optString("accentHex", ""),
                        steps = steps.ifEmpty { listOf(MacroStep("key", key = "Enter")) }
                    )
                )
            }
            result.add(
                DeckLayout(
                    id = obj.optString("id", "layout_$i"),
                    name = obj.optString("name", "Layout"),
                    showFunctionRow = obj.optBoolean("showFunctionRow", false),
                    showNavCluster = obj.optBoolean("showNavCluster", true),
                    macros = macros
                )
            )
        }
        result.ifEmpty { starterLayouts() }
    } catch (_: Exception) {
        starterLayouts()
    }
}
