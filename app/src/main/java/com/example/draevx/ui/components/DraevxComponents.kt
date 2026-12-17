package com.example.draevx.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.draevx.core.preferences.LauncherSettingsState
import com.example.draevx.engine.characters.StaticMeshData
import com.example.draevx.engine.minecraft.LaunchSessionState
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.ui.theme.LocalDraevxStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Refined translucent glass panel using hairline surface strokes rather than heavy neon outlines.
 */
@Composable
fun DraevxGlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    customAlpha: Float? = null,
    contentPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalDraevxStyle.current
    val shape = RoundedCornerShape(style.cornerRadius)
    val bgColor = style.cardBase.copy(alpha = (customAlpha ?: style.cardAlpha).coerceIn(0.30f, 0.98f))
    val borderBrush = when {
        accentBorder && style.neonGlowEnabled -> Brush.linearGradient(
            listOf(style.primary.copy(alpha = 0.72f), style.secondary.copy(alpha = 0.55f))
        )
        accentBorder -> Brush.linearGradient(
            listOf(style.primary.copy(alpha = 0.36f), style.subtleStrokeColor)
        )
        else -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.13f), style.subtleStrokeColor)
        )
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .border(width = style.borderWidth.coerceAtLeast(0.75.dp), brush = borderBrush, shape = shape),
        color = bgColor,
        shape = shape
    ) {
        Column(
            modifier = Modifier.padding(contentPadding ?: style.cardPadding),
            content = content
        )
    }
}

/**
 * Authentic isometric Minecraft-style grass & soil block icon drawn crisply on Canvas.
 */
@Composable
fun MinecraftBlockEmblem(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
    accentTop: Color = Color(0xFF59C173),
    accentLeft: Color = Color(0xFF7B563B),
    accentRight: Color = Color(0xFF5D3F2A)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val topY = h * 0.08f
        val midTopY = h * 0.32f
        val centerY = h * 0.52f
        val botY = h * 0.94f
        val leftX = w * 0.10f
        val rightX = w * 0.90f

        // Top grass face
        val topFace = Path().apply {
            moveTo(cx, topY)
            lineTo(rightX, midTopY)
            lineTo(cx, centerY)
            lineTo(leftX, midTopY)
            close()
        }
        drawPath(topFace, color = accentTop)

        // Left dirt face
        val leftFace = Path().apply {
            moveTo(leftX, midTopY)
            lineTo(cx, centerY)
            lineTo(cx, botY)
            lineTo(leftX, h * 0.72f)
            close()
        }
        drawPath(leftFace, color = accentLeft)

        // Left grass lip overhang
        val leftGrassLip = Path().apply {
            moveTo(leftX, midTopY)
            lineTo(cx, centerY)
            lineTo(cx, centerY + h * 0.11f)
            lineTo(leftX, midTopY + h * 0.11f)
            close()
        }
        drawPath(leftGrassLip, color = accentTop.copy(alpha = 0.88f))

        // Right dirt face (shaded)
        val rightFace = Path().apply {
            moveTo(rightX, midTopY)
            lineTo(cx, centerY)
            lineTo(cx, botY)
            lineTo(rightX, h * 0.72f)
            close()
        }
        drawPath(rightFace, color = accentRight)

        // Right grass lip overhang (shaded)
        val rightGrassLip = Path().apply {
            moveTo(rightX, midTopY)
            lineTo(cx, centerY)
            lineTo(cx, centerY + h * 0.11f)
            lineTo(rightX, midTopY + h * 0.11f)
            close()
        }
        drawPath(rightGrassLip, color = Color(0xFF3E9A57))

        // Crisp subtle edge highlight
        drawPath(topFace, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = w * 0.03f))
    }
}

/**
 * Atmospheric full-bleed launcher backdrop with blur, brightness, overlay opacity, and subtle drifting particles.
 */
@Composable
fun DraevxBackdrop(
    guiConfig: GuiStudioConfig,
    settings: LauncherSettingsState,
    pauseHeavyEffects: Boolean,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val wallpaperSlot = guiConfig.artworkSlots.find { it.slotKey == "main_wallpaper" }
    val customUri = wallpaperSlot?.imageUri?.takeIf { it.isNotBlank() }
    val useCustom = settings.heroCharacterKey == "custom" && customUri != null
    val blurDp = settings.wallpaperBlurDp.coerceIn(0f, 24f)
    val brightness = settings.wallpaperBrightness.coerceIn(0.45f, 1.35f)
    val overlayOpacity = settings.wallpaperOverlayOpacity.coerceIn(0.18f, 0.88f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        style.background,
                        style.cardBase.copy(alpha = 0.92f),
                        style.background
                    )
                )
            )
    ) {
        val artModifier = Modifier
            .fillMaxSize()
            .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
            .graphicsLayer(
                scaleX = wallpaperSlot?.scale ?: 1.0f,
                scaleY = wallpaperSlot?.scale ?: 1.0f,
                translationX = (wallpaperSlot?.offsetX ?: 0f) * 140f,
                translationY = (wallpaperSlot?.offsetY ?: 0f) * 90f,
                alpha = 0.32f
            )

        if (useCustom && customUri != null) {
            val model: Any = if (customUri.startsWith("/")) File(customUri) else customUri
            val scaleMode = when (wallpaperSlot?.scaleMode) {
                "Fit" -> ContentScale.Fit
                "Fill" -> ContentScale.FillBounds
                else -> ContentScale.Crop
            }
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = scaleMode,
                modifier = artModifier
            )
        } else {
            Image(
                painter = painterResource(id = AnimeHeroCatalog.drawableForKey(settings.heroCharacterKey)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = artModifier
            )
        }

        // Ambient soft atmospheric radial bloom (gently drifts when motion is enabled)
        val animateAurora = guiConfig.effects.animatedWallpaperEnabled && !pauseHeavyEffects && !settings.reducedMotionEnabled
        val auroraOffset = if (animateAurora) {
            val auroraTransition = rememberInfiniteTransition(label = "backdrop_aurora")
            val drift by auroraTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "aurora_drift"
            )
            drift
        } else {
            0.5f
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            style.primary.copy(alpha = 0.16f),
                            style.background.copy(alpha = overlayOpacity),
                            style.background.copy(alpha = (overlayOpacity + 0.34f).coerceAtMost(0.95f))
                        ),
                        center = Offset(720f + auroraOffset * 380f, 180f + auroraOffset * 150f),
                        radius = 1380f
                    )
                )
        )

        // Brightness adjustment tint layer
        if (brightness < 0.98f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.55f)))
            )
        } else if (brightness > 1.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = ((brightness - 1f) * 0.22f).coerceIn(0f, 0.12f)))
            )
        }

        // Subtle floating ambient anime light motes, sakura petals & 4-point sparkles
        if (animateAurora) {
            AmbientAnimeParticles(
                primaryColor = style.primary,
                secondaryColor = style.secondary,
                accentColor = style.accent,
                particleCount = 18
            )
        }
    }
}

/**
 * Tactile spring bounce scale modifier for buttons and interactive cards.
 */
fun Modifier.draevxPressBounce(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "draevx_press_bounce"
    )
    this.graphicsLayer(scaleX = scale, scaleY = scale)
}

/**
 * Staggered spring entrance animation for cards and hero panels.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val alpha = remember { Animatable(if (enabled) 0f else 1f) }
    val translateY = remember { Animatable(if (enabled) 22f else 0f) }
    val scale = remember { Animatable(if (enabled) 0.97f else 1f) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            alpha.snapTo(1f)
            translateY.snapTo(0f)
            scale.snapTo(1f)
        } else {
            delay((index.coerceAtLeast(0) * 55L).coerceAtMost(330L))
            launch {
                alpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            }
            launch {
                translateY.animateTo(
                    0f,
                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                )
            }
            launch {
                scale.animateTo(
                    1f,
                    spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
    }

    Box(
        modifier = modifier.graphicsLayer(
            alpha = alpha.value,
            translationY = translateY.value,
            scaleX = scale.value,
            scaleY = scale.value
        )
    ) {
        content()
    }
}

/**
 * Subtle luminous diagonal shimmer sweep for hero CTAs (e.g., Play Minecraft button).
 */
@Composable
fun ShimmerSweepOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    if (!enabled) return
    val transition = rememberInfiniteTransition(label = "shimmer_sweep")
    val progress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, delayMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val centerX = w * progress
        val bandWidth = w * 0.34f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    tint.copy(alpha = 0.24f),
                    tint.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                start = Offset(centerX - bandWidth, 0f),
                end = Offset(centerX + bandWidth, h)
            )
        )
    }
}

/**
 * Glowing live status indicator dot with gentle sonar ring pulse.
 */
@Composable
fun PulsingStatusDot(
    color: Color,
    animated: Boolean = true,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "status_dot_pulse")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dot_ring"
        )
        p
    } else {
        0f
    }

    Canvas(modifier = modifier.size(size * 2.2f)) {
        val coreRadius = (size.toPx() / 2f)
        if (animated) {
            val ringRadius = coreRadius + (this.size.minDimension / 2f - coreRadius) * pulse
            val ringAlpha = (1f - pulse) * 0.55f
            drawCircle(color = color.copy(alpha = ringAlpha), radius = ringRadius, center = center)
        }
        drawCircle(color = color, radius = coreRadius, center = center)
    }
}

@Composable
fun AmbientAnimeParticles(
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    particleCount: Int = 18,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "anime_particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_twinkle"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (i in 0 until particleCount) {
            val seed = (i + 1) * 0.173f
            val baseX = ((seed * 4.7f) % 1f) * w
            val yProgress = (1f - ((phase + seed * 1.9f) % 1f))
            val driftX = sin((phase * 2.0 * PI) + i * 1.15).toFloat() * (18f + (i % 4) * 7f)
            val x = (baseX + driftX).coerceIn(0f, w)
            val y = yProgress * h
            val edgeFade = sin(yProgress * PI).toFloat().coerceIn(0f, 1f)
            val c = when (i % 3) {
                0 -> primaryColor
                1 -> secondaryColor
                else -> accentColor
            }

            when (i % 3) {
                0 -> {
                    // Luminous 4-point anime star sparkle
                    val localTwinkle = 0.55f + 0.45f * sin((twinkle * PI) + i).toFloat().let { it * it }
                    val starR = (4.2f + (i % 3) * 1.6f).dp.toPx() * localTwinkle
                    val innerR = starR * 0.28f
                    val starPath = Path().apply {
                        moveTo(x, y - starR)
                        lineTo(x + innerR, y - innerR)
                        lineTo(x + starR, y)
                        lineTo(x + innerR, y + innerR)
                        lineTo(x, y + starR)
                        lineTo(x - innerR, y + innerR)
                        lineTo(x - starR, y)
                        lineTo(x - innerR, y - innerR)
                        close()
                    }
                    drawCircle(
                        color = c.copy(alpha = edgeFade * 0.18f * localTwinkle),
                        radius = starR * 1.35f,
                        center = Offset(x, y)
                    )
                    drawPath(starPath, color = Color.White.copy(alpha = edgeFade * 0.52f * localTwinkle))
                }
                1 -> {
                    // Gently tumbling sakura-style anime petal
                    val petalLen = (6.0f + (i % 3) * 1.8f).dp.toPx()
                    val petalWid = petalLen * 0.52f
                    val angle = ((phase * 360f) + i * 47f) % 360f
                    rotate(degrees = angle, pivot = Offset(x, y)) {
                        val petal = Path().apply {
                            moveTo(x, y - petalLen * 0.6f)
                            cubicTo(
                                x + petalWid, y - petalLen * 0.25f,
                                x + petalWid * 0.85f, y + petalLen * 0.45f,
                                x, y + petalLen * 0.6f
                            )
                            cubicTo(
                                x - petalWid * 0.85f, y + petalLen * 0.45f,
                                x - petalWid, y - petalLen * 0.25f,
                                x, y - petalLen * 0.6f
                            )
                            close()
                        }
                        drawPath(petal, color = c.copy(alpha = edgeFade * 0.34f))
                    }
                }
                else -> {
                    // Soft double-halo bokeh light orb
                    val radius = (2.6f + (i % 4) * 1.5f).dp.toPx()
                    drawCircle(color = c.copy(alpha = edgeFade * 0.14f), radius = radius * 2.1f, center = Offset(x, y))
                    drawCircle(color = c.copy(alpha = edgeFade * 0.36f), radius = radius, center = Offset(x, y))
                }
            }
        }
    }
}

/**
 * Cinematic Anime Startup Experience.
 * Non-blocking: launcher database, Mojang manifest, and telemetry initialize concurrently underneath.
 */
@Composable
fun AnimeStartupScreen(
    visible: Boolean,
    settings: LauncherSettingsState,
    guiConfig: GuiStudioConfig,
    onFinished: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val logoAlpha = remember { Animatable(0f) }
    val logoOffsetY = remember { Animatable(24f) }
    val bgScale = remember { Animatable(if (settings.reducedMotionEnabled) 1f else 1.07f) }
    val progressAnim = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val durationMs = if (settings.reducedMotionEnabled) 550 else 1550
        launch {
            logoAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            logoOffsetY.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            bgScale.animateTo(1.0f, tween(durationMs, easing = FastOutSlowInEasing))
        }
        progressAnim.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        delay(140)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(420, easing = FastOutSlowInEasing))
    ) {
        val customStartupPath = settings.customStartupWallpaperUri.ifBlank {
            guiConfig.artworkSlots.find { it.slotKey == "startup_screen" }?.imageUri.orEmpty()
        }
        val useCustomStartup = settings.startupThemeKey == "custom" && customStartupPath.isNotBlank()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(style.background)
                .testTag("anime_startup_overlay")
        ) {
            if (useCustomStartup) {
                val model: Any = if (customStartupPath.startsWith("/")) File(customStartupPath) else customStartupPath
                AsyncImage(
                    model = model,
                    contentDescription = "Startup anime background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = bgScale.value, scaleY = bgScale.value)
                )
            } else {
                Image(
                    painter = painterResource(id = AnimeHeroCatalog.drawableForKey(settings.startupThemeKey)),
                    contentDescription = "Startup anime background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = bgScale.value, scaleY = bgScale.value)
                )
            }

            // Atmospheric twilight gradient veil
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                style.background.copy(alpha = 0.42f),
                                style.background.copy(alpha = 0.56f),
                                style.background.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            if (!settings.reducedMotionEnabled) {
                AmbientAnimeParticles(
                    primaryColor = style.primary,
                    secondaryColor = style.secondary,
                    accentColor = style.accent,
                    particleCount = 22
                )
            }

            // Top-right Skip button (>= 48dp touch target)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onFinished() }
                        .testTag("skip_startup_button"),
                    color = style.cardBase.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Skip", style = MaterialTheme.typography.labelLarge, color = style.text)
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = "Skip startup animation",
                            tint = style.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Rotating luminous anime crest ring behind centered branding
            if (!settings.reducedMotionEnabled) {
                val crestTransition = rememberInfiniteTransition(label = "startup_crest")
                val crestRotation by crestTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 22000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "crest_rot"
                )
                val crestPulse by crestTransition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.05f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "crest_pulse"
                )
                Canvas(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(280.dp)
                        .graphicsLayer(
                            alpha = logoAlpha.value * 0.65f,
                            scaleX = crestPulse,
                            scaleY = crestPulse
                        )
                ) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(style.primary.copy(alpha = 0.22f), Color.Transparent)
                        ),
                        radius = r
                    )
                    rotate(degrees = crestRotation) {
                        drawArc(
                            color = style.secondary.copy(alpha = 0.45f),
                            startAngle = 0f,
                            sweepAngle = 72f,
                            useCenter = false,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = style.primary.copy(alpha = 0.45f),
                            startAngle = 120f,
                            sweepAngle = 72f,
                            useCenter = false,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = style.accent.copy(alpha = 0.45f),
                            startAngle = 240f,
                            sweepAngle = 72f,
                            useCenter = false,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Centered DRAEVX Cinematic Branding & Progress
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer(
                        alpha = logoAlpha.value,
                        translationY = logoOffsetY.value
                    )
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MinecraftBlockEmblem(size = 44.dp)
                    Text(
                        text = "DRAEVX",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 46.sp,
                            letterSpacing = 4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.minecraft_java_edition),
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.8.sp),
                    color = style.secondary
                )

                Spacer(Modifier.height(28.dp))

                LinearProgressIndicator(
                    progress = { progressAnim.value },
                    modifier = Modifier
                        .width(280.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = style.primary,
                    trackColor = Color.White.copy(alpha = 0.16f)
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.startup_preparing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(0.85.dp, color.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MetricGaugeBar(
    label: String,
    valueText: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessLow
        ),
        label = "metric_gauge_progress"
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = style.mutedText)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = style.text)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = Color.White.copy(alpha = 0.10f)
        )
    }
}

/**
 * STRICTLY STATIC 3D MESH VIEWPORT (ZERO ANIMATION / ZERO AUTO-ROTATION).
 * Supports ONLY user-controlled camera yaw, pitch/elevation, zoom, lighting azimuth, and background.
 */
@Composable
fun Static3DCanvasViewport(
    mesh: StaticMeshData,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float,
    lightAzimuthDeg: Float,
    lightIntensity: Float,
    backgroundMode: String, // Midnight Navy, Azure Studio, Blueprint Grid, Transparent
    onDragRotate: (deltaYaw: Float, deltaPitch: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val bgBrush = when (backgroundMode) {
        "Azure Studio", "Violet Studio" -> Brush.radialGradient(listOf(style.primary.copy(alpha = 0.30f), Color(0xFF0D1321)))
        "Blueprint Grid", "Neon Grid" -> Brush.verticalGradient(listOf(Color(0xFF0A1426), Color(0xFF132038)))
        "Transparent" -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        else -> Brush.verticalGradient(listOf(Color(0xFF10182B), Color(0xFF090E1A)))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(style.cornerRadius))
            .background(bgBrush)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragRotate(dragAmount.x * 0.55f, dragAmount.y * 0.45f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            if (backgroundMode == "Blueprint Grid" || backgroundMode == "Neon Grid") {
                val c = style.secondary.copy(alpha = 0.14f)
                for (i in 1..7) {
                    drawLine(c, Offset(0f, h * i / 8f), Offset(w, h * i / 8f), 1f)
                    drawLine(c, Offset(w * i / 8f, 0f), Offset(w * i / 8f, h), 1f)
                }
            }

            val yaw = Math.toRadians(yawDeg.toDouble())
            val pitch = Math.toRadians(pitchDeg.toDouble())
            val cosY = cos(yaw).toFloat(); val sinY = sin(yaw).toFloat()
            val cosP = cos(pitch).toFloat(); val sinP = sin(pitch).toFloat()

            val lightRad = Math.toRadians(lightAzimuthDeg.toDouble())
            val lx = cos(lightRad).toFloat() * 0.7f
            val ly = 0.65f
            val lz = sin(lightRad).toFloat() * 0.7f
            val lLen = sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(0.001f)
            val nlx = lx / lLen; val nly = ly / lLen; val nlz = lz / lLen

            val scalePx = min(w, h) * 0.36f * zoom.coerceIn(0.45f, 2.4f)
            val cx = w / 2f
            val cy = h / 2f

            val transformed = Array(mesh.vertices.size) { idx ->
                val v = mesh.vertices[idx]
                val x1 = v.x * cosY - v.z * sinY
                val z1 = v.x * sinY + v.z * cosY
                val y2 = v.y * cosP - z1 * sinP
                val z2 = v.y * sinP + z1 * cosP
                floatArrayOf(x1, y2, z2)
            }

            data class ProjectedTri(
                val x0: Float, val y0: Float,
                val x1: Float, val y1: Float,
                val x2: Float, val y2: Float,
                val depth: Float,
                val shade: Float
            )

            val projected = ArrayList<ProjectedTri>(mesh.triangles.size)
            for (tri in mesh.triangles) {
                val p0 = transformed[tri[0]]
                val p1 = transformed[tri[1]]
                val p2 = transformed[tri[2]]

                val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
                val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
                val nx = uy * vz - uz * vy
                val ny = uz * vx - ux * vz
                val nz = ux * vy - uy * vx
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                val dot = ((nx / nLen) * nlx + (ny / nLen) * nly + (nz / nLen) * nlz)
                val shade = (0.30f + max(0f, kotlin.math.abs(dot)) * 0.70f * lightIntensity).coerceIn(0.20f, 1.0f)

                val depth = (p0[2] + p1[2] + p2[2]) / 3f
                val persp0 = 3.6f / (3.6f - p0[2]).coerceAtLeast(0.8f)
                val persp1 = 3.6f / (3.6f - p1[2]).coerceAtLeast(0.8f)
                val persp2 = 3.6f / (3.6f - p2[2]).coerceAtLeast(0.8f)

                projected.add(
                    ProjectedTri(
                        cx + p0[0] * scalePx * persp0, cy - p0[1] * scalePx * persp0,
                        cx + p1[0] * scalePx * persp1, cy - p1[1] * scalePx * persp1,
                        cx + p2[0] * scalePx * persp2, cy - p2[1] * scalePx * persp2,
                        depth, shade
                    )
                )
            }

            projected.sortBy { it.depth }

            val baseR = style.primary.red
            val baseG = style.primary.green
            val baseB = style.primary.blue
            val wireColor = style.secondary.copy(alpha = 0.22f)

            for (t in projected) {
                val path = Path().apply {
                    moveTo(t.x0, t.y0)
                    lineTo(t.x1, t.y1)
                    lineTo(t.x2, t.y2)
                    close()
                }
                val fill = Color(
                    red = (baseR * t.shade + 0.14f * t.shade).coerceIn(0f, 1f),
                    green = (baseG * t.shade + 0.14f * t.shade).coerceIn(0f, 1f),
                    blue = (baseB * t.shade + 0.20f * t.shade).coerceIn(0f, 1f),
                    alpha = 0.94f
                )
                drawPath(path, color = fill)
                if (projected.size < 1200) {
                    drawPath(path, color = wireColor, style = Stroke(width = 0.8f))
                }
            }
        }
    }
}

@Composable
fun LaunchConsoleDialog(
    session: LaunchSessionState,
    onDismiss: () -> Unit,
    onOpenVersions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenJava: () -> Unit
) {
    val style = LocalDraevxStyle.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DraevxGlassCard(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.86f),
            accentBorder = true,
            customAlpha = 0.97f
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Terminal, contentDescription = null, tint = style.secondary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Minecraft Java Launch Console — ${session.instanceName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = style.text
                        )
                        Text(
                            session.statusBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (session.exitCode == 0 || session.exitCode == null) style.secondary else Color(0xFFFBBF24)
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_launch_console")) {
                    Icon(Icons.Default.Close, contentDescription = "Close console", tint = style.text)
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF080D18))
                    .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "CMD: ${session.commandPreview}",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF070B14))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(session.logs) { line ->
                    val lineColor = when {
                        line.contains("[ERROR]") || line.contains("[CRASH]") -> Color(0xFFFB7185)
                        line.contains("[AUTH]") || line.contains("[RUNTIME]") -> Color(0xFFFBBF24)
                        line.contains("[OK]") -> Color(0xFF34D399)
                        else -> Color(0xFFE2E8F0)
                    }
                    Text(line, style = MaterialTheme.typography.labelSmall, color = lineColor)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                if (session.exitCode == 2) {
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenVersions() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Download Minecraft Version")
                    }
                }
                if (session.exitCode == 4) {
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenAccounts() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Sign In Microsoft Account")
                    }
                }
                if (session.requiresAndroidJreNotice) {
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenJava() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Java Runtime Manager")
                    }
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close Console")
                }
            }
        }
    }
}
