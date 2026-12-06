package dev.neroices.zibzip

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.ui.ZibZipRoot
import dev.neroices.zibzip.ui.theme.ZibZipTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by zibZipApp.settings.settings.collectAsStateWithLifecycle()
            ZibZipTheme(settings) { ZibZipRoot() }
        }
    }
}
