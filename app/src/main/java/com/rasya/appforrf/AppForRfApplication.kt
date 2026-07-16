package com.rasya.appforrf

import android.app.Application
import android.content.Context
import android.util.Log
import com.rasya.appforrf.runtime.CloneGuestLifecycleCallback
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration

class AppForRfApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        runCatching {
            BlackBoxCore.get().doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
                override fun isEnableDaemonService(): Boolean = true
                override fun getLogSenderChatId(): String = ""
            })
            BlackBoxCore.get().addAppLifecycleCallback(CloneGuestLifecycleCallback())
        }.onFailure { Log.e(TAG, "BlackBox attach failed", it) }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { BlackBoxCore.get().doCreate() }
            .onFailure { Log.e(TAG, "BlackBox initialization failed", it) }
    }

    companion object {
        private const val TAG = "AppForRfApplication"
    }
}
