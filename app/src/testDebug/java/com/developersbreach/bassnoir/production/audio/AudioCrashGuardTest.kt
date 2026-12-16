package com.developersbreach.bassnoir.production.audio

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCrashGuardTest {

    @Test
    fun cleanupPrecedesOriginalFatalHandlerAndNeverChangesTheCrash() {
        val calls = mutableListOf<String>()
        val crash = IllegalStateException("original")
        val thread = Thread.currentThread()
        val guard = AudioCrashGuard(
            previous = { actualThread, actualError ->
                assertSame(thread, actualThread)
                assertSame(crash, actualError)
                calls.add("delegate")
            },
            cleanup = { calls.add("cleanup") },
        )
        guard.uncaughtException(thread, crash)
        guard.run { calls.add("late write") }
        guard.uncaughtException(thread, crash)
        assertEquals(listOf("cleanup", "delegate", "delegate"), calls)
    }

    @Test
    fun cleanupFailureStillDelegatesTheOriginalFatalError() {
        val original = AssertionError("fatal")
        var delegated: Throwable? = null
        val guard = AudioCrashGuard(
            previous = { _, error -> delegated = error },
            cleanup = { throw AssertionError("cleanup failed") },
        )
        guard.uncaughtException(Thread.currentThread(), original)
        assertSame(original, delegated)
        guard.run { error("Native writes must be blocked after failed crash cleanup") }
    }

    @Test
    fun workerCrashWaitsForInFlightNativeWriteBeforeCleanup() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val cleaned = AtomicBoolean(false)
        val delegated = CountDownLatch(1)
        val writerFailure = AtomicReference<Throwable?>(null)
        val guard = AudioCrashGuard(
            previous = { _, _ -> delegated.countDown() },
            cleanup = { cleaned.set(true) },
            waitMillis = 5_000,
        )
        val writer = Thread {
            try {
                guard.run {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    assertFalse(cleaned.get())
                }
            } catch (error: Throwable) {
                writerFailure.set(error)
            }
        }.apply { start() }
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        val crashing = Thread {
            guard.uncaughtException(Thread.currentThread(), IllegalStateException())
        }.apply { start() }
        release.countDown()
        assertTrue(delegated.await(5, TimeUnit.SECONDS))
        writer.join(5_000)
        crashing.join(5_000)
        assertFalse(writer.isAlive)
        assertFalse(crashing.isAlive)
        assertNull(writerFailure.get())
        assertTrue(cleaned.get())
    }

    @Test
    fun blockedNativeOperationCannotPreventDelegationAndCannotWriteAgainAfterward() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val cleaned = AtomicBoolean(false)
        val delegated = AtomicBoolean(false)
        val guard = AudioCrashGuard(
            previous = { _, _ -> delegated.set(true) },
            cleanup = { cleaned.set(true) },
            waitMillis = 0,
        )
        val writer = Thread {
            guard.run {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            }
        }.apply { start() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            guard.uncaughtException(Thread.currentThread(), IllegalStateException())
            assertTrue(delegated.get())
            assertFalse(cleaned.get())
        } finally {
            release.countDown()
            writer.join(5_000)
        }
        guard.run { error("Native work after a crash must be rejected") }
    }

    @Test
    fun nativeExceptionReleasesTheLockForFatalCleanup() {
        var cleaned = false
        val crash = IllegalStateException()
        val guard = AudioCrashGuard(
            previous = { _, _ -> },
            cleanup = { cleaned = true },
        )
        try {
            guard.run { throw crash }
        } catch (error: IllegalStateException) {
            guard.uncaughtException(Thread.currentThread(), error)
        }
        assertTrue(cleaned)
    }

    @Test
    fun uninstallRestoresOnlyItsOwnRegistration() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        val previous = Thread.UncaughtExceptionHandler { _, _ -> }
        val guard = AudioCrashGuard(previous = previous, cleanup = {})
        try {
            Thread.setDefaultUncaughtExceptionHandler(guard)
            guard.uninstall()
            assertSame(Thread.getDefaultUncaughtExceptionHandler(), previous)
            val newer = Thread.UncaughtExceptionHandler { _, _ -> }
            Thread.setDefaultUncaughtExceptionHandler(newer)
            guard.uninstall()
            assertSame(Thread.getDefaultUncaughtExceptionHandler(), newer)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }
}
