package local.dashboard

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import local.dashboard.ui.DashboardScreen
import local.dashboard.ui.DashboardViewModel
import local.dashboard.ui.SettingsViewModel

class MainActivity : ComponentActivity() {
    private val factory by lazy {
        val app = application as DashboardApp
        viewModelFactory {
            initializer { DashboardViewModel(app.settings, app.weather, app.calendar, app.dog, app.clock) }
            initializer { SettingsViewModel(app.settings, app.weather) }
        }
    }
    private val dashboard by viewModels<DashboardViewModel> { factory }
    private val settings by viewModels<SettingsViewModel> { factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { DashboardScreen(dashboard, settings) }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { dashboard.run() } }
        lifecycleScope.launch { dashboard.night.collect { dim(it) } }
    }

    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus) WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun dim(night: Boolean) {
        window.attributes = window.attributes.apply { screenBrightness = if (night) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
    }
}
