package app.naizust

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.naizust.ui.NaizustApp
import app.naizust.ui.NaizustTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NaizustApplication).container
        setContent { NaizustTheme { NaizustApp(container) } }
    }
}
