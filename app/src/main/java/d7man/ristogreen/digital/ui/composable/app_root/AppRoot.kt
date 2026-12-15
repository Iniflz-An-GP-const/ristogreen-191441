package d7man.ristogreen.digital.ui.composable.app_root

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import d7man.ristogreen.digital.data.model.ZorbixIntegrationState
import d7man.ristogreen.digital.ui.composable.app_root.background.AppBackground
import d7man.ristogreen.digital.ui.composable.navigation.AppNavHost
import d7man.ristogreen.digital.ui.composable.navigation.NavRoute
import d7man.ristogreen.digital.ui.composable.overlay.ZorbixOverlay
import d7man.ristogreen.digital.ui.theme.SystemBarsVisibility
import d7man.ristogreen.digital.ui.viewmodel.ZorbixOverlayViewModel
import org.koin.compose.viewmodel.koinViewModel
import kotlin.reflect.KClass

private val backgroundHiddenScreens: List<KClass<out NavRoute>> = listOf(
    NavRoute.Splash::class,
    NavRoute.Game::class,
)

@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val shouldShowBackground = !backStackEntry?.destination.matchesAnyRoute(backgroundHiddenScreens)

    val overlayViewModel: ZorbixOverlayViewModel = koinViewModel()
    val dataState by overlayViewModel.dataState.collectAsStateWithLifecycle()

    val isSplash = backStackEntry?.destination?.hasRoute(NavRoute.Splash::class) != false
    val isOffer = dataState is ZorbixIntegrationState.Present ||
            dataState is ZorbixIntegrationState.RejectOnce
    val showOverlay = !isSplash && isOffer

    // Keep the native app portrait but let the offer WebView rotate by the physical sensor.
    val context = LocalContext.current
    LaunchedEffect(isOffer) {
        (context as? Activity)?.requestedOrientation =
            if (isOffer) ActivityInfo.SCREEN_ORIENTATION_SENSOR
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    // Notification permission — request once at the app root (the native tree isn't composed under the offer).
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    SystemBarsVisibility(visible = false)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (shouldShowBackground) {
                AppBackground(modifier = Modifier.fillMaxSize())
            }

            AppNavHost(
                navController = navController,
                overlayViewModel = overlayViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            )

            ZorbixOverlay(
                viewModel = overlayViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (showOverlay) 1f else 0f },
            )
        }
    }
}

private fun NavDestination?.matchesAnyRoute(routes: List<KClass<out NavRoute>>): Boolean =
    this != null && routes.any { route -> hasRoute(route) }
