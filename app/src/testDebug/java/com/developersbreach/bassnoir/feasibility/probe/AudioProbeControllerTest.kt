package com.developersbreach.bassnoir.feasibility.probe

import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProbeControllerTest {

    @Test
    fun externalZeroIsRejectedAndFailedAttachDoesNotTryGlobal() {
        val backend = FakeProbe(rejectAttach = true)
        val controller = AudioProbeController(backend = backend)

        controller.selectMode(ProbeMode.EXTERNAL)
        controller.setExternalSession("0")
        controller.requestEnable()
        assertTrue(backend.sessions.isEmpty())
        assertFalse(controller.state.value.requested)

        controller.setExternalSession("42")
        controller.requestEnable()
        assertEquals(listOf(42), backend.sessions)
        assertTrue(controller.state.value.requested)
        assertFalse(controller.state.value.attached)
        assertFalse(controller.state.value.awakened)
    }

    @Test
    fun lateCallbackFromReleasedEffectCannotInterruptNextAttempt() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.selectMode(ProbeMode.GLOBAL)
        controller.requestEnable()
        assertTrue(controller.state.value.awakened)
        controller.disable()
        assertTrue(backend.effects.single().closed)
        assertFalse(controller.state.value.awakened)

        controller.requestEnable()
        backend.effects.first().interrupt()
        controller.setDepth(100)

        assertEquals(listOf(0, 0), backend.sessions)
        assertTrue(controller.state.value.awakened)
        assertEquals(
            1_000,
            controller.state.value.reading
                ?.roundedStrength,
        )
    }

    @Test
    fun engineSwitchReleasesCurrentEffectBeforeAttachingAndKeepsDepth() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.selectMode(ProbeMode.GLOBAL)
        controller.setDepth(37)
        controller.requestEnable()

        controller.selectEngine(ProbeEngine.EQUALIZER)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)

        assertEquals(ProbeEngine.DYNAMICS_PROCESSING, controller.state.value.engine)
        assertEquals(
            listOf(ProbeEngine.BASS_BOOST, ProbeEngine.EQUALIZER, ProbeEngine.DYNAMICS_PROCESSING),
            backend.engines,
        )
        assertEquals(listOf(0, 0, 0), backend.sessions)
        assertTrue(
            backend.effects
                .take(2)
                .all { it.closed },
        )
        assertTrue(controller.state.value.awakened)
        assertEquals(37, controller.state.value.depth)
        assertEquals(
            370,
            controller.state.value.reading
                ?.roundedStrength,
        )
    }

    @Test
    fun switchingFromExternalToAnEngineThatDoesNotSupportItStaysDormant() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.selectMode(ProbeMode.EXTERNAL)
        controller.setExternalSession("42")
        controller.requestEnable()

        controller.selectEngine(ProbeEngine.EQUALIZER)

        assertEquals(listOf(ProbeEngine.BASS_BOOST), backend.engines)
        assertEquals(listOf(42), backend.sessions)
        assertTrue(backend.effects.single().closed)
        assertFalse(controller.state.value.requested)
    }

    @Test
    fun typedExternalIdCannotTargetDynamicsProcessing() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        controller.selectMode(ProbeMode.EXTERNAL)
        controller.setExternalSession("42")
        controller.requestEnable()

        assertEquals(ProbeMode.OWNED, controller.state.value.mode)
        assertTrue(backend.sessions.isEmpty())
    }

    @Test
    fun ownedDynamicsProcessingKeepsItsToneSessionForCaptureAndAttachesOnlyToGlobal() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        controller.toggleTone()
        val target = SpectrumTarget(sessionId = 42, compareGlobal = true)
        assertEquals(target, controller.state.value.spectrumTarget)

        controller.requestEnable()

        assertEquals(listOf(0), backend.sessions)
        assertEquals(target, controller.state.value.spectrumTarget)
        controller.disable()
        assertEquals(target, controller.state.value.spectrumTarget)
    }

    @Test
    fun measurementRevisionChangesEvenWhenDepthReturnsToTheSameValue() {
        val controller = AudioProbeController(backend = FakeProbe())
        controller.selectMode(ProbeMode.GLOBAL)
        val dormant = controller.state.value
        controller.setDepth(100)
        controller.setDepth(dormant.depth)
        val sameDepth = controller.state.value
        assertEquals(dormant.depth, sameDepth.depth)
        assertEquals(dormant.measurementRevision + 2, sameDepth.measurementRevision)

        controller.requestEnable()
        val awakened = controller.state.value
        assertTrue(awakened.measurementRevision > sameDepth.measurementRevision)
        controller.disable()
        assertTrue(controller.state.value.measurementRevision > awakened.measurementRevision)
    }

    @Test
    fun reversedOrderReleasesBeforeAttachAndRecreatesAfterEnable() {
        val backend = FakeProbe()
        val steps = mutableListOf<String>()
        val target = SpectrumTarget(sessionId = 42, compareGlobal = true)
        val order = object : GlobalVisualizerOrder {

            override fun releaseBeforeEffect(
                target: SpectrumTarget,
            ) {
                assertEquals(SpectrumTarget(sessionId = 42, compareGlobal = true), target)
                assertTrue(backend.sessions.isEmpty())
                steps += "release"
            }

            override fun recreateAfterEffect(
                target: SpectrumTarget,
                effectEnabled: Boolean,
            ) {
                assertEquals(SpectrumTarget(sessionId = 42, compareGlobal = true), target)
                assertEquals(listOf(0), backend.sessions)
                assertTrue(effectEnabled)
                steps += "recreate"
            }
        }
        val controller = AudioProbeController(backend = backend, visualizerOrder = order, experimentsEnabled = true)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        controller.selectExperiment(DynamicsExperiment.REVERSED)
        controller.toggleTone()

        controller.requestEnable()

        assertEquals(listOf("release", "recreate"), steps)
        assertEquals(target, controller.state.value.spectrumTarget)
    }

    @Test
    fun individualExperimentUsesOwnedEffectSessionAndKeepsDualCapture() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend, experimentsEnabled = true)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        controller.selectExperiment(DynamicsExperiment.INDIVIDUAL)
        controller.toggleTone()
        controller.requestEnable()

        assertEquals(listOf(42), backend.sessions)
        assertEquals(SpectrumTarget(sessionId = 42, compareGlobal = true), controller.state.value.spectrumTarget)
    }

    @Test
    fun pcmControlsSelectGeneratedAmplitudeAndStayDormant() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend, experimentsEnabled = true)
        controller.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        controller.selectExperiment(DynamicsExperiment.PCM_FULL)
        controller.toggleTone()
        controller.requestEnable()
        assertFalse(controller.state.value.requested)
        controller.toggleTone()
        controller.selectExperiment(DynamicsExperiment.PCM_HALF)
        controller.toggleTone()
        controller.requestEnable()

        assertEquals(listOf(ToneAmplitude.FULL, ToneAmplitude.HALF), backend.amplitudes)
        assertEquals(ToneAmplitude.HALF, controller.state.value.playingAmplitude)
        assertTrue(backend.sessions.isEmpty())
        assertFalse(controller.state.value.requested)
    }

    @Test
    fun interruptAndRepeatedStopReleaseTheOwnedResourcesOnce() {
        val backend = FakeProbe()
        val controller = AudioProbeController(backend = backend)
        controller.toggleTone()
        controller.requestEnable()
        val effect = backend.effects.single()

        effect.interrupt()
        assertFalse(controller.state.value.awakened)
        assertTrue(controller.stop())
        assertTrue(controller.stop())

        assertEquals(1, effect.closeCount)
        assertEquals(1, backend.toneCloseCount)
        assertFalse(controller.state.value.attached)
    }

    private class FakeProbe(
        private val rejectAttach: Boolean = false,
    ) : AudioProbeBackend {

        val engines = mutableListOf<ProbeEngine>()
        val sessions = mutableListOf<Int>()
        val effects = mutableListOf<FakeEffect>()
        val amplitudes = mutableListOf<ToneAmplitude>()
        var toneCloseCount = 0
            private set

        override fun playTone(
            amplitude: ToneAmplitude,
        ): ProbeTone {
            amplitudes += amplitude
            return object : ProbeTone {

                override val sessionId = 42

                override fun close() {
                    toneCloseCount++
                }
            }
        }

        override fun attach(
            engine: ProbeEngine,
            sessionId: Int,
            onChanged: (Boolean) -> Unit,
        ): ProbeEffect {
            check(effects.all { it.closed }) { "Previous effect was not released before attach." }
            engines += engine
            sessions += sessionId
            check(!rejectAttach) { "Session rejected." }
            return FakeEffect(onChanged).also { effects += it }
        }
    }

    private class FakeEffect(
        private val onChanged: (Boolean) -> Unit,
    ) : ProbeEffect {

        var closeCount = 0
            private set
        val closed: Boolean get() = closeCount != 0
        private var depth = 0
        private var enabled = false

        override fun read(): EffectReading {
            check(!closed)
            return EffectReading(
                enabled = enabled,
                controllable = true,
                adjustable = true,
                roundedStrength = depth * 10,
            )
        }

        override fun enable(
            depth: Int,
        ) {
            this.depth = depth
            enabled = true
        }

        override fun setDepth(
            depth: Int,
        ) {
            this.depth = depth
        }

        override fun close() {
            closeCount++
        }

        fun interrupt() {
            onChanged(true)
        }
    }
}
