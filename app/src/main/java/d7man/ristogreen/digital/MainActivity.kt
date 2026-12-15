package d7man.ristogreen.digital

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import d7man.ristogreen.digital.ui.composable.app_root.AppRoot
import d7man.ristogreen.digital.ui.theme.AppPalette
import d7man.ristogreen.digital.ui.theme.DIRILAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AppPalette.primary.toArgb()))
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            DIRILAppTheme {
                AppRoot()
            }
        }
    }
}
