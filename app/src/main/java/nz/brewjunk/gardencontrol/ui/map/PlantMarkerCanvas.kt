package nz.brewjunk.gardencontrol.ui.map

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun CanopySize.markerDiameter(): Dp = when (this) {
    CanopySize.SMALL -> 38.dp
    CanopySize.MEDIUM -> 48.dp
    CanopySize.LARGE -> 58.dp
}

fun PlantArchetype.displayLabel(): String = when (this) {
    PlantArchetype.FRUIT_TREE -> "Fruit Tree"
    PlantArchetype.BERRY_CANE -> "Berry Cane"
    PlantArchetype.ROSE_FLOWER -> "Rose / Flower"
    PlantArchetype.CLIMBER -> "Climber"
    PlantArchetype.VEGGIE_HERB -> "Veggie / Herb"
    PlantArchetype.SHRUB_BUSH -> "Shrub / Bush"
    PlantArchetype.NATIVE_ORNAMENTAL -> "Native / Grass"
    PlantArchetype.LAWN_BED -> "Lawn / Bed"
}

/**
 * Safely parses `#RRGGBB` or `#AARRGGBB` hex colors without depending on `android.graphics.Color`
 * throwing on malformed AI output.
 */
fun parseHexColor(hex: String?, fallback: Color): Color {
    val cleaned = hex?.trim()?.removePrefix("#") ?: return fallback
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
}

@Composable
fun PlantMarkerCanvas(
    archetype: PlantArchetype,
    primaryColorHex: String,
    accentColorHex: String,
    canopySize: CanopySize,
    modifier: Modifier = Modifier,
    dueTaskCount: Int = 0,
    label: String? = null,
    isSelected: Boolean = false,
    swaySeed: Long = 0L,
    enableBreezeSway: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val primary = parseHexColor(primaryColorHex, Color(0xFF4CAF50))
    val accent = parseHexColor(accentColorHex, Color(0xFF81C784))
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val selectedRingColor = MaterialTheme.colorScheme.primary
    val badgeColor = MaterialTheme.colorScheme.tertiary
    val badgeContentColor = MaterialTheme.colorScheme.onTertiary

    val diameter = canopySize.markerDiameter()
    val bounceScale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isSelected) {
        if (isSelected) {
            bounceScale.snapTo(0.86f)
            bounceScale.animateTo(
                targetValue = 1.08f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            bounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val pulseProgress = if (dueTaskCount > 0) {
        val infiniteTransition = rememberInfiniteTransition(label = "dueTaskPulse")
        val progress by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dueTaskPulseProgress",
        )
        progress
    } else {
        0f
    }

    val breezeRotation = if (enableBreezeSway) {
        val positiveSeed = abs(swaySeed)
        val durationMs = 2_900 + ((positiveSeed % 5L).toInt() * 320)
        val phaseOffsetMs = ((positiveSeed % 7L).toInt() * 430)
        val breezeTransition = rememberInfiniteTransition(label = "plantBreezeSway")
        val angle by breezeTransition.animateFloat(
            initialValue = -1.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(phaseOffsetMs, StartOffsetType.FastForward),
            ),
            label = "plantBreezeAngle",
        )
        angle
    } else {
        0f
    }

    val interactionSource = remember { MutableInteractionSource() }
    val markerDescription = buildString {
        append(label ?: archetype.displayLabel())
        if (dueTaskCount > 0) {
            append(", $dueTaskCount due ${if (dueTaskCount == 1) "task" else "tasks"}")
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .semantics { contentDescription = markerDescription }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                    ) {
                        coroutineScope.launch {
                            bounceScale.snapTo(0.80f)
                            bounceScale.animateTo(
                                targetValue = if (isSelected) 1.08f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                        onClick()
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(diameter)
                .graphicsLayer {
                    scaleX = bounceScale.value
                    scaleY = bounceScale.value
                    rotationZ = breezeRotation
                    transformOrigin = TransformOrigin(0.5f, 0.85f)
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f

                // Ground drop shadow
                drawOval(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(cx - r * 0.72f, cy + r * 0.42f),
                    size = Size(r * 1.44f, r * 0.46f),
                )

                // Selection halo ring
                if (isSelected) {
                    drawCircle(
                        color = selectedRingColor.copy(alpha = 0.22f),
                        radius = r * 0.98f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = selectedRingColor,
                        radius = r * 0.94f,
                        center = Offset(cx, cy),
                        style = Stroke(width = size.minDimension * 0.055f),
                    )
                }

                when (archetype) {
                    PlantArchetype.FRUIT_TREE -> drawFruitTree(primary, accent, outlineColor)
                    PlantArchetype.BERRY_CANE -> drawBerryCane(primary, accent, outlineColor)
                    PlantArchetype.ROSE_FLOWER -> drawRoseFlower(primary, accent, outlineColor)
                    PlantArchetype.CLIMBER -> drawClimber(primary, accent, outlineColor)
                    PlantArchetype.VEGGIE_HERB -> drawVeggieHerb(primary, accent, outlineColor)
                    PlantArchetype.SHRUB_BUSH -> drawShrubBush(primary, accent, outlineColor)
                    PlantArchetype.NATIVE_ORNAMENTAL -> drawNativeOrnamental(primary, accent, outlineColor)
                    PlantArchetype.LAWN_BED -> drawLawnBed(primary, accent, outlineColor)
                }
            }

            if (dueTaskCount > 0) {
                DueTaskBadge(
                    count = dueTaskCount,
                    pulseProgress = pulseProgress,
                    badgeColor = badgeColor,
                    contentColor = badgeContentColor,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }

        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DueTaskBadge(
    count: Int,
    pulseProgress: Float,
    badgeColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(20.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.36f
            val pulseRadius = baseRadius + size.minDimension * 0.38f * pulseProgress
            val pulseAlpha = (1f - pulseProgress) * 0.55f
            drawCircle(
                color = badgeColor.copy(alpha = pulseAlpha),
                radius = pulseRadius,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(16.dp)
                .background(color = badgeColor, shape = CircleShape),
        ) {
            Text(
                text = if (count > 9) "9+" else count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp,
                ),
                color = contentColor,
            )
        }
    }
}

private fun DrawScope.drawFruitTree(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val darkLeaf = lerp(primary, Color.Black, 0.24f)
    val lightLeaf = lerp(primary, Color.White, 0.22f)
    val strokeW = size.minDimension * 0.045f

    // Small trunk base peeking below canopy
    drawRoundRect(
        color = Color(0xFF6D4C41),
        topLeft = Offset(cx - r * 0.14f, cy + r * 0.34f),
        size = Size(r * 0.28f, r * 0.36f),
        cornerRadius = CornerRadius(r * 0.08f, r * 0.08f),
    )

    // Layered scalloped canopy puffs
    val puffs = listOf(
        Offset(cx - r * 0.30f, cy - r * 0.10f) to r * 0.38f,
        Offset(cx + r * 0.30f, cy - r * 0.08f) to r * 0.37f,
        Offset(cx, cy - r * 0.30f) to r * 0.40f,
        Offset(cx - r * 0.20f, cy + r * 0.16f) to r * 0.34f,
        Offset(cx + r * 0.22f, cy + r * 0.16f) to r * 0.34f,
    )
    puffs.forEach { (center, radius) ->
        drawCircle(color = darkLeaf, radius = radius, center = center)
    }
    drawCircle(color = primary, radius = r * 0.50f, center = Offset(cx, cy - r * 0.06f))
    drawCircle(color = lightLeaf, radius = r * 0.28f, center = Offset(cx - r * 0.16f, cy - r * 0.22f))

    // Canopy ring outline
    drawCircle(
        color = outline.copy(alpha = 0.45f),
        radius = r * 0.64f,
        center = Offset(cx, cy - r * 0.04f),
        style = Stroke(width = strokeW * 0.8f),
    )

    // Accent fruits with tiny shine dots
    val fruits = listOf(
        Offset(cx - r * 0.26f, cy - r * 0.14f),
        Offset(cx + r * 0.22f, cy - r * 0.22f),
        Offset(cx + r * 0.06f, cy + r * 0.12f),
        Offset(cx - r * 0.16f, cy + r * 0.18f),
    )
    fruits.forEach { pos ->
        drawCircle(color = accent, radius = r * 0.12f, center = pos)
        drawCircle(
            color = Color.White.copy(alpha = 0.65f),
            radius = r * 0.035f,
            center = Offset(pos.x - r * 0.035f, pos.y - r * 0.035f),
        )
    }
}

private fun DrawScope.drawBerryCane(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val darkLeaf = lerp(primary, Color.Black, 0.22f)
    val caneColor = Color(0xFF5D4037)

    // Leafy base tufts
    drawCircle(color = darkLeaf, radius = r * 0.36f, center = Offset(cx - r * 0.26f, cy + r * 0.12f))
    drawCircle(color = darkLeaf, radius = r * 0.36f, center = Offset(cx + r * 0.26f, cy + r * 0.12f))
    drawCircle(color = primary, radius = r * 0.38f, center = Offset(cx, cy + r * 0.02f))

    // Three arching bramble canes
    val leftCane = Path().apply {
        moveTo(cx, cy + r * 0.45f)
        quadraticTo(cx - r * 0.15f, cy - r * 0.25f, cx - r * 0.56f, cy - r * 0.22f)
    }
    val centerCane = Path().apply {
        moveTo(cx, cy + r * 0.48f)
        quadraticTo(cx + r * 0.06f, cy - r * 0.15f, cx, cy - r * 0.58f)
    }
    val rightCane = Path().apply {
        moveTo(cx, cy + r * 0.45f)
        quadraticTo(cx + r * 0.18f, cy - r * 0.25f, cx + r * 0.56f, cy - r * 0.18f)
    }
    val caneStroke = Stroke(width = size.minDimension * 0.06f, cap = StrokeCap.Round)
    drawPath(leftCane, color = caneColor, style = caneStroke)
    drawPath(centerCane, color = caneColor, style = caneStroke)
    drawPath(rightCane, color = caneColor, style = caneStroke)

    // Leaf clusters along canes
    val leaves = listOf(
        Offset(cx - r * 0.34f, cy - r * 0.14f),
        Offset(cx + r * 0.34f, cy - r * 0.12f),
        Offset(cx - r * 0.08f, cy - r * 0.34f),
        Offset(cx + r * 0.14f, cy - r * 0.30f),
    )
    leaves.forEach { pos ->
        drawCircle(color = primary, radius = r * 0.18f, center = pos)
    }

    // Berry clusters (triplets)
    val berryClusters = listOf(
        Offset(cx - r * 0.44f, cy - r * 0.18f),
        Offset(cx + r * 0.02f, cy - r * 0.46f),
        Offset(cx + r * 0.42f, cy - r * 0.12f),
        Offset(cx - r * 0.12f, cy + r * 0.12f),
    )
    berryClusters.forEach { cluster ->
        drawCircle(color = accent, radius = r * 0.095f, center = Offset(cluster.x - r * 0.06f, cluster.y))
        drawCircle(color = accent, radius = r * 0.095f, center = Offset(cluster.x + r * 0.06f, cluster.y))
        drawCircle(color = lerp(accent, Color.White, 0.18f), radius = r * 0.095f, center = Offset(cluster.x, cluster.y - r * 0.07f))
        drawCircle(
            color = outline.copy(alpha = 0.28f),
            radius = r * 0.14f,
            center = cluster,
            style = Stroke(width = size.minDimension * 0.02f),
        )
    }
}

private fun DrawScope.drawRoseFlower(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val leafGreen = Color(0xFF388E3C)
    val innerPetal = lerp(accent, Color.White, 0.28f)

    // Radiating sepals / leaves behind the bloom
    for (i in 0 until 5) {
        val angle = (i * 72.0 - 90.0) * PI / 180.0
        val lx = cx + (r * 0.56f * cos(angle)).toFloat()
        val ly = cy + (r * 0.56f * sin(angle)).toFloat()
        drawCircle(color = leafGreen, radius = r * 0.22f, center = Offset(lx, ly))
    }

    // Outer petals
    for (i in 0 until 6) {
        val angle = (i * 60.0) * PI / 180.0
        val px = cx + (r * 0.32f * cos(angle)).toFloat()
        val py = cy + (r * 0.32f * sin(angle)).toFloat()
        drawCircle(color = primary, radius = r * 0.28f, center = Offset(px, py))
    }

    // Inner petals
    for (i in 0 until 5) {
        val angle = (i * 72.0 + 24.0) * PI / 180.0
        val px = cx + (r * 0.17f * cos(angle)).toFloat()
        val py = cy + (r * 0.17f * sin(angle)).toFloat()
        drawCircle(color = accent, radius = r * 0.20f, center = Offset(px, py))
    }

    // Spiral rose heart
    drawCircle(color = innerPetal, radius = r * 0.16f, center = Offset(cx, cy))
    drawCircle(color = Color(0xFFFFD54F), radius = r * 0.08f, center = Offset(cx, cy))
    drawArc(
        color = outline.copy(alpha = 0.4f),
        startAngle = 20f,
        sweepAngle = 240f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.24f, cy - r * 0.24f),
        size = Size(r * 0.48f, r * 0.48f),
        style = Stroke(width = size.minDimension * 0.032f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawClimber(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val trellisWood = Color(0xFF8D6E63)
    val barStroke = Stroke(width = size.minDimension * 0.055f, cap = StrokeCap.Round)

    // Miniature trellis frame
    val left = cx - r * 0.52f
    val right = cx + r * 0.52f
    val top = cy - r * 0.54f
    val bottom = cy + r * 0.54f
    drawLine(trellisWood, Offset(left, top), Offset(left, bottom), strokeWidth = barStroke.width, cap = StrokeCap.Round)
    drawLine(trellisWood, Offset(right, top), Offset(right, bottom), strokeWidth = barStroke.width, cap = StrokeCap.Round)
    drawLine(trellisWood, Offset(cx, top), Offset(cx, bottom), strokeWidth = barStroke.width * 0.7f, cap = StrokeCap.Round)
    drawLine(trellisWood, Offset(left - r * 0.06f, top + r * 0.18f), Offset(right + r * 0.06f, top + r * 0.18f), strokeWidth = barStroke.width * 0.8f, cap = StrokeCap.Round)
    drawLine(trellisWood, Offset(left - r * 0.06f, cy), Offset(right + r * 0.06f, cy), strokeWidth = barStroke.width * 0.8f, cap = StrokeCap.Round)
    drawLine(trellisWood, Offset(left - r * 0.06f, bottom - r * 0.18f), Offset(right + r * 0.06f, bottom - r * 0.18f), strokeWidth = barStroke.width * 0.8f, cap = StrokeCap.Round)

    // S-curve climbing vine
    val vine = Path().apply {
        moveTo(cx - r * 0.32f, bottom)
        cubicTo(
            cx + r * 0.55f, cy + r * 0.25f,
            cx - r * 0.55f, cy - r * 0.18f,
            cx + r * 0.36f, top + r * 0.08f,
        )
    }
    drawPath(
        path = vine,
        color = lerp(primary, Color.Black, 0.18f),
        style = Stroke(width = size.minDimension * 0.065f, cap = StrokeCap.Round),
    )

    // Vine leaves
    val vineLeaves = listOf(
        Offset(cx - r * 0.28f, cy + r * 0.32f),
        Offset(cx + r * 0.26f, cy + r * 0.12f),
        Offset(cx - r * 0.28f, cy - r * 0.12f),
        Offset(cx + r * 0.28f, cy - r * 0.36f),
    )
    vineLeaves.forEach { pos ->
        drawCircle(color = primary, radius = r * 0.17f, center = pos)
    }

    // Accent blooms along vine
    val blooms = listOf(
        Offset(cx + r * 0.30f, cy - r * 0.40f),
        Offset(cx - r * 0.18f, cy - r * 0.08f),
        Offset(cx + r * 0.18f, cy + r * 0.24f),
    )
    blooms.forEach { pos ->
        drawCircle(color = accent, radius = r * 0.12f, center = pos)
        drawCircle(color = outline.copy(alpha = 0.25f), radius = r * 0.12f, center = pos, style = Stroke(width = size.minDimension * 0.02f))
    }
}

private fun DrawScope.drawVeggieHerb(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val lightLeaf = lerp(primary, Color.White, 0.26f)
    val soilColor = Color(0xFF6D4C41)

    // Tidy soil bed rim
    drawCircle(color = soilColor, radius = r * 0.66f, center = Offset(cx, cy + r * 0.04f))
    drawCircle(
        color = outline.copy(alpha = 0.35f),
        radius = r * 0.66f,
        center = Offset(cx, cy + r * 0.04f),
        style = Stroke(width = size.minDimension * 0.035f),
    )

    // Radiating ruffled herb/veggie rosette leaves
    for (i in 0 until 7) {
        val angle = (i * (360.0 / 7.0) - 90.0) * PI / 180.0
        val lx = cx + (r * 0.36f * cos(angle)).toFloat()
        val ly = cy + (r * 0.36f * sin(angle)).toFloat()
        drawCircle(color = primary, radius = r * 0.22f, center = Offset(lx, ly))
    }
    for (i in 0 until 5) {
        val angle = (i * 72.0 + 18.0) * PI / 180.0
        val lx = cx + (r * 0.18f * cos(angle)).toFloat()
        val ly = cy + (r * 0.18f * sin(angle)).toFloat()
        drawCircle(color = lightLeaf, radius = r * 0.16f, center = Offset(lx, ly))
    }

    // Crisp harvest accent buds
    drawCircle(color = accent, radius = r * 0.12f, center = Offset(cx, cy))
    drawCircle(color = accent, radius = r * 0.08f, center = Offset(cx + r * 0.24f, cy + r * 0.16f))
    drawCircle(color = accent, radius = r * 0.08f, center = Offset(cx - r * 0.22f, cy - r * 0.18f))
}

private fun DrawScope.drawShrubBush(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val darkLeaf = lerp(primary, Color.Black, 0.20f)
    val lightLeaf = lerp(primary, Color.White, 0.24f)

    // Rounded organic shrub silhouette
    val baseLobes = listOf(
        Offset(cx - r * 0.34f, cy + r * 0.06f) to r * 0.36f,
        Offset(cx + r * 0.34f, cy + r * 0.06f) to r * 0.36f,
        Offset(cx - r * 0.18f, cy - r * 0.26f) to r * 0.36f,
        Offset(cx + r * 0.20f, cy - r * 0.24f) to r * 0.34f,
        Offset(cx, cy + r * 0.22f) to r * 0.34f,
    )
    baseLobes.forEach { (center, radius) ->
        drawCircle(color = darkLeaf, radius = radius, center = center)
    }

    drawCircle(color = primary, radius = r * 0.46f, center = Offset(cx, cy))
    drawCircle(color = lightLeaf, radius = r * 0.24f, center = Offset(cx - r * 0.18f, cy - r * 0.16f))
    drawCircle(color = lightLeaf, radius = r * 0.18f, center = Offset(cx + r * 0.18f, cy - r * 0.10f))

    // Accent buds sprinkled across foliage
    val buds = listOf(
        Offset(cx - r * 0.28f, cy - r * 0.06f),
        Offset(cx + r * 0.04f, cy - r * 0.26f),
        Offset(cx + r * 0.28f, cy + r * 0.10f),
        Offset(cx - r * 0.08f, cy + r * 0.20f),
    )
    buds.forEach { pos ->
        drawCircle(color = accent, radius = r * 0.085f, center = pos)
    }

    drawCircle(
        color = outline.copy(alpha = 0.32f),
        radius = r * 0.66f,
        center = Offset(cx, cy),
        style = Stroke(width = size.minDimension * 0.03f),
    )
}

private fun DrawScope.drawNativeOrnamental(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val darkBlade = lerp(primary, Color.Black, 0.22f)
    val lightBlade = lerp(primary, Color.White, 0.20f)
    val baseY = cy + r * 0.44f

    // Arching NZ flax / ornamental grass blades radiating from crown
    val bladeTargets = listOf(
        Triple(cx - r * 0.72f, cy - r * 0.18f, darkBlade),
        Triple(cx + r * 0.72f, cy - r * 0.16f, darkBlade),
        Triple(cx - r * 0.50f, cy - r * 0.52f, primary),
        Triple(cx + r * 0.50f, cy - r * 0.50f, primary),
        Triple(cx - r * 0.18f, cy - r * 0.68f, lightBlade),
        Triple(cx + r * 0.20f, cy - r * 0.66f, lightBlade),
    )

    bladeTargets.forEach { (tipX, tipY, color) ->
        val blade = Path().apply {
            moveTo(cx, baseY)
            quadraticTo((cx + tipX) * 0.48f + cx * 0.04f, cy - r * 0.20f, tipX, tipY)
        }
        drawPath(
            path = blade,
            color = color,
            style = Stroke(
                width = size.minDimension * 0.085f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }

    // Accent flower stalks (flax korari / grass plumes)
    val stalk = Path().apply {
        moveTo(cx, baseY)
        quadraticTo(cx + r * 0.04f, cy - r * 0.15f, cx, cy - r * 0.72f)
    }
    drawPath(
        path = stalk,
        color = outline.copy(alpha = 0.65f),
        style = Stroke(width = size.minDimension * 0.045f, cap = StrokeCap.Round),
    )
    drawCircle(color = accent, radius = r * 0.11f, center = Offset(cx, cy - r * 0.66f))
    drawCircle(color = accent, radius = r * 0.085f, center = Offset(cx - r * 0.11f, cy - r * 0.52f))
    drawCircle(color = accent, radius = r * 0.085f, center = Offset(cx + r * 0.11f, cy - r * 0.50f))

    // Crown tuft base
    drawOval(
        color = darkBlade,
        topLeft = Offset(cx - r * 0.28f, baseY - r * 0.14f),
        size = Size(r * 0.56f, r * 0.26f),
    )
}

private fun DrawScope.drawLawnBed(primary: Color, accent: Color, outline: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val borderColor = lerp(primary, Color.Black, 0.26f)
    val lightGrass = lerp(primary, Color.White, 0.22f)

    // Rounded garden bed / turf patch
    val patchSize = Size(r * 1.48f, r * 1.12f)
    val topLeft = Offset(cx - patchSize.width / 2f, cy - patchSize.height / 2f)
    drawRoundRect(
        color = primary,
        topLeft = topLeft,
        size = patchSize,
        cornerRadius = CornerRadius(r * 0.36f, r * 0.36f),
    )
    drawRoundRect(
        color = borderColor,
        topLeft = topLeft,
        size = patchSize,
        cornerRadius = CornerRadius(r * 0.36f, r * 0.36f),
        style = Stroke(width = size.minDimension * 0.045f),
    )

    // Soft mowed highlight stripe
    drawRoundRect(
        color = lightGrass.copy(alpha = 0.55f),
        topLeft = Offset(topLeft.x + r * 0.22f, topLeft.y + r * 0.14f),
        size = Size(patchSize.width * 0.32f, patchSize.height - r * 0.28f),
        cornerRadius = CornerRadius(r * 0.16f, r * 0.16f),
    )

    // Crisp grass tufts
    val tufts = listOf(
        Offset(cx - r * 0.34f, cy + r * 0.08f),
        Offset(cx + r * 0.04f, cy - r * 0.08f),
        Offset(cx + r * 0.34f, cy + r * 0.12f),
    )
    tufts.forEach { t ->
        drawLine(
            color = borderColor,
            start = t,
            end = Offset(t.x - r * 0.09f, t.y - r * 0.22f),
            strokeWidth = size.minDimension * 0.04f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = borderColor,
            start = t,
            end = Offset(t.x + r * 0.09f, t.y - r * 0.20f),
            strokeWidth = size.minDimension * 0.04f,
            cap = StrokeCap.Round,
        )
    }

    // Little border daisies / accents
    drawCircle(color = accent, radius = r * 0.09f, center = Offset(cx - r * 0.44f, cy - r * 0.22f))
    drawCircle(color = accent, radius = r * 0.08f, center = Offset(cx + r * 0.42f, cy - r * 0.18f))
    drawCircle(
        color = outline.copy(alpha = 0.2f),
        radius = r * 0.09f,
        center = Offset(cx - r * 0.44f, cy - r * 0.22f),
        style = Stroke(width = size.minDimension * 0.02f),
    )
}

private data class ArchetypePreviewSpec(
    val archetype: PlantArchetype,
    val primaryHex: String,
    val accentHex: String,
    val canopySize: CanopySize,
    val dueTasks: Int,
)

private val PreviewArchetypes = listOf(
    ArchetypePreviewSpec(PlantArchetype.FRUIT_TREE, "#388E3C", "#FFB300", CanopySize.LARGE, 2),
    ArchetypePreviewSpec(PlantArchetype.BERRY_CANE, "#43A047", "#8E24AA", CanopySize.MEDIUM, 0),
    ArchetypePreviewSpec(PlantArchetype.ROSE_FLOWER, "#E91E63", "#F48FB1", CanopySize.SMALL, 1),
    ArchetypePreviewSpec(PlantArchetype.CLIMBER, "#2E7D32", "#FFCA28", CanopySize.MEDIUM, 0),
    ArchetypePreviewSpec(PlantArchetype.VEGGIE_HERB, "#66BB6A", "#EF5350", CanopySize.SMALL, 3),
    ArchetypePreviewSpec(PlantArchetype.SHRUB_BUSH, "#26A69A", "#FFAB91", CanopySize.MEDIUM, 0),
    ArchetypePreviewSpec(PlantArchetype.NATIVE_ORNAMENTAL, "#558B2F", "#D84315", CanopySize.LARGE, 0),
    ArchetypePreviewSpec(PlantArchetype.LAWN_BED, "#7CB342", "#FFF176", CanopySize.MEDIUM, 1),
)

@Composable
private fun PlantArchetypeGalleryPreviewContent() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "8 Plant Marker Archetypes",
                style = MaterialTheme.typography.titleMedium,
            )
            PreviewArchetypes.chunked(4).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    rowItems.forEach { spec ->
                        PlantMarkerCanvas(
                            archetype = spec.archetype,
                            primaryColorHex = spec.primaryHex,
                            accentColorHex = spec.accentHex,
                            canopySize = spec.canopySize,
                            dueTaskCount = spec.dueTasks,
                            label = spec.archetype.displayLabel(),
                            isSelected = spec.archetype == PlantArchetype.FRUIT_TREE,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Archetypes Light")
@Composable
private fun PlantArchetypeGalleryLightPreview() {
    GardenControlTheme(darkTheme = false) {
        PlantArchetypeGalleryPreviewContent()
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Archetypes Dark",
)
@Composable
private fun PlantArchetypeGalleryDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        PlantArchetypeGalleryPreviewContent()
    }
}
