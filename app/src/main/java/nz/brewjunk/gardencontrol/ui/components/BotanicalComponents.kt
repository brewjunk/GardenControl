package nz.brewjunk.gardencontrol.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors

/**
 * Reusable field-journal card with 20.dp rounded parchment/herbarium styling, 1.dp organic ink
 * border, gentle spring scale-down (`0.97f`) on press, and an optional warm accent strip.
 */
@Composable
fun JournalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentColor: Color? = null,
    containerColor: Color = LocalBotanicalColors.current.paperCard,
    borderColor: Color = LocalBotanicalColors.current.inkBorder,
    cornerRadius: Dp = 20.dp,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "journalCardPressScale",
    )
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
    ) {
        if (accentColor != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            color = accentColor,
                            topLeft = Offset.Zero,
                            size = Size(width = 4.dp.toPx(), height = size.height),
                        )
                    }
                    .padding(start = 4.dp),
                content = content,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

data class DockNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Floating translucent pill bottom dock hovering above the system navigation bar with a
 * spring-animated active capsule indicator.
 */
@Composable
fun FloatingBottomDock(
    items: List<DockNavItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val botanicalColors = LocalBotanicalColors.current
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = botanicalColors.dockSurface,
            border = BorderStroke(1.dp, botanicalColors.inkBorder),
            shadowElevation = 10.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val itemCount = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / itemCount
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * safeIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "dockCapsuleOffset",
                )

                // Sliding active capsule indicator
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == safeIndex
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            label = "dockItemColor_${item.id}",
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val itemScale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "dockItemScale_${item.id}",
                        )

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                ) { onSelectIndex(index) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier.size(21.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class BotanicalIllustration {
    TERRACOTTA_POT,
    GARDEN_TOOLS,
    BOTANICAL_SPRIG,
}

/**
 * Reusable warm empty-state component with custom Compose Canvas spot illustrations instead of
 * generic grey Material icons.
 */
@Composable
fun BotanicalEmptyState(
    illustration: BotanicalIllustration,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    primaryAction: (@Composable () -> Unit)? = null,
    secondaryAction: (@Composable () -> Unit)? = null,
) {
    val botanical = LocalBotanicalColors.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val terracotta = botanical.terracottaAccent
    val marigold = botanical.marigoldAccent
    val ink = MaterialTheme.colorScheme.onSurface
    val border = botanical.inkBorder

    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(modifier = Modifier.size(128.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.44f

            // Soft botanical ink halo & paper disc
            drawCircle(
                color = primaryContainer.copy(alpha = 0.55f),
                radius = r,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = border.copy(alpha = 0.85f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5f),
            )

            when (illustration) {
                BotanicalIllustration.TERRACOTTA_POT ->
                    drawTerracottaPotIllustration(primary, terracotta, marigold, ink)

                BotanicalIllustration.GARDEN_TOOLS ->
                    drawGardenToolsIllustration(primary, terracotta, marigold, ink)

                BotanicalIllustration.BOTANICAL_SPRIG ->
                    drawBotanicalSprigIllustration(primary, terracotta, marigold, ink)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (primaryAction != null || secondaryAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            primaryAction?.invoke()
            if (primaryAction != null && secondaryAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
            }
            secondaryAction?.invoke()
        }
    }
}

private fun DrawScope.drawTerracottaPotIllustration(
    leafGreen: Color,
    terracotta: Color,
    marigold: Color,
    ink: Color,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = size.minDimension
    val inkStroke = Stroke(width = s * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val inkLine = ink.copy(alpha = 0.72f)

    // Sprouting stem
    val stem = Path().apply {
        moveTo(cx, cy + s * 0.04f)
        quadraticTo(cx - s * 0.02f, cy - s * 0.12f, cx + s * 0.01f, cy - s * 0.25f)
    }
    drawPath(stem, color = leafGreen, style = Stroke(width = s * 0.032f, cap = StrokeCap.Round))

    // Left leaf
    val leftLeaf = Path().apply {
        moveTo(cx, cy - s * 0.05f)
        cubicTo(
            cx - s * 0.20f, cy - s * 0.04f,
            cx - s * 0.24f, cy - s * 0.22f,
            cx - s * 0.05f, cy - s * 0.21f,
        )
        close()
    }
    drawPath(leftLeaf, color = leafGreen)
    drawPath(leftLeaf, color = inkLine, style = inkStroke)

    // Right leaf
    val rightLeaf = Path().apply {
        moveTo(cx + s * 0.01f, cy - s * 0.10f)
        cubicTo(
            cx + s * 0.22f, cy - s * 0.10f,
            cx + s * 0.24f, cy - s * 0.28f,
            cx + s * 0.04f, cy - s * 0.25f,
        )
        close()
    }
    drawPath(rightLeaf, color = leafGreen.copy(alpha = 0.88f))
    drawPath(rightLeaf, color = inkLine, style = inkStroke)

    // Small marigold blossom at tip
    drawCircle(color = marigold, radius = s * 0.045f, center = Offset(cx + s * 0.01f, cy - s * 0.28f))
    drawCircle(color = inkLine, radius = s * 0.045f, center = Offset(cx + s * 0.01f, cy - s * 0.28f), style = inkStroke)

    // Terracotta pot body (trapezoid)
    val potBody = Path().apply {
        moveTo(cx - s * 0.19f, cy + s * 0.05f)
        lineTo(cx + s * 0.19f, cy + s * 0.05f)
        lineTo(cx + s * 0.14f, cy + s * 0.30f)
        lineTo(cx - s * 0.14f, cy + s * 0.30f)
        close()
    }
    drawPath(potBody, color = terracotta)
    drawPath(potBody, color = inkLine, style = inkStroke)

    // Terracotta pot rim
    val rimTopLeft = Offset(cx - s * 0.23f, cy - s * 0.02f)
    val rimSize = Size(s * 0.46f, s * 0.085f)
    drawRoundRect(
        color = terracotta.copy(alpha = 0.92f),
        topLeft = rimTopLeft,
        size = rimSize,
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f),
    )
    drawRoundRect(
        color = inkLine,
        topLeft = rimTopLeft,
        size = rimSize,
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f),
        style = inkStroke,
    )
}

private fun DrawScope.drawGardenToolsIllustration(
    leafGreen: Color,
    terracotta: Color,
    marigold: Color,
    ink: Color,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = size.minDimension
    val inkLine = ink.copy(alpha = 0.72f)
    val stroke = Stroke(width = s * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Hand trowel diagonal (top-left scoop to bottom-right timber handle)
    val trowelBlade = Path().apply {
        moveTo(cx - s * 0.26f, cy - s * 0.22f)
        quadraticTo(cx - s * 0.05f, cy - s * 0.25f, cx - s * 0.02f, cy - s * 0.04f)
        lineTo(cx - s * 0.10f, cy + s * 0.04f)
        quadraticTo(cx - s * 0.27f, cy - s * 0.04f, cx - s * 0.26f, cy - s * 0.22f)
        close()
    }
    drawPath(trowelBlade, color = leafGreen.copy(alpha = 0.82f))
    drawPath(trowelBlade, color = inkLine, style = stroke)

    // Trowel wooden handle
    drawLine(
        color = terracotta,
        start = Offset(cx - s * 0.05f, cy + s * 0.01f),
        end = Offset(cx + s * 0.21f, cy + s * 0.25f),
        strokeWidth = s * 0.08f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = inkLine,
        start = Offset(cx - s * 0.05f, cy + s * 0.01f),
        end = Offset(cx + s * 0.21f, cy + s * 0.25f),
        strokeWidth = s * 0.02f,
        cap = StrokeCap.Round,
    )

    // Crossing secateurs / pruning shears
    val shearBladeA = Path().apply {
        moveTo(cx + s * 0.01f, cy - s * 0.01f)
        quadraticTo(cx + s * 0.16f, cy - s * 0.12f, cx + s * 0.26f, cy - s * 0.24f)
        quadraticTo(cx + s * 0.14f, cy - s * 0.25f, cx - s * 0.02f, cy - s * 0.05f)
        close()
    }
    drawPath(shearBladeA, color = marigold.copy(alpha = 0.85f))
    drawPath(shearBladeA, color = inkLine, style = stroke)

    // Shear curved handle bottom-left
    val shearHandle = Path().apply {
        moveTo(cx + s * 0.01f, cy + s * 0.01f)
        quadraticTo(cx - s * 0.12f, cy + s * 0.16f, cx - s * 0.22f, cy + s * 0.24f)
    }
    drawPath(shearHandle, color = leafGreen, style = Stroke(width = s * 0.065f, cap = StrokeCap.Round))
    drawPath(shearHandle, color = inkLine, style = stroke)

    // Brass pivot rivet
    drawCircle(color = marigold, radius = s * 0.042f, center = Offset(cx, cy))
    drawCircle(color = inkLine, radius = s * 0.042f, center = Offset(cx, cy), style = stroke)
}

private fun DrawScope.drawBotanicalSprigIllustration(
    leafGreen: Color,
    terracotta: Color,
    marigold: Color,
    ink: Color,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = size.minDimension
    val inkLine = ink.copy(alpha = 0.72f)
    val stroke = Stroke(width = s * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Sweeping botanical stem
    val stem = Path().apply {
        moveTo(cx - s * 0.16f, cy + s * 0.28f)
        cubicTo(
            cx - s * 0.06f, cy + s * 0.06f,
            cx + s * 0.06f, cy - s * 0.08f,
            cx + s * 0.14f, cy - s * 0.26f,
        )
    }
    drawPath(stem, color = leafGreen, style = Stroke(width = s * 0.03f, cap = StrokeCap.Round))

    // Paired field-journal leaves along the stem
    val leafPairs = listOf(
        Pair(Offset(cx - s * 0.09f, cy + s * 0.14f), Offset(cx - s * 0.25f, cy + s * 0.05f)),
        Pair(Offset(cx - s * 0.04f, cy + s * 0.07f), Offset(cx + s * 0.16f, cy + s * 0.11f)),
        Pair(Offset(cx + s * 0.01f, cy - s * 0.03f), Offset(cx - s * 0.18f, cy - s * 0.13f)),
        Pair(Offset(cx + s * 0.06f, cy - s * 0.10f), Offset(cx + s * 0.24f, cy - s * 0.07f)),
    )
    leafPairs.forEach { (base, tip) ->
        val midX = (base.x + tip.x) / 2f
        val midY = (base.y + tip.y) / 2f
        val dx = tip.x - base.x
        val dy = tip.y - base.y
        val leaf = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(midX - dy * 0.35f, midY + dx * 0.35f, tip.x, tip.y)
            quadraticTo(midX + dy * 0.35f, midY - dx * 0.35f, base.x, base.y)
            close()
        }
        drawPath(leaf, color = leafGreen.copy(alpha = 0.85f))
        drawPath(leaf, color = inkLine, style = stroke)
    }

    // Pressed marigold & terracotta berry blossoms
    val berries = listOf(
        Triple(Offset(cx + s * 0.15f, cy - s * 0.26f), s * 0.055f, marigold),
        Triple(Offset(cx + s * 0.03f, cy - s * 0.22f), s * 0.042f, terracotta),
        Triple(Offset(cx + s * 0.21f, cy - s * 0.16f), s * 0.038f, marigold),
    )
    berries.forEach { (center, radius, color) ->
        drawCircle(color = color, radius = radius, center = center)
        drawCircle(color = inkLine, radius = radius, center = center, style = stroke)
    }
}

/**
 * Reusable warm inline error banner with Material error container styling and optional retry.
 */
@Composable
fun InlineErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    JournalCard(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
        cornerRadius = 16.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("Retry", color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private val PreviewDockItems = listOf(
    DockNavItem("map", "Map", Icons.Rounded.Map, Icons.Outlined.Map),
    DockNavItem("schedule", "Schedule", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    DockNavItem("shed", "Shed", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
)

@Preview(showBackground = true, name = "Botanical Components Light")
@Composable
private fun BotanicalComponentsLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                JournalCard(
                    onClick = {},
                    accentColor = LocalBotanicalColors.current.marigoldAccent,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Meyer Lemon — Winter Prune",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Use citrus fertilizer already in your shed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                BotanicalEmptyState(
                    illustration = BotanicalIllustration.TERRACOTTA_POT,
                    title = "Start your garden journal",
                    subtitle = "Fetch a satellite view of your yard and turn it into an illustrated map.",
                    primaryAction = { Button(onClick = {}) { Text("Find My Property") } },
                    secondaryAction = { OutlinedButton(onClick = {}) { Text("Import from Gallery") } },
                )
                FloatingBottomDock(
                    items = PreviewDockItems,
                    selectedIndex = 0,
                    onSelectIndex = {},
                )
            }
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Botanical Components Dark",
)
@Composable
private fun BotanicalComponentsDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BotanicalEmptyState(
                    illustration = BotanicalIllustration.GARDEN_TOOLS,
                    title = "Your shed is empty",
                    subtitle = "Scan labels on supplies you own so care plans stay budget-first.",
                )
                FloatingBottomDock(
                    items = PreviewDockItems,
                    selectedIndex = 2,
                    onSelectIndex = {},
                )
            }
        }
    }
}
