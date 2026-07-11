package com.sammydev.todowidget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditor
import com.mohamedrejeb.richeditor.ui.material3.RichTextEditorDefaults
import com.sammydev.todowidget.data.*
import com.sammydev.todowidget.widget.NoteAppWidget
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

import com.sammydev.todowidget.ui.theme.DesignTokens
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription

// ── Intent extras ─────────────────────────────────────────────────────────────
const val EXTRA_NOTE_ID = "note_id"  // String — pass to open an existing note

class NoteEditorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge so the keyboard slides content instead of resizing the window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.black)

        val noteId = intent.getStringExtra(EXTRA_NOTE_ID)

        setContent {
            NoteEditorScreen(
                context        = applicationContext,
                noteId         = noteId,
                lifecycleScope = lifecycleScope,
                onBack         = ::finish
            )
        }
    }
}

// ── Root screen ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorScreen(
    context: android.content.Context,
    noteId: String?,
    lifecycleScope: CoroutineScope,
    onBack: () -> Unit
) {
    val repo       = remember { NotesRepository(context) }
    val richState  = rememberRichTextState()
    var title      by remember { mutableStateOf("") }
    var colorHex   by remember { mutableStateOf(NoteColor.DEFAULT.hex) }
    var isPinned   by remember { mutableStateOf(false) }
    var isLoading  by remember { mutableStateOf(noteId != null) }
    var existingId by remember { mutableStateOf(noteId ?: UUID.randomUUID().toString()) }
    val haptic     = LocalHapticFeedback.current

    // Load existing note
    LaunchedEffect(noteId) {
        if (noteId != null) {
            val note = repo.getById(noteId)
            if (note != null) {
                title    = note.title
                colorHex = note.colorHex
                isPinned = note.isPinned
                richState.setHtml(note.bodyHtml)
            }
            isLoading = false
        }
    }

    // Auto-save helper
    fun save() {
        val html = richState.toHtml()
        if (title.isBlank() && html.isBlank()) return // don't save empty notes
        
        repo.saveAsync(
            NoteItem(
                id       = existingId,
                title    = title,
                bodyHtml = html,
                colorHex = colorHex,
                isPinned = isPinned
            )
        ) {
            // If pinned, push a widget update after saving completes
            if (isPinned) {
                NoteAppWidget.updateAll(context)
            }
        }
    }

    // Auto-save on exit
    DisposableEffect(Unit) {
        onDispose { save() }
    }

    val accentColor = Color(android.graphics.Color.parseColor(colorHex))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(DesignTokens.SheetGradientColors))
            .systemBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── Top toolbar ──────────────────────────────────────────────────
            EditorTopBar(
                isPinned    = isPinned,
                accentColor = accentColor,
                onBack      = {
                    save()
                    onBack()
                },
                onDelete    = {
                    repo.deleteAsync(existingId) {
                        onBack()
                    }
                },
                onTogglePin = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isPinned = !isPinned
                    save()
                }
            )

            // Thin colour accent bar across the full width
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accentColor.copy(alpha = 0.7f))
            )

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = DesignTokens.AccentBlue)
                }
            } else {
                // ── Title field ──────────────────────────────────────────────
                androidx.compose.foundation.text.BasicTextField(
                    value       = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    modifier    = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    textStyle   = TextStyle(
                        color      = DesignTokens.TextPrimary,
                        fontSize   = 26.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 32.sp
                    ),
                    maxLines    = 3,
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                "Title",
                                style = TextStyle(
                                    color      = DesignTokens.TextSecondary.copy(alpha = 0.5f),
                                    fontSize   = 26.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        inner()
                    }
                )

                // Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .padding(horizontal = 20.dp)
                        .background(DesignTokens.BorderColor)
                )

                // ── Rich text body ────────────────────────────────────────────
                RichTextEditor(
                    state   = richState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    textStyle = TextStyle(
                        color      = DesignTokens.TextPrimary.copy(alpha = 0.9f),
                        fontSize   = 16.sp,
                        lineHeight = 24.sp
                    ),
                    placeholder = {
                        Text(
                            "Start writing…",
                            style = TextStyle(
                                color    = DesignTokens.TextSecondary.copy(alpha = 0.4f),
                                fontSize = 16.sp
                            )
                        )
                    },
                    colors = RichTextEditorDefaults.richTextEditorColors(
                        containerColor        = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor           = DesignTokens.AccentBlue
                    )
                )

                // ── Format toolbar ────────────────────────────────────────────
                FormatToolbar(
                    richState   = richState,
                    colorHex    = colorHex,
                    onColorPick = { colorHex = it }
                )
            }
        }
    }
}

// ── Top bar ───────────────────────────────────────────────────────────────────

@Composable
private fun EditorTopBar(
    isPinned: Boolean,
    accentColor: Color,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Back + auto-save
        IconButton(onClick = onBack) {
            Icon(
                imageVector        = Icons.Rounded.ArrowBackIosNew,
                contentDescription = "Back",
                tint               = DesignTokens.TextPrimary,
                modifier           = Modifier.size(20.dp)
            )
        }

        Text(
            text  = "NOTE",
            style = TextStyle(
                color         = DesignTokens.AccentBlue,
                fontSize      = 12.sp,
                fontWeight    = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            ),
            modifier = Modifier.weight(1f)
        )

        // Word count
        Text(
            text  = "Auto-saved",
            style = TextStyle(
                color    = DesignTokens.TextSecondary.copy(alpha = 0.5f),
                fontSize = 10.sp
            )
        )

        Spacer(Modifier.width(8.dp))

        // Pin toggle
        IconButton(onClick = onTogglePin) {
            Icon(
                imageVector        = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.PushPin,
                contentDescription = if (isPinned) "Unpin from widget" else "Pin to widget",
                tint               = if (isPinned) accentColor else DesignTokens.TextSecondary.copy(alpha = 0.5f),
                modifier           = Modifier.size(20.dp)
            )
        }

        // Delete
        IconButton(onClick = onDelete) {
            Icon(
                imageVector        = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete note",
                tint               = Color(0xFFEF4444).copy(alpha = 0.7f),
                modifier           = Modifier.size(20.dp)
            )
        }
    }
}

// ── Format toolbar ─────────────────────────────────────────────────────────────

@Composable
private fun FormatToolbar(
    richState: com.mohamedrejeb.richeditor.model.RichTextState,
    colorHex: String,
    onColorPick: (String) -> Unit
) {
    val colours = NoteColor.entries

    Surface(
        modifier    = Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC060D1F)))),
        color       = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        Column {
            // Top divider
            Box(Modifier.fillMaxWidth().height(1.dp).background(DesignTokens.BorderColor))

            // Format actions row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                FormatButton("B", richState.currentSpanStyle.fontWeight == FontWeight.Bold, "Bold") {
                    richState.toggleSpanStyle(
                        androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)
                    )
                }
                FormatButton("I", richState.currentSpanStyle.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic, "Italic") {
                    richState.toggleSpanStyle(
                        androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                    )
                }
                FormatButton("U", richState.currentSpanStyle.textDecoration?.contains(androidx.compose.ui.text.style.TextDecoration.Underline) == true, "Underline") {
                    richState.toggleSpanStyle(
                        androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                    )
                }
                FormatButton("S̶", richState.currentSpanStyle.textDecoration?.contains(androidx.compose.ui.text.style.TextDecoration.LineThrough) == true, "Strikethrough") {
                    richState.toggleSpanStyle(
                        androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                    )
                }

                // Divider
                Box(
                    modifier = Modifier
                        .height(22.dp)
                        .width(1.dp)
                        .background(DesignTokens.BorderColor)
                        .padding(horizontal = 6.dp)
                )

                FormatButton("• List", richState.isUnorderedList, "Bullet List") {
                    richState.toggleUnorderedList()
                }
                FormatButton("1. List", richState.isOrderedList, "Numbered List") {
                    richState.toggleOrderedList()
                }

                Box(Modifier.height(22.dp).width(1.dp).background(DesignTokens.BorderColor).padding(horizontal = 6.dp))

                // Colour swatches
                colours.forEach { nc ->
                    val selected = nc.hex == colorHex
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(android.graphics.Color.parseColor(nc.hex)))
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { onColorPick(nc.hex) }
                            .semantics {
                                contentDescription = "Color " + nc.name
                                stateDescription = if (selected) "Selected" else "Unselected"
                            }
                    )
                }
            }
        }
    }
}

// ── Format button ─────────────────────────────────────────────────────────────

@Composable
private fun FormatButton(label: String, isActive: Boolean, contentDescription: String? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) Color(0xFF1E3A5F) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { 
                this.contentDescription = contentDescription ?: label
                this.stateDescription = if (isActive) "Active" else "Inactive"
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text  = label,
            style = TextStyle(
                color      = if (isActive) Color(0xFF3B82F6) else DesignTokens.TextSecondary,
                fontSize   = 13.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
            )
        )
    }
}
