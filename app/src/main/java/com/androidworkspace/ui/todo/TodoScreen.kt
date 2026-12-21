package com.androidworkspace.ui.todo

import com.androidworkspace.ui.i18n.t
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.androidworkspace.service.ScannedTodoComment
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalReducedMotion
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TodoScreen(
    todoViewModel: TodoViewModel,
    isDrawerOpen: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onExecuteWithAi: (TodoItem) -> Unit = {}
) {
    val todos by todoViewModel.filteredTodos.collectAsState()
    val stats by todoViewModel.stats.collectAsState()
    val searchQuery by todoViewModel.searchQuery.collectAsState()
    val selectedFilter by todoViewModel.selectedFilter.collectAsState()
    val selectedCategory by todoViewModel.selectedCategory.collectAsState()
    val selectedSort by todoViewModel.selectedSort.collectAsState()
    val activeWorkspace by todoViewModel.activeWorkspace.collectAsState()
    val showAllWorkspaces by todoViewModel.showAllWorkspaces.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var showFabOnScroll by remember { mutableStateOf(true) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                todoViewModel.exportTodosToUri(uri)
                    .onSuccess { count ->
                        snackbarHostState.showSnackbar(
                            message = "Exported $count task(s) to JSON",
                            duration = SnackbarDuration.Short
                        )
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(
                            message = err.message ?: "Failed to export tasks",
                            duration = SnackbarDuration.Short
                        )
                    }
            }
        }
    }

    val importTodosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                todoViewModel.importTodosFromUri(uri)
                    .onSuccess { result ->
                        snackbarHostState.showSnackbar(
                            message = "Imported: ${result.added} added, ${result.updated} updated, ${result.skipped} skipped",
                            duration = SnackbarDuration.Short
                        )
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(
                            message = err.message ?: "Failed to import tasks",
                            duration = SnackbarDuration.Short
                        )
                    }
            }
        }
    }

    LaunchedEffect(listState) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (!listState.canScrollBackward) {
                    showFabOnScroll = true
                    prevIndex = index
                    prevOffset = offset
                } else if (index != prevIndex) {
                    showFabOnScroll = index < prevIndex
                    prevIndex = index
                    prevOffset = offset
                } else if (kotlin.math.abs(offset - prevOffset) > 8) {
                    showFabOnScroll = offset < prevOffset
                    prevIndex = index
                    prevOffset = offset
                }
            }
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRepoScanSheet by remember { mutableStateOf(false) }
    var isScanningRepo by remember { mutableStateOf(false) }
    var repoScanError by remember { mutableStateOf<String?>(null) }
    var scannedRepoTodos by remember { mutableStateOf<List<ScannedTodoComment>>(emptyList()) }
    var selectedRepoIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var repoScanJob by remember { mutableStateOf<Job?>(null) }
    val quickTitle by todoViewModel.quickInputDraft.collectAsState()
    var editorTarget by remember { mutableStateOf<TodoItem?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    val pendingOpenCreateSheet by todoViewModel.pendingOpenCreateSheet.collectAsState()
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    var lastSelectedCount by remember { mutableStateOf(0) }
    if (selectedIds.isNotEmpty()) {
        lastSelectedCount = selectedIds.size
    }

    LaunchedEffect(pendingOpenCreateSheet) {
        if (pendingOpenCreateSheet) {
            showCreateSheet = true
            todoViewModel.consumeOpenCreateSheet()
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    LaunchedEffect(todos) {
        if (todos.isEmpty()) {
            showFabOnScroll = true
        }
        if (selectedIds.isNotEmpty()) {
            val validIds = todos.mapTo(HashSet()) { it.id }
            val pruned = selectedIds.intersect(validIds)
            if (pruned.size != selectedIds.size) {
                selectedIds = pruned
            }
        }
    }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(
            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
        ),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                },
                label = "todo_topbar"
            ) { selectionActive ->
                if (selectionActive) {
                val selectedItems = todos.filter { it.id in selectedIds }
                val allDone = selectedItems.isNotEmpty() && selectedItems.all { it.isDone }
                val allPinned = selectedItems.isNotEmpty() && selectedItems.all { it.isPinned }
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = t("Clear selection", "Limpar seleção")
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "$lastSelectedCount selected",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            todoViewModel.batchSetDone(selectedIds, !allDone)
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = if (allDone) "Mark incomplete" else "Mark complete"
                            )
                        }
                        IconButton(onClick = {
                            todoViewModel.batchSetPinned(selectedIds, !allPinned)
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                imageVector = if (allPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                                contentDescription = if (allPinned) "Unpin selected" else "Pin selected"
                            )
                        }
                        IconButton(onClick = {
                            val removed = todoViewModel.batchDelete(selectedIds)
                            selectedIds = emptySet()
                            if (removed.isNotEmpty()) {
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Deleted ${removed.size} task(s)",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        todoViewModel.restoreTodos(removed)
                                    }
                                }
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = t("Delete selected", "Excluir selecionadas")
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        if (!isDrawerOpen) {
                            IconButton(onClick = onOpenDrawer) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = t("Open navigation menu", "Abrir menu")
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = t("To-Do List", "Tarefas"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (stats.total > 0) {
                                Text(
                                    text = "${stats.active} active · ${stats.completed} done",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) todoViewModel.setSearchQuery("")
                        }) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Default.Clear else Icons.Default.Search,
                                contentDescription = t("Search tasks", "Buscar tarefas")
                            )
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = t("Sort tasks", "Ordenar tarefas")
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                TodoSort.entries.forEach { sortOption ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = sortOption.label,
                                                fontWeight = if (selectedSort == sortOption) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                        },
                                        trailingIcon = if (selectedSort == sortOption) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            todoViewModel.setSort(sortOption)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        if (stats.completed > 0) {
                            IconButton(onClick = {
                                val removed = todoViewModel.clearCompleted()
                                if (removed.isNotEmpty()) {
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Cleared ${removed.size} completed task(s)",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            todoViewModel.restoreTodos(removed)
                                        }
                                    }
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear completed"
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = t("More options", "Mais opções")
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Select tasks") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.DoneAll,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    enabled = todos.isNotEmpty(),
                                    onClick = {
                                        showMoreMenu = false
                                        selectedIds = todos.firstOrNull()?.let { setOf(it.id) } ?: emptySet()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan Repo TODOs") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Code,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showRepoScanSheet = true
                                        isScanningRepo = true
                                        repoScanError = null
                                        scannedRepoTodos = emptyList()
                                        selectedRepoIndices = emptySet()
                                        repoScanJob?.cancel()
                                        repoScanJob = scope.launch {
                                            todoViewModel.scanWorkspaceTodoComments()
                                                .onSuccess { found ->
                                                    scannedRepoTodos = found
                                                    selectedRepoIndices = found.indices.toSet()
                                                    isScanningRepo = false
                                                }
                                                .onFailure { err ->
                                                    repoScanError = err.message ?: "Failed to scan workspace"
                                                    isScanningRepo = false
                                                }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export To-Dos (JSON)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Upload,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        if (todoViewModel.exportMarkdownText().isBlank()) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    message = "No tasks to export",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        } else {
                                            exportJsonLauncher.launch("agya_todos.json")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import To-Dos (JSON / MD)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        importTodosLauncher.launch(
                                            arrayOf("application/json", "text/markdown", "text/plain", "*/*")
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy as Markdown") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val markdown = todoViewModel.exportMarkdownText()
                                        if (markdown.isBlank()) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    message = "No tasks to export",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        } else {
                                            clipboardManager.setText(AnnotatedString(markdown))
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    message = "Copied tasks as Markdown",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
            }
        },
        floatingActionButton = {
            val fabReducedMotion = LocalReducedMotion.current
            AnimatedVisibility(
                visible = !isSelectionMode && showFabOnScroll,
                enter = if (fabReducedMotion) EnterTransition.None else {
                    scaleIn(
                        animationSpec = AgyMotion.spatialDefaultSpec(false)
                    ) + fadeIn(AgyMotion.effectsFastSpec(false))
                },
                exit = if (fabReducedMotion) ExitTransition.None else {
                    scaleOut(animationSpec = AgyMotion.effectsFastSpec(false)) + fadeOut(AgyMotion.effectsFastSpec(false))
                }
            ) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateSheet = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("New Task") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "overview") {
                TodoProgressCard(stats = stats)
            }

            item(key = "workspace_scope") {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedButton(
                        selected = !showAllWorkspaces,
                        onClick = { todoViewModel.setShowAllWorkspaces(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Current Workspace", maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = showAllWorkspaces,
                        onClick = { todoViewModel.setShowAllWorkspaces(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("All Workspaces", maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            item(key = "search_bar") {
                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = expandVertically(AgyMotion.cardMorphIntSize()) + fadeIn(AgyMotion.subtleFadeSpec()),
                    exit = shrinkVertically(AgyMotion.cardMorphIntSize()) + fadeOut(AgyMotion.subtleFadeSpec())
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { todoViewModel.setSearchQuery(it) },
                        placeholder = { Text("Search tasks, notes, or subtasks...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { todoViewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "quick_add") {
                val hasQuickInput = quickTitle.isNotBlank()
                val addBtnScale by animateFloatAsState(
                    targetValue = if (hasQuickInput) 1f else 0.92f,
                    animationSpec = AgyMotion.specOrSnap(
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                        LocalReducedMotion.current
                    ),
                    label = "quick_add_btn_scale"
                )
                val addBtnContainerColor by animateColorAsState(
                    targetValue = if (hasQuickInput) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    label = "quick_add_btn_container"
                )
                val addBtnContentColor by animateColorAsState(
                    targetValue = if (hasQuickInput) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "quick_add_btn_content"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { todoViewModel.setQuickInputDraft(it) },
                        placeholder = { Text("Quick add (e.g. Fix auth !high #bugfix @today)") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (quickTitle.isNotBlank()) {
                                    val created = todoViewModel.addTodoFromQuickInput(quickTitle)
                                    if (created != null) {
                                        todoViewModel.setQuickInputDraft("")
                                    }
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        onClick = {
                            if (quickTitle.isNotBlank()) {
                                val created = todoViewModel.addTodoFromQuickInput(quickTitle)
                                if (created != null) {
                                    todoViewModel.setQuickInputDraft("")
                                }
                            }
                        },
                        enabled = hasQuickInput,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = addBtnContainerColor,
                            contentColor = addBtnContentColor,
                            disabledContainerColor = addBtnContainerColor,
                            disabledContentColor = addBtnContentColor
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = addBtnScale
                                scaleY = addBtnScale
                            }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add task")
                    }
                }
            }

            item(key = "filter_chips") {
                var showCategoryMenu by remember { mutableStateOf(false) }
                val catChevronRotation by animateFloatAsState(
                    targetValue = if (showCategoryMenu) 180f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "category_chevron_rotation"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        FilterChip(
                            selected = selectedCategory != null,
                            onClick = { showCategoryMenu = true },
                            shape = CircleShape,
                            label = { Text(selectedCategory?.label ?: "Category") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = catChevronRotation }
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = t("All Categories", "Todas as categorias"),
                                        fontWeight = if (selectedCategory == null) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    todoViewModel.setCategory(null)
                                    showCategoryMenu = false
                                }
                            )
                            TodoCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = cat.label,
                                            fontWeight = if (selectedCategory == cat) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        todoViewModel.setCategory(if (selectedCategory == cat) null else cat)
                                        showCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    )
                    TodoFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { todoViewModel.setFilter(filter) },
                            shape = CircleShape,
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            if (todos.isEmpty()) {
                item(key = "empty_state") {
                    TodoEmptyState(
                        hasAnyTasks = stats.total > 0,
                        onCreateTask = { showCreateSheet = true }
                    )
                }
            } else {
                itemsIndexed(todos, key = { _, item -> item.id }) { index, item ->
                    val isSelected = item.id in selectedIds
                    val toggleSelection = {
                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                    }
                    val deleteWithUndo = {
                        val removed = todoViewModel.deleteTodo(item.id)
                        if (removed != null) {
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "Deleted \"${removed.title}\"",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    todoViewModel.restoreTodo(removed)
                                }
                            }
                        }
                    }
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    todoViewModel.toggleDone(item.id)
                                    false
                                }
                                SwipeToDismissBoxValue.EndToStart -> {
                                    deleteWithUndo()
                                    true
                                }
                                SwipeToDismissBoxValue.Settled -> false
                            }
                        }
                    )
                    LaunchedEffect(item.id, todos.size) {
                        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                        }
                    }
                    LaunchedEffect(dismissState.targetValue) {
                        if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    val itemReducedMotion = LocalReducedMotion.current
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = !isSelectionMode,
                        enableDismissFromEndToStart = !isSelectionMode,
                        modifier = Modifier.animateItem(
                            fadeInSpec = AgyMotion.effectsDefaultSpec(itemReducedMotion),
                            fadeOutSpec = AgyMotion.effectsDefaultSpec(itemReducedMotion),
                            placementSpec = AgyMotion.spatialDefaultSpec(itemReducedMotion)
                        ),
                        backgroundContent = {
                            val direction = dismissState.dismissDirection
                            val bgColor by animateColorAsState(
                                targetValue = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                },
                                animationSpec = AgyMotion.effectsFastSpec(itemReducedMotion),
                                label = "swipe_bg_color"
                            )
                            val isTargeted = dismissState.targetValue != SwipeToDismissBoxValue.Settled
                            val iconScale by animateFloatAsState(
                                targetValue = if (isTargeted) 1.15f else 0.9f,
                                animationSpec = AgyMotion.spatialFastSpec(itemReducedMotion),
                                label = "swipe_icon_scale"
                            )
                            val alignment = when (direction) {
                                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                SwipeToDismissBoxValue.Settled -> Alignment.Center
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(bgColor)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = alignment
                            ) {
                                when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = t("Toggle done", "Marcar concluída"),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                    SwipeToDismissBoxValue.EndToStart -> Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = t("Delete task", "Excluir tarefa"),
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                    SwipeToDismissBoxValue.Settled -> Unit
                                }
                            }
                        }
                    ) {
                        TodoItemCard(
                            item = item,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            showWorkspaceBadge = showAllWorkspaces,
                            showReorderControls = selectedSort == TodoSort.MANUAL && !isSelectionMode,
                            canMoveUp = index > 0,
                            canMoveDown = index < todos.lastIndex,
                            onMoveUp = { todoViewModel.moveTodoUp(item.id) },
                            onMoveDown = { todoViewModel.moveTodoDown(item.id) },
                            onClick = {
                                if (isSelectionMode) toggleSelection()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!isSelectionMode) {
                                    selectedIds = setOf(item.id)
                                } else {
                                    toggleSelection()
                                }
                            },
                            onToggleDone = {
                                if (isSelectionMode) toggleSelection() else todoViewModel.toggleDone(item.id)
                            },
                            onExecuteWithAi = { onExecuteWithAi(item) },
                            onTogglePin = { todoViewModel.togglePin(item.id) },
                            onEdit = { editorTarget = item },
                            onDelete = deleteWithUndo,
                            onAddSubtask = { title -> todoViewModel.addSubtask(item.id, title) },
                            onToggleSubtask = { subId -> todoViewModel.toggleSubtask(item.id, subId) },
                            onDeleteSubtask = { subId -> todoViewModel.deleteSubtask(item.id, subId) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        TodoEditorBottomSheet(
            initial = null,
            activeWorkspace = activeWorkspace,
            onDismiss = { showCreateSheet = false },
            onBreakDownWithAi = { t, n -> todoViewModel.breakDownTaskWithAi(t, n) },
            onSave = { title, notes, priority, category, dueMillis, isPinned, subtasks, workspacePath ->
                todoViewModel.addTodo(
                    title = title,
                    notes = notes,
                    priority = priority,
                    category = category,
                    dueDateMillis = dueMillis,
                    isPinned = isPinned,
                    subtasks = subtasks,
                    workspacePath = workspacePath
                )
                showCreateSheet = false
            }
        )
    }

    editorTarget?.let { target ->
        TodoEditorBottomSheet(
            initial = target,
            activeWorkspace = activeWorkspace,
            onDismiss = { editorTarget = null },
            onBreakDownWithAi = { t, n -> todoViewModel.breakDownTaskWithAi(t, n) },
            onSave = { title, notes, priority, category, dueMillis, isPinned, subtasks, workspacePath ->
                todoViewModel.updateTodo(
                    target.copy(
                        title = title,
                        notes = notes,
                        priority = priority,
                        category = category,
                        dueDateMillis = dueMillis,
                        isPinned = isPinned,
                        subtasks = subtasks,
                        workspacePath = workspacePath
                    )
                )
                editorTarget = null
            }
        )
    }

    if (showRepoScanSheet) {
        val scanSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                repoScanJob?.cancel()
                repoScanJob = null
                showRepoScanSheet = false
            },
            sheetState = scanSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = t("Scan Repo TODOs", "Buscar TODOs no código"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Workspace: ${File(activeWorkspace).name.ifBlank { activeWorkspace }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    isScanningRepo -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = t("Scanning workspace files for TODO/FIXME/BUG comments...", "Procurando comentários TODO/FIXME/BUG no projeto..."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    repoScanError != null -> {
                        Text(
                            text = repoScanError ?: "Scan failed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showRepoScanSheet = false }) {
                                Text(t("Close", "Fechar"))
                            }
                        }
                    }
                    scannedRepoTodos.isEmpty() -> {
                        Text(
                            text = t("No new TODO, FIXME, or BUG comments found in this workspace.", "Nenhum novo TODO, FIXME ou BUG encontrado neste projeto."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showRepoScanSheet = false }) {
                                Text(t("Close", "Fechar"))
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(scannedRepoTodos) { index, comment ->
                                val isChecked = index in selectedRepoIndices
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedRepoIndices = if (isChecked) {
                                                    selectedRepoIndices - index
                                                } else {
                                                    selectedRepoIndices + index
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedRepoIndices = if (checked) {
                                                    selectedRepoIndices + index
                                                } else {
                                                    selectedRepoIndices - index
                                                }
                                            }
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "[${comment.tag}] ${comment.text}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${comment.filePath}:${comment.lineNumber}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 20.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showRepoScanSheet = false }) {
                                Text(t("Cancel", "Cancelar"))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val selectedComments = scannedRepoTodos.filterIndexed { idx, _ -> idx in selectedRepoIndices }
                            Button(
                                onClick = {
                                    val count = todoViewModel.importScannedTodoComments(selectedComments)
                                    showRepoScanSheet = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "Imported $count task(s) from repo",
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                },
                                enabled = selectedComments.isNotEmpty()
                            ) {
                                Text("Import Selected (${selectedComments.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoProgressCard(stats: TodoStats) {
    val animatedProgress by animateFloatAsState(
        targetValue = stats.completionFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "todo_progress"
    )
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Workspace Progress",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (stats.total == 0) {
                            "No tasks yet — add your first task below"
                        } else {
                            "${(stats.completionFraction * 100).toInt()}% completed (${stats.completed}/${stats.total})"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    AnimatedContent(
                        targetState = stats.active,
                        transitionSpec = {
                            (slideInVertically { -it / 2 } + fadeIn()) togetherWith
                                (slideOutVertically { it / 2 } + fadeOut())
                        },
                        label = "todo_active_count"
                    ) { activeCount ->
                        Text(
                            text = "$activeCount left",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            if (stats.highPriorityActive > 0 || stats.overdueActive > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stats.highPriorityActive > 0) {
                        StatPill(
                            text = "${stats.highPriorityActive} high priority",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (stats.overdueActive > 0) {
                        StatPill(
                            text = "${stats.overdueActive} overdue",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun TodoItemCard(
    item: TodoItem,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    showWorkspaceBadge: Boolean = false,
    showReorderControls: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onToggleDone: () -> Unit,
    onExecuteWithAi: () -> Unit = {},
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDeleteSubtask: (String) -> Unit
) {
    var expanded by remember(item.id) { mutableStateOf(item.subtasks.isNotEmpty()) }
    var newSubtaskTitle by remember(item.id) { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    val now = System.currentTimeMillis()
    val isOverdue = !item.isDone && item.dueDateMillis != null && item.dueDateMillis < now

    val cardContainerColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            item.isDone -> MaterialTheme.colorScheme.surfaceContainerLowest
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "todo_card_container"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (item.isDone && !isSelected) 0.72f else 1f,
        label = "todo_card_alpha"
    )

    val reducedMotion = LocalReducedMotion.current
    val checkScale = remember(item.id) { Animatable(1f) }
    var wasDone by remember(item.id) { mutableStateOf(item.isDone) }
    LaunchedEffect(item.isDone, reducedMotion) {
        if (item.isDone != wasDone) {
            wasDone = item.isDone
            if (!reducedMotion) {
                checkScale.snapTo(1.1f)
                checkScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            } else {
                checkScale.snapTo(1f)
            }
        }
    }

    val pinRotation by animateFloatAsState(
        targetValue = if (item.isPinned) 0f else 45f,
        animationSpec = AgyMotion.spatialFastSpec(reducedMotion),
        label = "pin_rotation"
    )
    val pinTint by animateColorAsState(
        targetValue = if (item.isPinned) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AgyMotion.effectsFastSpec(reducedMotion),
        label = "pin_tint"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = AgyMotion.spatialFastSpec(reducedMotion),
        label = "subtask_chevron_rotation"
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            item.isPinned && !item.isDone -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            !item.isDone && item.priority == TodoPriority.URGENT -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
            !item.isDone && item.priority == TodoPriority.HIGH -> BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                selected = isSelected
                customActions = listOf(
                    CustomAccessibilityAction(if (item.isDone) "Mark incomplete" else "Mark complete") {
                        onToggleDone()
                        true
                    },
                    CustomAccessibilityAction("Edit") {
                        onEdit()
                        true
                    },
                    CustomAccessibilityAction("Delete") {
                        onDelete()
                        true
                    }
                )
            }
            .graphicsLayer { alpha = cardAlpha }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Checkbox(
                    checked = if (isSelectionMode) isSelected else item.isDone,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isSelectionMode) onClick() else onToggleDone()
                    },
                    modifier = Modifier.graphicsLayer {
                        scaleX = checkScale.value
                        scaleY = checkScale.value
                    }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.notes.isNotBlank()) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        PriorityBadge(priority = item.priority)
                        StatPill(
                            text = item.category.label,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (item.dueDateMillis != null) {
                            StatPill(
                                text = formatDueDate(item.dueDateMillis),
                                containerColor = if (isOverdue) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (isOverdue) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (item.subtasks.isNotEmpty()) {
                            val doneSubs = item.subtasks.count { it.isDone }
                            StatPill(
                                text = "$doneSubs/${item.subtasks.size} subtasks",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (showWorkspaceBadge) {
                            val workspaceLabel = item.workspacePath
                                ?.let { File(it).name.ifBlank { it } }
                                ?: "Global"
                            StatPill(
                                text = workspaceLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showReorderControls) {
                        IconButton(
                            onClick = onMoveUp,
                            enabled = canMoveUp,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Move up",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onMoveDown,
                            enabled = canMoveDown,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Move down",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (!isSelectionMode && !item.isDone) {
                        IconButton(onClick = onExecuteWithAi) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Execute with AI",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePin()
                    }) {
                        Icon(
                            imageVector = if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (item.isPinned) "Unpin task" else "Pin task",
                            tint = pinTint,
                            modifier = Modifier.graphicsLayer { rotationZ = pinRotation }
                        )
                    }
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = "Toggle subtasks",
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(AgyMotion.cardMorphIntSize()) + fadeIn(AgyMotion.subtleFadeSpec()),
                exit = shrinkVertically(AgyMotion.cardMorphIntSize()) + fadeOut(AgyMotion.subtleFadeSpec())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    item.subtasks.forEach { sub ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = sub.isDone,
                                onCheckedChange = { onToggleSubtask(sub.id) },
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (sub.isDone) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { onDeleteSubtask(sub.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Remove subtask",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            placeholder = { Text("Add subtask...", style = MaterialTheme.typography.bodyMedium) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (newSubtaskTitle.isNotBlank()) {
                                        onAddSubtask(newSubtaskTitle)
                                        newSubtaskTitle = ""
                                    }
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (newSubtaskTitle.isNotBlank()) {
                                    onAddSubtask(newSubtaskTitle)
                                    newSubtaskTitle = ""
                                }
                            },
                            enabled = newSubtaskTitle.isNotBlank()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add subtask")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                        TextButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: TodoPriority) {
    val (bg, fg) = when (priority) {
        TodoPriority.LOW -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        TodoPriority.MEDIUM -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TodoPriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TodoPriority.URGENT -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    StatPill(text = priority.label, containerColor = bg, contentColor = fg)
}

@Composable
private fun TodoEmptyState(
    hasAnyTasks: Boolean,
    onCreateTask: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Checklist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasAnyTasks) "No tasks match your filters" else "Your To-Do List is clear",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasAnyTasks) {
                    "Try clearing search or switching filter chips."
                } else {
                    "Capture coding tasks, bugfixes, subtasks, and due dates in one place."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAnyTasks) {
                Button(onClick = onCreateTask) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create First Task")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TodoEditorBottomSheet(
    initial: TodoItem?,
    activeWorkspace: String,
    onDismiss: () -> Unit,
    onBreakDownWithAi: suspend (title: String, notes: String) -> Result<AiBreakdownResult> = { _, _ ->
        Result.failure(UnsupportedOperationException("AI breakdown unavailable"))
    },
    onSave: (
        title: String,
        notes: String,
        priority: TodoPriority,
        category: TodoCategory,
        dueMillis: Long?,
        isPinned: Boolean,
        subtasks: List<TodoSubtask>,
        workspacePath: String?
    ) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: TodoPriority.MEDIUM) }
    var category by remember { mutableStateOf(initial?.category ?: TodoCategory.GENERAL) }
    var dueMillis by remember { mutableStateOf(initial?.dueDateMillis) }
    var isPinned by remember { mutableStateOf(initial?.isPinned ?: false) }
    var isGlobalScope by remember { mutableStateOf(initial != null && initial.workspacePath == null) }
    val subtasks = remember {
        mutableStateListOf<TodoSubtask>().apply {
            if (initial != null) addAll(initial.subtasks)
        }
    }
    var subtaskDraft by remember { mutableStateOf("") }
    var isBreakingDown by remember { mutableStateOf(false) }
    var breakdownError by remember { mutableStateOf<String?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    val sheetScope = rememberCoroutineScope()

    val hasUnsavedChanges = if (initial == null) {
        title.isNotBlank() || notes.isNotBlank() || subtasks.isNotEmpty() || subtaskDraft.isNotBlank()
    } else {
        title != initial.title ||
            notes != initial.notes ||
            priority != initial.priority ||
            category != initial.category ||
            dueMillis != initial.dueDateMillis ||
            isPinned != initial.isPinned ||
            isGlobalScope != (initial.workspacePath == null) ||
            subtasks.toList() != initial.subtasks ||
            subtaskDraft.isNotBlank()
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden && hasUnsavedChanges) {
                showUnsavedDialog = true
                false
            } else {
                true
            }
        }
    )

    val saveCurrentTask = {
        val finalSubtasks = if (subtaskDraft.isNotBlank()) {
            subtasks.toList() + TodoSubtask(
                id = UUID.randomUUID().toString(),
                title = subtaskDraft.trim()
            )
        } else {
            subtasks.toList()
        }
        val targetWorkspace = if (isGlobalScope) {
            null
        } else {
            initial?.workspacePath ?: activeWorkspace
        }
        onSave(
            title,
            notes,
            priority,
            category,
            dueMillis,
            isPinned,
            finalSubtasks,
            targetWorkspace
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Unsaved changes") },
            text = {
                Text(
                    if (title.isNotBlank()) {
                        "Save your task before closing?"
                    } else {
                        "You have unsaved text. Discard it or keep editing?"
                    }
                )
            },
            confirmButton = {
                if (title.isNotBlank()) {
                    Button(
                        onClick = {
                            showUnsavedDialog = false
                            saveCurrentTask()
                        }
                    ) {
                        Text("Save")
                    }
                } else {
                    Button(onClick = { showUnsavedDialog = false }) {
                        Text("Keep Editing")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onDismiss()
                    }
                ) {
                    Text("Discard")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (hasUnsavedChanges) {
                showUnsavedDialog = true
            } else {
                onDismiss()
            }
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "New Task" else "Edit Task",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Priority",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TodoPriority.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = priority == option,
                        onClick = { priority = option },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TodoPriority.entries.size
                        )
                    ) {
                        Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TodoCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            Text(
                text = "Due Date",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { dueMillis = endOfDayOffset(0) },
                    label = { Text("Today") },
                    leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { dueMillis = endOfDayOffset(1) },
                    label = { Text("Tomorrow") }
                )
                AssistChip(
                    onClick = { dueMillis = endOfDayOffset(7) },
                    label = { Text("Next Week") }
                )
                if (dueMillis != null) {
                    AssistChip(
                        onClick = { dueMillis = null },
                        label = { Text("Clear (${formatDueDate(dueMillis!!)})") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pin to top",
                    style = MaterialTheme.typography.bodyLarge
                )
                Switch(
                    checked = isPinned,
                    onCheckedChange = { isPinned = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Global (all workspaces)",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    val wsName = File(initial?.workspacePath ?: activeWorkspace).name.ifBlank { "current workspace" }
                    Text(
                        text = if (isGlobalScope) "Visible across all workspaces" else "Scoped to $wsName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isGlobalScope,
                    onCheckedChange = { isGlobalScope = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Subtasks",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        breakdownError = null
                        isBreakingDown = true
                        sheetScope.launch {
                            onBreakDownWithAi(title, notes)
                                .onSuccess { result ->
                                    val existingNormalized = subtasks.mapTo(HashSet()) {
                                        it.title.trim().lowercase()
                                    }
                                    for (step in result.subtasks) {
                                        val cleanStep = step.trim()
                                        if (cleanStep.isNotEmpty() && existingNormalized.add(cleanStep.lowercase())) {
                                            subtasks.add(
                                                TodoSubtask(
                                                    id = UUID.randomUUID().toString(),
                                                    title = cleanStep
                                                )
                                            )
                                        }
                                    }
                                    if (initial == null) {
                                        if (priority == TodoPriority.MEDIUM && result.suggestedPriority != null) {
                                            priority = result.suggestedPriority
                                        }
                                        if (category == TodoCategory.GENERAL && result.suggestedCategory != null) {
                                            category = result.suggestedCategory
                                        }
                                    }
                                    isBreakingDown = false
                                }
                                .onFailure { err ->
                                    breakdownError = err.message ?: "Failed to break down task"
                                    isBreakingDown = false
                                }
                        }
                    },
                    enabled = title.isNotBlank() && !isBreakingDown,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    if (isBreakingDown) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Breaking down...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Break Down with AI")
                    }
                }
            }
            if (breakdownError != null) {
                Text(
                    text = breakdownError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            subtasks.forEachIndexed { idx, sub ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = sub.isDone,
                        onCheckedChange = { checked ->
                            subtasks[idx] = sub.copy(isDone = checked)
                        }
                    )
                    Text(
                        text = sub.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { subtasks.removeAt(idx) }) {
                        Icon(Icons.Default.Clear, contentDescription = "Remove subtask")
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = subtaskDraft,
                    onValueChange = { subtaskDraft = it },
                    placeholder = { Text("Add a subtask...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledIconButton(
                    onClick = {
                        if (subtaskDraft.isNotBlank()) {
                            subtasks.add(
                                TodoSubtask(
                                    id = UUID.randomUUID().toString(),
                                    title = subtaskDraft.trim()
                                )
                            )
                            subtaskDraft = ""
                        }
                    },
                    enabled = subtaskDraft.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add subtask")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(t("Cancel", "Cancelar"))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = saveCurrentTask,
                    enabled = title.isNotBlank()
                ) {
                    Text(if (initial == null) "Create Task" else "Save Changes")
                }
            }
        }
    }
}

private fun endOfDayOffset(daysFromToday: Int): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysFromToday)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun formatDueDate(millis: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
    return when {
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
        target.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR) -> "Tomorrow"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
    }
}
