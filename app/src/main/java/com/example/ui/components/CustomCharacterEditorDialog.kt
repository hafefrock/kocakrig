package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AccessoryType
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.CustomCharacterTemplate
import com.example.model.HandPropType
import com.example.model.RigView
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.theme.HandleSky
import com.example.ui.theme.OnSketchYellow
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.SwatchPalette
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.toggleAccessoryOnChar
import java.util.UUID

@Composable
fun CustomCharacterEditorDialog(
    initial: CustomCharacterTemplate?,
    onSave: (CustomCharacterTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var draft by remember(initial?.id) {
        mutableStateOf(
            initial?.character ?: CharacterState(
                id = UUID.randomUUID().toString(),
                name = "Karakter Kustom",
                bodyStyle = BodyStyle.CLASSIC,
                view = RigView.FRONT,
                bodyColorHex = 0xFFFFFE22L,
                accessory = AccessoryType.NONE,
                extraAccessories = emptyList(),
                handProp = HandPropType.NONE,
            ),
        )
    }
    var showFreeformEditor by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = if (initial == null) "Buat Karakter Kustom" else "Edit Karakter Kustom",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Live preview card
                Surface(
                    color = StudioSurfaceHighest,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                ) {
                    Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawIntoCanvas { canvas ->
                                CharacterCanvasRenderer.drawCharacterPreview(
                                    canvas = canvas.nativeCanvas,
                                    char = draft,
                                    width = size.width,
                                    height = size.height,
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = StudioSurfaceHighest,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (!draft.morph.isNeutral) SketchYellow else HandleSky.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showFreeformEditor = true }
                        .testTag("custom_char_open_freeform"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (!draft.morph.isNeutral) SketchYellow else HandleSky,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (!draft.morph.isNeutral) "  Bentuk Bebas (Kustom)" else "  Ubah Bentuk Bebas (Titik / Gambar)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!draft.morph.isNeutral) SketchYellow else HandleSky,
                            maxLines = 1,
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    label = { Text("Nama karakter") },
                    placeholder = { Text("Nama tokoh...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_char_name_input"),
                )

                // Body Style
                Text("Bentuk", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    BodyStyle.selectable.forEach { style ->
                        StudioChip(
                            label = style.label,
                            selected = draft.bodyStyle == style,
                            onClick = { draft = draft.copy(bodyStyle = style) },
                            modifier = Modifier.weight(1f),
                            tag = "custom_char_style_${style.name.lowercase()}",
                        )
                    }
                }

                // Facing Direction
                Text("Arah", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    RigView.entries.forEach { v ->
                        StudioChip(
                            label = v.label,
                            selected = draft.view == v,
                            onClick = { draft = draft.copy(view = v) },
                            modifier = Modifier.weight(1f),
                            accent = HandleSky,
                            onAccent = StudioBg,
                        )
                    }
                }

                // Body Color
                Text("Warna Badan", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SwatchPalette.forEachIndexed { idx, color ->
                        val hexLong = color.toArgb().toLong() and 0xFFFFFFFFL
                        val selected = (draft.bodyColorHex and 0xFFFFFFFFL) == hexLong
                        val checkColor = if (color.luminance() > 0.45f) OnSketchYellow else Color.White
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { draft = draft.copy(bodyColorHex = hexLong) }
                                .testTag("custom_char_swatch_$idx"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 30.dp else 26.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else StudioOutline,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = checkColor,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Accessories
                Text("Aksesoris", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    AccessoryType.entries.forEach { acc ->
                        StudioChip(
                            label = acc.label,
                            selected = draft.hasAccessory(acc),
                            onClick = { draft = toggleAccessoryOnChar(draft, acc) },
                            accent = HandleSky,
                            onAccent = StudioBg,
                        )
                    }
                }

                // Hand Props
                Text("Properti Tangan", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    HandPropType.entries.forEach { prop ->
                        StudioChip(
                            label = prop.label,
                            selected = draft.handProp == prop,
                            onClick = { draft = draft.copy(handProp = prop) },
                        )
                    }
                }

                // Style toggles
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioChip(
                        label = if (draft.outlineEnabled) "✓ Garis" else "Garis",
                        selected = draft.outlineEnabled,
                        onClick = { draft = draft.copy(outlineEnabled = !draft.outlineEnabled) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = StudioBg,
                    )
                    StudioChip(
                        label = if (draft.withFeet) "✓ Kaki" else "Kaki",
                        selected = draft.withFeet,
                        onClick = { draft = draft.copy(withFeet = !draft.withFeet) },
                        modifier = Modifier.weight(1f),
                        accent = HandleSky,
                        onAccent = StudioBg,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.trim().ifBlank { "Karakter" }
                    onSave(
                        CustomCharacterTemplate(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = finalName,
                            character = draft.copy(name = finalName),
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SketchYellow, contentColor = OnSketchYellow),
                modifier = Modifier.testTag("custom_char_save_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )

    if (showFreeformEditor) {
        FreeformBodyEditorDialog(
            character = draft,
            onApply = { updated ->
                draft = updated
                showFreeformEditor = false
            },
            onDismiss = { showFreeformEditor = false },
        )
    }
}
