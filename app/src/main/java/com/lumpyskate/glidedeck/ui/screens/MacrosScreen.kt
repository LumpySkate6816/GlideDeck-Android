package com.lumpyskate.glidedeck.ui.screens

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumpyskate.glidedeck.model.ActiveModifiers
import com.lumpyskate.glidedeck.model.DeckLayout
import com.lumpyskate.glidedeck.model.MacroItem
import com.lumpyskate.glidedeck.model.MacroStep
import com.lumpyskate.glidedeck.model.parseHexColor
import com.lumpyskate.glidedeck.ui.theme.LocalDeckTokens
import java.util.UUID

@Composable
fun MacrosScreen(
    layouts: List<DeckLayout>,
    activeLayout: DeckLayout,
    onSelectLayout: (String) -> Unit,
    onCreateLayout: (String) -> Unit,
    onUpdateLayout: (DeckLayout) -> Unit,
    onDeleteLayout: (String) -> Unit,
    onRunMacro: (MacroItem) -> Unit
) {
    val tokens = LocalDeckTokens.current
    val view = LocalView.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var editMode by rememberSaveable { mutableStateOf(false) }
    var editingMacro by remember { mutableStateOf<MacroItem?>(null) }
    var isNewMacro by remember { mutableStateOf(false) }
    var showNewLayoutDialog by rememberSaveable { mutableStateOf(false) }
    var newLayoutName by rememberSaveable { mutableStateOf("") }

    fun haptic() {
        if (tokens.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Layout selector tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            layouts.forEach { layout ->
                val selected = layout.id == activeLayout.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) tokens.accent else tokens.surface)
                        .border(1.dp, if (selected) tokens.accent else tokens.border, RoundedCornerShape(12.dp))
                        .clickable { onSelectLayout(layout.id) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        layout.name,
                        color = if (selected) Color(0xFF050507) else tokens.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.surfaceElevated)
                    .border(1.dp, tokens.keyBorder, RoundedCornerShape(12.dp))
                    .clickable { showNewLayoutDialog = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "New layout", tint = tokens.text, modifier = Modifier.size(16.dp))
                    Text("Layout", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeLayout.name} · ${activeLayout.macros.size} macros",
                color = tokens.textMuted,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (editMode) tokens.accent.copy(alpha = 0.16f) else tokens.surfaceElevated)
                        .border(1.dp, if (editMode) tokens.accent else tokens.keyBorder, RoundedCornerShape(10.dp))
                        .clickable { editMode = !editMode }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(if (editMode) "Done" else "Edit", color = if (editMode) tokens.accent else tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.accent)
                        .clickable {
                            isNewMacro = true
                            editingMacro = MacroItem(
                                id = "m_${UUID.randomUUID().toString().take(8)}",
                                label = "New Shortcut",
                                steps = listOf(MacroStep("chord", key = "s", modifiers = ActiveModifiers(ctrl = true)))
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add macro", tint = Color(0xFF050507), modifier = Modifier.size(16.dp))
                        Text("Add", color = Color(0xFF050507), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Macro Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isLandscape) 3 else 2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(activeLayout.macros, key = { it.id }) { macro ->
                val accent = if (macro.accentHex.isNotEmpty()) parseHexColor(macro.accentHex, tokens.accent) else tokens.accent
                Column(
                    modifier = Modifier
                        .height(if (isLandscape) 86.dp else 100.dp)
                        .clip(RoundedCornerShape(tokens.keyRadiusDp.dp))
                        .background(tokens.surfaceElevated)
                        .border(
                            1.dp,
                            if (macro.accentHex.isNotEmpty()) accent.copy(alpha = 0.45f) else tokens.keyBorder,
                            RoundedCornerShape(tokens.keyRadiusDp.dp)
                        )
                        .clickable {
                            if (editMode) {
                                isNewMacro = false
                                editingMacro = macro
                            } else {
                                haptic()
                                onRunMacro(macro)
                            }
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        if (editMode) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = tokens.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    Column {
                        Text(macro.label, color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(macro.summary(), color = tokens.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (layouts.size > 1) {
            TextButton(
                onClick = { onDeleteLayout(activeLayout.id) },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Delete Layout", color = Color(0xFFFB7185), fontSize = 12.sp)
            }
        }
    }

    if (showNewLayoutDialog) {
        AlertDialog(
            onDismissRequest = { showNewLayoutDialog = false },
            containerColor = tokens.surface,
            title = { Text("New Layout", color = tokens.text) },
            text = {
                OutlinedTextField(
                    value = newLayoutName,
                    onValueChange = { newLayoutName = it.take(36) },
                    label = { Text("Layout name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newLayoutName.isNotBlank()) {
                            onCreateLayout(newLayoutName.trim())
                            newLayoutName = ""
                            showNewLayoutDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color(0xFF050507))
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewLayoutDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingMacro?.let { draft ->
        MacroEditorDialog(
            initial = draft,
            isNew = isNewMacro,
            onDismiss = { editingMacro = null },
            onDelete = {
                onUpdateLayout(activeLayout.copy(macros = activeLayout.macros.filterNot { it.id == draft.id }))
                editingMacro = null
            },
            onSave = { saved ->
                val updated = if (isNewMacro) {
                    activeLayout.macros + saved
                } else {
                    activeLayout.macros.map { if (it.id == saved.id) saved else it }
                }
                onUpdateLayout(activeLayout.copy(macros = updated))
                editingMacro = null
            }
        )
    }
}

@Composable
private fun MacroEditorDialog(
    initial: MacroItem,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (MacroItem) -> Unit
) {
    val tokens = LocalDeckTokens.current
    var label by remember { mutableStateOf(initial.label) }
    val firstStep = initial.steps.firstOrNull() ?: MacroStep("chord", key = "s", modifiers = ActiveModifiers(ctrl = true))
    var mode by remember { mutableStateOf(if (firstStep.kind == "text") "text" else "chord") }
    var keyText by remember { mutableStateOf(firstStep.key.ifEmpty { "s" }) }
    var snippet by remember { mutableStateOf(firstStep.value) }
    var ctrl by remember { mutableStateOf(firstStep.modifiers.ctrl) }
    var alt by remember { mutableStateOf(firstStep.modifiers.alt) }
    var meta by remember { mutableStateOf(firstStep.modifiers.meta) }
    var shift by remember { mutableStateOf(firstStep.modifiers.shift) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text(if (isNew) "Create Macro" else "Edit Macro", color = tokens.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(32) },
                    label = { Text("Button label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("chord" to "Shortcut", "text" to "Text").forEach { (id, text) ->
                        val active = mode == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) tokens.accent else tokens.surfaceElevated)
                                .clickable { mode = id }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text, color = if (active) Color(0xFF050507) else tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                if (mode == "text") {
                    OutlinedTextField(
                        value = snippet,
                        onValueChange = { snippet = it.take(200) },
                        label = { Text("Text to type") },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ModToggle("Ctrl", ctrl, Modifier.weight(1f)) { ctrl = !ctrl }
                        ModToggle("Alt", alt, Modifier.weight(1f)) { alt = !alt }
                        ModToggle("Cmd", meta, Modifier.weight(1f)) { meta = !meta }
                        ModToggle("Shift", shift, Modifier.weight(1f)) { shift = !shift }
                    }
                    OutlinedTextField(
                        value = keyText,
                        onValueChange = { keyText = it.take(16) },
                        label = { Text("Target key (e.g. c, s, Enter, F5)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val step = if (mode == "text") {
                        MacroStep(kind = "text", value = snippet)
                    } else {
                        MacroStep(kind = "chord", key = keyText.trim().ifEmpty { "Enter" }, modifiers = ActiveModifiers(ctrl, alt, meta, shift))
                    }
                    onSave(initial.copy(label = label.trim().ifEmpty { "Macro" }, steps = listOf(step)))
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color(0xFF050507))
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFFB7185)) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun ModToggle(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tokens = LocalDeckTokens.current
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) tokens.accent.copy(alpha = 0.2f) else tokens.surfaceElevated)
            .border(1.dp, if (active) tokens.accent else tokens.keyBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) tokens.accent else tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
