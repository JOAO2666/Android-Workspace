package com.androidworkspace.ui.todo

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.androidworkspace.runtime.AgyProcessManager
import com.androidworkspace.runtime.EnvironmentBootstrapper
import com.androidworkspace.runtime.GlibcSymlinkManager
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.ScannedTodoComment
import com.androidworkspace.service.WorkspaceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class TodoViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TodoRepository.getInstance(application)
    private val appSettings = AppSettings.getInstance(application)
    private val workspaceManager = WorkspaceManager(application)
    private val bootstrapper = EnvironmentBootstrapper(application)
    private val processManager = AgyProcessManager(GlibcSymlinkManager(application), bootstrapper)

    val activeWorkspace: StateFlow<String> = appSettings.activeWorkspace

    private val _showAllWorkspaces = MutableStateFlow(false)
    val showAllWorkspaces: StateFlow<Boolean> = _showAllWorkspaces.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _quickInputDraft = MutableStateFlow("")
    val quickInputDraft: StateFlow<String> = _quickInputDraft.asStateFlow()

    private val _selectedFilter = MutableStateFlow(TodoFilter.ALL)
    val selectedFilter: StateFlow<TodoFilter> = _selectedFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<TodoCategory?>(null)
    val selectedCategory: StateFlow<TodoCategory?> = _selectedCategory.asStateFlow()

    private val _selectedSort = MutableStateFlow(TodoSort.SMART)
    val selectedSort: StateFlow<TodoSort> = _selectedSort.asStateFlow()

    private val _pendingOpenCreateSheet = MutableStateFlow(false)
    val pendingOpenCreateSheet: StateFlow<Boolean> = _pendingOpenCreateSheet.asStateFlow()

    fun requestOpenCreateSheet() {
        _pendingOpenCreateSheet.value = true
    }

    fun consumeOpenCreateSheet() {
        _pendingOpenCreateSheet.value = false
    }

    private val scopedTodos: Flow<List<TodoItem>> = combine(
        repository.items,
        activeWorkspace,
        _showAllWorkspaces
    ) { items, workspace, showAll ->
        if (showAll) {
            items
        } else {
            items.filter { it.workspacePath == null || it.workspacePath == workspace }
        }
    }

    val stats: StateFlow<TodoStats> = scopedTodos
        .map { list ->
            val now = System.currentTimeMillis()
            val activeItems = list.filterNot { it.isDone }
            TodoStats(
                total = list.size,
                active = activeItems.size,
                completed = list.count { it.isDone },
                highPriorityActive = activeItems.count {
                    it.priority == TodoPriority.HIGH || it.priority == TodoPriority.URGENT
                },
                overdueActive = activeItems.count { it.dueDateMillis != null && it.dueDateMillis < now }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodoStats())

    val filteredTodos: StateFlow<List<TodoItem>> = combine(
        scopedTodos,
        _searchQuery,
        _selectedFilter,
        _selectedCategory,
        _selectedSort
    ) { items, query, filter, category, sort ->
        filterAndSort(items, query, filter, category, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setShowAllWorkspaces(showAll: Boolean) {
        _showAllWorkspaces.value = showAll
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setQuickInputDraft(draft: String) {
        _quickInputDraft.value = draft
    }

    fun setFilter(filter: TodoFilter) {
        _selectedFilter.value = filter
    }

    fun setCategory(category: TodoCategory?) {
        _selectedCategory.value = category
    }

    fun setSort(sort: TodoSort) {
        _selectedSort.value = sort
    }

    fun addTodo(
        title: String,
        notes: String = "",
        priority: TodoPriority = TodoPriority.MEDIUM,
        category: TodoCategory = TodoCategory.GENERAL,
        dueDateMillis: Long? = null,
        isPinned: Boolean = false,
        subtasks: List<TodoSubtask> = emptyList(),
        workspacePath: String? = appSettings.activeWorkspace.value
    ): TodoItem? = repository.addItem(
        title = title,
        notes = notes,
        priority = priority,
        category = category,
        dueDateMillis = dueDateMillis,
        isPinned = isPinned,
        subtasks = subtasks,
        workspacePath = workspacePath
    )

    fun addTodoFromQuickInput(
        rawInput: String,
        workspacePath: String? = appSettings.activeWorkspace.value
    ): TodoItem? {
        val parsed = TodoQuickInputParser.parse(rawInput)
        if (parsed.title.isBlank()) return null
        return repository.addItem(
            title = parsed.title,
            priority = parsed.priority,
            category = parsed.category,
            dueDateMillis = parsed.dueDateMillis,
            workspacePath = workspacePath
        )
    }

    fun moveTodoUp(id: String) {
        if (_selectedSort.value != TodoSort.MANUAL) return
        val currentList = filteredTodos.value
        val index = currentList.indexOfFirst { it.id == id }
        if (index > 0) {
            repository.swapOrder(currentList[index].id, currentList[index - 1].id)
        }
    }

    fun moveTodoDown(id: String) {
        if (_selectedSort.value != TodoSort.MANUAL) return
        val currentList = filteredTodos.value
        val index = currentList.indexOfFirst { it.id == id }
        if (index in 0 until currentList.lastIndex) {
            repository.swapOrder(currentList[index].id, currentList[index + 1].id)
        }
    }

    fun updateTodo(item: TodoItem) = repository.updateItem(item)
    fun toggleDone(id: String) = repository.toggleDone(id)
    fun markDone(id: String) = repository.markDone(id)
    fun togglePin(id: String) = repository.togglePin(id)
    fun deleteTodo(id: String): TodoItem? = repository.deleteItem(id)
    fun restoreTodo(item: TodoItem) = repository.restoreItem(item)
    fun restoreTodos(items: List<TodoItem>) = repository.restoreItems(items)
    fun batchSetDone(ids: Set<String>, isDone: Boolean) = repository.batchSetDone(ids, isDone)
    fun batchSetPinned(ids: Set<String>, isPinned: Boolean) = repository.batchSetPinned(ids, isPinned)
    fun batchDelete(ids: Set<String>): List<TodoItem> = repository.batchDelete(ids)
    fun addSubtask(todoId: String, title: String) = repository.addSubtask(todoId, title)
    fun toggleSubtask(todoId: String, subtaskId: String) = repository.toggleSubtask(todoId, subtaskId)
    fun deleteSubtask(todoId: String, subtaskId: String) = repository.deleteSubtask(todoId, subtaskId)
    fun clearCompleted(): List<TodoItem> = repository.clearCompleted(
        workspacePath = activeWorkspace.value,
        includeAllWorkspaces = _showAllWorkspaces.value
    )

    fun exportMarkdownText(): String = TodoMarkdownCodec.exportMarkdown(repository.items.value)

    suspend fun exportTodosToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val items = repository.items.value
            val json = repository.exportJson(items)
            val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Unable to open output stream for export.")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(json)
            }
            items.size
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun importTodosFromUri(uri: Uri): Result<TodoImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to open input stream for import.")
            val raw = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val trimmed = raw.trimStart('\uFEFF').trimStart()
            if (trimmed.isBlank()) {
                throw IllegalArgumentException("Selected file is empty.")
            }
            val parsed = if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                repository.decodeImportJson(trimmed)
            } else {
                TodoMarkdownCodec.parseMarkdown(trimmed, workspacePath = activeWorkspace.value)
            }
            if (parsed.isEmpty()) {
                throw IllegalArgumentException("No tasks found in selected file.")
            }
            repository.importItems(parsed)
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun breakDownTaskWithAi(title: String, notes: String): Result<AiBreakdownResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanTitle = title.trim()
                if (cleanTitle.isEmpty()) {
                    throw IllegalArgumentException("Enter a task title before breaking it down.")
                }

                val prompt = buildString {
                    appendLine("Break down the following task into 3 to 7 concrete, actionable subtasks.")
                    appendLine("Return ONLY a JSON object with this schema:")
                    appendLine("""{"subtasks": ["step 1", "step 2", ...], "priority": "LOW|MEDIUM|HIGH|URGENT", "category": "GENERAL|CODING|BUGFIX|REVIEW|IDEAS"}""")
                    appendLine()
                    appendLine("Task: $cleanTitle")
                    if (notes.isNotBlank()) {
                        appendLine("Notes: ${notes.trim()}")
                    }
                }

                val wsPath = activeWorkspace.value
                val workingDir = File(wsPath).takeIf { it.exists() && it.isDirectory }
                    ?: bootstrapper.homeDir

                val rawOutput = when (val activeEngine = appSettings.selectedEngine.value) {
                    com.androidworkspace.service.EngineType.OPENCODE -> {
                        val ocMgr = com.androidworkspace.runtime.OpenCodeInstallManager.getInstance(getApplication())
                        if (!ocMgr.isInstalled()) {
                            throw IllegalStateException("OpenCode runtime is not installed. Install it in Engine Hub.")
                        }
                        com.androidworkspace.chat.OpenCodeStreamAdapter(getApplication()).runOneShot(
                            prompt = prompt,
                            model = appSettings.modelForEngine(activeEngine),
                            workingDir = workingDir.absolutePath
                        ).getOrElse { err ->
                            throw IllegalStateException(err.message ?: "OpenCode breakdown failed", err)
                        }
                    }
                    com.androidworkspace.service.EngineType.CODEX -> {
                        val codexMgr = com.androidworkspace.runtime.CodexInstallManager.getInstance(getApplication())
                        if (!codexMgr.isInstalled()) {
                            throw IllegalStateException("Codex CLI is not installed. Install it in Engine Hub.")
                        }
                        com.androidworkspace.chat.CodexStreamAdapter(getApplication()).runOneShot(
                            prompt = prompt,
                            model = appSettings.modelForEngine(activeEngine),
                            workingDir = workingDir.absolutePath
                        )
                    }
                    com.androidworkspace.service.EngineType.AGY -> {
                        if (!GlibcSymlinkManager(getApplication()).isEngineInstalled()) {
                            throw IllegalStateException("Antigravity engine is not installed. Install it in Engine Hub.")
                        }
                        val result = processManager.runPrintPrompt(
                            prompt = prompt,
                            model = appSettings.selectedModel.value,
                            workingDir = workingDir,
                            timeoutMs = 45_000L
                        )
                        if (result.exitCode != 0) {
                            val err = result.stderr.ifBlank { result.stdout }.trim()
                            throw IllegalStateException(
                                err.ifBlank { "AI breakdown failed with exit code ${result.exitCode}" }
                            )
                        }
                        result.stdout.ifBlank { result.stderr.trim() }
                    }
                }
                val parsed = TodoAiParsers.parseBreakdownResult(rawOutput)
                if (parsed.subtasks.isEmpty()) {
                    throw IllegalStateException("No subtasks could be parsed from AI response.")
                }
                parsed
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

    suspend fun scanWorkspaceTodoComments(): Result<List<ScannedTodoComment>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val wsPath = activeWorkspace.value
                val scanned = workspaceManager.scanWorkspaceTodoComments(wsPath)
                val existingInWorkspace = repository.items.value.filter {
                    it.workspacePath == null || it.workspacePath == wsPath
                }
                val existingTitles = existingInWorkspace.mapTo(HashSet()) {
                    it.title.trim().lowercase()
                }
                val existingLocations = HashSet<String>()
                for (item in existingInWorkspace) {
                    item.notes.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { existingLocations.add(it) }
                }
                scanned.filterNot { comment ->
                    val locationKey = "${comment.filePath}:${comment.lineNumber}"
                    val normalizedTitle = "[${comment.tag}] ${comment.text}".trim().lowercase()
                    val plainTitle = comment.text.trim().lowercase()
                    locationKey in existingLocations ||
                        normalizedTitle in existingTitles ||
                        plainTitle in existingTitles
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

    fun importScannedTodoComments(comments: List<ScannedTodoComment>): Int {
        val wsPath = activeWorkspace.value
        var count = 0
        for (c in comments) {
            val category = when (c.tag.uppercase()) {
                "FIXME", "BUG" -> TodoCategory.BUGFIX
                else -> TodoCategory.CODING
            }
            val priority = when (c.tag.uppercase()) {
                "BUG" -> TodoPriority.HIGH
                "FIXME" -> TodoPriority.HIGH
                else -> TodoPriority.MEDIUM
            }
            val added = addTodo(
                title = "[${c.tag}] ${c.text}",
                notes = "${c.filePath}:${c.lineNumber}\n${c.rawLine}",
                priority = priority,
                category = category,
                workspacePath = wsPath
            )
            if (added != null) count++
        }
        return count
    }

    companion object {
        internal fun filterAndSort(
            items: List<TodoItem>,
            query: String,
            filter: TodoFilter,
            category: TodoCategory?,
            sort: TodoSort
        ): List<TodoItem> {
            val trimmedQuery = query.trim().lowercase()
            val filtered = items.asSequence()
                .filter { item ->
                    when (filter) {
                        TodoFilter.ALL -> true
                        TodoFilter.ACTIVE -> !item.isDone
                        TodoFilter.PINNED -> item.isPinned
                        TodoFilter.HIGH_PRIORITY ->
                            !item.isDone && (item.priority == TodoPriority.HIGH || item.priority == TodoPriority.URGENT)
                        TodoFilter.COMPLETED -> item.isDone
                    }
                }
                .filter { item -> category == null || item.category == category }
                .filter { item ->
                    if (trimmedQuery.isEmpty()) {
                        true
                    } else {
                        item.title.lowercase().contains(trimmedQuery) ||
                            item.notes.lowercase().contains(trimmedQuery) ||
                            item.subtasks.any { it.title.lowercase().contains(trimmedQuery) }
                    }
                }

            val comparator: Comparator<TodoItem> = when (sort) {
                TodoSort.SMART -> compareBy<TodoItem>(
                    { it.isDone },
                    { !it.isPinned },
                    { -it.priority.weight },
                    { it.dueDateMillis ?: Long.MAX_VALUE },
                    { -it.createdAt }
                )
                TodoSort.MANUAL -> compareBy<TodoItem>(
                    { it.orderIndex },
                    { -it.createdAt }
                )
                TodoSort.PRIORITY -> compareBy<TodoItem>(
                    { it.isDone },
                    { -it.priority.weight },
                    { -it.createdAt }
                )
                TodoSort.DUE_DATE -> compareBy<TodoItem>(
                    { it.isDone },
                    { it.dueDateMillis ?: Long.MAX_VALUE },
                    { -it.priority.weight }
                )
                TodoSort.NEWEST -> compareByDescending { it.createdAt }
                TodoSort.TITLE -> compareBy<TodoItem>({ it.isDone }, { it.title.lowercase() })
            }

            return filtered.sortedWith(comparator).toList()
        }
    }
}
