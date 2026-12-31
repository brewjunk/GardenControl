package nz.brewjunk.gardencontrol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import nz.brewjunk.gardencontrol.ui.navigation.GardenAppShell
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as GardenControlApp).container
        setContent {
            GardenControlTheme {
                GardenAppShell(appContainer = appContainer)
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
