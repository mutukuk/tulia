package com.tulia.app.overlay

import android.app.Application
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import com.tulia.app.core.Constants
import com.tulia.app.core.CountdownEngine
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Production overlay window manager (Android 8–14).
 * Countdown timing is delegated to [CountdownEngine].
 */
class OverlayManager(
    private val application: Application,
) {
    private val windowManager: WindowManager =
        application.getSystemService(WindowManager::class.java)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val countdownEngine = CountdownEngine(mainHandler)

    private var overlayViews: OverlayViews? = null
    private var onCompleteCallback: (() -> Unit)? = null

    private val attached = AtomicBoolean(false)
    private val showing = AtomicBoolean(false)
    private val completionDispatched = AtomicBoolean(false)

    val isVisible: Boolean
        get() = showing.get() && attached.get()

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(application)

    fun show(
        delaySeconds: Int = Constants.COUNTDOWN_SECONDS,
        onComplete: () -> Unit,
    ) {
        mainHandler.post { showOnMainThread(delaySeconds, onComplete) }
    }

    fun dismiss() {
        mainHandler.post {
            countdownEngine.cancelSilently()
            complete(invokeCallback = false)
        }
    }

    fun release() {
        mainHandler.post {
            countdownEngine.destroy()
            complete(invokeCallback = false)
        }
    }

    private fun showOnMainThread(delaySeconds: Int, onComplete: () -> Unit) {
        synchronized(lock) {
            onCompleteCallback = onComplete

            if (countdownEngine.isRunning) {
                Log.d(TAG, "show while running — redraw only, countdown preserved")
                if (!canDrawOverlays()) return
                completionDispatched.set(false)
                if (attachOverlay()) {
                    showing.set(true)
                    updateCountdownText(countdownEngine.remainingSeconds())
                }
                return
            }

            if (showing.get()) {
                Log.d(TAG, "show ignored — overlay already visible")
                return
            }
            if (!canDrawOverlays()) {
                Log.w(TAG, "show aborted — overlay permission missing")
                return
            }

            completionDispatched.set(false)

            if (!attachOverlay()) {
                resetStateLocked()
                return
            }

            showing.set(true)

            countdownEngine.start(
                seconds = delaySeconds,
                listener = countdownListener,
            )

            Log.d(TAG, "overlay shown")
        }
    }

    private val countdownListener = object : CountdownEngine.Listener {
        override fun onTick(remainingSeconds: Int) {
            mainHandler.post { updateCountdownText(remainingSeconds) }
        }

        override fun onComplete() {
            mainHandler.post { complete(invokeCallback = true) }
        }

        override fun onCancelled() {
            mainHandler.post { complete(invokeCallback = false) }
        }
    }

    private fun attachOverlay(): Boolean {
        if (attached.get() && overlayViews != null) return true

        removeOverlayViewSafe()

        val views = OverlayLayoutFactory.create(application)
        val params = buildLayoutParams()

        return try {
            windowManager.addView(views.root, params)
            overlayViews = views
            attached.set(true)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "addView failed", t)
            overlayViews = null
            attached.set(false)
            false
        }
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private fun complete(invokeCallback: Boolean) {
        synchronized(lock) {
            if (!showing.get() && !attached.get()) {
                resetStateLocked()
                return
            }

            showing.set(false)
            removeOverlayViewSafe()

            val callback = if (invokeCallback) {
                dispatchCompletionOnce()
            } else {
                completionDispatched.set(true)
                null
            }

            resetStateLocked()
            callback?.invoke()
        }
    }

    private fun dispatchCompletionOnce(): (() -> Unit)? {
        if (!completionDispatched.compareAndSet(false, true)) return null
        return onCompleteCallback
    }

    private fun removeOverlayViewSafe() {
        val view = overlayViews?.root
        overlayViews = null
        attached.set(false)

        if (view == null) return

        try {
            if (view.isAttachedToWindow) {
                windowManager.removeView(view)
            }
        } catch (e: IllegalArgumentException) {
            Log.d(TAG, "removeView: view already detached")
        } catch (e: Throwable) {
            Log.w(TAG, "removeView failed", e)
        }
    }

    private fun updateCountdownText(seconds: Int) {
        val textView = overlayViews?.countdownText ?: return
        if (!attached.get()) return
        runCatching { textView.text = seconds.toString() }
            .onFailure { Log.w(TAG, "updateCountdownText failed", it) }
    }

    private fun resetStateLocked() {
        onCompleteCallback = null
        showing.set(false)
        attached.set(false)
        overlayViews = null
    }
}

private const val TAG = "TuliaOverlay"
