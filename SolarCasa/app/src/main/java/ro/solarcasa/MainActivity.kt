package ro.solarcasa

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import ro.solarcasa.ui.SolarCasaApp
import ro.solarcasa.ui.theme.SolarCasaTheme

class MainActivity : ComponentActivity() {
    /** Screen requested by a notification (deep link), for example "emergency" or "alert:string2". */
    private val openRequest = mutableStateOf<String?>(null)

    private val settings by lazy { (application as SolarCasaApplication).repository.uiState(lifecycleScope) { it.settings } }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openRequest.value = intent.getStringExtra(EXTRA_OPEN)
        setContent {
            val settings by settings.collectAsStateWithLifecycle()
            SolarCasaTheme(settings) {
                SolarCasaApp(openRequest = openRequest.value, onOpenHandled = { openRequest.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequest.value = intent.getStringExtra(EXTRA_OPEN)
    }

    companion object {
        const val EXTRA_OPEN = "open"
    }
}
