package com.sammydev.todowidget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.sammydev.todowidget.data.*
import com.sammydev.todowidget.widget.NoteAppWidget
import com.sammydev.todowidget.widget.TodoAppWidget
import com.sammydev.todowidget.widget.TodoWidgetReceiver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import sh.calvin.reorderable.*
import java.text.SimpleDateFormat
import java.util.*

// ── Tabs ─────────────────────────────────────────────────────────────────────
private enum class ManagerTab { TASKS, NOTES }

// ── Design tokens ─────────────────────────────────────────────────────────────
private val BgScrim       = Color(0xBF000000)
private val SheetBg       = Color(0xFF080F1E)
private val CardBg        = Color(0xFF0E1A30)
private val CardDone      = Color(0xFF070D1A)
private val AccentBlue    = Color(0xFF3B82F6)
private val AccentBlueLo  = Color(0xFF1E3A5F)
private val AccentGreen   = Color(0xFF22C55E)
private val DeleteRed     = Color(0xFFEF4444)
private val DeleteRedLo   = Color(0xFF4A1515)
private val TextPrimary   = Color(0xFFF0F4FF)
private val TextSecondary = Color(0xFF6B7FA3)
private val TextDone      = Color(0xFF2E4060)
private val BorderColor   = Color(0xFF1A2744)
private val PillBg        = Color(0xFF131F38)

class TaskManagerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        setContent {
            TaskManagerScreen(
                context        = applicationContext,
                onDismiss      = ::finish,
                lifecycleScope = lifecycleScope
            )
        }
    }
}

// ── Root screen ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskManagerScreen(
    context: android.content.Context,
    onDismiss: () -> Unit,
    lifecycleScope: CoroutineScope
) {
    val repository    = remember { TodoWidgetRepository(context) }
    val notesRepo     = remember { NotesRepository(context) }
    val glanceManager = remember { GlanceAppWidgetManager(context) }

    var tasks        by remember { mutableStateOf(listOf<TodoItem>()) }
    var notes        by remember { mutableStateOf(listOf<NoteItem>()) }
    var glanceIds    by remember { mutableStateOf(listOf<GlanceId>()) }
    var isLoading    by remember { mutableStateOf(true) }
    var newTaskText  by remember { mutableStateOf("") }
    var isExpanded   by remember { mutableStateOf(false) }
    var activeTab    by remember { mutableStateOf(ManagerTab.TASKS) }
    var doneExpanded by remember { mutableStateOf(false) }
    val focusReq     = remember { FocusRequester() }

    // Load tasks on start; observe notes from Room
    LaunchedEffect(Unit) {
        glanceIds = glanceManager.getGlanceIds(TodoAppWidget::class.java)
        tasks = if (glanceIds.isNotEmpty()) repository.getTasksDirect(glanceIds.first()) else emptyList()
        isLoading = false
    }
    LaunchedEffect(Unit) {
        notesRepo.observeAll().collectLatest { notes = it }
    }

    // Re-read task state + push updates to all task widget instances
    fun reload() = lifecycleScope.launch {
        if (glanceIds.isNotEmpty()) {
            tasks = repository.getTasksDirect(glanceIds.first())
            glanceIds.forEach { TodoAppWidget().update(context, it) }
        }
    }

    val doneCount  = tasks.count { it.isCompleted }
    val totalCount = tasks.size
    val progress   = if (totalCount > 0) doneCount.toFloat() / totalCount else 0f

    val today = remember {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault())
    }

    // Animate sheet height between compact (88%) and expanded (100%)
    val sheetFraction by animateFloatAsState(
        targetValue   = if (isExpanded) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 350f),
        label         = "sheet_height"
    )
    val cornerRadius by animateDpAsState(
        targetValue   = if (isExpanded) 0.dp else 32.dp,
        animationSpec = tween(300),
        label         = "corner_radius"
    )

    // Sheet entry visibility
    var sheetVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) { if (!isLoading) sheetVisible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {

        // ── Scrim ──────────────────────────────────────────────────────────
        AnimatedVisibility(
            visible = sheetVisible,
            enter   = fadeIn(tween(200)),
            exit    = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgScrim)
                    .clickable(enabled = !isExpanded, onClick = onDismiss)
            )
        }

        // ── Bottom sheet ────────────────────────────────────────────────────
        AnimatedVisibility(
            visible  = sheetVisible,
            enter    = slideInVertically(animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f), initialOffsetY = { it }) + fadeIn(),
            exit     = slideOutVertically(animationSpec = tween(200), targetOffsetY = { it }) + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(sheetFraction)
                    .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
                    .background(SheetBg)
            ) {
                // Drag pill — hidden when fully expanded
                AnimatedVisibility(visible = !isExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(BorderColor)
                        )
                    }
                }

                // Header
                SheetHeader(
                    today           = today,
                    doneCount       = doneCount,
                    totalCount      = totalCount,
                    isExpanded      = isExpanded,
                    onToggleExpand  = { isExpanded = !isExpanded },
                    onDismiss       = onDismiss
                )

                // ── Tab bar ─────────────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SheetBg)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabPill(
                        label    = "Tasks",
                        icon     = Icons.Rounded.CheckCircle,
                        selected = activeTab == ManagerTab.TASKS,
                        count    = tasks.count { !it.isCompleted }
                    ) { activeTab = ManagerTab.TASKS }
                    TabPill(
                        label    = "Notes",
                        icon     = Icons.Rounded.Edit,
                        selected = activeTab == ManagerTab.NOTES,
                        count    = notes.size
                    ) { activeTab = ManagerTab.NOTES }
                }

                // ── Animated content area (Tasks / Notes) ───────────────────
                AnimatedContent(
                    targetState  = activeTab,
                    modifier     = Modifier.weight(1f),
                    transitionSpec = {
                        val dir = if (targetState == ManagerTab.NOTES) 1 else -1
                        (slideInHorizontally(initialOffsetX = { dir * it }) + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(targetOffsetX = { -dir * it }) + fadeOut(tween(120)))
                    },
                    label = "tab_content"
                ) { tab ->
                    when (tab) {

                        // ── TASKS tab ──────────────────────────────────────
                        ManagerTab.TASKS -> Box(Modifier.fillMaxSize()) {
                            val activeTasks = tasks.filter { !it.isCompleted }
                            val doneTasks   = tasks.filter { it.isCompleted }
                            when {
                                isLoading -> CircularProgressIndicator(
                                    color    = AccentBlue,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                activeTasks.isEmpty() && doneTasks.isEmpty() ->
                                    EmptyState(modifier = Modifier.align(Alignment.Center))
                                else -> {
                                    val lazyListState = rememberLazyListState()
                                    val reorderState  = rememberReorderableLazyListState(
                                        lazyListState = lazyListState,
                                        onMove        = { from, to ->
                                            tasks = tasks.toMutableList().apply {
                                                add(to.index, removeAt(from.index))
                                            }
                                        }
                                    )
                                    LazyColumn(
                                        state          = lazyListState,
                                        modifier       = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Active tasks with swipe-to-delete + drag
                                        items(activeTasks, key = { it.id }) { task ->
                                            ReorderableItem(reorderState, key = task.id) { isDragging ->
                                                val elevation by animateDpAsState(if (isDragging) 20.dp else 0.dp, label = "elev")
                                                val scale     by animateFloatAsState(if (isDragging) 1.03f else 1f, label = "scale")
                                                val dismissState = rememberSwipeToDismissBoxState(
                                                    confirmValueChange = { v ->
                                                        if (v == SwipeToDismissBoxValue.EndToStart) {
                                                            lifecycleScope.launch {
                                                                glanceIds.forEach { repository.deleteTask(it, task.id) }
                                                                reload()
                                                            }; true
                                                        } else false
                                                    }
                                                )
                                                SwipeToDismissBox(
                                                    state = dismissState,
                                                    enableDismissFromStartToEnd = false,
                                                    backgroundContent = { DeleteBackground() },
                                                    modifier = Modifier.scale(scale).shadow(elevation, RoundedCornerShape(16.dp))
                                                ) {
                                                    val haptic = LocalHapticFeedback.current
                                                    TaskCard(
                                                        task = task,
                                                        onToggle = {
                                                            lifecycleScope.launch {
                                                                glanceIds.forEach { repository.toggleTaskCompletion(it, task.id) }
                                                                reload()
                                                            }
                                                        },
                                                        dragModifier = Modifier.draggableHandle(
                                                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                                            onDragStopped = {
                                                                lifecycleScope.launch {
                                                                    glanceIds.forEach { repository.reorderTasks(it, tasks.map { t -> t.id }) }
                                                                    glanceIds.forEach { TodoAppWidget().update(context, it) }
                                                                }
                                                            }
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        // ── Done section ─────────────────────
                                        if (doneTasks.isNotEmpty()) {
                                            item(key = "done_header") {
                                                DoneSectionHeader(
                                                    count       = doneTasks.size,
                                                    isExpanded  = doneExpanded,
                                                    onToggle    = { doneExpanded = !doneExpanded },
                                                    onClearAll  = {
                                                        lifecycleScope.launch {
                                                            glanceIds.forEach { repository.clearCompleted(it) }
                                                            reload()
                                                        }
                                                    }
                                                )
                                            }
                                            if (doneExpanded) {
                                                items(doneTasks, key = { it.id }) { task ->
                                                    TaskCard(
                                                        task = task,
                                                        onToggle = {
                                                            lifecycleScope.launch {
                                                                glanceIds.forEach { repository.toggleTaskCompletion(it, task.id) }
                                                                reload()
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ── NOTES tab ──────────────────────────────────────
                        ManagerTab.NOTES -> Box(Modifier.fillMaxSize()) {
                            if (notes.isEmpty()) {
                                EmptyNotesState(modifier = Modifier.align(Alignment.Center))
                            } else {
                                LazyVerticalStaggeredGrid(
                                    columns        = StaggeredGridCells.Fixed(2),
                                    modifier       = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalItemSpacing   = 10.dp
                                ) {
                                    items(notes, key = { it.id }) { note ->
                                        NoteCard(
                                            note     = note,
                                            onTap    = {
                                                context.startActivity(
                                                    Intent(context, NoteEditorActivity::class.java).apply {
                                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                        putExtra(EXTRA_NOTE_ID, note.id)
                                                    }
                                                )
                                            },
                                            onDelete = {
                                                lifecycleScope.launch {
                                                    notesRepo.delete(note.id)
                                                    if (note.isPinned) NoteAppWidget.updateAll(context)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Bottom action bar — adapts to active tab ─────────────
                if (activeTab == ManagerTab.TASKS) {
                    QuickAddBar(
                        text           = newTaskText,
                        onTextChange   = { newTaskText = it },
                        focusRequester = focusReq,
                        onAdd          = {
                            if (newTaskText.isNotBlank()) {
                                val txt = newTaskText.trim()
                                newTaskText = ""
                                lifecycleScope.launch {
                                    var atCap = false
                                    glanceIds.forEach { id ->
                                        if (!repository.addTask(id, txt)) atCap = true
                                    }
                                    if (atCap) {
                                        Toast.makeText(
                                            context,
                                            "Widget full (max ${TodoConstraints.MAX_TASKS} tasks)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    reload()
                                }
                            }
                        }
                    )
                } else {
                    NewNoteBar {
                        context.startActivity(
                            Intent(context, NoteEditorActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        )
                    }
                }

                // ── Progress footer ───────────────────────────────────────
                ProgressFooter(
                    doneCount  = doneCount,
                    totalCount = totalCount,
                    progress   = progress
                )
            }
        }
    }
}

// ── Header ────────────────────────────────────────────────────────────────────

@Composable
private fun SheetHeader(
    today: String,
    doneCount: Int,
    totalCount: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text  = "TODAY TASKS",
                style = androidx.compose.ui.text.TextStyle(
                    color         = AccentBlue,
                    fontSize      = 13.sp,
                    fontWeight    = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text  = today,
                style = androidx.compose.ui.text.TextStyle(
                    color    = TextSecondary,
                    fontSize = 12.sp
                )
            )
        }

        // Task count badge
        if (totalCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(AccentBlueLo)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text  = "$doneCount / $totalCount",
                    style = androidx.compose.ui.text.TextStyle(
                        color      = AccentBlue,
                        fontSize   = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(Modifier.width(10.dp))
        }

        // Expand / compress button
        IconButton(
            onClick   = onToggleExpand,
            modifier  = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(PillBg)
        ) {
            Icon(
                imageVector        = if (isExpanded) Icons.Rounded.CloseFullscreen
                                     else Icons.Rounded.OpenInFull,
                contentDescription = if (isExpanded) "Collapse" else "Expand to full screen",
                tint               = TextSecondary,
                modifier           = Modifier.size(18.dp)
            )
        }

        // Close button — always visible so the user can dismiss even when expanded
        Spacer(Modifier.width(6.dp))
        IconButton(
            onClick   = onDismiss,
            modifier  = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(PillBg)
        ) {
            Icon(
                imageVector        = Icons.Rounded.Close,
                contentDescription = "Close",
                tint               = TextSecondary,
                modifier           = Modifier.size(18.dp)
            )
        }
    }

    // Bottom divider
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(BorderColor)
    )
}

// ── Task card ─────────────────────────────────────────────────────────────────

@Composable
private fun TaskCard(
    task: TodoItem,
    onToggle: () -> Unit,
    dragModifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (task.isCompleted) CardDone else CardBg)
            .border(
                width = 1.dp,
                color = if (task.isCompleted) BorderColor.copy(alpha = 0.4f) else BorderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left accent bar
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    if (task.isCompleted) AccentGreen.copy(alpha = 0.35f) else AccentBlue
                )
        )

        Spacer(Modifier.width(12.dp))

        // Custom circle checkbox
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    if (task.isCompleted) AccentGreen.copy(alpha = 0.15f) else Color.Transparent
                )
                .border(
                    width = 2.dp,
                    color = if (task.isCompleted) AccentGreen else AccentBlue.copy(alpha = 0.5f),
                    shape = CircleShape
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompleted) {
                Icon(
                    imageVector        = Icons.Rounded.Check,
                    contentDescription = "Done",
                    tint               = AccentGreen,
                    modifier           = Modifier.size(14.dp)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        // Task text
        Text(
            text     = task.text,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style    = androidx.compose.ui.text.TextStyle(
                color          = if (task.isCompleted) TextDone else TextPrimary,
                fontSize       = 15.sp,
                fontWeight     = if (task.isCompleted) FontWeight.Normal else FontWeight.Medium,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
            )
        )

        Spacer(Modifier.width(8.dp))

        // Drag handle — provides the drag-to-reorder interaction (only if not completed)
        if (!task.isCompleted) {
            Icon(
                imageVector        = Icons.Rounded.DragHandle,
                contentDescription = "Drag to reorder",
                tint               = TextSecondary.copy(alpha = 0.45f),
                modifier           = Modifier
                    .size(24.dp)
                    .then(dragModifier)
            )
        }
    }
}

// ── Delete swipe background ───────────────────────────────────────────────────

@Composable
private fun DeleteBackground() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(DeleteRedLo, DeleteRed),
                    startX = 300f
                )
            )
            .padding(end = 20.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector        = Icons.Rounded.Delete,
                contentDescription = "Delete",
                tint               = Color.White,
                modifier           = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text  = "DELETE",
                style = androidx.compose.ui.text.TextStyle(
                    color         = Color.White,
                    fontSize      = 9.sp,
                    fontWeight    = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            )
        }
    }
}

// ── Empty state ───────────────────────────────────────────────────────────────

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier            = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(AccentBlueLo),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector        = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint               = AccentBlue,
                modifier           = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text  = "All clear!",
            style = androidx.compose.ui.text.TextStyle(
                color      = TextPrimary,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text      = "Type below to add your first task",
            textAlign = TextAlign.Center,
            style     = androidx.compose.ui.text.TextStyle(
                color    = TextSecondary,
                fontSize = 14.sp
            )
        )
    }
}

// ── Inline quick-add bar ─────────────────────────────────────────────────────

@Composable
private fun QuickAddBar(
    text: String,
    onTextChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onAdd: () -> Unit
) {
    Column {
        // Top divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BorderColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SheetBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value           = text,
                onValueChange   = onTextChange,
                modifier        = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PillBg)
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .focusRequester(focusRequester),
                singleLine      = true,
                textStyle       = androidx.compose.ui.text.TextStyle(
                    color    = TextPrimary,
                    fontSize = 15.sp
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                decorationBox   = { innerTextField ->
                    if (text.isEmpty()) {
                        Text(
                            "Add a new task…",
                            style = androidx.compose.ui.text.TextStyle(
                                color    = TextSecondary,
                                fontSize = 15.sp
                            )
                        )
                    }
                    innerTextField()
                }
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (text.isNotBlank()) AccentBlue else AccentBlueLo)
                    .clickable(enabled = text.isNotBlank(), onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector        = Icons.Rounded.Add,
                    contentDescription = "Add task",
                    tint               = if (text.isNotBlank()) Color.White else TextSecondary,
                    modifier           = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ── Progress footer ───────────────────────────────────────────────────────────

@Composable
private fun ProgressFooter(doneCount: Int, totalCount: Int, progress: Float) {
    val pct = if (totalCount > 0) (progress * 100).toInt() else 0

    val animatedProgress by animateFloatAsState(
        targetValue   = progress,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label         = "progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SheetBg)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text  = "$doneCount OF $totalCount",
                style = androidx.compose.ui.text.TextStyle(
                    color         = TextSecondary,
                    fontSize      = 11.sp,
                    fontWeight    = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            )
            Text(
                text  = "$pct%",
                style = androidx.compose.ui.text.TextStyle(
                    color      = if (pct == 100) AccentGreen else AccentBlue,
                    fontSize   = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        // Progress track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(BorderColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = if (pct == 100)
                                listOf(AccentGreen, Color(0xFF16A34A))
                            else
                                listOf(AccentBlue, Color(0xFF60A5FA))
                        )
                    )
            )
        }
    }
}

// ── Tab pill ──────────────────────────────────────────────────────────────────

@Composable
private fun TabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    count: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(if (selected) AccentBlueLo else PillBg)
            .border(
                width = 1.dp,
                color = if (selected) AccentBlue else BorderColor,
                shape = RoundedCornerShape(50.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            tint               = if (selected) AccentBlue else TextSecondary,
            modifier           = Modifier.size(15.dp)
        )
        Text(
            text  = label,
            style = androidx.compose.ui.text.TextStyle(
                color      = if (selected) AccentBlue else TextSecondary,
                fontSize   = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        )
        if (count > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) AccentBlue else BorderColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text  = "$count",
                    style = androidx.compose.ui.text.TextStyle(
                        color      = if (selected) Color.White else TextSecondary,
                        fontSize   = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

// ── Done section header ───────────────────────────────────────────────────────

@Composable
private fun DoneSectionHeader(
    count: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onClearAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PillBg)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector        = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (isExpanded) "Collapse" else "Expand",
            tint               = AccentGreen,
            modifier           = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text  = "Done  ($count)",
            style = androidx.compose.ui.text.TextStyle(
                color         = AccentGreen,
                fontSize      = 13.sp,
                fontWeight    = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (isExpanded) {
            TextButton(
                onClick        = onClearAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text  = "Clear all",
                    style = androidx.compose.ui.text.TextStyle(
                        color    = Color(0xFFEF4444).copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                )
            }
        }
    }
}

// ── Note card (staggered grid) ────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteCard(
    note: NoteItem,
    onTap: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor = try {
        Color(android.graphics.Color.parseColor(note.colorHex))
    } catch (e: Exception) { AccentBlue }

    val plainBody = note.bodyHtml
        .replace(Regex("<[^>]*>"), "")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        }
    )

    SwipeToDismissBox(
        state                      = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent          = { DeleteBackground() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardBg)
                .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                .clickable(onClick = onTap)
        ) {
            // Top colour accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentColor)
            )

            Column(modifier = Modifier.padding(12.dp)) {
                if (note.isPinned) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector        = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint               = accentColor,
                            modifier           = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text  = "PINNED",
                            style = androidx.compose.ui.text.TextStyle(
                                color         = accentColor,
                                fontSize      = 8.sp,
                                fontWeight    = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        )
                    }
                }

                if (note.title.isNotBlank()) {
                    Text(
                        text     = note.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style    = androidx.compose.ui.text.TextStyle(
                            color      = TextPrimary,
                            fontSize   = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    if (plainBody.isNotBlank()) Spacer(Modifier.height(4.dp))
                }

                if (plainBody.isNotBlank()) {
                    Text(
                        text     = plainBody,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        style    = androidx.compose.ui.text.TextStyle(
                            color      = TextPrimary.copy(alpha = 0.65f),
                            fontSize   = 12.sp,
                            lineHeight = 17.sp
                        )
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text  = SimpleDateFormat("MMM d", Locale.getDefault())
                                .format(Date(note.updatedAt)),
                    style = androidx.compose.ui.text.TextStyle(
                        color    = TextSecondary.copy(alpha = 0.5f),
                        fontSize = 9.sp
                    )
                )
            }
        }
    }
}

// ── New note bar ──────────────────────────────────────────────────────────────

@Composable
private fun NewNoteBar(onNew: () -> Unit) {
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderColor))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SheetBg)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PillBg)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .clickable(onClick = onNew)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector        = Icons.Rounded.Add,
                        contentDescription = null,
                        tint               = AccentBlue,
                        modifier           = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text  = "New note…",
                        style = androidx.compose.ui.text.TextStyle(
                            color    = TextSecondary,
                            fontSize = 15.sp
                        )
                    )
                }
            }
        }
    }
}

// ── Empty notes state ─────────────────────────────────────────────────────────

@Composable
private fun EmptyNotesState(modifier: Modifier = Modifier) {
    Column(
        modifier            = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(AccentBlueLo),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector        = Icons.Rounded.Edit,
                contentDescription = null,
                tint               = AccentBlue,
                modifier           = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text  = "No notes yet",
            style = androidx.compose.ui.text.TextStyle(
                color      = TextPrimary,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text      = "Tap below to write your first note",
            textAlign = TextAlign.Center,
            style     = androidx.compose.ui.text.TextStyle(
                color    = TextSecondary,
                fontSize = 14.sp
            )
        )
    }
}

