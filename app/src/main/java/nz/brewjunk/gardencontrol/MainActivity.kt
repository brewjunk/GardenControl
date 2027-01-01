package nz.brewjunk.gardencontrol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import nz.brewjunk.gardencontrol.ui.navigation.GardenAppShell
import nz.brewjunk.gardencontrol.ui.splash.BotanicalSplashScreen
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as GardenControlApp).container
        setContent {
            var showSplash by rememberSaveable { mutableStateOf(true) }
            GardenControlTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    GardenAppShell(appContainer = appContainer)
                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 420)),
                    ) {
                        BotanicalSplashScreen(
                            onContinue = { showSplash = false },
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainActivityPreview() {
    GardenControlTheme {
        GardenAppShell()
    }
}
