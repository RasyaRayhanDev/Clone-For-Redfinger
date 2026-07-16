package com.rasya.appforrf.container

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import top.niunaijun.blackbox.BlackBoxCore
import java.util.concurrent.Executors

class ContainerActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var message: TextView
    private lateinit var progress: ProgressBar
    private lateinit var retry: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(createContentView())
        startGuest()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun startGuest() {
        progress.visibility = View.VISIBLE
        retry.visibility = View.GONE
        message.text = "Preparing isolated app..."

        executor.execute {
            val result = runCatching {
                @Suppress("DEPRECATION")
                val applicationInfo = packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.GET_META_DATA
                )
                val sourcePackage = checkNotNull(
                    applicationInfo.metaData?.getString(META_GUEST_PACKAGE)
                ) { "Container guest package is missing." }
                check(sourcePackage != GUEST_PLACEHOLDER) {
                    "Container has not been configured."
                }

                val taskLabel = applicationInfo.loadLabel(packageManager).toString()
                val core = BlackBoxCore.get()
                if (!core.isInstalled(sourcePackage, CONTAINER_USER_ID)) {
                    val install = core.installPackageAsUser(sourcePackage, CONTAINER_USER_ID)
                    check(install.success) {
                        install.msg ?: "Unable to install the guest in this container."
                    }
                }
                core.setUserName(CONTAINER_USER_ID, taskLabel)
                check(core.launchApk(sourcePackage, CONTAINER_USER_ID)) {
                    "Unable to resolve the guest launcher activity."
                }
            }

            runOnUiThread {
                result.onSuccess { finish() }
                    .onFailure { error ->
                        progress.visibility = View.GONE
                        retry.visibility = View.VISIBLE
                        message.text = error.message ?: "Unable to start this clone."
                    }
            }
        }
    }

    private fun createContentView(): LinearLayout {
        val density = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((28 * density).toInt(), 0, (28 * density).toInt(), 0)
            setBackgroundColor(Color.rgb(247, 249, 250))

            progress = ProgressBar(context).also {
                addView(it, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
            message = TextView(context).also {
                it.gravity = Gravity.CENTER
                it.setTextColor(Color.rgb(26, 35, 39))
                it.textSize = 16f
                addView(it, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (18 * density).toInt() })
            }
            retry = Button(context).also {
                it.text = "Retry"
                it.setOnClickListener { startGuest() }
                addView(it, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (18 * density).toInt() })
            }
        }
    }

    private companion object {
        const val META_GUEST_PACKAGE = "com.rasya.appforrf.GUEST_PACKAGE"
        const val GUEST_PLACEHOLDER = "__APPFORRF_GUEST_PACKAGE__"
        const val CONTAINER_USER_ID = 1
    }
}
