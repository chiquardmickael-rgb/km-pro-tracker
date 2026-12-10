package fr.kmpro.tracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import fr.kmpro.tracker.ui.AppRoot

class MainActivity : ComponentActivity() {
    private val openGps = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent { AppRoot(openGps) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i?.action == ACTION_OPEN_GPS) openGps.value = true
    }

    companion object {
        const val ACTION_OPEN_GPS = "fr.kmpro.tracker.OPEN_GPS"
    }
}
