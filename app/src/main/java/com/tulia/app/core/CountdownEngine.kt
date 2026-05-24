package com.tulia.app.core

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.atomic.AtomicReference

/**
 * Elapsed-realtime countdown with no UI dependencies.
 *
 * - Survives delayed handlers after backgrounding (deadline-based)
 * - Does not restart while [State.RUNNING] unless [cancel] / [destroy]
 * - Cancellable; notifies [Listener] on tick, complete, and cancel
 */
class CountdownEngine(
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {

    enum class State {
        IDLE,
        RUNNING,
        COMPLETED,
        CANCELLED,
    }

    interface Listener {
        fun onTick(remainingSeconds: Int)
        fun onComplete()
        fun onCancelled()
    }

    private val lock = Any()

    @Volatile
    private var state: State = State.IDLE

    private var listener = AtomicReference<Listener?>(null)
    private var totalSeconds: Int = 0
    private var endTimeElapsedMs: Long = 0L
    private var lastEmittedSecond: Int = -1

    private val tickRunnable = Runnable { reconcile() }
    private val safetyRunnable = Runnable { forceComplete() }

    val isRunning: Boolean
        get() = state == State.RUNNING

    fun remainingSeconds(): Int = synchronized(lock) {
        if (state != State.RUNNING) return@synchronized 0
        computeRemainingSeconds()
    }

    /**
     * Starts a countdown unless one is already running (no reset on redraw).
     *
     * @return false if a countdown was already [State.RUNNING] when invoked.
     */
    fun start(seconds: Int, listener: Listener): Boolean {
        synchronized(lock) {
            if (state == State.RUNNING) return false
        }
        handler.post { startOnMainThread(seconds, listener) }
        return true
    }

    fun cancel() {
        handler.post { cancelInternal(notify = true) }
    }

    /** Stops the countdown without invoking [Listener.onCancelled]. */
    fun cancelSilently() {
        handler.post { cancelInternal(notify = false) }
    }

    /** Clears callbacks and listener; call when host lifecycle ends. */
    fun destroy() {
        handler.post {
            cancelInternal(notify = false)
            listener.set(null)
        }
    }

    private fun startOnMainThread(seconds: Int, newListener: Listener): Boolean {
        synchronized(lock) {
            if (state == State.RUNNING) {
                Log.d(TAG, "start ignored — countdown already running")
                return false
            }

            val duration = seconds.coerceIn(Constants.MIN_DELAY_SECONDS, Constants.MAX_DELAY_SECONDS)
            totalSeconds = duration
            endTimeElapsedMs = SystemClock.elapsedRealtime() + duration * 1000L
            lastEmittedSecond = -1
            state = State.RUNNING
            listener.set(newListener)

            removeCallbacksLocked()
            emitTickIfChanged(computeRemainingSeconds())
            scheduleReconcile()
            scheduleSafetyTimeout(duration)
            Log.d(TAG, "countdown started (${duration}s)")
            return true
        }
    }

    private fun reconcile() {
        synchronized(lock) {
            if (state != State.RUNNING) return

            val remaining = computeRemainingSeconds()
            if (remaining <= 0) {
                completeInternal()
                return
            }

            emitTickIfChanged(remaining)
            scheduleReconcile()
        }
    }

    private fun forceComplete() {
        synchronized(lock) {
            if (state != State.RUNNING) return
            Log.w(TAG, "safety timeout — forcing complete")
            completeInternal()
        }
    }

    private fun completeInternal() {
        if (state != State.RUNNING) return

        state = State.COMPLETED
        removeCallbacksLocked()

        val target = listener.getAndSet(null)
        runCatching { target?.onComplete() }
            .onFailure { Log.e(TAG, "onComplete listener failed", it) }
    }

    private fun cancelInternal(notify: Boolean) {
        if (state == State.IDLE || state == State.CANCELLED) {
            removeCallbacksLocked()
            listener.set(null)
            return
        }

        val wasRunning = state == State.RUNNING
        state = State.CANCELLED
        removeCallbacksLocked()

        val target = listener.getAndSet(null)
        if (notify && wasRunning) {
            runCatching { target?.onCancelled() }
                .onFailure { Log.e(TAG, "onCancelled listener failed", it) }
        }
    }

    private fun emitTickIfChanged(remainingSeconds: Int) {
        if (remainingSeconds == lastEmittedSecond) return
        lastEmittedSecond = remainingSeconds
        runCatching { listener.get()?.onTick(remainingSeconds) }
            .onFailure { Log.e(TAG, "onTick listener failed", it) }
    }

    private fun computeRemainingSeconds(): Int {
        val millisRemaining = endTimeElapsedMs - SystemClock.elapsedRealtime()
        return ((millisRemaining + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    private fun scheduleReconcile() {
        handler.postDelayed(tickRunnable, TICK_POLL_MS)
    }

    private fun scheduleSafetyTimeout(durationSeconds: Int) {
        val safetyMs = (durationSeconds + 1) * 1000L + SAFETY_BUFFER_MS
        handler.postDelayed(safetyRunnable, safetyMs)
    }

    private fun removeCallbacksLocked() {
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(safetyRunnable)
    }
}

private const val TAG = "TuliaCountdown"
private const val TICK_POLL_MS = 250L
private const val SAFETY_BUFFER_MS = 500L
