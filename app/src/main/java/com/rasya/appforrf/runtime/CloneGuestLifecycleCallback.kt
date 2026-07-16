package com.rasya.appforrf.runtime

import android.app.Activity
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.AppLifecycleCallback
import top.niunaijun.blackbox.fake.frameworks.BActivityManager
import java.io.ByteArrayOutputStream
import java.util.WeakHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

class CloneGuestLifecycleCallback : AppLifecycleCallback() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val captureLoops = WeakHashMap<Activity, Runnable>()
    private val captureInFlight = AtomicBoolean(false)

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        runSafely { applyCloneTitle(activity) }
    }

    override fun onActivityResumed(activity: Activity) {
        runSafely {
            applyCloneTitle(activity)
            stopCaptureLoop(activity)
            val captureLoop = object : Runnable {
                override fun run() {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        capturePreview(activity)
                        mainHandler.postDelayed(this, CAPTURE_INTERVAL_MS)
                    }
                }
            }
            captureLoops[activity] = captureLoop
            activity.window.decorView.postDelayed(captureLoop, FIRST_CAPTURE_DELAY_MS)
        }
    }

    override fun onActivityPaused(activity: Activity) {
        runSafely {
            stopCaptureLoop(activity)
            capturePreview(activity)
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        runSafely { stopCaptureLoop(activity) }
    }

    private fun applyCloneTitle(activity: Activity) {
        val taskLabel = BlackBoxCore.getTaskDescriptionLabel()?.takeIf { it.isNotBlank() } ?: return
        activity.title = taskLabel
    }

    private fun stopCaptureLoop(activity: Activity) {
        captureLoops.remove(activity)?.let(mainHandler::removeCallbacks)
    }

    private fun capturePreview(activity: Activity) {
        if (!captureInFlight.compareAndSet(false, true)) return
        if (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0) {
            captureInFlight.set(false)
            return
        }

        val sourceWidth = activity.window.decorView.width
        val sourceHeight = activity.window.decorView.height
        if (sourceWidth <= 0 || sourceHeight <= 0) {
            captureInFlight.set(false)
            return
        }

        val scale = minOf(
            1f,
            MAX_PREVIEW_WIDTH.toFloat() / sourceWidth,
            MAX_PREVIEW_HEIGHT.toFloat() / sourceHeight
        )
        val width = (sourceWidth * scale).roundToInt().coerceAtLeast(1)
        val height = (sourceHeight * scale).roundToInt().coerceAtLeast(1)
        val bitmap = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }.getOrElse {
            captureInFlight.set(false)
            return
        }

        runCatching {
            PixelCopy.request(
                activity.window,
                bitmap,
                { result ->
                    if (result != PixelCopy.SUCCESS) {
                        bitmap.recycle()
                        captureInFlight.set(false)
                        return@request
                    }
                    previewWriter.execute {
                        try {
                            val output = ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                            val bytes = output.toByteArray()
                            if (bytes.size <= MAX_THUMBNAIL_BYTES) {
                                BActivityManager.get().publishTaskThumbnail(bytes)
                            }
                        } catch (_: Throwable) {
                            // Preview is best-effort and must never interrupt the guest app.
                        } finally {
                            bitmap.recycle()
                            captureInFlight.set(false)
                        }
                    }
                },
                mainHandler
            )
        }.onFailure {
            bitmap.recycle()
            captureInFlight.set(false)
        }
    }

    private inline fun runSafely(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // BlackBox does not isolate lifecycle callback failures.
        }
    }

    companion object {
        private const val FIRST_CAPTURE_DELAY_MS = 700L
        private const val CAPTURE_INTERVAL_MS = 5_000L
        private const val MAX_PREVIEW_WIDTH = 320
        private const val MAX_PREVIEW_HEIGHT = 640
        private const val MAX_THUMBNAIL_BYTES = 200_000
        private const val JPEG_QUALITY = 68
        private val previewWriter = Executors.newSingleThreadExecutor()
    }
}
