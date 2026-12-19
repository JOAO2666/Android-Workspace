package com.androidworkspace.ui.todo

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TodoRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addTogglePinSubtasksAndPersistAcrossReload() {
        val file = tempFolder.newFile("todos.json")
        file.delete()

        val repo = TodoRepository(file)
        val created = repo.addItem(
            title = "Ship MD3 To-Do List",
            notes = "Right above Terminal",
            priority = TodoPriority.HIGH,
            category = TodoCategory.CODING,
            isPinned = true
        )
        assertNotNull(created)
        val id = created!!.id
        repo.addSubtask(id, "Wire drawer entry")
        val subId = repo.items.value.first().subtasks.first().id
        repo.toggleSubtask(id, subId)
        repo.toggleDone(id)

        val reloaded = TodoRepository(file)
        assertEquals(1, reloaded.items.value.size)
        val item = reloaded.items.value.first()
        assertEquals("Ship MD3 To-Do List", item.title)
        assertEquals(TodoPriority.HIGH, item.priority)
        assertEquals(TodoCategory.CODING, item.category)
        assertTrue(item.isPinned)
        assertTrue(item.isDone)
        assertEquals(1, item.subtasks.size)
        assertTrue(item.subtasks.first().isDone)
    }

    @Test
    fun filterAndSort_ordersPinnedAndPriorityBeforeCompleted() {
        val low = TodoItem(id = "1", title = "Low", priority = TodoPriority.LOW, createdAt = 1L)
        val urgent = TodoItem(id = "2", title = "Urgent", priority = TodoPriority.URGENT, createdAt = 2L)
        val pinned = TodoItem(id = "3", title = "Pinned", priority = TodoPriority.LOW, isPinned = true, createdAt = 3L)
        val done = TodoItem(id = "4", title = "Done", priority = TodoPriority.URGENT, isDone = true, createdAt = 4L)

        val sorted = TodoViewModel.filterAndSort(
            items = listOf(low, done, urgent, pinned),
            query = "",
            filter = TodoFilter.ALL,
            category = null,
            sort = TodoSort.SMART
        )

        assertEquals(listOf("3", "2", "1", "4"), sorted.map { it.id })

        val activeOnly = TodoViewModel.filterAndSort(
            items = listOf(low, done, urgent, pinned),
            query = "urg",
            filter = TodoFilter.ACTIVE,
            category = null,
            sort = TodoSort.SMART
        )
        assertEquals(listOf("2"), activeOnly.map { it.id })
        assertFalse(activeOnly.first().isDone)
    }

    @Test
    fun workspacePathPersistenceAndLegacyJsonFallback() {
        val file = tempFolder.newFile("legacy_todos.json")
        file.writeText(
            """
            [
              {
                "id": "legacy-1",
                "title": "Legacy first",
                "notes": "",
                "isDone": false,
                "isPinned": false,
                "priority": "MEDIUM",
                "category": "GENERAL",
                "dueDateMillis": null,
                "createdAt": 100,
                "updatedAt": 100,
                "subtasks": []
              },
              {
                "id": "legacy-2",
                "title": "Legacy second",
                "notes": "",
                "isDone": false,
                "isPinned": false,
                "priority": "HIGH",
                "category": "CODING",
                "dueDateMillis": null,
                "createdAt": 200,
                "updatedAt": 200,
                "subtasks": []
              }
            ]
            """.trimIndent()
        )

        val repo = TodoRepository(file)
        assertEquals(2, repo.items.value.size)
        assertNull(repo.items.value[0].workspacePath)
        assertEquals(0, repo.items.value[0].orderIndex)
        assertNull(repo.items.value[1].workspacePath)
        assertEquals(1, repo.items.value[1].orderIndex)

        val scoped = repo.addItem(
            title = "Scoped task",
            workspacePath = "  /data/project-a  "
        )
        assertNotNull(scoped)
        assertEquals("/data/project-a", scoped!!.workspacePath)
        assertEquals(-1, scoped.orderIndex)

        val reloaded = TodoRepository(file)
        val reloadedScoped = reloaded.items.value.first { it.id == scoped.id }
        assertEquals("/data/project-a", reloadedScoped.workspacePath)
        assertEquals(-1, reloadedScoped.orderIndex)
    }

    @Test
    fun swapOrder_handlesDistinctAndEqualOrderIndicesDeterministically() {
        val file = tempFolder.newFile("order_todos.json")
        file.delete()

        val repo = TodoRepository(file)
        val first = repo.addItem("First")!!
        val second = repo.addItem("Second")!!
        // Second was added after first, so second.orderIndex == -2 < first.orderIndex == -1
        val initialSorted = TodoViewModel.filterAndSort(
            items = repo.items.value,
            query = "",
            filter = TodoFilter.ALL,
            category = null,
            sort = TodoSort.MANUAL
        )
        assertEquals(listOf(second.id, first.id), initialSorted.map { it.id })

        repo.swapOrder(first.id, second.id)
        val swappedSorted = TodoViewModel.filterAndSort(
            items = repo.items.value,
            query = "",
            filter = TodoFilter.ALL,
            category = null,
            sort = TodoSort.MANUAL
        )
        assertEquals(listOf(first.id, second.id), swappedSorted.map { it.id })

        // Test equal orderIndex collision fallback
        val collidingFile = tempFolder.newFile("colliding_order.json")
        collidingFile.writeText(
            TodoRepository.encodeJson(
                listOf(
                    TodoItem(id = "a", title = "A", orderIndex = 0, createdAt = 200L),
                    TodoItem(id = "b", title = "B", orderIndex = 0, createdAt = 100L)
                )
            )
        )
        val collidingRepo = TodoRepository(collidingFile)
        collidingRepo.swapOrder("a", "b")
        val afterCollisionSwap = TodoViewModel.filterAndSort(
            items = collidingRepo.items.value,
            query = "",
            filter = TodoFilter.ALL,
            category = null,
            sort = TodoSort.MANUAL
        )
        assertEquals(listOf("b", "a"), afterCollisionSwap.map { it.id })
    }

    @Test
    fun batchOperationsAndScopeAwareClearCompleted() {
        val file = tempFolder.newFile("batch_todos.json")
        file.delete()

        val repo = TodoRepository(file)
        val wsA = repo.addItem("Task A", workspacePath = "/ws/a")!!
        val wsB = repo.addItem("Task B", workspacePath = "/ws/b")!!
        val global = repo.addItem("Global", workspacePath = null)!!

        val ids = setOf(wsA.id, wsB.id)
        repo.batchSetDone(ids, true)
        repo.batchSetPinned(setOf(wsA.id, global.id), true)

        assertTrue(repo.items.value.first { it.id == wsA.id }.isDone)
        assertTrue(repo.items.value.first { it.id == wsB.id }.isDone)
        assertFalse(repo.items.value.first { it.id == global.id }.isDone)
        assertTrue(repo.items.value.first { it.id == wsA.id }.isPinned)
        assertTrue(repo.items.value.first { it.id == global.id }.isPinned)

        // Clear completed only in /ws/a scope (should remove wsA, keep wsB)
        val clearedInA = repo.clearCompleted(workspacePath = "/ws/a", includeAllWorkspaces = false)
        assertEquals(listOf(wsA.id), clearedInA.map { it.id })
        assertTrue(repo.items.value.any { it.id == wsB.id })

        // Batch delete & restoreItems
        val deleted = repo.batchDelete(setOf(wsB.id, global.id))
        assertEquals(2, deleted.size)
        assertTrue(repo.items.value.isEmpty())

        repo.restoreItems(deleted)
        assertEquals(2, repo.items.value.size)
    }

    @Test
    fun markDoneIsIdempotent() {
        val file = tempFolder.newFile("mark_done_todos.json")
        file.delete()

        val repo = TodoRepository(file)
        val item = repo.addItem("Run tests")!!
        assertFalse(repo.items.value.first().isDone)

        repo.markDone(item.id)
        val afterFirstMark = repo.items.value.first()
        assertTrue(afterFirstMark.isDone)

        // Calling markDone again should be a no-op
        repo.markDone(item.id)
        val afterSecondMark = repo.items.value.first()
        assertTrue(afterSecondMark.isDone)
        assertEquals(afterFirstMark.updatedAt, afterSecondMark.updatedAt)

        // Unknown ID should also be safe
        repo.markDone("non-existent-id")
        assertEquals(1, repo.items.value.size)
    }

    @Test
    fun importItems_mergesByIdAndRespectsUpdatedAt() {
        val file = tempFolder.newFile("import_merge_todos.json")
        file.delete()

        val repo = TodoRepository(file)
        val existingOlder = TodoItem(
            id = "id-1",
            title = "Original 1",
            updatedAt = 200L,
            createdAt = 100L
        )
        val existingNewer = TodoItem(
            id = "id-2",
            title = "Original 2",
            updatedAt = 500L,
            createdAt = 100L
        )
        repo.importItems(listOf(existingOlder, existingNewer))
        assertEquals(2, repo.items.value.size)

        val incoming = listOf(
            // Newer updatedAt -> should update
            TodoItem(id = "id-1", title = "Updated 1", updatedAt = 300L, createdAt = 100L),
            // Equal updatedAt -> should skip
            TodoItem(id = "id-2", title = "Equal 2", updatedAt = 500L, createdAt = 100L),
            // New ID -> should add
            TodoItem(id = "id-3", title = "Added 3", updatedAt = 150L, createdAt = 150L)
        )
        val result1 = repo.importItems(incoming)
        assertEquals(TodoImportResult(added = 1, updated = 1, skipped = 1), result1)
        assertEquals("Updated 1", repo.items.value.first { it.id == "id-1" }.title)
        assertEquals("Original 2", repo.items.value.first { it.id == "id-2" }.title)
        assertEquals("Added 3", repo.items.value.first { it.id == "id-3" }.title)

        // Older updatedAt -> should skip
        val olderIncoming = listOf(
            TodoItem(id = "id-1", title = "Stale 1", updatedAt = 100L, createdAt = 100L)
        )
        val result2 = repo.importItems(olderIncoming)
        assertEquals(TodoImportResult(added = 0, updated = 0, skipped = 1), result2)
        assertEquals("Updated 1", repo.items.value.first { it.id == "id-1" }.title)
    }

    @Test
    fun decodeImportJson_supportsArrayAndWrappedObjectFormats() {
        val file = tempFolder.newFile("decode_import.json")
        file.delete()
        val repo = TodoRepository(file)

        val items = listOf(
            TodoItem(id = "j-1", title = "Array Task", isDone = true, updatedAt = 100L, createdAt = 100L)
        )
        val arrayJson = repo.exportJson(items)
        val wrappedJson = """{"version": 1, "items": $arrayJson}"""

        val decodedFromArray = repo.decodeImportJson(arrayJson)
        val decodedFromWrapped = repo.decodeImportJson(wrappedJson)

        assertEquals(1, decodedFromArray.size)
        assertEquals("j-1", decodedFromArray.first().id)
        assertEquals("Array Task", decodedFromArray.first().title)
        assertTrue(decodedFromArray.first().isDone)

        assertEquals(1, decodedFromWrapped.size)
        assertEquals("j-1", decodedFromWrapped.first().id)
        assertEquals("Array Task", decodedFromWrapped.first().title)
        assertTrue(decodedFromWrapped.first().isDone)
    }

    @Test
    fun markdownCodec_roundtripsTasksAndSubtasks() {
        val items = listOf(
            TodoItem(
                id = "m-1",
                title = "Build widget",
                isDone = false,
                subtasks = listOf(
                    TodoSubtask(id = "s-1", title = "Add ellipsize", isDone = true),
                    TodoSubtask(id = "s-2", title = "Fix 4x2 layout", isDone = false)
                )
            ),
            TodoItem(
                id = "m-2",
                title = "Run unit tests",
                isDone = true,
                subtasks = emptyList()
            )
        )

        val markdown = TodoMarkdownCodec.exportMarkdown(items)
        val expected = """
            - [ ] Build widget
              - [x] Add ellipsize
              - [ ] Fix 4x2 layout
            - [x] Run unit tests
        """.trimIndent()
        assertEquals(expected, markdown)

        val parsed = TodoMarkdownCodec.parseMarkdown(markdown, workspacePath = "  /ws/demo  ")
        assertEquals(2, parsed.size)
        assertEquals("Build widget", parsed[0].title)
        assertFalse(parsed[0].isDone)
        assertEquals("/ws/demo", parsed[0].workspacePath)
        assertEquals(2, parsed[0].subtasks.size)
        assertEquals("Add ellipsize", parsed[0].subtasks[0].title)
        assertTrue(parsed[0].subtasks[0].isDone)
        assertEquals("Fix 4x2 layout", parsed[0].subtasks[1].title)
        assertFalse(parsed[0].subtasks[1].isDone)

        assertEquals("Run unit tests", parsed[1].title)
        assertTrue(parsed[1].isDone)
        assertTrue(parsed[1].subtasks.isEmpty())
    }

    @Test
    fun decodeImportJson_handlesEmptyBomAndInvalidJson() {
        val file = tempFolder.newFile("decode_edge.json")
        file.delete()
        val repo = TodoRepository(file)

        assertTrue(repo.decodeImportJson("").isEmpty())
        assertTrue(repo.decodeImportJson("   \n\t ").isEmpty())
        assertTrue(repo.decodeImportJson("""{"version": 1}""").isEmpty())

        val bomJson = "\uFEFF" + """[{"id":"b-1","title":"BOM task","workspacePath":"  ","subtasks":[{"title":"  sub 1  ","isDone":true}]}]"""
        val decoded = repo.decodeImportJson(bomJson)
        assertEquals(1, decoded.size)
        assertEquals("b-1", decoded[0].id)
        assertEquals("BOM task", decoded[0].title)
        assertNull(decoded[0].workspacePath)
        assertEquals(0, decoded[0].orderIndex)
        assertEquals(1, decoded[0].subtasks.size)
        assertEquals("sub 1", decoded[0].subtasks[0].title)
        assertTrue(decoded[0].subtasks[0].isDone)

        assertThrows(JSONException::class.java) {
            repo.decodeImportJson("{not valid json")
        }
    }

    @Test
    fun markdownCodec_handlesAsterisksUppercaseXAndNonTaskLines() {
        val markdown = """
            # Project Tasks
            Some intro paragraph

              - [ ] Orphan subtask before any parent should be ignored
            * [ ] First asterisk task
              * [X] Subtask with asterisk and uppercase X
            - regular bullet without checkbox
            - [X] Second task
        """.trimIndent()

        val parsed = TodoMarkdownCodec.parseMarkdown(markdown, workspacePath = "   ")
        assertEquals(2, parsed.size)
        assertNull(parsed[0].workspacePath)
        assertEquals("First asterisk task", parsed[0].title)
        assertFalse(parsed[0].isDone)
        assertEquals(1, parsed[0].subtasks.size)
        assertEquals("Subtask with asterisk and uppercase X", parsed[0].subtasks[0].title)
        assertTrue(parsed[0].subtasks[0].isDone)

        assertEquals("Second task", parsed[1].title)
        assertTrue(parsed[1].isDone)
        assertTrue(parsed[1].subtasks.isEmpty())

        assertTrue(TodoMarkdownCodec.parseMarkdown("# Only heading\nNo tasks here").isEmpty())
    }
}
