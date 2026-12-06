package ug.formpilot

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModelProvider
import ug.formpilot.ui.FormPilotRoot
import ug.formpilot.ui.FormPilotTheme
import ug.formpilot.ui.FormPilotViewModel

class MainActivity : ComponentActivity() {
    private val isUnlocked = mutableStateOf(false)
    private lateinit var applicationState: FormPilotApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        applicationState = application as FormPilotApplication
        val viewModel = ViewModelProvider(this)[FormPilotViewModel::class.java]
        setContent {
            FormPilotTheme {
                FormPilotRoot(
                    viewModel = viewModel,
                    pinSecurity = applicationState.pinSecurity,
                    isUnlocked = isUnlocked.value,
                    onUnlock = { isUnlocked.value = true },
                    onLock = { isUnlocked.value = false }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val preferences = getSharedPreferences("formpilot_lock", MODE_PRIVATE)
        val backgroundAt = preferences.getLong("background_at", 0L)
        if (backgroundAt > 0L && System.currentTimeMillis() - backgroundAt >= AUTO_LOCK_MILLIS) {
            isUnlocked.value = false
        }
    }

    override fun onStop() {
        getSharedPreferences("formpilot_lock", MODE_PRIVATE)
            .edit()
            .putLong("background_at", System.currentTimeMillis())
            .apply()
        super.onStop()
    }

    private companion object {
        const val AUTO_LOCK_MILLIS = 5 * 60 * 1000L
    }
}
