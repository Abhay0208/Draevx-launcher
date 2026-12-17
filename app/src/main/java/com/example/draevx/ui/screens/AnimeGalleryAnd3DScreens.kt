package com.example.draevx.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.network.AnimeArtworkApiClient
import com.example.draevx.core.network.OnlineAnimeArtwork
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.Static3DCanvasViewport
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File

private sealed class WallpaperPreviewItem {
    data class BundledHero(val key: String, val title: String, val subtitle: String, val drawableRes: Int) : WallpaperPreviewItem()
    data class OnlineArt(val art: OnlineAnimeArtwork) : WallpaperPreviewItem()
    data class LocalArt(val title: String, val subtitle: String, val localPath: String) : WallpaperPreviewItem()
}

// =============================================================================
// ANIME THEME & WALLPAPER STUDIO
// =============================================================================

@Composable
fun AnimeGalleryScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val settings by vm.settings.collectAsState()
    val onlineArt by vm.onlineArtworks.collectAsState()
    val downloadedArt by vm.downloadedArtworks.collectAsState()
    val isLoading by vm.isLoadingAnime.collectAsState()
    val errorMsg by vm.animeError.collectAsState()

    // 0 = Studio Heroes, 1 = Online Discovery, 2 = Offline Library, 3 = Favorites
    var tab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("Fantasy") }
    var searchQuery by remember { mutableStateOf("") }
    var showBackdropTuning by remember { mutableStateOf(false) }
    var previewItem by remember { mutableStateOf<WallpaperPreviewItem?>(null) }

    // Zero-permission Android Photo Picker for custom wallpapers
    val homePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.importPhotoFromPicker("main_wallpaper", uri)
    }

    val startupPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.importPhotoFromPicker("startup_screen", uri)
    }

    LaunchedEffect(tab, selectedCategory) {
        if (tab == 1 && onlineArt.isEmpty()) {
            vm.discoverAnimeArtwork(selectedCategory, searchQuery)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Mode Tabs
        DraevxGlassCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Anime Theme & Wallpaper Studio", style = MaterialTheme.typography.headlineSmall, color = style.text)
                    Text(
                        "Preview fullscreen artwork, customize Home & Startup backgrounds, and adjust visual atmosphere.",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showBackdropTuning = !showBackdropTuning },
                        modifier = Modifier.heightIn(min = 44.dp).testTag("toggle_backdrop_tuning_btn")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Blur & Lighting")
                    }
                    Button(
                        onClick = { homePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 44.dp).testTag("import_home_wallpaper_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Custom")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "Studio Heroes",
                    1 to "Online Discovery",
                    2 to "Offline Library (${downloadedArt.size})",
                    3 to "Favorites (${downloadedArt.count { it.isFavorite }})"
                ).forEach { (idx, label) ->
                    FilterChip(
                        selected = tab == idx,
                        onClick = {
                            tab = idx
                            if (idx == 1 && onlineArt.isEmpty()) vm.discoverAnimeArtwork(selectedCategory, searchQuery)
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (showBackdropTuning) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(style.background.copy(alpha = 0.50f))
                        .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        SliderControlRow("Background Blur (${settings.wallpaperBlurDp.toInt()} dp)", settings.wallpaperBlurDp, 0f..20f) { v ->
                            vm.updateLauncherSettings { it.copy(wallpaperBlurDp = v) }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        SliderControlRow("Brightness (${(settings.wallpaperBrightness * 100).toInt()}%)", settings.wallpaperBrightness, 0.5f..1.30f) { v ->
                            vm.updateLauncherSettings { it.copy(wallpaperBrightness = v) }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        SliderControlRow("Overlay Opacity (${(settings.wallpaperOverlayOpacity * 100).toInt()}%)", settings.wallpaperOverlayOpacity, 0.20f..0.85f) { v ->
                            vm.updateLauncherSettings { it.copy(wallpaperOverlayOpacity = v) }
                        }
                    }
                }
            }
        }

        // Content Body
        when (tab) {
            // TAB 0: CURATED STUDIO ANIME HEROES
            0 -> {
                val builtIn = AnimeHeroCatalog.PRESETS.filter { it.drawableRes != null }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 310.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(builtIn, key = { it.key }) { hero ->
                        val resId = hero.drawableRes ?: return@items
                        val isHome = settings.heroCharacterKey == hero.key
                        val isStartup = settings.startupThemeKey == hero.key

                        DraevxGlassCard(contentPadding = 12.dp) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        previewItem = WallpaperPreviewItem.BundledHero(hero.key, hero.label, hero.subtitle, resId)
                                    }
                            ) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = hero.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isHome) StatusPill("HOME ACTIVE", style.primary)
                                    if (isStartup) StatusPill("STARTUP ACTIVE", style.secondary)
                                }
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                    color = Color.Black.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Icon(
                                        Icons.Default.Fullscreen,
                                        contentDescription = "Fullscreen preview",
                                        tint = Color.White,
                                        modifier = Modifier.padding(6.dp).size(18.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            Text(hero.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = style.text)
                            Text("${hero.subtitle} • Theme: ${hero.recommendedThemeName}", style = MaterialTheme.typography.bodySmall, color = style.mutedText)

                            Spacer(Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { vm.selectHeroCharacterPreset(hero.key, applyRecommendedTheme = true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                ) {
                                    Text("Set Home + Theme", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { vm.selectStartupThemePreset(hero.key) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text("Startup", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    // Custom Startup Wallpaper Importer Tile
                    item {
                        DraevxGlassCard(contentPadding = 16.dp) {
                            Text("Custom Startup Wallpaper", style = MaterialTheme.typography.titleMedium, color = style.text)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Pick any image from your Android gallery via the zero-permission Photo Picker for your cinematic anime startup screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.mutedText
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { startupPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Startup Image from Device")
                            }
                        }
                    }
                }
            }

            // TAB 1: ONLINE DISCOVERY (ANILIST & JIKAN — 12 CATEGORIES, ON-DEMAND ONLY)
            1 -> {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search anime artwork (AniList / Jikan)…") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { vm.discoverAnimeArtwork(selectedCategory, searchQuery) },
                            colors = ButtonDefaults.buttonColors(containerColor = style.button),
                            modifier = Modifier.height(54.dp)
                        ) { Text("Discover") }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimeArtworkApiClient.CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = cat
                                    vm.discoverAnimeArtwork(cat, searchQuery)
                                },
                                label = { Text(cat) }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = style.primary)
                            }
                            errorMsg != null -> DraevxGlassCard(modifier = Modifier.align(Alignment.Center)) {
                                Text(errorMsg ?: "Network error", color = Color(0xFFFB7185))
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { vm.discoverAnimeArtwork(selectedCategory, searchQuery) }) { Text("Retry") }
                            }
                            else -> LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 240.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(onlineArt, key = { it.id }) { art ->
                                    DraevxGlassCard(contentPadding = 10.dp) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { previewItem = WallpaperPreviewItem.OnlineArt(art) }
                                        ) {
                                            AsyncImage(
                                                model = art.imageUrl,
                                                contentDescription = art.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(art.title, style = MaterialTheme.typography.titleMedium, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${art.source} • ${art.creator}", style = MaterialTheme.typography.bodySmall, color = style.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = { vm.downloadOnlineArtwork(art, setAsHome = true, setAsStartup = false) },
                                                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                            ) { Text("Set Home", style = MaterialTheme.typography.labelSmall) }
                                            OutlinedButton(
                                                onClick = { vm.downloadOnlineArtwork(art, setAsHome = false, setAsStartup = true) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 42.dp)
                                            ) { Text("Startup", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2 & 3: OFFLINE LIBRARY & FAVORITES
            else -> {
                val list = if (tab == 3) downloadedArt.filter { it.isFavorite } else downloadedArt
                if (list.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        DraevxGlassCard {
                            Text(
                                if (tab == 3) "No favorite wallpapers saved yet." else "No offline wallpapers downloaded yet. Download from Online Discovery or import from your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = style.mutedText
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 260.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(list, key = { it.id }) { art ->
                            DraevxGlassCard(contentPadding = 10.dp) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            previewItem = WallpaperPreviewItem.LocalArt(art.title, "${art.source} • ${art.creator}", art.localPath)
                                        }
                                ) {
                                    AsyncImage(
                                        model = File(art.thumbnailPath.ifBlank { art.localPath }),
                                        contentDescription = art.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(art.title, style = MaterialTheme.typography.titleMedium, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(art.category, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                    }
                                    IconButton(onClick = { vm.toggleArtworkFavorite(art) }) {
                                        Icon(
                                            if (art.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (art.isFavorite) style.accent else style.mutedText
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteDownloadedArtwork(art) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFB7185))
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { vm.setWallpaperAsHomeAndOrStartup(art.localPath, setHome = true, setStartup = false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                    ) { Text("Home", style = MaterialTheme.typography.labelSmall) }
                                    OutlinedButton(
                                        onClick = { vm.setWallpaperAsHomeAndOrStartup(art.localPath, setHome = false, setStartup = true) },
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                    ) { Text("Startup", style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // FULLSCREEN WALLPAPER PREVIEW DIALOG
    previewItem?.let { item ->
        Dialog(
            onDismissRequest = { previewItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("fullscreen_wallpaper_preview")
            ) {
                when (item) {
                    is WallpaperPreviewItem.BundledHero -> Image(
                        painter = painterResource(item.drawableRes),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    is WallpaperPreviewItem.OnlineArt -> AsyncImage(
                        model = item.art.imageUrl,
                        contentDescription = item.art.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    is WallpaperPreviewItem.LocalArt -> AsyncImage(
                        model = File(item.localPath),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom frosted action bar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)))
                        )
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            val title = when (item) {
                                is WallpaperPreviewItem.BundledHero -> item.title
                                is WallpaperPreviewItem.OnlineArt -> item.art.title
                                is WallpaperPreviewItem.LocalArt -> item.title
                            }
                            val sub = when (item) {
                                is WallpaperPreviewItem.BundledHero -> item.subtitle
                                is WallpaperPreviewItem.OnlineArt -> "${item.art.source} • ${item.art.creator} • ${item.art.license}"
                                is WallpaperPreviewItem.LocalArt -> item.subtitle
                            }
                            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    when (item) {
                                        is WallpaperPreviewItem.BundledHero -> vm.selectHeroCharacterPreset(item.key, applyRecommendedTheme = false)
                                        is WallpaperPreviewItem.OnlineArt -> vm.downloadOnlineArtwork(item.art, setAsHome = true, setAsStartup = false)
                                        is WallpaperPreviewItem.LocalArt -> vm.setWallpaperAsHomeAndOrStartup(item.localPath, setHome = true, setStartup = false)
                                    }
                                    previewItem = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Set Home")
                            }
                            OutlinedButton(
                                onClick = {
                                    when (item) {
                                        is WallpaperPreviewItem.BundledHero -> vm.selectStartupThemePreset(item.key)
                                        is WallpaperPreviewItem.OnlineArt -> vm.downloadOnlineArtwork(item.art, setAsHome = false, setAsStartup = true)
                                        is WallpaperPreviewItem.LocalArt -> vm.setWallpaperAsHomeAndOrStartup(item.localPath, setHome = false, setStartup = true)
                                    }
                                    previewItem = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Set Startup")
                            }
                            Button(
                                onClick = {
                                    when (item) {
                                        is WallpaperPreviewItem.BundledHero -> {
                                            vm.selectHeroCharacterPreset(item.key, applyRecommendedTheme = true)
                                            vm.selectStartupThemePreset(item.key)
                                        }
                                        is WallpaperPreviewItem.OnlineArt -> vm.downloadOnlineArtwork(item.art, setAsHome = true, setAsStartup = true)
                                        is WallpaperPreviewItem.LocalArt -> vm.setWallpaperAsHomeAndOrStartup(item.localPath, setHome = true, setStartup = true)
                                    }
                                    previewItem = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Apply Both")
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { previewItem = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(18.dp)
                        .size(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
                }
            }
        }
    }
}

// =============================================================================
// 3D ANIME CHARACTER STUDIO (STRICTLY STATIC — ZERO ANIMATION)
// =============================================================================

@Composable
fun Character3DScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val activeMesh by vm.activeStaticMesh.collectAsState()
    val savedModels by vm.characterModels.collectAsState()

    var yawDeg by remember { mutableFloatStateOf(24f) }
    var pitchDeg by remember { mutableFloatStateOf(-8f) }
    var zoom by remember { mutableFloatStateOf(1.05f) }
    var lightAzimuth by remember { mutableFloatStateOf(40f) }
    var lightIntensity by remember { mutableFloatStateOf(0.85f) }
    var bgMode by remember { mutableStateOf("Azure Studio") }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importLocal3DModel(uri, uri.lastPathSegment ?: "character.glb")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Strictly Static 3D Mesh Viewport + Manual Camera/Light Controls
        DraevxGlassCard(
            modifier = Modifier
                .weight(0.56f)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Static 3D Character Studio", style = MaterialTheme.typography.titleLarge, color = style.text)
                    Text(
                        "${activeMesh.name} (${activeMesh.format} • ${activeMesh.vertexCount} verts) — Static Pose",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.secondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { yawDeg = 24f; pitchDeg = -8f; zoom = 1.05f; lightAzimuth = 40f; lightIntensity = 0.85f },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                    Button(
                        onClick = { modelPicker.launch(arrayOf("*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import .GLB/.VRM")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Static3DCanvasViewport(
                mesh = activeMesh,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                zoom = zoom,
                lightAzimuthDeg = lightAzimuth,
                lightIntensity = lightIntensity,
                backgroundMode = bgMode,
                onDragRotate = { dy, dp ->
                    yawDeg = (yawDeg + dy) % 360f
                    pitchDeg = (pitchDeg + dp).coerceIn(-75f, 75f)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    SliderControlRow("Zoom (${"%.2f".format(zoom)}x)", zoom, 0.5f..2.2f) { zoom = it }
                }
                Column(Modifier.weight(1f)) {
                    SliderControlRow("Light Angle (${lightAzimuth.toInt()}°)", lightAzimuth, 0f..360f) { lightAzimuth = it }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Azure Studio", "Midnight Navy", "Blueprint Grid", "Transparent").forEach { m ->
                    FilterChip(selected = bgMode == m, onClick = { bgMode = m }, label = { Text(m) })
                }
            }
        }

        // Right: Saved & Open-License Online Catalog
        DraevxGlassCard(
            modifier = Modifier
                .weight(0.44f)
                .fillMaxHeight()
        ) {
            Text("3D Model Library", style = MaterialTheme.typography.titleLarge, color = style.text)
            Text("Drag viewport to rotate camera. Models remain strictly in static reference pose.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (savedModels.isNotEmpty()) {
                    item {
                        Text("Downloaded / Imported (${savedModels.size})", style = MaterialTheme.typography.labelLarge, color = style.secondary)
                    }
                    items(savedModels, key = { it.id }) { m ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = style.background.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, style.subtleStrokeColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.titleMedium, color = style.text)
                                    Text("${m.format} • ${m.creator} • ${m.license}", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(onClick = { vm.loadStatic3DModelForPreview(m) }) { Text("View") }
                                    IconButton(onClick = { vm.delete3DModel(m) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete 3D model", tint = Color(0xFFFB7185))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Open-License Catalog (CC0 / CC-BY)", style = MaterialTheme.typography.labelLarge, color = style.primary)
                }
                items(vm.online3DCatalog, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = style.background.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, style.subtleStrokeColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = style.text)
                                Text("${item.format} • ${item.creator} • ${item.license}", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                            }
                            Button(
                                onClick = { vm.downloadCatalog3DModel(item) },
                                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Get")
                            }
                        }
                    }
                }
            }
        }
    }
}
