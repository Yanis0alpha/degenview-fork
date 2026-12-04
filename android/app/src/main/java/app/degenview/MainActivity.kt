package app.degenview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.degenview.ui.chart.ChartScreen
import app.degenview.ui.theme.DegenViewTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DegenViewTheme {
                ChartScreen()
            }
        }
    }
}
