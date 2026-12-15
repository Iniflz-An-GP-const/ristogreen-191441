package d7man.ristogreen.digital.ui.composable.screen.splash

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import d7man.ristogreen.digital.data.model.ZorbixIntegrationState
import d7man.ristogreen.digital.ui.composable.screen.splash.cover.SplashCover
import d7man.ristogreen.digital.ui.composable.screen.splash.entrance.SplashEntrance
import d7man.ristogreen.digital.ui.composable.screen.splash.lockup.SplashLockup
import d7man.ristogreen.digital.ui.viewmodel.ZorbixOverlayViewModel

@Composable
fun DIRILSplashScreen(
    modifier: Modifier = Modifier,
    overlayViewModel: ZorbixOverlayViewModel,
    onMainMenuScreenNavigation: () -> Unit,
) {
    var isEntranceStarted by remember { mutableStateOf(false) }
    var isAnimationFinished by remember { mutableStateOf(false) }
    val dataState by overlayViewModel.dataState.collectAsStateWithLifecycle()

    // Hold the splash until the overlay has resolved (Present / Denied / RejectOnce); only then navigate.
    LaunchedEffect(isAnimationFinished, dataState) {
        if (!isAnimationFinished) return@LaunchedEffect
        if (dataState is ZorbixIntegrationState.NoValue) return@LaunchedEffect
        onMainMenuScreenNavigation()
    }

    SplashBackground(modifier = modifier) {
        Box(modifier = Modifier.alpha(if (isEntranceStarted) 1f else 0f)) {
            SplashEntrance(
                isStarted = isEntranceStarted,
                lockup = { logo, title -> SplashLockup(logo = logo, title = title) },
                onFinished = { isAnimationFinished = true },
            )
        }

        SplashCover(onRevealed = { isEntranceStarted = true })
    }
}
