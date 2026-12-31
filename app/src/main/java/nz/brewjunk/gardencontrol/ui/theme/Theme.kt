package nz.brewjunk.gardencontrol.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

@Immutable
data class BotanicalExtendedColors(
    val paperCard: Color,
    val inkBorder: Color,
    val marigoldAccent: Color,
    val terracottaAccent: Color,
    val dockSurface: Color,
    val floatingPillSurface: Color,
)

private val LightBotanicalExtendedColors = BotanicalExtendedColors(
    paperCard = CreamPaperCard,
    inkBorder = ParchmentInkBorder,
    marigoldAccent = MarigoldTertiary,
    terracottaAccent = TerracottaSecondary,
    dockSurface = CreamPaperCard.copy(alpha = 0.92f),
    floatingPillSurface = CreamPaperCard.copy(alpha = 0.90f),
)

private val DarkBotanicalExtendedColors = BotanicalExtendedColors(
    paperCard = DarkHerbariumCard,
    inkBorder = MossSubtleBorder,
    marigoldAccent = SoftGoldDarkTertiary,
    terracottaAccent = WarmClayDarkSecondary,
    dockSurface = DarkHerbariumCard.copy(alpha = 0.92f),
    floatingPillSurface = DarkHerbariumCard.copy(alpha = 0.90f),
)

val LocalBotanicalColors = staticCompositionLocalOf { LightBotanicalExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = SageLeafDarkPrimary,
    onPrimary = OnSageLeafDarkPrimary,
    primaryContainer = SageLeafDarkContainer,
    onPrimaryContainer = OnSageLeafDarkContainer,
    secondary = WarmClayDarkSecondary,
    onSecondary = OnWarmClayDarkSecondary,
    secondaryContainer = WarmClayDarkContainer,
    onSecondaryContainer = OnWarmClayDarkContainer,
    tertiary = SoftGoldDarkTertiary,
    onTertiary = OnSoftGoldDarkTertiary,
    tertiaryContainer = SoftGoldDarkContainer,
    onTertiaryContainer = OnSoftGoldDarkContainer,
    background = PressedMossBackground,
    onBackground = ParchmentInkDark,
    surface = PressedMossBackground,
    onSurface = ParchmentInkDark,
    surfaceVariant = MossSurfaceVariant,
    onSurfaceVariant = MutedParchmentInk,
    surfaceContainerLowest = MossSurfaceContainerLowest,
    surfaceContainerLow = MossSurfaceContainerLow,
    surfaceContainer = MossSurfaceContainer,
    surfaceContainerHigh = MossSurfaceContainerHigh,
    surfaceContainerHighest = MossSurfaceContainerHighest,
    outline = MossOutline,
    outlineVariant = MossSubtleBorder,
    error = GardenErrorDark,
    onError = GardenOnErrorDark,
    errorContainer = GardenErrorContainerDark,
    onErrorContainer = GardenOnErrorContainerDark,
)

private val LightColorScheme = lightColorScheme(
    primary = BotanicalGreenPrimary,
    onPrimary = OnBotanicalGreenPrimary,
    primaryContainer = BotanicalGreenContainer,
    onPrimaryContainer = OnBotanicalGreenContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = MarigoldTertiary,
    onTertiary = OnMarigoldTertiary,
    tertiaryContainer = MarigoldContainer,
    onTertiaryContainer = OnMarigoldContainer,
    background = ParchmentBackground,
    onBackground = ForestInk,
    surface = ParchmentBackground,
    onSurface = ForestInk,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = MutedForestInk,
    surfaceContainerLowest = ParchmentSurfaceContainerLowest,
    surfaceContainerLow = ParchmentSurfaceContainerLow,
    surfaceContainer = ParchmentSurfaceContainer,
    surfaceContainerHigh = ParchmentSurfaceContainerHigh,
    surfaceContainerHighest = ParchmentSurfaceContainerHighest,
    outline = ParchmentOutline,
    outlineVariant = ParchmentInkBorder,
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

    val extendedColors = if (darkTheme) {
        DarkBotanicalExtendedColors
    } else {
        LightBotanicalExtendedColors
    }

    val typography = if (LocalInspectionMode.current) {
        FallbackBotanicalTypography
    } else {
        BotanicalTypography
    }

    CompositionLocalProvider(LocalBotanicalColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
