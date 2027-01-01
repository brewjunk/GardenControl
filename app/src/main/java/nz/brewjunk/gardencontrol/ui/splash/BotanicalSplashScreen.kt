package nz.brewjunk.gardencontrol.ui.splash

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import nz.brewjunk.gardencontrol.R
import nz.brewjunk.gardencontrol.domain.SplashTiming
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme

private val SplashParchmentPill = Color(0xFFFFFBF2)
private val SplashBotanicalGreen = Color(0xFF2C4A34)
private val SplashTerracottaAccent = Color(0xFFB85D3B)
private val SplashDarkBackdrop = Color(0xFF121A15)
private val SplashLightBackdrop = Color(0xFFF5EFE2)
private const val SplashEntryFadeMillis = 260

@Composable
fun BotanicalSplashScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    previewShowContinue: Boolean = false,
) {
    val isPreview = LocalInspectionMode.current
    var playbackCompleted by rememberSaveable { mutableStateOf(false) }
    var showContinue by rememberSaveable(isPreview, previewShowContinue) {
        mutableStateOf(playbackCompleted || (isPreview && previewShowContinue))
    }
    var videoDurationMs by remember { mutableStateOf<Int?>(null) }

    if (!isPreview && !showContinue) {
        // Safety fallback so the user is never blocked if video preparation or playback stalls.
        LaunchedEffect(videoDurationMs) {
            delay(SplashTiming.computeFallbackRevealMillis(videoDurationMs))
            showContinue = true
        }
    }

    BotanicalSplashContent(
        showContinue = showContinue,
        playVideo = !isPreview,
        holdFinalFrame = playbackCompleted,
        animateEntry = !isPreview,
        onVideoPrepared = { durationMs ->
            if (durationMs > 0) {
                videoDurationMs = durationMs
            }
        },
        onVideoCompleted = {
            playbackCompleted = true
            showContinue = true
        },
        onVideoFailed = { showContinue = true },
        onContinue = onContinue,
        modifier = modifier,
    )
}

@Composable
private fun BotanicalSplashContent(
    showContinue: Boolean,
    playVideo: Boolean,
    holdFinalFrame: Boolean,
    animateEntry: Boolean,
    onVideoPrepared: (Int) -> Unit,
    onVideoCompleted: () -> Unit,
    onVideoFailed: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdropColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        SplashDarkBackdrop
    } else {
        SplashLightBackdrop
    }
    val entryAlpha = remember { Animatable(if (animateEntry) 0f else 1f) }
    LaunchedEffect(animateEntry) {
        if (animateEntry) {
            entryAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = SplashEntryFadeMillis),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor)
            .pointerInput(Unit) {}, // Block taps from reaching the Map screen underneath.
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = entryAlpha.value },
        ) {
            // Instant first-frame poster matching the video opening frame.
            Image(
                painter = painterResource(id = R.drawable.splash_garden_house),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (playVideo) {
                SplashVideoLayer(
                    holdFinalFrame = holdFinalFrame,
                    onVideoPrepared = onVideoPrepared,
                    onVideoCompleted = onVideoCompleted,
                    onVideoFailed = onVideoFailed,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Position Continue button centered at ~72% down the portrait viewport.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.weight(0.72f))
                AnimatedVisibility(
                    visible = showContinue,
                    enter = fadeIn(animationSpec = tween(durationMillis = 420)) +
                        scaleIn(
                            initialScale = 0.90f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ),
                ) {
                    SplashContinueButton(onClick = onContinue)
                }
                Spacer(modifier = Modifier.weight(0.28f))
            }
        }
    }
}

@Composable
private fun SplashVideoLayer(
    holdFinalFrame: Boolean,
    onVideoPrepared: (Int) -> Unit,
    onVideoCompleted: () -> Unit,
    onVideoFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentHoldFinalFrame by rememberUpdatedState(holdFinalFrame)
    val currentOnVideoPrepared by rememberUpdatedState(onVideoPrepared)
    val currentOnVideoCompleted by rememberUpdatedState(onVideoCompleted)
    val currentOnVideoFailed by rememberUpdatedState(onVideoFailed)

    var isVideoVisible by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "splashVideoFadeIn",
    )

    val mediaPlayerRef = remember { arrayOfNulls<MediaPlayer>(1) }
    val surfaceRef = remember { arrayOfNulls<Surface>(1) }
    val textureViewRef = remember { arrayOfNulls<TextureView>(1) }

    DisposableEffect(Unit) {
        onDispose {
            textureViewRef[0]?.surfaceTextureListener = null
            textureViewRef[0] = null
            runCatching {
                mediaPlayerRef[0]?.stop()
            }
            runCatching {
                mediaPlayerRef[0]?.reset()
                mediaPlayerRef[0]?.release()
            }
            mediaPlayerRef[0] = null
            runCatching {
                surfaceRef[0]?.release()
            }
            surfaceRef[0] = null
        }
    }

    AndroidView(
        factory = { viewContext ->
            TextureView(viewContext).apply {
                textureViewRef[0] = this
                isOpaque = false

                var videoWidth = 0
                var videoHeight = 0

                fun applyCenterCrop(viewW: Int, viewH: Int) {
                    if (viewW <= 0 || viewH <= 0 || videoWidth <= 0 || videoHeight <= 0) return
                    val scaleX = viewW.toFloat() / videoWidth.toFloat()
                    val scaleY = viewH.toFloat() / videoHeight.toFloat()
                    val scale = maxOf(scaleX, scaleY)
                    val scaledW = videoWidth * scale
                    val scaledH = videoHeight * scale
                    val matrix = Matrix().apply {
                        setScale(
                            scaledW / viewW.toFloat(),
                            scaledH / viewH.toFloat(),
                            viewW / 2f,
                            viewH / 2f,
                        )
                    }
                    setTransform(matrix)
                }

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        runCatching {
                            val surface = Surface(surfaceTexture)
                            surfaceRef[0] = surface
                            val player = MediaPlayer()
                            mediaPlayerRef[0] = player

                            resources.openRawResourceFd(R.raw.splash_garden_house).use { afd ->
                                player.setDataSource(
                                    afd.fileDescriptor,
                                    afd.startOffset,
                                    afd.length,
                                )
                            }
                            player.setSurface(surface)
                            player.isLooping = false
                            player.setVolume(0f, 0f)
                            player.setOnVideoSizeChangedListener { _, vw, vh ->
                                videoWidth = vw
                                videoHeight = vh
                                applyCenterCrop(this@apply.width, this@apply.height)
                            }
                            player.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    isVideoVisible = true
                                }
                                false
                            }
                            player.setOnPreparedListener { mp ->
                                videoWidth = mp.videoWidth
                                videoHeight = mp.videoHeight
                                applyCenterCrop(this@apply.width, this@apply.height)
                                val durationMs = runCatching { mp.duration }.getOrDefault(0)
                                currentOnVideoPrepared(durationMs)
                                if (currentHoldFinalFrame) {
                                    runCatching {
                                        mp.setOnSeekCompleteListener {
                                            isVideoVisible = true
                                        }
                                        mp.seekTo(
                                            durationMs.toLong().coerceAtLeast(0L),
                                            MediaPlayer.SEEK_CLOSEST,
                                        )
                                    }.onFailure {
                                        isVideoVisible = false
                                        currentOnVideoFailed()
                                    }
                                } else {
                                    mp.start()
                                }
                            }
                            player.setOnCompletionListener {
                                // Hold on the final rendered frame until the user taps Continue.
                                currentOnVideoCompleted()
                            }
                            player.setOnErrorListener { _, _, _ ->
                                isVideoVisible = false
                                currentOnVideoFailed()
                                true
                            }
                            player.prepareAsync()
                        }.onFailure {
                            isVideoVisible = false
                            currentOnVideoFailed()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        applyCenterCrop(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        runCatching { mediaPlayerRef[0]?.reset() }
                        runCatching { mediaPlayerRef[0]?.release() }
                        mediaPlayerRef[0] = null
                        runCatching { surfaceRef[0]?.release() }
                        surfaceRef[0] = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
                        if (!isVideoVisible && mediaPlayerRef[0]?.isPlaying == true) {
                            isVideoVisible = true
                        }
                    }
                }
            }
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
    )
}

@Composable
private fun SplashContinueButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "splashContinuePressScale",
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(percent = 50),
        color = SplashParchmentPill,
        border = BorderStroke(1.5.dp, SplashBotanicalGreen),
        shadowElevation = 6.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 30.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Continue",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = SplashBotanicalGreen,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = SplashTerracottaAccent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    name = "Botanical Splash Portrait",
)
@Composable
private fun BotanicalSplashScreenPreview() {
    GardenControlTheme(darkTheme = false) {
        BotanicalSplashScreen(
            onContinue = {},
            previewShowContinue = true,
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    name = "Botanical Splash Portrait (Dark)",
)
@Composable
private fun BotanicalSplashScreenDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        BotanicalSplashScreen(
            onContinue = {},
            previewShowContinue = true,
        )
    }
}
