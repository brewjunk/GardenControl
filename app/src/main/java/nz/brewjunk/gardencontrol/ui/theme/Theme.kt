package nz.brewjunk.gardencontrol.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = LeafGreenDarkPrimary,
    onPrimary = OnLeafGreenDarkPrimary,
    primaryContainer = LeafGreenDarkContainer,
    onPrimaryContainer = OnLeafGreenDarkContainer,
    secondary = SageDarkSecondary,
    onSecondary = OnSageDarkSecondary,
    secondaryContainer = SageDarkContainer,
    onSecondaryContainer = OnSageDarkContainer,
    tertiary = TerracottaDarkTertiary,
    onTertiary = OnTerracottaDarkTertiary,
    tertiaryContainer = TerracottaDarkContainer,
    onTertiaryContainer = OnTerracottaDarkContainer,
    background = MossBackground,
    onBackground = OnMossBackground,
    surface = MossSurface,
    onSurface = OnMossSurface,
    surfaceVariant = MossSurfaceVariant,
    onSurfaceVariant = OnMossSurfaceVariant,
    surfaceContainerLowest = MossSurfaceContainerLowest,
    surfaceContainerLow = MossSurfaceContainerLow,
    surfaceContainer = MossSurfaceContainer,
    surfaceContainerHigh = MossSurfaceContainerHigh,
    surfaceContainerHighest = MossSurfaceContainerHighest,
    outline = MossOutline,
    outlineVariant = MossOutlineVariant,
    error = GardenErrorDark,
    onError = GardenOnErrorDark,
    errorContainer = GardenErrorContainerDark,
    onErrorContainer = GardenOnErrorContainerDark,
)

private val LightColorScheme = lightColorScheme(
    primary = LeafGreenPrimary,
    onPrimary = OnLeafGreenPrimary,
    primaryContainer = LeafGreenContainer,
    onPrimaryContainer = OnLeafGreenContainer,
    secondary = SageSecondary,
    onSecondary = OnSageSecondary,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = TerracottaTertiary,
    onTertiary = OnTerracottaTertiary,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = CreamBackground,
    onBackground = OnCreamBackground,
    surface = CreamSurface,
    onSurface = OnCreamSurface,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = OnCreamSurfaceVariant,
    surfaceContainerLowest = CreamSurfaceContainerLowest,
    surfaceContainerLow = CreamSurfaceContainerLow,
    surfaceContainer = CreamSurfaceContainer,
    surfaceContainerHigh = CreamSurfaceContainerHigh,
    surfaceContainerHighest = CreamSurfaceContainerHighest,
    outline = CreamOutline,
    outlineVariant = CreamOutlineVariant,
    error = GardenErrorLight,
    onError = GardenOnErrorLight,
    errorContainer = GardenErrorContainerLight,
    onErrorContainer = GardenOnErrorContainerLight,
)

@Composable
fun GardenControlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
