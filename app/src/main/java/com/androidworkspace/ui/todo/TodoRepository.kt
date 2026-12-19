package com.androidworkspace.ui.todo

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Summary of a To-Do import operation.
 */
data class TodoImportResult(
    val added: Int,
    val updated: Int,
    val skipped: Int
)

/**
 * Codec for exporting and parsing To-Do lists in Markdown checklist format.
 */
object TodoMarkdownCodec {
    private val TOP_LEVEL_TASK_REGEX = Regex("""^[-*]\s+\[([ xX])]\s+(.+)$""")
    private val SUBTASK_REGEX = Regex("""^\s+[-*]\s+\[([ xX])]\s+(.+)$""")

    fun exportMarkdown(items: List<TodoItem>): String {
        if (items.isEmpty()) return ""
        return buildString {
            items.forEachIndexed { index, item ->
                val check = if (item.isDone) "x" else " "
                append("- [").append(check).append("] ").append(item.title)
                item.subtasks.forEach { sub ->
                    val subCheck = if (sub.isDone) "x" else " "
                    append("\n  - [").append(subCheck).append("] ").append(sub.title)
                }
                if (index < items.lastIndex) {
                    append('\n')
                }
            }
        }
    }

    fun parseMarkdown(raw: String, workspacePath: String? = null): List<TodoItem> {
        if (raw.isBlank()) return emptyList()
        val normalizedWorkspace = workspacePath?.trim()?.ifBlank { null }
        val now = System.currentTimeMillis()
        val result = mutableListOf<TodoItem>()
        val currentSubtasks = mutableListOf<TodoSubtask>()
        var currentTitle: String? = null
        var currentDone = false

        fun flushCurrent() {
            val title = currentTitle?.trim()
            if (!title.isNullOrEmpty()) {
                result.add(
                    TodoItem(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        isDone = currentDone,
                        subtasks = currentSubtasks.toList(),
                        workspacePath = normalizedWorkspace,
                        orderIndex = result.size,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            currentTitle = null
            currentDone = false
            currentSubtasks.clear()
        }

        for (line in raw.lineSequence()) {
            val subMatch = SUBTASK_REGEX.matchEntire(line)
            if (subMatch != null && currentTitle != null) {
                val subDone = subMatch.groupValues[1].equals("x", ignoreCase = true)
                val subTitle = subMatch.groupValues[2].trim()
                if (subTitle.isNotEmpty()) {
                    currentSubtasks.add(
                        TodoSubtask(
                            id = UUID.randomUUID().toString(),
                            title = subTitle,
                            isDone = subDone
                        )
                    )
                }
                continue
            }

            val topMatch = TOP_LEVEL_TASK_REGEX.matchEntire(line)
            if (topMatch != null) {
                flushCurrent()
                currentDone = topMatch.groupValues[1].equals("x", ignoreCase = true)
                currentTitle = topMatch.groupValues[2].trim()
            }
        }
        flushCurrent()
        return result
    }
}

/**
 * Thread-safe, atomic JSON-backed repository for [TodoItem] persistence.
 */
class TodoRepository(private val storageFile: File) {

    private val lock = Any()
    private val _items = MutableStateFlow(loadFromDisk())
    val items: StateFlow<List<TodoItem>> = _items.asStateFlow()

    fun addItem(
        title: String,
        notes: String = "",
        priority: TodoPriority = TodoPriority.MEDIUM,
        category: TodoCategory = TodoCategory.GENERAL,
        dueDateMillis: Long? = null,
        isPinned: Boolean = false,
        subtasks: List<TodoSubtask> = emptyList(),
        workspacePath: String? = null
    ): TodoItem? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val normalizedWorkspace = workspacePath?.trim()?.ifBlank { null }
        val now = System.currentTimeMillis()
        var createdItem: TodoItem? = null
        mutate { current ->
            val nextOrderIndex = (current.minOfOrNull { it.orderIndex } ?: 0) - 1
            val item = TodoItem(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                notes = notes.trim(),
                isDone = false,
                isPinned = isPinned,
                priority = priority,
                category = category,
                dueDateMillis = dueDateMillis,
                subtasks = subtasks.filter { it.title.isNotBlank() },
                workspacePath = normalizedWorkspace,
                orderIndex = nextOrderIndex,
                createdAt = now,
                updatedAt = now
            )
            createdItem = item
            listOf(item) + current
        }
        return createdItem
    }

    fun updateItem(updated: TodoItem) {
        val cleanTitle = updated.title.trim()
        if (cleanTitle.isEmpty()) return
        val normalized = updated.copy(
            title = cleanTitle,
            notes = updated.notes.trim(),
            subtasks = updated.subtasks.filter { it.title.isNotBlank() },
            workspacePath = updated.workspacePath?.trim()?.ifBlank { null },
            updatedAt = System.currentTimeMillis()
        )
        mutate { current ->
            current.map { if (it.id == normalized.id) normalized else it }
        }
    }

    fun toggleDone(id: String) {
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id == id) item.copy(isDone = !item.isDone, updatedAt = now) else item
            }
        }
    }

    fun markDone(id: String) {
        mutate { current ->
            val target = current.firstOrNull { it.id == id }
            if (target == null || target.isDone) {
                current
            } else {
                val now = System.currentTimeMillis()
                current.map { item ->
                    if (item.id == id) item.copy(isDone = true, updatedAt = now) else item
                }
            }
        }
    }

    fun togglePin(id: String) {
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id == id) item.copy(isPinned = !item.isPinned, updatedAt = now) else item
            }
        }
    }

    fun deleteItem(id: String): TodoItem? {
        var removed: TodoItem? = null
        mutate { current ->
            removed = current.firstOrNull { it.id == id }
            current.filterNot { it.id == id }
        }
        return removed
    }

    fun restoreItem(item: TodoItem) {
        mutate { current ->
            if (current.any { it.id == item.id }) current else listOf(item) + current
        }
    }

    fun restoreItems(items: List<TodoItem>) {
        if (items.isEmpty()) return
        mutate { current ->
            val existingIds = current.mapTo(HashSet()) { it.id }
            val toRestore = items.filter { it.id !in existingIds }
            if (toRestore.isEmpty()) current else toRestore + current
        }
    }

    fun swapOrder(firstId: String, secondId: String) {
        if (firstId == secondId) return
        mutate { current ->
            val first = current.firstOrNull { it.id == firstId } ?: return@mutate current
            val second = current.firstOrNull { it.id == secondId } ?: return@mutate current
            val now = System.currentTimeMillis()

            if (first.orderIndex != second.orderIndex) {
                current.map { item ->
                    when (item.id) {
                        firstId -> item.copy(orderIndex = second.orderIndex, updatedAt = now)
                        secondId -> item.copy(orderIndex = first.orderIndex, updatedAt = now)
                        else -> item
                    }
                }
            } else {
                // Normalize colliding orderIndex values deterministically before swapping.
                val sortedIds = current
                    .sortedWith(compareBy<TodoItem>({ it.orderIndex }, { -it.createdAt }))
                    .map { it.id }
                val indexMap = HashMap<String, Int>(sortedIds.size)
                sortedIds.forEachIndexed { idx, id -> indexMap[id] = idx }
                val firstOrder = indexMap[firstId] ?: return@mutate current
                val secondOrder = indexMap[secondId] ?: return@mutate current
                indexMap[firstId] = secondOrder
                indexMap[secondId] = firstOrder
                current.map { item ->
                    val newOrder = indexMap[item.id] ?: item.orderIndex
                    if (item.id == firstId || item.id == secondId) {
                        item.copy(orderIndex = newOrder, updatedAt = now)
                    } else if (newOrder != item.orderIndex) {
                        item.copy(orderIndex = newOrder)
                    } else {
                        item
                    }
                }
            }
        }
    }

    fun batchSetDone(ids: Set<String>, isDone: Boolean) {
        if (ids.isEmpty()) return
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id in ids) item.copy(isDone = isDone, updatedAt = now) else item
            }
        }
    }

    fun batchSetPinned(ids: Set<String>, isPinned: Boolean) {
        if (ids.isEmpty()) return
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id in ids) item.copy(isPinned = isPinned, updatedAt = now) else item
            }
        }
    }

    fun batchDelete(ids: Set<String>): List<TodoItem> {
        if (ids.isEmpty()) return emptyList()
        var removed: List<TodoItem> = emptyList()
        mutate { current ->
            removed = current.filter { it.id in ids }
            current.filterNot { it.id in ids }
        }
        return removed
    }

    fun addSubtask(todoId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val subtask = TodoSubtask(id = UUID.randomUUID().toString(), title = clean, isDone = false)
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id == todoId) {
                    item.copy(subtasks = item.subtasks + subtask, updatedAt = now)
                } else {
                    item
                }
            }
        }
    }

    fun toggleSubtask(todoId: String, subtaskId: String) {
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id == todoId) {
                    item.copy(
                        subtasks = item.subtasks.map { sub ->
                            if (sub.id == subtaskId) sub.copy(isDone = !sub.isDone) else sub
                        },
                        updatedAt = now
                    )
                } else {
                    item
                }
            }
        }
    }

    fun deleteSubtask(todoId: String, subtaskId: String) {
        mutate { current ->
            val now = System.currentTimeMillis()
            current.map { item ->
                if (item.id == todoId) {
                    item.copy(
                        subtasks = item.subtasks.filterNot { it.id == subtaskId },
                        updatedAt = now
                    )
                } else {
                    item
                }
            }
        }
    }

    fun clearCompleted(
        workspacePath: String? = null,
        includeAllWorkspaces: Boolean = true
    ): List<TodoItem> {
        val normalizedScope = workspacePath?.trim()?.ifBlank { null }
        var removed: List<TodoItem> = emptyList()
        mutate { current ->
            val shouldRemove: (TodoItem) -> Boolean = { item ->
                item.isDone && (
                    includeAllWorkspaces ||
                        item.workspacePath == null ||
                        item.workspacePath == normalizedScope
                    )
            }
            removed = current.filter(shouldRemove)
            current.filterNot(shouldRemove)
        }
        return removed
    }

    fun exportJson(items: List<TodoItem> = _items.value): String = encodeJson(items)

    fun decodeImportJson(raw: String): List<TodoItem> {
        val trimmed = raw.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) return emptyList()
        val array = if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            obj.optJSONArray("items") ?: JSONArray()
        } else {
            JSONArray(trimmed)
        }
        return decodeJsonArray(array)
    }

    fun importItems(imported: List<TodoItem>): TodoImportResult {
        if (imported.isEmpty()) return TodoImportResult(added = 0, updated = 0, skipped = 0)
        var added = 0
        var updated = 0
        var skipped = 0
        mutate { current ->
            val byId = current.associateBy { it.id }.toMutableMap()
            val newItems = mutableListOf<TodoItem>()
            for (incoming in imported) {
                val cleanTitle = incoming.title.trim()
                if (cleanTitle.isEmpty()) {
                    skipped++
                    continue
                }
                val normalizedIncoming = incoming.copy(
                    title = cleanTitle,
                    notes = incoming.notes.trim(),
                    subtasks = incoming.subtasks.mapNotNull { sub ->
                        val subTitle = sub.title.trim()
                        if (subTitle.isEmpty()) null else sub.copy(title = subTitle)
                    },
                    workspacePath = incoming.workspacePath?.trim()?.ifBlank { null }
                )
                val existing = byId[normalizedIncoming.id]
                if (existing == null) {
                    byId[normalizedIncoming.id] = normalizedIncoming
                    newItems.add(normalizedIncoming)
                    added++
                } else if (normalizedIncoming.updatedAt > existing.updatedAt) {
                    byId[normalizedIncoming.id] = normalizedIncoming
                    updated++
                } else {
                    skipped++
                }
            }
            val updatedCurrent = current.map { byId[it.id] ?: it }
            newItems + updatedCurrent
        }
        return TodoImportResult(added = added, updated = updated, skipped = skipped)
    }

    private inline fun mutate(transform: (List<TodoItem>) -> List<TodoItem>) {
        synchronized(lock) {
            val next = transform(_items.value)
            _items.value = next
            saveToDisk(next)
        }
    }

    private fun loadFromDisk(): List<TodoItem> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val raw = storageFile.readText()
            if (raw.isBlank()) return emptyList()
            decodeJson(raw)
        } catch (_: Exception) {
            backupCorruptFile()
            emptyList()
        }
    }

    private fun backupCorruptFile() {
        try {
            if (storageFile.exists()) {
                val backup = File(storageFile.parentFile, "${storageFile.name}.corrupt")
                if (!storageFile.renameTo(backup)) {
                    storageFile.copyTo(backup, overwrite = true)
                }
            }
        } catch (_: Exception) {
            // Best-effort backup only
        }
    }

    private fun saveToDisk(list: List<TodoItem>) {
        try {
            val encoded = encodeJson(list)
            storageFile.parentFile?.mkdirs()
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(encoded)
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(encoded)
                tmp.delete()
            }
        } catch (_: Exception) {
            // Keep in-memory state if disk write fails
        }
    }

    companion object {
        private const val FILE_NAME = "agya_todos.json"

        @Volatile
        private var INSTANCE: TodoRepository? = null

        fun getInstance(context: Context): TodoRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TodoRepository(
                    File(context.applicationContext.filesDir, FILE_NAME)
                ).also { INSTANCE = it }
            }
        }

        internal fun encodeJson(items: List<TodoItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("notes", item.notes)
                    put("isDone", item.isDone)
                    put("isPinned", item.isPinned)
                    put("priority", item.priority.name)
                    put("category", item.category.name)
                    if (item.dueDateMillis != null) {
                        put("dueDateMillis", item.dueDateMillis)
                    } else {
                        put("dueDateMillis", JSONObject.NULL)
                    }
                    if (item.workspacePath != null) {
                        put("workspacePath", item.workspacePath)
                    } else {
                        put("workspacePath", JSONObject.NULL)
                    }
                    put("orderIndex", item.orderIndex)
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                    val subArray = JSONArray()
                    item.subtasks.forEach { sub ->
                        subArray.put(
                            JSONObject().apply {
                                put("id", sub.id)
                                put("title", sub.title)
                                put("isDone", sub.isDone)
                            }
                        )
                    }
                    put("subtasks", subArray)
                }
                array.put(obj)
            }
            return array.toString()
        }

        internal fun decodeJson(raw: String): List<TodoItem> = decodeJsonArray(JSONArray(raw))

        private fun JSONObject.optNonNullString(key: String): String =
            if (isNull(key)) "" else optString(key, "")

        internal fun decodeJsonArray(array: JSONArray): List<TodoItem> {
            val result = ArrayList<TodoItem>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optNonNullString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                val title = obj.optNonNullString("title").trim()
                if (title.isEmpty()) continue
                val subArray = obj.optJSONArray("subtasks")
                val subtasks = mutableListOf<TodoSubtask>()
                if (subArray != null) {
                    for (j in 0 until subArray.length()) {
                        val subObj = subArray.optJSONObject(j) ?: continue
                        val subTitle = subObj.optNonNullString("title").trim()
                        if (subTitle.isNotEmpty()) {
                            subtasks.add(
                                TodoSubtask(
                                    id = subObj.optNonNullString("id").takeIf { it.isNotBlank() }
                                        ?: UUID.randomUUID().toString(),
                                    title = subTitle,
                                    isDone = subObj.optBoolean("isDone", false)
                                )
                            )
                        }
                    }
                }
                val due = if (obj.isNull("dueDateMillis")) null else obj.optLong("dueDateMillis", 0L).takeIf { it > 0L }
                val workspacePath = obj.optNonNullString("workspacePath").trim().ifBlank { null }
                val orderIndex = if (obj.has("orderIndex") && !obj.isNull("orderIndex")) {
                    obj.optInt("orderIndex", i)
                } else {
                    i
                }
                result.add(
                    TodoItem(
                        id = id,
                        title = title,
                        notes = obj.optNonNullString("notes"),
                        isDone = obj.optBoolean("isDone", false),
                        isPinned = obj.optBoolean("isPinned", false),
                        priority = TodoPriority.fromName(obj.optNonNullString("priority")),
                        category = TodoCategory.fromName(obj.optNonNullString("category")),
                        dueDateMillis = due,
                        subtasks = subtasks,
                        workspacePath = workspacePath,
                        orderIndex = orderIndex,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
            return result
        }
    }
}
