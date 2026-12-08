package cz.tenerife.doprava

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cz.tenerife.doprava.core.ui.theme.DopravaTenerifeTheme
import cz.tenerife.doprava.navigation.AppNavHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0B0F14")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0B0F14"))
        )

        val appContainer = (application as DopravaTenerifeApp).appContainer

        setContent {
            DopravaTenerifeTheme {
                AppNavHost(
                    appContainer = appContainer,
                    onExitApp = { finishAndRemoveTask() }
                )
            }
        }
    }
}
