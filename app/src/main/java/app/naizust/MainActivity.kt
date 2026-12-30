package app.naizust

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.naizust.ui.NaizustApp
import app.naizust.ui.NaizustTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(Settings(newBase).configuration())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NaizustApplication).container
        val openHome = savedInstanceState == null && intent.getBooleanExtra(OPEN_HOME, false)
        setContent { NaizustTheme(Settings(this).textSize.scale) { NaizustApp(container, openHome) } }
    }
}
