package com.developersbreach.bassnoir.feasibility.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.designsystem.NoirToolbar
import com.developersbreach.bassnoir.feasibility.session.ExternalAttachmentState
import com.developersbreach.bassnoir.feasibility.session.FixtureHomeBackend
import com.developersbreach.bassnoir.feature.home.HomeViewModel
import com.developersbreach.bassnoir.feature.home.screen.HomeRoute
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import java.text.NumberFormat
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named

@Composable
internal fun FixtureHomeDialog(
    runtime: ExternalAttachmentRuntime,
    routeAtArm: String,
    armed: ExternalAttachmentState,
    close: () -> Unit,
) {
    val application = checkNotNull(LocalActivity.current).application as BassNoirApplication
    val output = remember(application) { application.dependencies.get<ExpectedMediaOutput>() }
    val scope = rememberCoroutineScope()
    val backend = remember(runtime, routeAtArm, armed) {
        FixtureHomeBackend(
            attachment = runtime.attachment,
            scope = scope,
            confirm = runtime::confirm,
            routeAtArm = routeAtArm,
            armed = armed,
            expectedRoute = output.route,
        )
    }
    val store = remember(backend) {
        PlaybackStore(backend = backend, scope = scope).apply {
            dispatch(PlaybackIntent.SetDepth(depth = 0))
        }
    }
    val owner = remember(store) {
        object : ViewModelStoreOwner {

            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(backend) {
        output.start()
        onDispose {
            backend.close()
            owner.viewModelStore.clear()
            output.stop()
        }
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    val playback by store.state.collectAsStateWithLifecycle()
    val dismiss = {
        backend.close()
        close()
    }
    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        KoinIsolatedContext(application.graph) {
            val model = koinViewModel<HomeViewModel>(
                qualifier = named("fixtureHome"),
                viewModelStoreOwner = owner,
                parameters = { parametersOf(store) },
            )
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding()) {
                    NoirToolbar(
                        title = stringResource(R.string.fixture_home_title),
                        backLabel = stringResource(R.string.fixture_home_exit),
                        onBack = dismiss,
                    )
                    val depth = playback.processing.actualDepth
                    val locale = LocalConfiguration.current.locales[0]
                    val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
                    val depthLabel = if (depth == null) {
                        stringResource(R.string.fixture_home_no_depth)
                    } else {
                        stringResource(R.string.fixture_home_applied_depth, percent.format(depth / 100.0))
                    }
                    NoirText(
                        text = depthLabel,
                        role = NoirTextRole.Detail,
                        modifier = Modifier.padding(horizontal = NoirSpacing.Content),
                    )
                    if (depth != null && depth != playback.requestedDepth) {
                        NoirText(
                            text = stringResource(R.string.fixture_home_reading_pending),
                            role = NoirTextRole.Detail,
                            modifier = Modifier.padding(horizontal = NoirSpacing.Content),
                        )
                    }
                    HomeRoute(viewModel = model, motion = lifecycle == Lifecycle.State.RESUMED, navigate = null)
                }
            }
        }
    }
}
