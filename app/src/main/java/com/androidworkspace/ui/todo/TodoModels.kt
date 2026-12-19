package com.androidworkspace.ui.todo

enum class TodoPriority(val label: String, val weight: Int) {
    LOW("Low", 0),
    MEDIUM("Medium", 1),
    HIGH("High", 2),
    URGENT("Urgent", 3);

    companion object {
        fun fromName(name: String?): TodoPriority =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TodoCategory(val label: String) {
    GENERAL("General"),
    CODING("Coding"),
    BUGFIX("Bugfix"),
    REVIEW("Review"),
    IDEAS("Ideas");

    companion object {
        fun fromName(name: String?): TodoCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GENERAL
    }
}

enum class TodoFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PINNED("Pinned"),
    HIGH_PRIORITY("High Priority"),
    COMPLETED("Done")
}

enum class TodoSort(val label: String) {
    SMART("Smart (Pinned & Priority)"),
    MANUAL("Manual Order"),
    PRIORITY("Highest Priority"),
    DUE_DATE("Due Date"),
    NEWEST("Newest First"),
    TITLE("Alphabetical")
}

data class TodoSubtask(
    val id: String,
    val title: String,
    val isDone: Boolean = false
)

data class TodoItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val isDone: Boolean = false,
    val isPinned: Boolean = false,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val category: TodoCategory = TodoCategory.GENERAL,
    val dueDateMillis: Long? = null,
    val subtasks: List<TodoSubtask> = emptyList(),
    val workspacePath: String? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)

data class TodoStats(
    val total: Int = 0,
    val active: Int = 0,
    val completed: Int = 0,
    val highPriorityActive: Int = 0,
    val overdueActive: Int = 0
) {
    val completionFraction: Float
        get() = if (total == 0) 0f else completed.toFloat() / total.toFloat()
}
