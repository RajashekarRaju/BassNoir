package com.developersbreach.bassnoir.production.audio

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Best-effort Java/Kotlin crash cleanup. SIGKILL, native death and force-stop bypass this handler. */
internal class AudioCrashGuard(
    private val previous: Thread.UncaughtExceptionHandler,
    private val cleanup: () -> Unit,
    private val waitMillis: Long = 500,
) : Thread.UncaughtExceptionHandler {

    private val lock = ReentrantLock()
    private val failed = AtomicBoolean(false)

    /** All native construction, writes and cleanup share this lock; no suspension inside a block. */
    fun run(
        block: () -> Unit,
    ) {
        lock.withLock {
            if (!failed.get()) block()
        }
    }

    override fun uncaughtException(
        thread: Thread,
        error: Throwable,
    ) {
        try {
            if (failed.compareAndSet(false, true) && lock.tryLock(waitMillis, TimeUnit.MILLISECONDS)) {
                try {
                    cleanup()
                } finally {
                    lock.unlock()
                }
            }
        } catch (_: Throwable) {
            // Never replace the original crash or prevent Android's fatal handling. The journal stays.
        } finally {
            previous.uncaughtException(thread, error)
        }
    }

    fun uninstall() {
        if (Thread.getDefaultUncaughtExceptionHandler() === this) {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }

    companion object {
        fun install(
            cleanup: () -> Unit,
        ): AudioCrashGuard? {
            val previous = Thread.getDefaultUncaughtExceptionHandler() ?: return null
            return AudioCrashGuard(previous = previous, cleanup = cleanup).also {
                Thread.setDefaultUncaughtExceptionHandler(it)
            }
        }
    }
}
