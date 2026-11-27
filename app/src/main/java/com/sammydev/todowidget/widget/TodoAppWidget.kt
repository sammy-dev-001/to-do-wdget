package com.sammydev.todowidget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sammydev.todowidget.R
import com.sammydev.todowidget.TaskManagerActivity
import com.sammydev.todowidget.data.TodoItem
import com.sammydev.todowidget.data.TodoWidgetRepository

// ── Colour palette — Transparent widget with Vibrant Teal Accents ─────────────────────────
private val AccentTeal      = ColorProvider(Color(0xFF00F5D4)) // Vibrant Teal
private val AccentTealMuted = ColorProvider(Color(0x3300F5D4)) // Muted/semi-transparent Teal
private val TextPrimary     = ColorProvider(Color(0xFFFFFFFF)) // Pure White
private val TextSecondary   = ColorProvider(Color(0xFF94A3B8)) // Slate Gray
private val TextDone        = ColorProvider(Color(0xFF64748B)) // Muted Gray for done tasks
private val DividerColor    = ColorProvider(Color(0xFF1E293B)) // Dark border/divider
private val TrackColor      = ColorProvider(Color(0xFF1E293B)) // Progress bar track background
private val DeleteRed       = ColorProvider(Color(0xFFEF4444))

class TodoAppWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = TodoWidgetRepository(context)
        val initialTasks = repository.getTasks()

        provideContent {
            val todoList by repository.observeTasks().collectAsState(initial = initialTasks)
            val doneCount   = todoList.count { it.isCompleted }
            val totalCount  = todoList.size
            val hasCompleted = doneCount > 0

            // Scaling fonts based on widget size
            val size = LocalSize.current
            val titleSize = when {
                size.width < 120.dp -> 14.sp
                size.width < 180.dp -> 16.sp
                size.width < 250.dp -> 18.sp
                else -> 20.sp
            }
            val itemSize = when {
                size.width < 120.dp -> 13.sp
                size.width < 180.dp -> 15.sp
                size.width < 250.dp -> 16.sp
                else -> 17.sp
            }
            val subtitleSize = when {
                size.width < 120.dp -> 11.sp
                size.width < 180.dp -> 12.sp
                size.width < 250.dp -> 13.sp
                else -> 14.sp
            }

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .padding(12.dp)
            ) {
                // ── Header ──────────────────────────────────────────────────
                Header(
                    context       = context,
                    hasCompleted  = hasCompleted,
                    titleSize     = titleSize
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
                    EmptyState(titleSize, subtitleSize)
                } else {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        LazyColumn(
                            modifier = GlanceModifier.fillMaxSize()
                        ) {
                            items(todoList) { item ->
                                Column(modifier = GlanceModifier.fillMaxWidth()) {
                                    TodoItemRow(
                                        item = item,
                                        itemSize = itemSize
                                    )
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

                // ── Progress Bar at the bottom ────────────────────────────────
                if (totalCount > 0) {
                    val progress = doneCount.toFloat() / totalCount
                    val pct = (progress * 100).toInt()

                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = progress,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .cornerRadius(3.dp),
                            color = AccentTeal,
                            backgroundColor = TrackColor
                        )

                        Spacer(modifier = GlanceModifier.height(4.dp))

                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$doneCount OF $totalCount",
                                style = TextStyle(
                                    color = TextSecondary,
                                    fontSize = subtitleSize,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.defaultWeight())
                            Text(
                                text = "$pct%",
                                style = TextStyle(
                                    color = if (pct == 100) AccentTeal else TextSecondary,
                                    fontSize = subtitleSize,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        /** Refreshes all placed To-Do widget instances on the home screen. */
        suspend fun updateAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(TodoAppWidget::class.java)
            for (id in glanceIds) {
                TodoAppWidget().update(context, id)
            }
        }
    }
}

// ── Header composable ─────────────────────────────────────────────────────────

@Composable
private fun Header(
    context: Context,
    hasCompleted: Boolean,
    titleSize: androidx.compose.ui.unit.TextUnit
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // App title
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "⋮ TODAY TASKS",
                style = TextStyle(
                    color = AccentTeal,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        // "Clear done" icon button — only when there are completed items
        if (hasCompleted) {
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(ColorProvider(Color(0xFF2C0F0F)))
                    .clickable(actionRunCallback<ClearCompletedAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_delete),
                    contentDescription = "Clear completed",
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(DeleteRed)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        // Expand / open task manager button
        Box(
            modifier = GlanceModifier
                .size(44.dp)
                .cornerRadius(22.dp)
                .background(AccentTealMuted)
                .clickable(
                    actionStartActivity(
                        Intent(context, TaskManagerActivity::class.java)
                            .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = "Open full task manager",
                modifier = GlanceModifier.size(24.dp),
                colorFilter = ColorFilter.tint(AccentTeal)
            )
        }
    }
}

// ── Empty state composable ────────────────────────────────────────────────────

@Composable
private fun EmptyState(
    titleSize: androidx.compose.ui.unit.TextUnit,
    subtitleSize: androidx.compose.ui.unit.TextUnit
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "All clear!",
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "Tap + to add your first task",
                style = TextStyle(
                    color = TextSecondary,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

// ── Task row composable ───────────────────────────────────────────────────────

@Composable
fun TodoItemRow(
    item: TodoItem,
    itemSize: androidx.compose.ui.unit.TextUnit
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Toggle button — shows rounded checkbox outline or check icon
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .clickable(
                    actionRunCallback<ToggleTaskAction>(
                        actionParametersOf(actionTaskIdKey to item.id)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(
                    if (item.isCompleted) R.drawable.ic_checkbox_checked
                    else R.drawable.ic_checkbox_unchecked
                ),
                contentDescription = if (item.isCompleted) "Mark incomplete" else "Mark complete",
                modifier = GlanceModifier.size(20.dp),
                colorFilter = ColorFilter.tint(
                    if (item.isCompleted) TextDone else AccentTeal
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Task text
        Text(
            text = if (item.text.length > 55) item.text.take(52) + "…" else item.text,
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = itemSize,
                color = if (item.isCompleted) TextDone else TextPrimary
            ),
            modifier = GlanceModifier.defaultWeight()
        )

        Spacer(modifier = GlanceModifier.width(6.dp))

        // Delete icon button
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .cornerRadius(12.dp)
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
                modifier = GlanceModifier.size(14.dp),
                colorFilter = ColorFilter.tint(TextSecondary)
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
        TodoWidgetRepository(context).toggleTaskCompletion(taskId)
        TodoAppWidget.updateAll(context)
    }
}

class DeleteTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[actionTaskIdKey] ?: return
        TodoWidgetRepository(context).deleteTask(taskId)
        TodoAppWidget.updateAll(context)
    }
}

class ClearCompletedAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        TodoWidgetRepository(context).clearCompleted()
        TodoAppWidget.updateAll(context)
    }
}

// ── Receiver ──────────────────────────────────────────────────────────────────

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget
        get() = TodoAppWidget()
}
