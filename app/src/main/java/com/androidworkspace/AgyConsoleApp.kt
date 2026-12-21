package com.androidworkspace

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.androidworkspace.service.voice.LiveVoiceRuntimeBridge

class AgyConsoleApp : Application() {

    companion object {
        private const val TAG = "AgyConsoleApp"
        private const val CONFIG_CHANGE_GRACE_MS = 700L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var startedCount = 0
    private val pendingBackgroundCheck = Runnable {
        if (startedCount == 0) {
            LiveVoiceRuntimeBridge.setAppInForeground(false)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                com.androidworkspace.service.ChatLogger.getInstance(this).logError(
                    "UNCAUGHT_CRASH",
                    "Uncaught exception on thread ${thread.name}: ${throwable.message}",
                    throwable
                )
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                mainHandler.removeCallbacks(pendingBackgroundCheck)
                startedCount++
                LiveVoiceRuntimeBridge.setAppInForeground(true)
            }

            override fun onActivityResumed(activity: Activity) = Unit

            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivityStopped(activity: Activity) {
                startedCount = (startedCount - 1).coerceAtLeast(0)
                if (activity.isChangingConfigurations) {
                    if (startedCount == 0) {
                        mainHandler.removeCallbacks(pendingBackgroundCheck)
                        mainHandler.postDelayed(pendingBackgroundCheck, CONFIG_CHANGE_GRACE_MS)
                    }
                } else {
                    mainHandler.removeCallbacks(pendingBackgroundCheck)
                    LiveVoiceRuntimeBridge.setAppInForeground(startedCount > 0)
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        com.androidworkspace.widget.WidgetSyncManager.start(this)
        com.androidworkspace.widget.TodoWidgetSyncManager.start(this)
        Log.i(TAG, "Agy Console application initialized.")
    }
}
