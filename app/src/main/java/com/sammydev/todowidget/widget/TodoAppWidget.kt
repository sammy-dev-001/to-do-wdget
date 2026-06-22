package com.sammydev.todowidget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.padding
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sammydev.todowidget.R
import com.sammydev.todowidget.data.TodoItem
import com.sammydev.todowidget.data.TodoWidgetRepository

// ── Colour palette — kept in sync with TaskManagerActivity ───────────────────
private val BgDark        = ColorProvider(Color(0xFF080F1E)) // matches SheetBg
private val AccentBlueW   = ColorProvider(Color(0xFF3B82F6)) // electric blue
private val AccentBlueDimW= ColorProvider(Color(0xFF1E3A5F)) // dimmed blue
private val TextPrimary   = ColorProvider(Color(0xFFF0F4FF))
private val TextSecondary = ColorProvider(Color(0xFF6B7FA3))
private val TextDone      = ColorProvider(Color(0xFF475569))
private val DividerColor  = ColorProvider(Color(0xFF1A2744))
private val DeleteRed     = ColorProvider(Color(0xFFEF4444))

class TodoAppWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = TodoWidgetRepository(context)

        provideContent {
            val prefs       = currentState<Preferences>()
            val todoList    = repository.getTodoList(prefs)
            val doneCount   = todoList.count { it.isCompleted }
            val totalCount  = todoList.size
            val hasCompleted = doneCount > 0

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(BgDark)
                    .cornerRadius(20.dp)
                    .padding(0.dp)
            ) {
                // ── Header ──────────────────────────────────────────────────
                Header(
                    context       = context,
                    totalCount    = totalCount,
                    doneCount     = doneCount,
                    hasCompleted  = hasCompleted
                )

                // ── Thin divider ─────────────────────────────────────────────
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(DividerColor)
                ) {}

                // ── Task list / empty state ──────────────────────────────────
                if (todoList.isEmpty()) {
                    EmptyState()
                } else {
                    LazyColumn(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        items(todoList) { item ->
                            TodoItemRow(item = item)
                            // Row separator
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(DividerColor)
                            ) {}
                        }
                    }
                }
            }
        }
    }
}

// ── Header composable ─────────────────────────────────────────────────────────

@Composable
private fun Header(
    context: Context,
    totalCount: Int,
    doneCount: Int,
    hasCompleted: Boolean
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // App title
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "My Tasks",
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            if (totalCount > 0) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = "$doneCount of $totalCount done",
                    style = TextStyle(
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
            }
        }

        // "Clear done" icon button — only when there are completed items
        if (hasCompleted) {
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .cornerRadius(17.dp)
                    .background(ColorProvider(Color(0xFF3B1515)))
                    .clickable(actionRunCallback<ClearCompletedAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_delete),
                    contentDescription = "Clear completed",
                    modifier = GlanceModifier.size(16.dp),
                    colorFilter = androidx.glance.ColorFilter.tint(DeleteRed)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        // Expand / open task manager button
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .cornerRadius(17.dp)
                .background(AccentBlueDimW)
                .clickable(
                    actionStartActivity(
                        android.content.Intent(context, com.sammydev.todowidget.TaskManagerActivity::class.java)
                            .apply { flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK }
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = "Open full task manager",
                modifier = GlanceModifier.size(18.dp)
            )
        }
    }
}

// ── Empty state composable ────────────────────────────────────────────────────

@Composable
private fun EmptyState() {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "All clear!",
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "Tap + to add your first task",
                style = TextStyle(
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            )
        }
    }
}

// ── Task row composable ───────────────────────────────────────────────────────

@Composable
fun TodoItemRow(item: TodoItem) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Toggle button — shows circle or check-circle icon
        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .clickable(
                    actionRunCallback<ToggleTaskAction>(
                        actionParametersOf(actionTaskIdKey to item.id)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(
                    if (item.isCompleted) R.drawable.ic_check_circle
                    else R.drawable.ic_circle_outline
                ),
                contentDescription = if (item.isCompleted) "Mark incomplete" else "Mark complete",
                modifier = GlanceModifier.size(22.dp)
            )
        }

        Spacer(modifier = GlanceModifier.width(10.dp))

        // Task text
        Text(
            text = if (item.text.length > 55) item.text.take(52) + "…" else item.text,
            style = if (item.isCompleted) {
                TextStyle(
                    color = TextDone,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    textDecoration = TextDecoration.LineThrough
                )
            } else {
                TextStyle(
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            modifier = GlanceModifier.defaultWeight()
        )

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Delete icon button
        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .cornerRadius(14.dp)
                .clickable(
                    actionRunCallback<DeleteTaskAction>(
                        actionParametersOf(actionTaskIdKey to item.id)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_delete),
                contentDescription = "Delete task",
                modifier = GlanceModifier.size(18.dp),
                colorFilter = androidx.glance.ColorFilter.tint(
                    ColorProvider(Color(0xFF64748B))
                )
            )
        }
    }
}

// ── Action parameter key ──────────────────────────────────────────────────────

val actionTaskIdKey = ActionParameters.Key<String>("taskId")

// ── Action callbacks ──────────────────────────────────────────────────────────

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[actionTaskIdKey] ?: return
        TodoWidgetRepository(context).toggleTaskCompletion(glanceId, taskId)
        TodoAppWidget().update(context, glanceId)
    }
}

class DeleteTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[actionTaskIdKey] ?: return
        TodoWidgetRepository(context).deleteTask(glanceId, taskId)
        TodoAppWidget().update(context, glanceId)
    }
}

class ClearCompletedAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        TodoWidgetRepository(context).clearCompleted(glanceId)
        TodoAppWidget().update(context, glanceId)
    }
}

// ── Receiver ──────────────────────────────────────────────────────────────────

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget
        get() = TodoAppWidget()
}
