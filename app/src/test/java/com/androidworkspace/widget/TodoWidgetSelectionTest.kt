package com.androidworkspace.widget

import com.androidworkspace.ui.todo.TodoItem
import com.androidworkspace.ui.todo.TodoPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoWidgetSelectionTest {

    private fun item(
        id: String,
        title: String = "Task $id",
        isDone: Boolean = false,
        isPinned: Boolean = false,
        priority: TodoPriority = TodoPriority.MEDIUM,
        dueDateMillis: Long? = null,
        workspacePath: String? = "/ws/alpha",
        createdAt: Long = 1_000L
    ) = TodoItem(
        id = id,
        title = title,
        isDone = isDone,
        isPinned = isPinned,
        priority = priority,
        dueDateMillis = dueDateMillis,
        workspacePath = workspacePath,
        createdAt = createdAt
    )

    @Test
    fun `selectWidgetTodos scopes to activeWorkspace and global items`() {
        val items = listOf(
            item("alpha", workspacePath = "/ws/alpha"),
            item("beta", workspacePath = "/ws/beta"),
            item("global", workspacePath = null)
        )

        val selected = selectWidgetTodos(
            items = items,
            activeWorkspace = "/ws/alpha",
            filter = TodoWidgetFilter.ACTIVE,
            limit = 10
        )

        assertEquals(listOf("alpha", "global"), selected.map { it.id })
    }

    @Test
    fun `selectWidgetTodos includes all workspaces when activeWorkspace is null or blank`() {
        val items = listOf(
            item("alpha", workspacePath = "/ws/alpha"),
            item("beta", workspacePath = "/ws/beta"),
            item("global", workspacePath = null)
        )

        val selected = selectWidgetTodos(
            items = items,
            activeWorkspace = null,
            filter = TodoWidgetFilter.ACTIVE,
            limit = 10
        )

        assertEquals(3, selected.size)
    }

    @Test
    fun `ACTIVE filter excludes completed items`() {
        val items = listOf(
            item("open", isDone = false),
            item("done", isDone = true)
        )

        val selected = selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.ACTIVE, 10)

        assertEquals(listOf("open"), selected.map { it.id })
    }

    @Test
    fun `PINNED filter keeps only active pinned items`() {
        val items = listOf(
            item("pinned_open", isDone = false, isPinned = true),
            item("pinned_done", isDone = true, isPinned = true),
            item("unpinned_open", isDone = false, isPinned = false)
        )

        val selected = selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.PINNED, 10)

        assertEquals(listOf("pinned_open"), selected.map { it.id })
    }

    @Test
    fun `HIGH_PRIORITY filter keeps only active HIGH and URGENT items`() {
        val items = listOf(
            item("low", priority = TodoPriority.LOW),
            item("medium", priority = TodoPriority.MEDIUM),
            item("high", priority = TodoPriority.HIGH),
            item("urgent", priority = TodoPriority.URGENT),
            item("urgent_done", priority = TodoPriority.URGENT, isDone = true)
        )

        val selected = selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.HIGH_PRIORITY, 10)

        assertEquals(listOf("urgent", "high"), selected.map { it.id })
    }

    @Test
    fun `selectWidgetTodos applies SMART sort order`() {
        val items = listOf(
            item("med_old", priority = TodoPriority.MEDIUM, createdAt = 100L),
            item("med_new", priority = TodoPriority.MEDIUM, createdAt = 200L),
            item("high_later", priority = TodoPriority.HIGH, dueDateMillis = 5_000L),
            item("high_sooner", priority = TodoPriority.HIGH, dueDateMillis = 2_000L),
            item("urgent", priority = TodoPriority.URGENT),
            item("pinned_low", isPinned = true, priority = TodoPriority.LOW)
        )

        val selected = selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.ACTIVE, 10)

        assertEquals(
            listOf("pinned_low", "urgent", "high_sooner", "high_later", "med_new", "med_old"),
            selected.map { it.id }
        )
    }

    @Test
    fun `selectWidgetTodos truncates to limit and handles non-positive limit`() {
        val items = listOf(
            item("1", createdAt = 500L),
            item("2", createdAt = 400L),
            item("3", createdAt = 300L),
            item("4", createdAt = 200L)
        )

        assertEquals(listOf("1", "2"), selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.ACTIVE, 2).map { it.id })
        assertTrue(selectWidgetTodos(items, "/ws/alpha", TodoWidgetFilter.ACTIVE, 0).isEmpty())
    }

    @Test
    fun `TodoWidgetFilter cycles and parses names safely`() {
        assertEquals(TodoWidgetFilter.PINNED, TodoWidgetFilter.ACTIVE.next())
        assertEquals(TodoWidgetFilter.HIGH_PRIORITY, TodoWidgetFilter.PINNED.next())
        assertEquals(TodoWidgetFilter.ACTIVE, TodoWidgetFilter.HIGH_PRIORITY.next())

        assertEquals(TodoWidgetFilter.PINNED, TodoWidgetFilter.fromName("pinned"))
        assertEquals(TodoWidgetFilter.ACTIVE, TodoWidgetFilter.fromName("unknown"))
        assertEquals(TodoWidgetFilter.ACTIVE, TodoWidgetFilter.fromName(null))
    }
}
