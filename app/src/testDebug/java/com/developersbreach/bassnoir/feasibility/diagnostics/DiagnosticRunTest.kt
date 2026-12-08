package com.developersbreach.bassnoir.feasibility.diagnostics

import com.developersbreach.bassnoir.audio.engine.DynamicsReading
import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeBackend
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.probe.DynamicsExperiment
import com.developersbreach.bassnoir.feasibility.probe.ProbeTone
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import com.developersbreach.bassnoir.feasibility.visualization.ProbeSpectrum
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticRunTest {

    @Test
    fun allStepsRunAgainstTheirOwnBaselineAndReleaseResources() {
        runTest {
            val fixture = RunFixture(this)
            fixture.controller.setDepth(37)
            fixture.runner.start()
            advanceTimeBy(150_000)

            val steps = fixture.events("STEP_START")
            assertEquals(
                listOf("PCM_FULL", "PCM_HALF") +
                    listOf("ORIGINAL", "REVERSED", "INDIVIDUAL").flatMap { name ->
                        List(6) { name }
                    },
                steps.map {
                    it.field("experiment_id")
                },
            )
            assertEquals(
                listOf("false:0", "false:0") +
                    List(3) {
                        listOf("false:0", "true:0", "true:50", "true:100", "true:0", "false:0")
                    }.flatten(),
                steps.map {
                    "${it.field("requested_awakened")}:${it.field("requested_depth")}"
                },
            )
            assertTrue(
                steps.all {
                    it.field("duration_ms") == "6000"
                },
            )
            val id = fixture
                .events("AUTO_RUN_START")
                .single()
                .field("run_id")
            assertTrue(
                steps.all {
                    it.field("run_id") == id
                },
            )
            assertEquals(
                20,
                fixture
                    .events("STEP_END")
                    .count {
                        it.field("status") == "valid"
                    },
            )
            val pcm = fixture.comparison("PCM_HALF", "1")
            assertEquals("half_minus_full", pcm.field("comparison"))
            assertEquals("101", pcm.field("baseline_source_session"))
            assertEquals("102", pcm.field("measured_source_session"))
            assertTrue(
                pcm
                    .field("waveform_delta_db")
                    .contains("rms:-6.021"),
            )
            assertTrue(
                pcm
                    .field("native_delta_db")
                    .contains("rms:-6.021"),
            )
            for ((name, session) in listOf("ORIGINAL" to "103", "REVERSED" to "104", "INDIVIDUAL" to "105")) {
                val comparison = fixture.comparison(name, "4")
                assertEquals("step_minus_dormant", comparison.field("comparison"))
                assertEquals(session, comparison.field("baseline_source_session"))
                assertTrue(
                    comparison
                        .field("fft_delta_db")
                        .startsWith("[bass:4.000,"),
                )
            }
            val complete = fixture
                .events("AUTO_RUN_COMPLETE")
                .single()
            assertEquals(id, complete.field("run_id"))
            assertEquals("20", complete.field("completed_steps"))
            assertEquals("true", complete.field("resources_released"))
            assertEquals("Diagnostics complete", fixture.runner.status.value.message)
            assertEquals(listOf(0, 0, 105), fixture.effectSessions)
            assertEquals(3, fixture.closedEffects)
            assertEquals(5, fixture.closedTones)
            assertEquals(37, fixture.controller.state.value.depth)
            assertEquals(ProbeEngine.BASS_BOOST, fixture.controller.state.value.engine)
            assertNull(fixture.controller.state.value.toneSessionId)
        }
    }

    @Test
    fun staleOrIncompletePairedWindowsFailTheStepAndLeaveLaterCasesRunnable() {
        runTest {
            val fixture = RunFixture(this) { experiment, window ->
                when (experiment) {
                    DynamicsExperiment.PCM_FULL -> window.copy(revision = window.revision - 1)
                    DynamicsExperiment.PCM_HALF -> window.copy(global = window.global?.copy(sampleCount = 19))
                    else -> window
                }
            }
            fixture.runner.start()
            advanceTimeBy(150_000)

            val failed = fixture
                .events("STEP_END")
                .filter {
                    it.field("status") == "failed"
                }
            assertEquals(
                listOf("PCM_FULL", "PCM_HALF"),
                failed.map {
                    it.field("experiment_id")
                },
            )
            assertEquals(
                18,
                fixture
                    .events("STEP_END")
                    .count {
                        it.field("status") == "valid"
                    },
            )
            assertEquals(
                2,
                fixture
                    .events("STEP_RESULT")
                    .count {
                        it.contains("reason=\"No valid paired three-second window.\"")
                    },
            )
            assertEquals(
                "18",
                fixture
                    .events("AUTO_RUN_COMPLETE")
                    .single()
                    .field("completed_steps"),
            )
            assertEquals("Diagnostics completed with failures", fixture.runner.status.value.message)
            assertEquals(5, fixture.closedTones)
            assertEquals(3, fixture.closedEffects)
        }
    }

    @Test
    fun aNonzeroDepthReadbackMismatchFailsEachEffectCaseAndReleasesItsHandle() {
        runTest {
            val fixture = RunFixture(this)
            fixture.badReadbackAtDepth = 50
            fixture.runner.start()
            advanceTimeBy(150_000)

            val failed = fixture
                .events("STEP_END")
                .filter {
                    it.field("status") == "failed"
                }
            assertEquals(
                listOf("ORIGINAL", "REVERSED", "INDIVIDUAL"),
                failed.map {
                    it.field("experiment_id")
                },
            )
            assertTrue(
                failed.all {
                    it.field("step_id") == "3"
                },
            )
            assertEquals(
                3,
                fixture
                    .events("STEP_RESULT")
                    .count {
                        it.contains("channel_1_discrepancies=[pre_eq_gain]")
                    },
            )
            val complete = fixture
                .events("AUTO_RUN_COMPLETE")
                .single()
            assertEquals("8", complete.field("completed_steps"))
            assertEquals("true", complete.field("resources_released"))
            assertEquals(3, fixture.closedEffects)
            assertEquals(5, fixture.closedTones)
        }
    }

    @Test
    fun routeChangeCancelsAnAwakenedCaseAndReleasesCaptureAndEffect() {
        runTest {
            val fixture = RunFixture(this)
            fixture.runner.start()
            advanceTimeBy(21_000)
            assertTrue(fixture.controller.state.value.awakened)
            fixture.route = "track:bluetooth_a2dp:type=8:id=7"
            advanceTimeBy(1_000)

            assertTrue(
                fixture
                    .events("AUTO_RUN_ERROR")
                    .any {
                        it.contains("reason=output_route_changed")
                    },
            )
            assertTrue(
                fixture
                    .events("AUTO_RUN_CANCELLED")
                    .single()
                    .contains("status=\"output_route_changed\""),
            )
            fixture.assertStopped()
        }
    }

    @Test
    fun activityStopCancelsAnAwakenedCaseAndReleasesCaptureAndEffect() {
        runTest {
            val fixture = RunFixture(this)
            fixture.runner.start()
            advanceTimeBy(21_000)
            assertTrue(fixture.controller.state.value.awakened)
            fixture.runner.cancel("activity_stopped")
            runCurrent()
            advanceTimeBy(1_000)

            assertTrue(
                fixture
                    .events("AUTO_RUN_CANCELLED")
                    .single()
                    .contains("status=\"activity_stopped\""),
            )
            fixture.assertStopped()
        }
    }

    private class RunFixture(
        scope: TestScope,
        modifyWindow: (DynamicsExperiment, BassAverages) -> BassAverages = { _, window -> window },
    ) {

        private val lines = mutableListOf<String>()
        private val diagnostics = ProbeDiagnostics(sink = lines::add)
        private val capture = MutableStateFlow(SpectrumReading())
        private var lastSession = 100
        val effectSessions = mutableListOf<Int>()
        var closedEffects = 0
            private set
        var closedTones = 0
            private set
        var route = "track:speaker:type=2:id=3"
        var badReadbackAtDepth: Int? = null

        private val backend = object : AudioProbeBackend {

            override fun playTone(
                amplitude: ToneAmplitude,
            ): ProbeTone {
                val id = ++lastSession
                diagnostics.ownedRoute = { route }
                return object : ProbeTone {

                    override val sessionId = id

                    override fun close() {
                        closedTones++
                        diagnostics.ownedRoute = null
                    }
                }
            }

            override fun attach(
                engine: ProbeEngine,
                sessionId: Int,
                onChanged: (Boolean) -> Unit,
            ): ProbeEffect {
                effectSessions += sessionId
                return object : ProbeEffect {

                    private var enabled = false
                    private var appliedDepth: Int? = null

                    override fun read(): EffectReading {
                        return EffectReading(
                            enabled = enabled,
                            controllable = true,
                            adjustable = true,
                            dynamics = DynamicsReading(
                                channels = emptyList(),
                                discrepancies = listOf(
                                    emptyList(),
                                    if (enabled && appliedDepth == badReadbackAtDepth) {
                                        listOf("pre_eq_gain")
                                    } else {
                                        emptyList()
                                    },
                                ),
                            ),
                        )
                    }

                    override fun enable(
                        depth: Int,
                    ) {
                        appliedDepth = depth
                        enabled = true
                    }

                    override fun setDepth(
                        depth: Int,
                    ) {
                        appliedDepth = depth
                    }

                    override fun close() {
                        closedEffects++
                    }
                }
            }
        }
        val controller = AudioProbeController(backend = backend, diagnostics = diagnostics)
        val runner = AutomatedDiagnostics(
            scope = scope,
            probe = controller,
            spectrum = capture,
            isCapturing = { capture.value.target != null },
            diagnostics = diagnostics,
        ) {
            scope.currentTime
        }

        init {
            val frame = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 1f))
            scope.backgroundScope.launch {
                while (isActive) {
                    delay(50)
                    val probe = controller.state.value
                    val target = probe.spectrumTarget
                    if (target == null) {
                        capture.value = SpectrumReading()
                    } else {
                        val now = scope.currentTime
                        val level = -30f + probe.experiment.ordinal + probe.depth * 0.04f
                        val average = BassAverage(
                            levelDb = level,
                            bins = listOf(BassBinAverage(frequencyHz = 46.875, levelDb = level)),
                            sampleCount = 31,
                            sampleSpanMs = 3000,
                        )
                        val window = BassAverages(
                            revision = probe.measurementRevision,
                            individual = average,
                            global = average,
                            endedAtMs = now,
                        )
                        val amplitude = probe.playingAmplitude!!.scale * 0.125
                        val metrics = TapMetrics(
                            waveform = mapOf("rms" to amplitude),
                            native = mapOf("rms" to amplitude),
                        )
                        capture.value = SpectrumReading(
                            target = target,
                            individual = frame,
                            global = frame,
                            bassAverages = modifyWindow(probe.experiment, window),
                            measurementRevision = probe.measurementRevision,
                            diagnosticSample = DiagnosticCaptureSample(
                                elapsedMs = now,
                                revision = probe.measurementRevision,
                                individual = metrics,
                                global = metrics,
                            ),
                        )
                    }
                }
            }
        }

        fun events(
            category: String,
        ): List<String> {
            return lines.filter {
                it.startsWith("event=$category ")
            }
        }

        fun comparison(
            experiment: String,
            step: String,
        ): String {
            return events(category = "EXPERIMENT_RESULT").single {
                it.field("experiment_id") == experiment && it.field("step_id") == step && it.field("source") == "global"
            }
        }

        fun assertStopped() {
            assertFalse(runner.status.value.running)
            assertFalse(controller.state.value.requested)
            assertNull(controller.state.value.toneSessionId)
            assertNull(capture.value.target)
            assertEquals(3, closedTones)
            assertEquals(1, closedEffects)
            assertEquals("true", events(category = "AUTO_RUN_CANCELLED").single().field("resources_released"))
        }
    }
}

private fun String.field(
    name: String,
): String {
    return Regex("(?:^| )$name=([^ ]+)")
        .find(this)
        ?.groupValues
        ?.get(1)
        .orEmpty()
}
