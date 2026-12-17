package com.example.draevx.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.engine.models.InstanceIconCatalog
import com.example.draevx.engine.models.InstanceIconCategory
import com.example.draevx.engine.models.InstanceIconSelection
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File

fun MinecraftInstanceEntity.toIconSelection(): InstanceIconSelection = InstanceIconSelection(
    iconType = iconType,
    iconKey = iconKey,
    customIconPath = customIconPath,
    cropScale = iconCropScale,
    cropOffsetX = iconCropOffsetX,
    cropOffsetY = iconCropOffsetY
)

/**
 * Renders any DRAEVX instance icon: Minecraft blocks/items, Launcher emblems, Anime avatars,
 * or Custom Uploaded Image with persisted zoom & pan crop framing.
 */
@Composable
fun InstanceIconAvatar(
    icon: InstanceIconSelection,
    size: Dp = 48.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(style.cardBase, style.background.copy(alpha = 0.92f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            icon.iconType == "CUSTOM" && icon.customIconPath.isNotBlank() -> {
                val model: Any = if (icon.customIconPath.startsWith("/")) File(icon.customIconPath) else icon.customIconPath
                AsyncImage(
                    model = model,
                    contentDescription = "Custom instance icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = icon.cropScale.coerceIn(1.0f, 2.5f),
                            scaleY = icon.cropScale.coerceIn(1.0f, 2.5f),
                            translationX = icon.cropOffsetX * size.value * 0.65f,
                            translationY = icon.cropOffsetY * size.value * 0.65f
                        )
                )
            }
            icon.iconType == "ANIME" -> {
                val res = InstanceIconCatalog.findByKey(icon.iconKey)?.drawableRes
                    ?: InstanceIconCatalog.ANIME_ICONS.first().drawableRes!!
                Image(
                    painter = painterResource(res),
                    contentDescription = "Anime instance icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = 1.15f, scaleY = 1.15f)
                )
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize().padding((size.value * 0.11f).dp)) {
                    drawMinecraftOrLauncherIcon(icon.iconKey, style.primary, style.secondary, style.accent)
                }
            }
        }
    }
}

private fun DrawScope.drawIsoCube(top: Color, left: Color, right: Color, lipColor: Color? = null) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val topY = h * 0.06f
    val midY = h * 0.31f
    val centerY = h * 0.52f
    val botY = h * 0.94f
    val lx = w * 0.08f
    val rx = w * 0.92f

    val topFace = Path().apply {
        moveTo(cx, topY); lineTo(rx, midY); lineTo(cx, centerY); lineTo(lx, midY); close()
    }
    val leftFace = Path().apply {
        moveTo(lx, midY); lineTo(cx, centerY); lineTo(cx, botY); lineTo(lx, h * 0.72f); close()
    }
    val rightFace = Path().apply {
        moveTo(rx, midY); lineTo(cx, centerY); lineTo(cx, botY); lineTo(rx, h * 0.72f); close()
    }
    drawPath(topFace, top)
    drawPath(leftFace, left)
    drawPath(rightFace, right)
    if (lipColor != null) {
        val leftLip = Path().apply {
            moveTo(lx, midY); lineTo(cx, centerY); lineTo(cx, centerY + h * 0.11f); lineTo(lx, midY + h * 0.11f); close()
        }
        val rightLip = Path().apply {
            moveTo(rx, midY); lineTo(cx, centerY); lineTo(cx, centerY + h * 0.11f); lineTo(rx, midY + h * 0.11f); close()
        }
        drawPath(leftLip, lipColor)
        drawPath(rightLip, lipColor.copy(alpha = 0.80f))
    }
    drawPath(topFace, Color.White.copy(alpha = 0.22f), style = Stroke(width = w * 0.025f))
}

private fun DrawScope.drawMinecraftOrLauncherIcon(
    key: String,
    primary: Color,
    secondary: Color,
    accent: Color
) {
    val w = size.width
    val h = size.height
    val cell = w / 8f

    when (key) {
        "grass_block" -> drawIsoCube(
            top = Color(0xFF59C173),
            left = Color(0xFF7B563B),
            right = Color(0xFF5B3D28),
            lipColor = Color(0xFF47AA60)
        )
        "diamond_block" -> {
            drawIsoCube(Color(0xFF67E8F9), Color(0xFF22D3EE), Color(0xFF0891B2))
            drawLine(Color.White.copy(alpha = 0.65f), Offset(w * 0.34f, h * 0.28f), Offset(w * 0.50f, h * 0.18f), strokeWidth = w * 0.05f)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.30f))
        }
        "netherite_block" -> {
            drawIsoCube(Color(0xFF52525B), Color(0xFF3F3F46), Color(0xFF27272A))
            drawLine(Color(0xFFA1A1AA).copy(alpha = 0.45f), Offset(w * 0.28f, h * 0.30f), Offset(w * 0.52f, h * 0.18f), strokeWidth = w * 0.04f)
            drawLine(Color(0xFF18181B), Offset(w * 0.50f, h * 0.52f), Offset(w * 0.50f, h * 0.90f), strokeWidth = w * 0.03f)
        }
        "crafting_table" -> {
            drawIsoCube(Color(0xFFD49A5A), Color(0xFFA46C3B), Color(0xFF81522B))
            // 3x3 grid hint on top face
            drawLine(Color(0xFF5C381C), Offset(w * 0.36f, h * 0.21f), Offset(w * 0.64f, h * 0.37f), strokeWidth = w * 0.03f)
            drawLine(Color(0xFF5C381C), Offset(w * 0.64f, h * 0.21f), Offset(w * 0.36f, h * 0.37f), strokeWidth = w * 0.03f)
            // Tool accents on left face
            drawRect(Color(0xFFCBD5E1), Offset(w * 0.22f, h * 0.52f), Size(w * 0.14f, h * 0.10f))
        }
        "ender_chest" -> {
            drawIsoCube(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF090E1A))
            // Teal Ender glow trim & clasp
            drawRect(Color(0xFF2DD4BF), Offset(w * 0.44f, h * 0.46f), Size(w * 0.12f, h * 0.16f))
            drawCircle(Color(0xFF5EEAD4).copy(alpha = 0.45f), radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.54f))
        }
        "creeper" -> {
            // Iconic pixel green mosaic + Creeper face
            drawRoundRect(Color(0xFF4ADE80), Offset(w * 0.06f, h * 0.06f), Size(w * 0.88f, h * 0.88f), CornerRadius(w * 0.12f))
            drawRect(Color(0xFF22C55E), Offset(cell * 1f, cell * 1f), Size(cell * 2f, cell * 2f))
            drawRect(Color(0xFF86EFAC), Offset(cell * 5f, cell * 1f), Size(cell * 2f, cell * 1.5f))
            val dark = Color(0xFF0B1F11)
            // Eyes
            drawRect(dark, Offset(cell * 1.6f, cell * 2.1f), Size(cell * 1.6f, cell * 1.6f))
            drawRect(dark, Offset(cell * 4.8f, cell * 2.1f), Size(cell * 1.6f, cell * 1.6f))
            // Mouth
            drawRect(dark, Offset(cell * 3.2f, cell * 3.7f), Size(cell * 1.6f, cell * 2.0f))
            drawRect(dark, Offset(cell * 2.4f, cell * 4.6f), Size(cell * 3.2f, cell * 1.6f))
            drawRect(dark, Offset(cell * 2.4f, cell * 5.7f), Size(cell * 0.9f, cell * 1.1f))
            drawRect(dark, Offset(cell * 4.7f, cell * 5.7f), Size(cell * 0.9f, cell * 1.1f))
        }
        "ender_dragon" -> {
            drawRoundRect(Color(0xFF18181B), Offset(w * 0.08f, h * 0.14f), Size(w * 0.84f, h * 0.74f), CornerRadius(w * 0.12f))
            // Snout
            drawRoundRect(Color(0xFF27272A), Offset(w * 0.24f, h * 0.56f), Size(w * 0.52f, h * 0.32f), CornerRadius(w * 0.06f))
            // Horns
            drawRect(Color(0xFF3F3F46), Offset(w * 0.18f, h * 0.06f), Size(w * 0.14f, h * 0.18f))
            drawRect(Color(0xFF3F3F46), Offset(w * 0.68f, h * 0.06f), Size(w * 0.14f, h * 0.18f))
            // Glowing violet dragon eyes
            drawRect(Color(0xFFE879F9), Offset(w * 0.18f, h * 0.36f), Size(w * 0.22f, h * 0.11f))
            drawRect(Color(0xFFE879F9), Offset(w * 0.60f, h * 0.36f), Size(w * 0.22f, h * 0.11f))
            drawRect(Color(0xFF86198F), Offset(w * 0.24f, h * 0.36f), Size(w * 0.09f, h * 0.11f))
            drawRect(Color(0xFF86198F), Offset(w * 0.67f, h * 0.36f), Size(w * 0.09f, h * 0.11f))
        }
        "nether_portal" -> {
            // Obsidian outer frame
            drawRoundRect(Color(0xFF1E1B2E), Offset(w * 0.12f, h * 0.06f), Size(w * 0.76f, h * 0.88f), CornerRadius(w * 0.08f))
            // Glowing amethyst portal core
            drawRoundRect(
                brush = Brush.radialGradient(listOf(Color(0xFFE879F9), Color(0xFF9333EA), Color(0xFF4C1D95))),
                topLeft = Offset(w * 0.24f, h * 0.18f),
                size = Size(w * 0.52f, h * 0.64f),
                cornerRadius = CornerRadius(w * 0.05f)
            )
            // Swirl rings
            drawCircle(Color.White.copy(alpha = 0.28f), radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(w * 0.035f))
        }
        "sword" -> {
            // Pixel-art diagonal diamond sword
            val bladeColor = Color(0xFF38BDF8)
            val edgeColor = Color(0xFFBAE6FD)
            val guardColor = Color(0xFF0E7490)
            val hiltColor = Color(0xFF92400E)
            for (i in 0..4) {
                val px = w * (0.76f - i * 0.10f)
                val py = h * (0.12f + i * 0.10f)
                drawRect(bladeColor, Offset(px, py), Size(w * 0.14f, h * 0.14f))
                drawRect(edgeColor, Offset(px + w * 0.02f, py + h * 0.02f), Size(w * 0.05f, h * 0.05f))
            }
            // Crossguard
            drawRect(guardColor, Offset(w * 0.20f, h * 0.48f), Size(w * 0.12f, h * 0.12f))
            drawRect(guardColor, Offset(w * 0.30f, h * 0.58f), Size(w * 0.12f, h * 0.12f))
            drawRect(guardColor, Offset(w * 0.40f, h * 0.68f), Size(w * 0.12f, h * 0.12f))
            // Handle & pommel
            drawRect(hiltColor, Offset(w * 0.20f, h * 0.68f), Size(w * 0.12f, h * 0.12f))
            drawRect(Color(0xFF22D3EE), Offset(w * 0.11f, h * 0.77f), Size(w * 0.12f, h * 0.12f))
        }
        "pickaxe" -> {
            val headColor = Color(0xFF22D3EE)
            val hiColor = Color(0xFFA5F3FC)
            val handleColor = Color(0xFFB45309)
            // Handle diagonal
            for (i in 0..4) {
                val px = w * (0.16f + i * 0.11f)
                val py = h * (0.74f - i * 0.11f)
                drawRect(handleColor, Offset(px, py), Size(w * 0.11f, h * 0.11f))
            }
            // Curved cyan pickaxe head
            drawRect(headColor, Offset(w * 0.32f, h * 0.12f), Size(w * 0.36f, h * 0.13f))
            drawRect(headColor, Offset(w * 0.64f, h * 0.16f), Size(w * 0.15f, h * 0.15f))
            drawRect(headColor, Offset(w * 0.74f, h * 0.28f), Size(w * 0.13f, h * 0.36f))
            drawRect(hiColor, Offset(w * 0.44f, h * 0.15f), Size(w * 0.18f, h * 0.06f))
        }
        "minimal_mc" -> {
            drawRoundRect(
                brush = Brush.linearGradient(listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.18f))),
                topLeft = Offset(w * 0.04f, h * 0.04f),
                size = Size(w * 0.92f, h * 0.92f),
                cornerRadius = CornerRadius(w * 0.22f)
            )
            drawIsoCube(primary, primary.copy(alpha = 0.72f), secondary.copy(alpha = 0.58f))
        }
        "draevx_logo" -> {
            val crest = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.30f)
                lineTo(w * 0.78f, h * 0.80f)
                lineTo(w * 0.50f, h * 0.94f)
                lineTo(w * 0.22f, h * 0.80f)
                lineTo(w * 0.12f, h * 0.30f)
                close()
            }
            drawPath(crest, brush = Brush.linearGradient(listOf(primary, secondary)))
            val inner = Path().apply {
                moveTo(w * 0.34f, h * 0.34f)
                lineTo(w * 0.66f, h * 0.68f)
                moveTo(w * 0.66f, h * 0.34f)
                lineTo(w * 0.34f, h * 0.68f)
            }
            drawPath(inner, color = Color.White, style = Stroke(width = w * 0.09f))
        }
        "pixel_gamepad" -> {
            drawRoundRect(primary.copy(alpha = 0.88f), Offset(w * 0.10f, h * 0.26f), Size(w * 0.80f, h * 0.48f), CornerRadius(w * 0.18f))
            // D-Pad
            drawRect(Color.White, Offset(w * 0.22f, h * 0.44f), Size(w * 0.18f, h * 0.07f))
            drawRect(Color.White, Offset(w * 0.275f, h * 0.385f), Size(w * 0.07f, h * 0.18f))
            // Buttons
            drawCircle(accent, radius = w * 0.055f, center = Offset(w * 0.72f, h * 0.43f))
            drawCircle(secondary, radius = w * 0.055f, center = Offset(w * 0.62f, h * 0.54f))
        }
        "pixel_star" -> {
            val star = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.62f, h * 0.36f)
                lineTo(w * 0.92f, h * 0.39f)
                lineTo(w * 0.69f, h * 0.59f)
                lineTo(w * 0.76f, h * 0.90f)
                lineTo(w * 0.50f, h * 0.73f)
                lineTo(w * 0.24f, h * 0.90f)
                lineTo(w * 0.31f, h * 0.59f)
                lineTo(w * 0.08f, h * 0.39f)
                lineTo(w * 0.38f, h * 0.36f)
                close()
            }
            drawPath(star, brush = Brush.linearGradient(listOf(accent, primary, secondary)))
        }
        else -> drawIsoCube(
            top = Color(0xFF59C173),
            left = Color(0xFF7B563B),
            right = Color(0xFF5B3D28),
            lipColor = Color(0xFF47AA60)
        )
    }
}

/**
 * Custom vector emblem for each official Mod Loader: Vanilla, Fabric, Forge, NeoForge, Quilt.
 */
@Composable
fun ModLoaderLogo(
    loaderType: String,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        when (loaderType.lowercase()) {
            "fabric" -> {
                // Woven parchment scroll icon
                drawRoundRect(Color(0xFFE5C185), Offset(w * 0.16f, h * 0.14f), Size(w * 0.68f, h * 0.72f), CornerRadius(w * 0.16f))
                drawRoundRect(Color(0xFFC29B61), Offset(w * 0.12f, h * 0.66f), Size(w * 0.76f, h * 0.20f), CornerRadius(w * 0.10f))
                drawLine(Color(0xFF8C693B), Offset(w * 0.28f, h * 0.34f), Offset(w * 0.72f, h * 0.34f), strokeWidth = w * 0.06f)
                drawLine(Color(0xFF8C693B), Offset(w * 0.28f, h * 0.50f), Offset(w * 0.62f, h * 0.50f), strokeWidth = w * 0.06f)
            }
            "forge" -> {
                // Blacksmith anvil silhouette
                val anvil = Path().apply {
                    moveTo(w * 0.08f, h * 0.30f)
                    lineTo(w * 0.92f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.52f)
                    lineTo(w * 0.64f, h * 0.52f)
                    lineTo(w * 0.74f, h * 0.84f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.34f, h * 0.52f)
                    lineTo(w * 0.22f, h * 0.52f)
                    close()
                }
                drawPath(anvil, color = Color(0xFF60A5FA))
                drawLine(Color.White.copy(alpha = 0.55f), Offset(w * 0.18f, h * 0.35f), Offset(w * 0.78f, h * 0.35f), strokeWidth = w * 0.05f)
            }
            "neoforge" -> {
                // Modern amber-orange NeoForge crest
                val crest = Path().apply {
                    moveTo(w * 0.14f, h * 0.24f)
                    lineTo(w * 0.34f, h * 0.12f)
                    lineTo(w * 0.50f, h * 0.28f)
                    lineTo(w * 0.66f, h * 0.12f)
                    lineTo(w * 0.86f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.74f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.22f, h * 0.74f)
                    close()
                }
                drawPath(crest, brush = Brush.linearGradient(listOf(Color(0xFFFB923C), Color(0xFFEA580C))))
                drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.37f, h * 0.50f))
                drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.63f, h * 0.50f))
            }
            "quilt" -> {
                // 4-tile colorful patchwork diamond
                val mid = w * 0.5f
                drawRect(Color(0xFFC084FC), Offset(w * 0.14f, h * 0.14f), Size(w * 0.34f, h * 0.34f))
                drawRect(Color(0xFF38BDF8), Offset(mid + w * 0.02f, h * 0.14f), Size(w * 0.34f, h * 0.34f))
                drawRect(Color(0xFFF472B6), Offset(w * 0.14f, mid + h * 0.02f), Size(w * 0.34f, h * 0.34f))
                drawRect(Color(0xFF60A5FA), Offset(mid + w * 0.02f, mid + h * 0.02f), Size(w * 0.34f, h * 0.34f))
            }
            else -> {
                // Vanilla grass block
                drawIsoCube(Color(0xFF59C173), Color(0xFF7B563B), Color(0xFF5B3D28), Color(0xFF47AA60))
            }
        }
    }
}

/**
 * Full Visual Instance Icon Selection Gallery with 3 Categories (Minecraft, Launcher, Anime)
 * plus Custom Image Upload (Android Photo Picker) and live Crop & Position controls!
 */
@Composable
fun InstanceIconPickerDialog(
    initialSelection: InstanceIconSelection,
    onImportCustomImage: (Uri, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (InstanceIconSelection) -> Unit
) {
    val style = LocalDraevxStyle.current
    var draft by remember(initialSelection) { mutableStateOf(initialSelection) }
    var activeCategory by remember {
        mutableStateOf(
            when (initialSelection.iconType) {
                "LAUNCHER" -> InstanceIconCategory.LAUNCHER
                "ANIME" -> InstanceIconCategory.ANIME
                else -> InstanceIconCategory.MINECRAFT
            }
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomImage(uri) { savedPath ->
                draft = InstanceIconSelection(
                    iconType = "CUSTOM",
                    iconKey = "custom",
                    customIconPath = savedPath,
                    cropScale = 1.0f,
                    cropOffsetX = 0f,
                    cropOffsetY = 0f
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DraevxGlassCard(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.88f)
                .testTag("icon_picker_dialog"),
            accentBorder = true,
            customAlpha = 0.96f,
            contentPadding = 18.dp
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Choose Instance Icon", style = MaterialTheme.typography.headlineSmall, color = style.text)
                    Text(
                        "Pick a Minecraft block, launcher emblem, anime avatar, or upload & crop a custom image.",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close icon picker", tint = style.text)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left Pane: Large Live Preview & Custom Image Crop/Position Controls
                Column(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(style.background.copy(alpha = 0.55f))
                        .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Live Preview", style = MaterialTheme.typography.labelLarge, color = style.secondary)
                        Spacer(Modifier.height(14.dp))

                        // Interactive drag-to-pan preview when using a custom image
                        val panModifier = if (draft.iconType == "CUSTOM" && draft.customIconPath.isNotBlank()) {
                            Modifier.pointerInput(draft.customIconPath) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    draft = draft.copy(
                                        cropOffsetX = (draft.cropOffsetX + drag.x / 180f).coerceIn(-0.85f, 0.85f),
                                        cropOffsetY = (draft.cropOffsetY + drag.y / 180f).coerceIn(-0.85f, 0.85f)
                                    )
                                }
                            }
                        } else Modifier

                        InstanceIconAvatar(
                            icon = draft,
                            size = 112.dp,
                            cornerRadius = 24.dp,
                            modifier = panModifier.testTag("icon_picker_preview")
                        )

                        Spacer(Modifier.height(10.dp))

                        val selectedLabel = if (draft.iconType == "CUSTOM") {
                            "Custom Uploaded Image"
                        } else {
                            InstanceIconCatalog.findByKey(draft.iconKey)?.label ?: "Grass Block"
                        }
                        Text(selectedLabel, style = MaterialTheme.typography.titleMedium, color = style.text, textAlign = TextAlign.Center)

                        if (draft.iconType == "CUSTOM" && draft.customIconPath.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Drag preview to position • Zoom ${"%.2f".format(draft.cropScale)}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = style.mutedText
                            )
                            Slider(
                                value = draft.cropScale,
                                onValueChange = { s -> draft = draft.copy(cropScale = s) },
                                valueRange = 1.0f..2.4f
                            )
                            OutlinedButton(
                                onClick = { draft = draft.copy(cropScale = 1.0f, cropOffsetX = 0f, cropOffsetY = 0f) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset Crop", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Upload Custom Image Button
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("upload_custom_icon_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Custom Image")
                    }
                }

                // Right Pane: Categorized Visual Icon Gallery
                Column(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InstanceIconCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = activeCategory == cat,
                                onClick = { activeCategory = cat },
                                label = { Text("${cat.label} (${InstanceIconCatalog.byCategory(cat).size})") },
                                modifier = Modifier.testTag("icon_cat_${cat.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val items = InstanceIconCatalog.byCategory(activeCategory)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(items, key = { it.key }) { spec ->
                            val isSelected = draft.iconType != "CUSTOM" && draft.iconKey == spec.key
                            val previewSel = InstanceIconSelection(
                                iconType = spec.category.name,
                                iconKey = spec.key
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { draft = previewSel }
                                    .testTag("icon_choice_${spec.key}"),
                                color = if (isSelected) style.primary.copy(alpha = 0.22f) else style.background.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) style.primary else Color.White.copy(alpha = 0.08f)
                                )
                            ) {
                                Box(modifier = Modifier.padding(10.dp)) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        InstanceIconAvatar(icon = previewSel, size = 56.dp, cornerRadius = 14.dp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = spec.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) style.text else style.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(style.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
                Button(
                    onClick = { onConfirm(draft) },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_icon_selection_button")
                ) { Text("Use This Icon") }
            }
        }
    }
}
