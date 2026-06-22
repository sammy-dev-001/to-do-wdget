package com.sammydev.todowidget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.sammydev.todowidget.EXTRA_NOTE_ID
import com.sammydev.todowidget.NoteEditorActivity
import com.sammydev.todowidget.R
import com.sammydev.todowidget.data.NoteColor
import com.sammydev.todowidget.data.NoteItem
import com.sammydev.todowidget.data.NotesRepository

// ── Palette ────────────────────────────────────────────────────────────────────
private val NoteWidgetBg   = ColorProvider(Color(0xFF080F1E))
private val NoteTextPrim   = ColorProvider(Color(0xFFF0F4FF))
private val NoteTextSec    = ColorProvider(Color(0xFF6B7FA3))
private val NoteAccentBlue = ColorProvider(Color(0xFF3B82F6))
private val NoteDivider    = ColorProvider(Color(0xFF1A2744))

/**
 * A standalone home-screen widget that displays the user's single pinned note.
 *
 * Unlike [TodoAppWidget], this widget reads directly from the Room database on
 * every update rather than from Glance state — notes can be large and are
 * unsuitable for Preferences DataStore in the widget state.
 *
 * Tap anywhere on the widget opens [NoteEditorActivity] pre-loaded with the pinned note.
 * If nothing is pinned, tapping opens a new blank note.
 */
class NoteAppWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo       = NotesRepository(context)
        val pinnedNote = repo.getPinned()

        provideContent {
            NoteWidgetContent(context = context, note = pinnedNote)
        }
    }

    companion object {
        /** Call this after pinning/unpinning a note to refresh all widget instances. */
        suspend fun updateAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(NoteAppWidget::class.java)
            for (id in glanceIds) {
                NoteAppWidget().update(context, id)
            }
        }
    }
}

// ── Widget content ─────────────────────────────────────────────────────────────

@Composable
private fun NoteWidgetContent(context: Context, note: NoteItem?) {
    val tapIntent = Intent(context, NoteEditorActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
        if (note != null) putExtra(EXTRA_NOTE_ID, note.id)
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(NoteWidgetBg)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity(tapIntent)),
        contentAlignment = Alignment.TopStart
    ) {
        if (note == null) {
            EmptyNoteState()
        } else {
            PinnedNoteContent(note = note)
        }
    }
}

// ── Pinned note display ────────────────────────────────────────────────────────

@Composable
private fun PinnedNoteContent(note: NoteItem) {
    val accentColor = try {
        ColorProvider(Color(android.graphics.Color.parseColor(note.colorHex)))
    } catch (e: Exception) {
        NoteAccentBlue
    }

    Column(modifier = GlanceModifier.fillMaxSize()) {
        // Top accent bar in the note's colour
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(4.dp)
                .background(accentColor)
                .cornerRadius(20.dp)
        ) {}

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Pin indicator + title row
            Row(
                modifier          = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider           = ImageProvider(R.drawable.ic_add), // repurposed as pin icon
                    contentDescription = "Pinned",
                    modifier           = GlanceModifier.size(12.dp),
                    colorFilter        = ColorFilter.tint(accentColor)
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text  = "PINNED NOTE",
                    style = TextStyle(
                        color      = accentColor,
                        fontSize   = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            // Note title (if present)
            if (note.title.isNotBlank()) {
                Text(
                    text  = note.title,
                    style = TextStyle(
                        color      = NoteTextPrim,
                        fontSize   = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )
                Spacer(GlanceModifier.height(6.dp))
            }

            // Divider line
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(NoteDivider)
            ) {}

            Spacer(GlanceModifier.height(6.dp))

            // Body preview — strip HTML tags for plain-text widget display
            val plainBody = note.bodyHtml
                .replace(Regex("<[^>]*>"), "")   // strip HTML tags
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .trim()

            if (plainBody.isNotBlank()) {
                Text(
                    text  = plainBody,
                    style = TextStyle(
                        color      = ColorProvider(Color(0xFFF0F4FF).copy(alpha = 0.8f)),
                        fontSize   = 13.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 8
                )
            }
        }
    }
}

// ── Empty state ────────────────────────────────────────────────────────────────

@Composable
private fun EmptyNoteState() {
    Box(
        modifier         = GlanceModifier.fillMaxSize().padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text  = "No pinned note",
                style = TextStyle(
                    color      = NoteTextPrim,
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(GlanceModifier.height(6.dp))
            Text(
                text  = "Open WidgIt → Notes → 📌 to pin one here",
                style = TextStyle(
                    color    = NoteTextSec,
                    fontSize = 11.sp
                )
            )
        }
    }
}

// ── Receiver ───────────────────────────────────────────────────────────────────

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = NoteAppWidget()
}
