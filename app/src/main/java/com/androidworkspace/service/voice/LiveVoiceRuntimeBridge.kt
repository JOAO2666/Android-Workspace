package com.androidworkspace.service.voice

import android.content.Context
import android.content.Intent
import android.util.Log
import com.androidworkspace.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide state and action bridge connecting [LiveVoiceCoordinator]
 * with foreground/background tracking in [com.androidworkspace.AgyConsoleApp]
 * and the system-wide overlay in [com.androidworkspace.service.AgySessionService].
 */
object LiveVoiceRuntimeBridge {
    private const val TAG = "LiveVoiceRuntimeBridge"
    const val EXTRA_EXPAND_LIVE_VOICE = "extra_expand_live_voice"

    private val _voiceState = MutableStateFlow(LiveVoiceUiState())
    val voiceState: StateFlow<LiveVoiceUiState> = _voiceState.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(true)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    private val actionLock = Any()
    private var onExpandAction: (() -> Unit)? = null
    private var onToggleMuteAction: (() -> Unit)? = null
    private var onEndSessionAction: (() -> Unit)? = null

    fun updateVoiceState(state: LiveVoiceUiState) {
        _voiceState.value = state
    }

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }

    fun registerActions(
        onExpand: () -> Unit,
        onToggleMute: () -> Unit,
        onEndSession: () -> Unit
    ) {
        synchronized(actionLock) {
            onExpandAction = onExpand
            onToggleMuteAction = onToggleMute
            onEndSessionAction = onEndSession
        }
    }

    fun clearActions() {
        synchronized(actionLock) {
            onExpandAction = null
            onToggleMuteAction = null
            onEndSessionAction = null
        }
    }

    fun requestExpand(context: Context) {
        val action = synchronized(actionLock) { onExpandAction }
        try {
            action?.invoke()
        } catch (e: Exception) {
            Log.w(TAG, "Error invoking onExpand action: ${e.message}")
        }

        val appContext = context.applicationContext
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(EXTRA_EXPAND_LIVE_VOICE, true)
        }
        try {
            appContext.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch MainActivity from Live Voice overlay: ${e.message}")
        }
    }

    fun requestToggleMute() {
        val action = synchronized(actionLock) { onToggleMuteAction }
        try {
            action?.invoke()
        } catch (e: Exception) {
            Log.w(TAG, "Error invoking onToggleMute action: ${e.message}")
        }
    }

    fun requestEndSession() {
        val action = synchronized(actionLock) { onEndSessionAction }
        try {
            action?.invoke()
        } catch (e: Exception) {
            Log.w(TAG, "Error invoking onEndSession action: ${e.message}")
        }
    }
}
