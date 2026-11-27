package com.sammydev.todowidget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sammydev.todowidget.data.*
import com.sammydev.todowidget.ui.theme.DesignTokens
import com.sammydev.todowidget.utils.stripHtml
import sh.calvin.reorderable.*
import java.text.SimpleDateFormat
import java.util.*

class TaskManagerActivity : ComponentActivity() {

    private var requestedTab by mutableStateOf<ManagerTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTab = parseTabFromIntent(intent)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        setContent {
            TaskManagerScreen(
                onDismiss    = ::finish,
                requestedTab = requestedTab
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = parseTabFromIntent(intent)
    }

    private fun parseTabFromIntent(intent: Intent?): ManagerTab? {
        return when (intent?.getStringExtra("open_tab")) {
            "NOTES" -> ManagerTab.NOTES
            "TASKS" -> ManagerTab.TASKS
            else    -> null
        }
    }
}

// ── Root screen ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskManagerScreen(
    onDismiss: () -> Unit,
    requestedTab: ManagerTab? = null,
    viewModel: TaskManagerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val localContext = LocalContext.current

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            viewModel.setActiveTab(requestedTab)
        }
    }

    var newTaskText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    val focusReq = remember { FocusRequester() }

    val filteredTasks by remember(uiState.tasks, uiState.selectedDate) {
        derivedStateOf { uiState.tasks.filter { isSameDay(Date(it.createdAt), uiState.selectedDate) } }
    }
    val doneCount  = filteredTasks.count { it.isCompleted }
    val totalCount = filteredTasks.size
    val progress   = if (totalCount > 0) doneCount.toFloat() / totalCount else 0f

    // Sheet entry visibility
    var sheetVisible by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoading) { if (!uiState.isLoading) sheetVisible = true }

    if (showDatePicker) {
        TaskDatePickerDialog(
            selectedDate = uiState.selectedDate,
            onDateSelected = { pickedDate ->
                viewModel.setSelectedDate(pickedDate)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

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
                    .background(DesignTokens.AppBackground)
            )
        }

        // ── Main sheet ──────────────────────────────────────────────────────
        AnimatedVisibility(
            visible  = sheetVisible,
            enter    = slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                initialOffsetY = { it }
            ) + fadeIn(),
            exit     = slideOutVertically(
                animationSpec = tween(200),
                targetOffsetY = { it }
            ) + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(DesignTokens.SheetGradientColors))
            ) {
                // Header & Date Picker
                HeaderSection(
                    activeTab      = uiState.activeTab,
                    selectedDate   = uiState.selectedDate,
                    onDateSelected = { viewModel.setSelectedDate(it) },
                    onOpenCalendar = { showDatePicker = true },
                    onDismiss      = onDismiss
                )

                // ── Animated content area (Tasks / Notes) ───────────────────
                AnimatedContent(
                    targetState    = uiState.activeTab,
                    modifier       = Modifier.weight(1f),
                    transitionSpec = {
                        val dir = if (targetState == ManagerTab.NOTES) 1 else -1
                        (slideInHorizontally(initialOffsetX = { dir * it }) + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(targetOffsetX = { -dir * it }) + fadeOut(tween(120)))
                    },
                    label          = "tab_content"
                ) { tab ->
                    when (tab) {

                        // ── TASKS tab ──────────────────────────────────────
                        ManagerTab.TASKS -> Box(Modifier.fillMaxSize()) {
                            val activeTasks = filteredTasks.filter { !it.isCompleted }
                            val doneTasks   = filteredTasks.filter { it.isCompleted }
                            when {
                                uiState.isLoading -> CircularProgressIndicator(
                                    color    = DesignTokens.AccentBlue,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                activeTasks.isEmpty() && doneTasks.isEmpty() ->
                                    EmptyState(modifier = Modifier.align(Alignment.Center))
                                else -> {
                                    val lazyListState = rememberLazyListState()
                                    val reorderState  = rememberReorderableLazyListState(
                                        lazyListState = lazyListState,
                                        onMove        = { from, to ->
                                            val fromItem = activeTasks.getOrNull(from.index)
                                            val toItem = activeTasks.getOrNull(to.index)
                                            if (fromItem != null && toItem != null) {
                                                val currentTasks = uiState.tasks.toMutableList()
                                                val fromGlobal = currentTasks.indexOfFirst { it.id == fromItem.id }
                                                val toGlobal = currentTasks.indexOfFirst { it.id == toItem.id }
                                                if (fromGlobal != -1 && toGlobal != -1) {
                                                    currentTasks.add(toGlobal, currentTasks.removeAt(fromGlobal))
                                                    viewModel.updateLocalTasks(currentTasks)
                                                }
                                            }
                                        }
                                    )
                                    LazyColumn(
                                        state               = lazyListState,
                                        modifier            = Modifier.fillMaxSize(),
                                        contentPadding      = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Active tasks with swipe-to-delete + drag
                                        itemsIndexed(activeTasks, key = { _, task -> task.id }) { _, task ->
                                            ReorderableItem(reorderState, key = task.id, modifier = Modifier.animateItem()) { isDragging ->
                                                val elevation by animateDpAsState(if (isDragging) 20.dp else 0.dp, label = "elev")
                                                val scale     by animateFloatAsState(if (isDragging) 1.03f else 1f, label = "scale")
                                                val dismissState = rememberSwipeToDismissBoxState(
                                                    confirmValueChange = { v ->
                                                        if (v == SwipeToDismissBoxValue.EndToStart) {
                                                            viewModel.deleteTask(task.id)
                                                            true
                                                        } else {
                                                            false
                                                        }
                                                    }
                                                )
                                                SwipeToDismissBox(
                                                    state                       = dismissState,
                                                    enableDismissFromStartToEnd = false,
                                                    backgroundContent           = { DeleteBackground() },
                                                    modifier                    = Modifier.scale(scale).shadow(elevation, RoundedCornerShape(16.dp))
                                                ) {
                                                    val haptic = LocalHapticFeedback.current
                                                    TaskCard(
                                                        task         = task,
                                                        onToggle     = { viewModel.toggleTaskCompletion(task.id) },
                                                        dragModifier = Modifier.draggableHandle(
                                                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                                            onDragStopped = { viewModel.saveTasksOrder() }
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        // ── Done section ─────────────────────
                                        if (doneTasks.isNotEmpty()) {
                                            item(key = "done_header") {
                                                DoneSectionHeader(
                                                    count      = doneTasks.size,
                                                    isExpanded = uiState.doneExpanded,
                                                    onToggle   = { viewModel.toggleDoneExpanded() },
                                                    onClearAll = { viewModel.clearCompleted() }
                                                )
                                            }
                                            if (uiState.doneExpanded) {
                                                itemsIndexed(doneTasks, key = { _, task -> task.id }) { _, task ->
                                                    TaskCard(
                                                        task     = task,
                                                        onToggle = { viewModel.toggleTaskCompletion(task.id) },
                                                        modifier = Modifier.animateItem()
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
                            if (uiState.notes.isEmpty()) {
                                EmptyNotesState(modifier = Modifier.align(Alignment.Center))
                            } else {
                                LazyVerticalGrid(
                                    columns               = GridCells.Fixed(2),
                                    modifier              = Modifier.fillMaxSize(),
                                    contentPadding        = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement   = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(uiState.notes, key = { it.id }) { note ->
                                        NoteCard(
                                            note     = note,
                                            onTap    = {
                                                localContext.startActivity(
                                                    Intent(localContext, NoteEditorActivity::class.java).apply {
                                                        putExtra(EXTRA_NOTE_ID, note.id)
                                                    }
                                                )
                                            },
                                            onDelete = {
                                                viewModel.deleteNote(note.id, note.isPinned)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Bottom action bar — adapts to active tab ─────────────
                if (uiState.activeTab == ManagerTab.TASKS) {
                    QuickAddBar(
                        text           = newTaskText,
                        onTextChange   = { newTaskText = it },
                        focusRequester = focusReq,
                        onAdd          = {
                            if (newTaskText.isNotBlank()) {
                                val txt = newTaskText.trim()
                                newTaskText = ""
                                viewModel.addTask(txt)
                            }
                        }
                    )

                    ProgressFooter(
                        doneCount  = doneCount,
                        totalCount = totalCount,
                        progress   = progress
                    )
                } else {
                    NewNoteBar {
                        localContext.startActivity(
                            Intent(localContext, NoteEditorActivity::class.java)
                        )
                    }
                }

                // ── Navigation Footer ───────────────────────────────────────
                NavigationBar(
                    containerColor = Color.Transparent,
                    contentColor   = Color.White
                ) {
                    NavigationBarItem(
                        selected = uiState.activeTab == ManagerTab.TASKS,
                        onClick  = { viewModel.setActiveTab(ManagerTab.TASKS) },
                        icon     = { Icon(Icons.Rounded.CheckCircle, contentDescription = "Tasks") },
                        label    = { Text("Tasks", fontWeight = FontWeight.Bold) },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor   = DesignTokens.AccentBlue,
                            selectedTextColor   = DesignTokens.AccentBlue,
                            unselectedIconColor = Color.Gray,
                            unselectedTextColor = Color.Gray,
                            indicatorColor      = DesignTokens.AccentTealMuted
                        )
                    )
                    NavigationBarItem(
                        selected = uiState.activeTab == ManagerTab.NOTES,
                        onClick  = { viewModel.setActiveTab(ManagerTab.NOTES) },
                        icon     = { Icon(Icons.Rounded.Edit, contentDescription = "Notes") },
                        label    = { Text("Notes", fontWeight = FontWeight.Bold) },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor   = DesignTokens.AccentBlue,
                            selectedTextColor   = DesignTokens.AccentBlue,
                            unselectedIconColor = Color.Gray,
                            unselectedTextColor = Color.Gray,
                            indicatorColor      = DesignTokens.AccentTealMuted
                        )
                    )
                }
            }
        }
    }
}

// ── Custom Helpers ────────────────────────────────────────────────────────────

private fun isSameDay(d1: Date, d2: Date): Boolean {
    val cal1 = Calendar.getInstance().apply { time = d1 }
    val cal2 = Calendar.getInstance().apply { time = d2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
        cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskDatePickerDialog(
    selectedDate: Date,
    onDateSelected: (Date) -> Unit,
    onDismiss: () -> Unit
) {
    val initialUtcMillis = remember(selectedDate) {
        val localCal = Calendar.getInstance().apply { time = selectedDate }
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = millis
                        }
                        val localDate = Calendar.getInstance().apply {
                            set(
                                utcCal.get(Calendar.YEAR),
                                utcCal.get(Calendar.MONTH),
                                utcCal.get(Calendar.DAY_OF_MONTH),
                                12, 0, 0
                            )
                            set(Calendar.MILLISECOND, 0)
                        }.time
                        onDateSelected(localDate)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Select", color = DesignTokens.AccentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DesignTokens.TextSecondary)
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

// ── Header & Date Picker ──────────────────────────────────────────────────────

@Composable
private fun HeaderSection(
    activeTab: ManagerTab,
    selectedDate: Date,
    onDateSelected: (Date) -> Unit,
    onOpenCalendar: () -> Unit,
    onDismiss: () -> Unit
) {
    val monthYearFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val dayNumFormat = remember { SimpleDateFormat("d", Locale.getDefault()) }
    val dayNameFormat = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val dates = remember(selectedDate) {
        val list = mutableListOf<Date>()
        val cal = Calendar.getInstance().apply { time = selectedDate }
        cal.add(Calendar.DAY_OF_YEAR, -3)
        repeat(7) {
            list.add(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        list
    }
    val isTodaySelected = isSameDay(selectedDate, Date())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val localContext = LocalContext.current
            IconButton(
                onClick = {
                    localContext.startActivity(
                        Intent(localContext, MainActivity::class.java).apply {
                            putExtra(EXTRA_FROM_MANAGER, true)
                        }
                    )
                }
            ) {
                Icon(
                    imageVector        = Icons.Rounded.Info,
                    contentDescription = "Help",
                    tint               = Color.White
                )
            }

            Text(
                text  = if (activeTab == ManagerTab.TASKS) "My Tasks" else "My Notes",
                style = TextStyle(
                    color      = Color.White,
                    fontSize   = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            IconButton(onClick = { (localContext as? Activity)?.finish() ?: onDismiss() }) {
                Icon(
                    imageVector        = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint               = Color.White
                )
            }
        }

        if (activeTab == ManagerTab.TASKS) {
            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier          = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenCalendar)
                        .padding(vertical = 2.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text  = monthYearFormat.format(selectedDate),
                        style = TextStyle(
                            color      = Color.White,
                            fontSize   = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector        = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select Month",
                        tint               = Color.White,
                        modifier           = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                if (!isTodaySelected) {
                    TextButton(
                        onClick        = { onDateSelected(Date()) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text  = "Today",
                            style = TextStyle(
                                color      = DesignTokens.AccentTeal,
                                fontSize   = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier              = Modifier.fillMaxWidth()
            ) {
                items(dates) { date ->
                    val isSelected = isSameDay(date, selectedDate)
                    val dayNum     = dayNumFormat.format(date)
                    val dayName    = dayNameFormat.format(date)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier            = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isSelected) DesignTokens.AccentBlue else DesignTokens.PillBackground)
                            .clickable { onDateSelected(date) }
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                            .width(36.dp)
                    ) {
                        Text(
                            text  = dayNum,
                            style = TextStyle(
                                color      = if (isSelected) Color.Black else Color.White,
                                fontSize   = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text  = dayName,
                            style = TextStyle(
                                color      = if (isSelected) Color.Black else DesignTokens.TextSecondary,
                                fontSize   = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DesignTokens.BorderColor)
    )
}

// ── Task card ─────────────────────────────────────────────────────────────────

@Composable
private fun TaskCard(
    task: TodoItem,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier
) {
    val contentColor = if (task.isCompleted) DesignTokens.TextDone else DesignTokens.TextPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(
                if (task.isCompleted) Modifier.background(DesignTokens.PillBackground, RoundedCornerShape(24.dp))
                else Modifier.background(Brush.linearGradient(DesignTokens.CardSurfaceGradient), RoundedCornerShape(24.dp))
            )
            .border(1.dp, Brush.linearGradient(DesignTokens.CardBorderGradient), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector        = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = "Toggle completion",
                tint               = if (task.isCompleted) DesignTokens.TextDone else DesignTokens.AccentTeal,
                modifier           = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text     = task.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style    = TextStyle(
                color      = contentColor,
                fontSize   = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = Modifier.weight(1f)
        )

        if (!task.isCompleted) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector        = Icons.Rounded.DragHandle,
                contentDescription = "Drag to reorder",
                tint               = DesignTokens.TextSecondary,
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
                    colors = listOf(DesignTokens.DeleteRedMuted, DesignTokens.DeleteRed),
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
                style = TextStyle(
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
                .size(96.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(DesignTokens.AccentTealMuted, Color.Transparent))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector        = Icons.Rounded.CheckCircle,
                contentDescription = "No tasks icon",
                tint               = DesignTokens.AccentTeal,
                modifier           = Modifier.size(48.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text  = "All clear!",
            style = TextStyle(
                color      = DesignTokens.TextPrimary,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text      = "Type below to add your first task",
            textAlign = TextAlign.Center,
            style     = TextStyle(
                color    = DesignTokens.TextSecondary,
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DesignTokens.BorderColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value           = text,
                onValueChange   = onTextChange,
                modifier        = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DesignTokens.PillBackground)
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .focusRequester(focusRequester),
                singleLine      = true,
                textStyle       = TextStyle(
                    color    = DesignTokens.TextPrimary,
                    fontSize = 15.sp
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                decorationBox   = { innerTextField ->
                    if (text.isEmpty()) {
                        Text(
                            "Add a new task…",
                            style = TextStyle(
                                color    = DesignTokens.TextSecondary,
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
                    .background(
                        if (text.isNotBlank()) Brush.linearGradient(DesignTokens.PrimaryActionGradient)
                        else Brush.linearGradient(listOf(DesignTokens.AccentTealMuted, DesignTokens.AccentTealMuted))
                    )
                    .clickable(enabled = text.isNotBlank(), onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector        = Icons.Rounded.Add,
                    contentDescription = "Add task",
                    tint               = if (text.isNotBlank()) Color.White else DesignTokens.TextSecondary,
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
            .background(Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text  = "$doneCount OF $totalCount",
                style = TextStyle(
                    color         = DesignTokens.TextSecondary,
                    fontSize      = 11.sp,
                    fontWeight    = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            )
            Text(
                text  = "$pct%",
                style = TextStyle(
                    color      = if (pct == 100) DesignTokens.AccentGreen else DesignTokens.AccentBlue,
                    fontSize   = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(DesignTokens.BorderColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = if (pct == 100)
                                listOf(DesignTokens.AccentGreen, Color(0xFF16A34A))
                            else
                                listOf(DesignTokens.AccentBlue, Color(0xFF60A5FA))
                        )
                    )
            )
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
            .background(DesignTokens.PillBackground)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector        = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (isExpanded) "Collapse" else "Expand",
            tint               = DesignTokens.AccentGreen,
            modifier           = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text     = "Done  ($count)",
            style    = TextStyle(
                color         = DesignTokens.AccentGreen,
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
                    style = TextStyle(
                        color    = Color(0xFFEF4444).copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                )
            }
        }
    }
}

// ── Note card (grid) ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteCard(
    note: NoteItem,
    onTap: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor = try {
        Color(android.graphics.Color.parseColor(note.colorHex))
    } catch (_: Exception) {
        DesignTokens.AccentBlue
    }

    val plainBody = note.bodyHtml.stripHtml()

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            if (v == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state                       = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent           = { DeleteBackground() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DesignTokens.CardBackground)
                .border(1.dp, DesignTokens.BorderColor, RoundedCornerShape(16.dp))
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
                        modifier          = Modifier.padding(bottom = 4.dp)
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
                            style = TextStyle(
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
                        style    = TextStyle(
                            color      = DesignTokens.TextPrimary,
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
                        style    = TextStyle(
                            color      = DesignTokens.TextPrimary.copy(alpha = 0.65f),
                            fontSize   = 12.sp,
                            lineHeight = 17.sp
                        )
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text  = SimpleDateFormat("MMM d", Locale.getDefault())
                        .format(Date(note.updatedAt)),
                    style = TextStyle(
                        color    = DesignTokens.TextSecondary.copy(alpha = 0.5f),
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
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(DesignTokens.BorderColor))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DesignTokens.SheetBackground)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DesignTokens.PillBackground)
                    .border(1.dp, DesignTokens.BorderColor, RoundedCornerShape(14.dp))
                    .clickable(onClick = onNew)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector        = Icons.Rounded.Add,
                        contentDescription = null,
                        tint               = DesignTokens.AccentBlue,
                        modifier           = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text  = "New note…",
                        style = TextStyle(
                            color    = DesignTokens.TextSecondary,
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
                .background(DesignTokens.AccentTealMuted),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector        = Icons.Rounded.Edit,
                contentDescription = null,
                tint               = DesignTokens.AccentBlue,
                modifier           = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text  = "No notes yet",
            style = TextStyle(
                color      = DesignTokens.TextPrimary,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text      = "Tap below to write your first note",
            textAlign = TextAlign.Center,
            style     = TextStyle(
                color    = DesignTokens.TextSecondary,
                fontSize = 14.sp
            )
        )
    }
}
