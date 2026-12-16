package com.developersbreach.bassnoir.production.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.designsystem.NoirTheme
import com.developersbreach.bassnoir.di.createBassNoirGraph
import com.developersbreach.bassnoir.feature.home.PreviewDepthControl as DepthControl
import com.developersbreach.bassnoir.feature.home.PreviewHomeSnapshot
import com.developersbreach.bassnoir.feature.home.PreviewSignalPath as SignalPath
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.ExpectedRoute.Kind
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class HomeRefinementTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offRequestShowsPendingAndFailedCleanupWithoutClaimingDormant() {
        val backend = UnconfirmedPlayback()
        compose.setContent {
            ControlledHome(backend = backend, requestChanges = 2)
        }
        compose
            .onNodeWithText("Turning off…")
            .assertIsOff()
        compose
            .onNodeWithText("Dormant")
            .assertDoesNotExist()
        compose.runOnIdle {
            backend.processing.value = ProcessingEvidence(generation = 2, failure = PlaybackFailure.ReleaseFailed)
        }
        compose
            .onNodeWithText("Interrupted")
            .assertIsOff()
            .assertIsNotEnabled()
        compose
            .onNodeWithText("Dormant")
            .assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Settings")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithText("Service status")
            .performScrollTo()
            .performClick()
        compose
            .onNodeWithText("Bass Noir could not confirm effect cleanup.")
            .assertExists()
        compose.runOnIdle {
            backend.processing.value = ProcessingEvidence(
                generation = 2,
                attachment = Attachment.Detached,
                enabled = NativeEnabled.Disabled,
            )
        }
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
    }

    @Test
    fun depthFailureIsVisibleOnHomeAndDetailsKeepTheActualValueSeparate() {
        val backend = UnconfirmedPlayback()
        compose.setContent {
            ControlledHome(backend = backend, requestChanges = 1)
        }
        compose.runOnIdle {
            backend.processing.value = ProcessingEvidence(
                generation = 1,
                availability = Availability.Available,
                attachment = Attachment.Attached,
                control = NativeControl.Held,
                enabled = NativeEnabled.Enabled,
                actualDepth = 42,
                failure = PlaybackFailure.DepthWriteFailed,
            )
        }
        val warning = "Bass Noir could not apply the requested Depth."
        compose
            .onNodeWithText("Awakened")
            .assertExists()
        compose
            .onNodeWithText(warning)
            .assertExists()
        compose
            .onNodeWithContentDescription("Settings")
            .performClick()
        compose
            .onNodeWithText("Service status")
            .performScrollTo()
            .performClick()
        compose
            .onNodeWithText(warning)
            .assertExists()
        compose
            .onNodeWithText("Requested Depth")
            .assertExists()
        compose
            .onNodeWithText("65%")
            .assertExists()
        compose
            .onNodeWithText("Last confirmed applied Depth")
            .assertExists()
        compose
            .onNodeWithText("42%")
            .assertExists()
        compose
            .onNodeWithText("Retry")
            .assertDoesNotExist()
    }

    @Composable
    private fun ControlledHome(
        backend: UnconfirmedPlayback,
        requestChanges: Int,
    ) {
        val scope = rememberCoroutineScope()
        val context = LocalContext.current.applicationContext
        val graph = remember(context) {
            val store = PlaybackStore(backend = backend, scope = scope)
            repeat(requestChanges) {
                store.dispatch(PlaybackIntent.Toggle)
            }
            createBassNoirGraph(
                context = context,
                overrides = listOf(
                    module {
                        single { store }
                        single<AppPreferencesRepository> {
                            TestAppPreferences()
                        }
                    },
                ),
            )
        }
        DisposableEffect(graph) {
            onDispose { graph.close() }
        }
        BassNoirApp(graph = graph, motion = false)
    }

    @Test
    fun depthTapDragAccessibilityAndEndpointHaptics() {
        var depth by mutableIntStateOf(65)
        val feedback = RecordingFeedback()
        compose.setContent {
            NoirTheme {
                CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                    DepthControl(
                        depth = depth,
                        fixed = false,
                        active = false,
                        onChange = { depth = it },
                        modifier = Modifier.padding(horizontal = 25.dp),
                    )
                }
            }
        }
        val slider = compose
            .onNodeWithContentDescription("Depth")
            .assertHeightIsAtLeast(48.dp)
        slider.performTouchInput {
            click(center)
        }
        compose
            .onNodeWithText("50%")
            .assertExists()
        slider.performTouchInput {
            swipe(center, Offset(right, centerY), 350)
        }
        compose
            .onNodeWithText("100%")
            .assertExists()
        slider.performTouchInput {
            click(trackStart)
        }
        compose
            .onNodeWithText("0%")
            .assertExists()
        slider.performSemanticsAction(SemanticsActions.SetProgress) {
            it(25f)
        }
        compose
            .onNodeWithText("25%")
            .assertExists()
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "25% requested"))
        compose.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.SegmentTick), feedback.events)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun depthRtlMirrorsTouchAndKeyboardAndFixedDoesNotExposeARange() {
        var depth by mutableIntStateOf(65)
        var fixed by mutableStateOf(false)
        compose.setContent {
            NoirTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    DepthControl(
                        depth = depth,
                        fixed = fixed,
                        active = false,
                        onChange = { depth = it },
                        modifier = Modifier.padding(horizontal = 25.dp),
                    )
                }
            }
        }
        val slider = compose.onNodeWithContentDescription("Depth")
        slider.performTouchInput {
            click(trackEnd)
        }
        compose
            .onNodeWithText("0%")
            .assertExists()
        slider.performTouchInput {
            click(trackStart)
        }
        compose
            .onNodeWithText("100%")
            .assertExists()
        slider.performKeyInput {
            pressKey(Key.Tab)
        }
        slider.assertIsFocused().performKeyInput {
            pressKey(Key.DirectionRight)
        }
        compose
            .onNodeWithText("99%")
            .assertExists()
        compose.runOnIdle { fixed = true }
        slider.assertDoesNotExist()
        compose
            .onNodeWithText("—")
            .assertExists()
        compose
            .onNodeWithText("Not adjustable")
            .assertExists()
        compose.runOnIdle {
            assertEquals(99, depth)
        }
    }

    @Test
    fun expectedRouteVariantsAreReadOnlyAndKeepTheFullAccessibleName() {
        val routes = listOf(
            ExpectedRoute.Output(kind = Kind.Phone, name = null, bluetooth = false) to "Phone speaker",
            ExpectedRoute.Output(
                kind = Kind.Headphones,
                name = "Bose QuietComfort Ultra Headphones",
                bluetooth = true,
            ) to "Bose QuietComfort Ultra Headphones, Bluetooth",
            ExpectedRoute.Output(kind = Kind.Earbuds, name = null, bluetooth = true) to "Earbuds, Bluetooth",
            ExpectedRoute.Output(kind = Kind.Speaker, name = "JBL Flip 6", bluetooth = true) to "JBL Flip 6, Bluetooth",
            ExpectedRoute.Output(kind = Kind.Headphones, name = null, bluetooth = false) to "Wired headphones",
            ExpectedRoute.Output(kind = Kind.Usb, name = null, bluetooth = false) to "USB audio device",
            ExpectedRoute.Unknown to "Output unknown",
            ExpectedRoute.Multiple to "Multiple audio outputs",
        )
        var route by mutableStateOf<ExpectedRoute>(ExpectedRoute.Unknown)
        compose.setContent {
            NoirTheme {
                Column {
                    SignalPath(route = route, compact = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        for ((value, label) in routes) {
            compose.runOnIdle { route = value }
            compose
                .onNodeWithContentDescription("Expected media output: $label")
                .assertHasNoClickAction()
        }
    }

    @Test
    fun homeControlsRemainReachableAtCompactWideLandscapeAndLargeTextSizes() {
        val configurations = listOf(
            DpSize(320.dp, 580.dp) to 2f,
            DpSize(360.dp, 700.dp) to 1.3f,
            DpSize(390.dp, 844.dp) to 1f,
            DpSize(412.dp, 890.dp) to 1f,
            DpSize(600.dp, 900.dp) to 1.3f,
            DpSize(844.dp, 390.dp) to 2f,
        )
        val name = "Bose QuietComfort Ultra Headphones"
        val state = PlaybackState(
            expectedRoute = ExpectedRoute.Output(kind = Kind.Headphones, name = name, bluetooth = true),
        )
        var configuration by mutableStateOf(configurations.first())
        compose.setContent {
            key(configuration) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(configuration.first) then
                        DeviceConfigurationOverride.FontScale(configuration.second),
                ) {
                    PreviewHomeSnapshot(state = state)
                }
            }
        }
        for (size in configurations) {
            compose.runOnIdle { configuration = size }
            compose
                .onNodeWithContentDescription("Settings")
                .assertIsDisplayed()
            compose
                .onNodeWithText("Dormant")
                .performScrollTo()
                .assertIsDisplayed()
            compose
                .onNodeWithContentDescription("Depth")
                .performScrollTo()
                .assertIsDisplayed()
            compose
                .onNodeWithText("Natural")
                .performScrollTo()
                .assertIsDisplayed()
            compose
                .onNodeWithText("Extra deep")
                .performScrollTo()
                .assertIsDisplayed()
            compose
                .onNodeWithContentDescription("Expected media output: $name, Bluetooth")
                .performScrollTo()
                .assertIsDisplayed()
        }
    }

    private class UnconfirmedPlayback : PlaybackBackend {

        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)

        override fun submit(
            command: PlaybackCommand,
        ) {}
    }

    private class RecordingFeedback : HapticFeedback {

        val events = mutableListOf<HapticFeedbackType>()

        override fun performHapticFeedback(
            hapticFeedbackType: HapticFeedbackType,
        ) {
            events += hapticFeedbackType
        }
    }
}

// Material expands its accessibility bounds by 10 dp on each horizontal side. Touches
// just inside those bounds land inside the slider and outside the inset thumb center.
private val TouchInjectionScope.trackStart: Offset get() = Offset(left + 11.dp.toPx(), centerY)
private val TouchInjectionScope.trackEnd: Offset get() = Offset(right - 11.dp.toPx(), centerY)
