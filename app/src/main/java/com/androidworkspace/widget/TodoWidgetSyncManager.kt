package com.androidworkspace.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.androidworkspace.service.AppSettings
import com.androidworkspace.ui.todo.TodoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Observes [TodoRepository.items] and [AppSettings.activeWorkspace] and keeps
 * all [TodoGlanceWidget] instances synchronized with debounced updates.
 */
object TodoWidgetSyncManager {
    private const val TAG = "TodoWidgetSyncManager"
    private const val DEBOUNCE_MS = 250L

    private val started = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(FlowPreview::class)
    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val repository = TodoRepository.getInstance(appContext)
        val appSettings = AppSettings.getInstance(appContext)

        scope.launch {
            combine(
                repository.items,
                appSettings.activeWorkspace
            ) { items, workspace ->
                items to workspace
            }
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .catch { e -> Log.w(TAG, "Todo widget sync stream error: ${e.message}") }
                .collect {
                    runCatching {
                        TodoGlanceWidget().updateAll(appContext)
                    }.onFailure { e ->
                        Log.w(TAG, "Failed to update TodoGlanceWidget: ${e.message}")
                    }
                }
        }
    }
}
