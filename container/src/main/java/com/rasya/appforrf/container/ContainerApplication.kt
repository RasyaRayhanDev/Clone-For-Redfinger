package com.rasya.appforrf.container

import android.app.Application
import android.content.Context
import android.util.Log
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration

class ContainerApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        runCatching {
            BlackBoxCore.get().doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
                override fun isEnableDaemonService(): Boolean = true
                override fun getLogSenderChatId(): String = ""
            })
        }.onFailure { Log.e(TAG, "Container runtime attach failed", it) }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { BlackBoxCore.get().doCreate() }
            .onFailure { Log.e(TAG, "Container runtime initialization failed", it) }
    }

    private companion object {
        const val TAG = "ContainerApplication"
    }
}
