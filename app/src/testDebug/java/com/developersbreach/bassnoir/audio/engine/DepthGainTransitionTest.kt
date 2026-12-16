package com.developersbreach.bassnoir.audio.engine

import com.developersbreach.bassnoir.feasibility.session.HeadroomProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DepthGainTransitionTest {

    @Test
    fun candidatesScaleAttenuationAndPreserveReference() {
        for (profile in HeadroomProfile.entries) {
            assertEquals(0f, profile.inputGainDb(0), 0f)
            assertEquals(profile.attenuationAt100Db / 2, profile.inputGainDb(50), 0f)
            assertEquals(profile.attenuationAt100Db, profile.inputGainDb(100), 0f)
            assertEquals(profile.inputGainDb(0), profile.inputGainDb(-1), 0f)
            assertEquals(profile.inputGainDb(100), profile.inputGainDb(101), 0f)
        }
        assertEquals(0f, ReferenceDynamicsProfile().inputGainDb, 0f)
    }

    @Test
    fun increasingBoostAttenuatesBothChannelsBeforeAnyEqWrite() {
        assertEquals(
            listOf("input0:-6.0", "input1:-6.0", "limiter0:true", "limiter1:true", "eq0:100", "eq1:100"),
            commands(old = 50, next = 100),
        )
    }

    @Test
    fun decreasingBoostReducesBothEqChannelsBeforeRecoveringGain() {
        assertEquals(
            listOf("eq0:50", "eq1:50", "input0:-3.0", "input1:-3.0", "limiter0:true", "limiter1:true"),
            commands(old = 100, next = 50),
        )
    }

    @Test
    fun neutralRestoresUnityAfterRemovingBoostAndDisablesLimiter() {
        assertEquals(
            listOf("eq0:0", "eq1:0", "input0:-0.0", "input1:-0.0", "limiter0:false", "limiter1:false"),
            commands(old = 50, next = 0),
        )
    }

    @Test
    fun failedAttenuationNeverProceedsToBoost() {
        val writes = mutableListOf<String>()
        try {
            applyDepthGainTransition(
                channels = 2,
                previousDepth = 50,
                depth = 100,
                inputGain = HeadroomProfile.FULL_MINUS_6::inputGainDb,
                writeInput = { _, _ ->
                    error("native failure")
                },
                writeEq = { _, _ -> writes += "eq" },
                writeLimiter = { _, _ -> writes += "limiter" },
            )
            fail("Expected failure")
        } catch (_: IllegalStateException) {
            assertTrue(writes.isEmpty())
        }
    }

    private fun commands(
        old: Int?,
        next: Int,
    ): List<String> {
        return buildList {
            applyDepthGainTransition(
                channels = 2,
                previousDepth = old,
                depth = next,
                inputGain = HeadroomProfile.FULL_MINUS_6::inputGainDb,
                writeInput = { ch, gain ->
                    add("input$ch:$gain")
                },
                writeEq = { ch, depth ->
                    add("eq$ch:$depth")
                },
                writeLimiter = { ch, active ->
                    add("limiter$ch:$active")
                },
            )
        }
    }
}
