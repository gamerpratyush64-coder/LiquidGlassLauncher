package com.devpratyush.liquidlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devpratyush.liquidlauncher.data.*
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import com.devpratyush.liquidlauncher.glass.LocalGlassBackdrop
import com.devpratyush.liquidlauncher.glass.PresetWallpaperGenerator
import com.devpratyush.liquidlauncher.media.MediaNotificationListener
import com.devpratyush.liquidlauncher.utils.SystemBridge

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconBg: Color
) {
    LIQUID_GLASS("Liquid Glass", "Refraction, dispersion & frost", Icons.Rounded.BlurOn, Color(0xFF283447)),
    WALLPAPER_SPATIAL("Wallpaper & 3D", "Cutout depth & 3D clocks", Icons.Rounded.ViewInAr, Color(0xFF2A263C)),
    HOME_DOCK("Home & Dock", "Grid, quote & search bar", Icons.Rounded.Home, Color(0xFF222830)),
    ICONS("Icons", "Glassify, packs & sizing", Icons.Rounded.WaterDrop, Color(0xFF2C2A2E)),
    DRAWER_FOLDERS("Drawer & Folders", "Smart categories & vertical sorter", Icons.Rounded.Apps, Color(0xFF232726)),
    PIXEL_ENHANCED("Pixel & PLenhanced", "Iconic Pixel preset, badges & tools", Icons.Rounded.AutoAwesome, Color(0xFF233040)),
    GESTURES_SYSTEM("Gestures & System", "Swipes, widgets & backup", Icons.Rounded.Tune, Color(0xFF25242A))
}

@Composable
fun PixelEnhancedSettingsScreen(
    settings: LauncherSettings,
    customCategories: List<CustomCategory>,
    availablePacks: List<IconPackInfo>,
    hostedWidgetIds: List<Int>,
    hasSpatialBg: Boolean,
    hasSpatialFg: Boolean,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onPickSpatialBg: () -> Unit,
    onPickSpatialFg: () -> Unit,
    onApplyPresetWallpaper: (PresetWallpaperGenerator.Preset) -> Unit,
    onClearSpatial: () -> Unit,
    onRequestWallpaperPerm: () -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (CustomCategory) -> Unit,
    onAddFolder: () -> Unit,
    onAddAndroidWidget: () -> Unit,
    onRemoveAndroidWidget: (Int) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Boolean,
    onExportHomeJson: () -> String,
    onImportHomeJson: (String) -> Boolean,
    onExportDrawerJson: () -> String,
    onImportDrawerJson: (String) -> Boolean,
    onOpenVault: () -> Unit,
    debugReportProvider: () -> String,
    onRestartLauncher: () -> Unit,
    onDismiss: () -> Unit
) {
    var activePage by remember { mutableStateOf<SettingsCategory?>(null) }

    BackHandler {
        if (activePage != null) activePage = null else onDismiss()
    }

    if (activePage != null) {
        CleanSettingsSubPage(
            category = activePage!!,
            settings = settings,
            customCategories = customCategories,
            availablePacks = availablePacks,
            hostedWidgetIds = hostedWidgetIds,
            hasSpatialBg = hasSpatialBg,
            hasSpatialFg = hasSpatialFg,
            onUpdateSettings = onUpdateSettings,
            onPickSpatialBg = onPickSpatialBg,
            onPickSpatialFg = onPickSpatialFg,
            onApplyPresetWallpaper = onApplyPresetWallpaper,
            onClearSpatial = onClearSpatial,
            onRequestWallpaperPerm = onRequestWallpaperPerm,
            onAddCategory = onAddCategory,
            onEditCategory = onEditCategory,
            onAddFolder = onAddFolder,
            onAddAndroidWidget = onAddAndroidWidget,
            onRemoveAndroidWidget = onRemoveAndroidWidget,
            onExportJson = onExportJson,
            onImportJson = onImportJson,
            onExportHomeJson = onExportHomeJson,
            onImportHomeJson = onImportHomeJson,
            onExportDrawerJson = onExportDrawerJson,
            onImportDrawerJson = onImportDrawerJson,
            onOpenVault = onOpenVault,
            debugReportProvider = debugReportProvider,
            onBack = { activePage = null }
        )
        return
    }

    val backdrop = LocalGlassBackdrop.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Home settings",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18191D))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF121318))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("LiquidLauncher v6.5", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (backdrop.isReadable) "Refraction: ${backdrop.sourceLabel}" else "Open Wallpaper & 3D to enable live sampling",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.5.sp
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF282A32))
                    .clickable { onRestartLauncher() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restart", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(18.dp))

        BentoGroup {
            SettingsCategory.entries.forEachIndexed { index, cat ->
                val pos = when {
                    index == 0 -> BentoPos.TOP
                    index == SettingsCategory.entries.lastIndex -> BentoPos.BOTTOM
                    else -> BentoPos.MIDDLE
                }
                BentoCardSurface(pos) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activePage = cat }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(cat.iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(cat.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.title, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.Medium)
                            Text(cat.subtitle, color = Color(0xFF9A9AA4), fontSize = 12.5.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF686972), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanSettingsSubPage(
    category: SettingsCategory,
    settings: LauncherSettings,
    customCategories: List<CustomCategory>,
    availablePacks: List<IconPackInfo>,
    hostedWidgetIds: List<Int>,
    hasSpatialBg: Boolean,
    hasSpatialFg: Boolean,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onPickSpatialBg: () -> Unit,
    onPickSpatialFg: () -> Unit,
    onApplyPresetWallpaper: (PresetWallpaperGenerator.Preset) -> Unit,
    onClearSpatial: () -> Unit,
    onRequestWallpaperPerm: () -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (CustomCategory) -> Unit,
    onAddFolder: () -> Unit,
    onAddAndroidWidget: () -> Unit,
    onRemoveAndroidWidget: (Int) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Boolean,
    onExportHomeJson: () -> String,
    onImportHomeJson: (String) -> Boolean,
    onExportDrawerJson: () -> String,
    onImportDrawerJson: (String) -> Boolean,
    onOpenVault: () -> Unit,
    debugReportProvider: () -> String,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val backdrop = LocalGlassBackdrop.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18191D))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(category.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Normal)
        }

        when (category) {
            SettingsCategory.LIQUID_GLASS -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF1B2030)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                            .liquidGlass(settings.glassStyle, cornerOverride = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(settings.activePreset.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (backdrop.isReadable) "Live AGSL Optical Shader • 60fps" else "Grant media access or pick wallpaper",
                                color = Color.White.copy(0.76f),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                BentoGroup {
                    BentoActionItem(
                        title = "Pick Wallpaper for Liquid Glass",
                        subtitle = if (hasSpatialBg) "Custom image active • Tap to change" else "Choose photo to power real-time refraction",
                        icon = Icons.Rounded.PhotoLibrary,
                        position = BentoPos.TOP,
                        onClick = onPickSpatialBg
                    )
                    BentoCardSurface(BentoPos.BOTTOM) {
                        val thumbs = remember {
                            PresetWallpaperGenerator.Preset.entries.map { it to PresetWallpaperGenerator.renderThumbnail(it, 120, 180) }
                        }
                        Column {
                            Text("Quick refractive presets", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                thumbs.forEach { (preset, thumb) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(72.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(0.7.dp, Color.White.copy(0.28f), RoundedCornerShape(14.dp))
                                            .clickable { onApplyPresetWallpaper(preset) }
                                    ) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = preset.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.AutoAwesome, "Presets")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.activePreset == preset,
                            onClick = {
                                onUpdateSettings(settings.copy(activePreset = preset, glassStyle = GlassStyle.fromPreset(preset)))
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }

                val g = settings.glassStyle
                BentoSectionHeader(Icons.Rounded.Lens, "Optical refraction")
                BentoGroup {
                    BentoSliderItem("Refraction strength", g.refractionStrength, 0f..1f, 0.75f, "${(g.refractionStrength * 100).toInt()}%", BentoPos.TOP) {
                        onUpdateSettings(settings.copy(glassStyle = g.copy(refractionStrength = it)))
                    }
                    BentoSliderItem("Chromatic dispersion", g.dispersionStrength, 0f..1f, 0.45f, "${(g.dispersionStrength * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(glassStyle = g.copy(dispersionStrength = it)))
                    }
                    BentoSliderItem("Frosted blur", g.blurIntensity, 0f..1f, 0.52f, "${(g.blurIntensity * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(glassStyle = g.copy(blurIntensity = it)))
                    }
                    BentoSliderItem("Specular rim glow", g.highlightStrength, 0f..1f, 0.80f, "${(g.highlightStrength * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(glassStyle = g.copy(highlightStrength = it)))
                    }
                    BentoSliderItem("Tint opacity", g.transparency, 0.03f..0.60f, 0.12f, "${(g.transparency * 100).toInt()}%", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(glassStyle = g.copy(transparency = it)))
                    }
                }
            }

            SettingsCategory.WALLPAPER_SPATIAL -> {
                BentoSectionHeader(Icons.Rounded.Layers, "Wallpaper & cutout layers")
                BentoGroup {
                    BentoActionItem(
                        title = "Pick Wallpaper Image",
                        subtitle = if (hasSpatialBg) "Custom image active (powers 3D & refraction)" else "Uses live Android system wallpaper",
                        icon = Icons.Rounded.Image,
                        position = BentoPos.TOP,
                        onClick = onPickSpatialBg
                    )
                    BentoActionItem(
                        title = "Pick Foreground Cutout (PNG)",
                        subtitle = if (hasSpatialFg) "Transparent cutout active" else "Optional layer to tuck clock behind subject",
                        icon = Icons.Rounded.AutoFixHigh,
                        position = BentoPos.MIDDLE,
                        onClick = onPickSpatialFg
                    )
                    BentoActionItem(
                        title = "Reset to System Wallpaper",
                        subtitle = "Clear custom Spatial 3D images",
                        icon = Icons.Rounded.DeleteOutline,
                        position = BentoPos.BOTTOM,
                        onClick = onClearSpatial
                    )
                }

                BentoSectionHeader(Icons.Rounded.Schedule, "Spatial 3D Clock")
                BentoGroup {
                    BentoCardSurface(BentoPos.TOP) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpatialClockFace.entries.forEach { face ->
                                FilterChip(
                                    selected = settings.spatialClockFace == face,
                                    onClick = { onUpdateSettings(settings.copy(spatialClockFace = face)) },
                                    label = { Text(face.label) }
                                )
                            }
                        }
                    }
                    BentoSwitchItem("Dual-tone digits", "Contrast hours and minutes", settings.spatialClockDualTone, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(spatialClockDualTone = it))
                    }
                    BentoSwitchItem("3D gyro tilt", "Perspective X/Y tilt on clocks", settings.spatialClock3DTilt, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(spatialClock3DTilt = it))
                    }
                    BentoSwitchItem("Clock widget on Page 2", "Compact clock above media player", settings.spatialClockShowWidgetOnPage2, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(spatialClockShowWidgetOnPage2 = it))
                    }
                }

                BentoSectionHeader(Icons.Rounded.ViewInAr, "Parallax depth")
                BentoGroup {
                    BentoSwitchItem("Enable Spatial 3D", "Gyroscope + swipe depth", settings.spatial3DEnabled, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(spatial3DEnabled = it))
                    }
                    BentoSliderItem("Gyro intensity", settings.spatialGyroIntensity, 0f..1f, 0.55f, "${(settings.spatialGyroIntensity * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(spatialGyroIntensity = it))
                    }
                    BentoSliderItem("Clock size", settings.clockSizeDp, 140f..250f, 216f, "${settings.clockSizeDp.toInt()} dp", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(clockSizeDp = it))
                    }
                }
            }

            SettingsCategory.HOME_DOCK -> {
                BentoSectionHeader(Icons.Rounded.GridView, "Home screen")
                BentoGroup {
                    BentoSliderItem("Grid columns", settings.gridColumns.toFloat(), 4f..6f, 5f, "${settings.gridColumns} cols", BentoPos.TOP) {
                        onUpdateSettings(settings.copy(gridColumns = it.toInt()))
                    }
                    BentoSwitchItem("Show app labels", "Display names under icons", settings.showLabels, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(showLabels = it))
                    }
                    BentoSliderItem("Label size", settings.labelSizeSp, 9f..15f, 11.5f, "${settings.labelSizeSp.toInt()} sp", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(labelSizeSp = it))
                    }
                }

                BentoSectionHeader(Icons.Rounded.Dock, "Dock & search bar")
                BentoGroup {
                    BentoSwitchItem("Disable dock", "Hide dock and search bar", settings.disableDock, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(disableDock = it))
                    }
                    BentoSwitchItem("Show Google search bar", "Search, voice & Lens shortcuts", settings.showSearchBar, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(showSearchBar = it))
                    }
                    BentoSwitchItem("Search bar above icons", "Flip placement inside dock", !settings.searchBelowDock, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(searchBelowDock = !it))
                    }
                    BentoSliderItem("Dock icons", settings.dockIconCount.toFloat(), 4f..6f, 5f, "${settings.dockIconCount} icons", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(dockIconCount = it.toInt()))
                    }
                }

                BentoSectionHeader(Icons.Rounded.FormatQuote, "Remember quote")
                BentoCardSurface(BentoPos.SINGLE) {
                    var quote by remember(settings.customQuote) { mutableStateOf(settings.customQuote) }
                    OutlinedTextField(
                        value = quote,
                        onValueChange = {
                            quote = it
                            onUpdateSettings(settings.copy(customQuote = it))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                }
            }

            SettingsCategory.ICONS -> {
                BentoSectionHeader(Icons.Rounded.Style, "Icon style")
                BentoGroup {
                    BentoSwitchItem("Custom overlay on icons", "Off keeps icons as-is; On adds monochrome glass tile", settings.monochromeGlassIcons, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(monochromeGlassIcons = it))
                    }
                    BentoCardSurface(BentoPos.BOTTOM) {
                        Column {
                            PackRow("System Default", settings.selectedIconPack == null) {
                                onUpdateSettings(settings.copy(selectedIconPack = null))
                            }
                            availablePacks.forEach { pack ->
                                PackRow(pack.label, settings.selectedIconPack == pack.packageName) {
                                    onUpdateSettings(settings.copy(selectedIconPack = pack.packageName))
                                }
                            }
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Tune, "Dimensions")
                BentoGroup {
                    BentoSliderItem("Icon size", settings.iconSizeDp, 46f..64f, 56f, "${settings.iconSizeDp.toInt()} dp", BentoPos.TOP) {
                        onUpdateSettings(settings.copy(iconSizeDp = it))
                    }
                    BentoSliderItem("Corner radius", settings.iconCornerRadiusDp, 10f..28f, 18f, "${settings.iconCornerRadiusDp.toInt()} dp", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(iconCornerRadiusDp = it))
                    }
                    BentoSliderItem("Tile glass opacity", settings.iconGlassOpacity, 0.10f..0.72f, 0.36f, "${(settings.iconGlassOpacity * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(iconGlassOpacity = it))
                    }
                    BentoSliderItem("Foreground scale", settings.iconForegroundScale, 0.55f..0.90f, 0.72f, "${(settings.iconForegroundScale * 100).toInt()}%", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(iconForegroundScale = it))
                    }
                }
            }

            SettingsCategory.DRAWER_FOLDERS -> {
                BentoSectionHeader(Icons.Rounded.Category, "Smart categories & vertical sorter")
                BentoGroup {
                    BentoSwitchItem("Vertical category bar", "Smart category rail on left edge", settings.useSmartCategories, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(useSmartCategories = it))
                    }
                    BentoSwitchItem("Vertical A–Z / index rail", "Fast-scroll scrub bar on right edge", settings.showVerticalIndexer, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(showVerticalIndexer = it))
                    }
                    BentoCardSurface(BentoPos.BOTTOM) {
                        Column {
                            Text("Sort mode", color = Color.White, fontSize = 15.5.sp)
                            Text(settings.drawerSortMode.subtitle, color = Color(0xFF9A9AA0), fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DrawerSortMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.drawerSortMode == mode,
                                        onClick = { onUpdateSettings(settings.copy(drawerSortMode = mode)) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Apps, "Floating app drawer")
                BentoGroup {
                    BentoSliderItem("Glass tint opacity", settings.drawerOpacity, 0.38f..0.94f, 0.80f, "${(settings.drawerOpacity * 100).toInt()}%", BentoPos.TOP) {
                        onUpdateSettings(settings.copy(drawerOpacity = it))
                    }
                    BentoSliderItem("Columns", settings.drawerColumns.toFloat(), 4f..5f, 4f, "${settings.drawerColumns} cols", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(drawerColumns = it.toInt()))
                    }
                    BentoSwitchItem("Hide drag handle", "Clean edge at top of drawer", settings.hideDragHandle, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(hideDragHandle = it))
                    }
                }

                if (settings.hiddenApps.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    BentoActionItem(
                        title = "Unhide all apps (${settings.hiddenApps.size})",
                        subtitle = "Restore hidden apps back into drawer",
                        icon = Icons.Rounded.Visibility,
                        position = BentoPos.SINGLE,
                        onClick = { onUpdateSettings(settings.copy(hiddenApps = emptyList())) }
                    )
                }

                BentoSectionHeader(Icons.Rounded.LibraryAdd, "Custom categories (${customCategories.size})")
                BentoGroup {
                    BentoActionItem(
                        title = "Add custom category",
                        subtitle = "Create a new tab in the vertical rail",
                        icon = Icons.Rounded.Add,
                        position = if (customCategories.isEmpty()) BentoPos.SINGLE else BentoPos.TOP,
                        onClick = onAddCategory
                    )
                    customCategories.forEachIndexed { idx, cat ->
                        BentoActionItem(
                            title = cat.title,
                            subtitle = "${cat.apps.size} app(s) • Tap to edit",
                            icon = customCategoryIcon(cat.iconKey),
                            position = if (idx == customCategories.lastIndex) BentoPos.BOTTOM else BentoPos.MIDDLE,
                            onClick = { onEditCategory(cat) }
                        )
                    }
                }

                BentoSectionHeader(Icons.Rounded.CreateNewFolder, "Home folders")
                BentoActionItem(
                    title = "Add folder to Home",
                    subtitle = "Resizable 1×1 to 3×3 • Drag icon onto icon to merge",
                    icon = Icons.Rounded.CreateNewFolder,
                    position = BentoPos.SINGLE,
                    onClick = onAddFolder
                )

                BentoSectionHeader(Icons.Rounded.Folder, "Folders & motion")
                BentoGroup {
                    BentoSwitchItem("Horizontal pill folder (Page 2)", "Morphing spring open animation", settings.folderPillStyle, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(folderPillStyle = it))
                    }
                    BentoSliderItem("Transition speed", settings.animationDurationMs.toFloat(), 60f..350f, 175f, "${settings.animationDurationMs} ms", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(animationDurationMs = it.toInt()))
                    }
                }
            }

            SettingsCategory.PIXEL_ENHANCED -> {
                val context = androidx.compose.ui.platform.LocalContext.current
                val notifGranted = remember { MediaNotificationListener.isPermissionGranted(context) }

                BentoSectionHeader(Icons.Rounded.AutoAwesome, "1-Tap Style Presets")
                BentoGroup {
                    BentoActionItem(
                        title = "Apply Iconic Pixel Style",
                        subtitle = if (settings.iconicPixelApplied) "Active • 5×5 Circle, Attached Dock, Search Below" else "Circle icons, Attached dock, Search below, standard dots",
                        icon = Icons.Rounded.CheckCircle,
                        position = BentoPos.TOP,
                        onClick = { onUpdateSettings(settings.withIconicPixelPreset()) }
                    )
                    BentoActionItem(
                        title = "Restore Liquid Glass Defaults",
                        subtitle = "Floating optical glass dock, squircle icons & 4-col drawer",
                        icon = Icons.Rounded.Restore,
                        position = BentoPos.BOTTOM,
                        onClick = { onUpdateSettings(settings.withLiquidGlassDefaults()) }
                    )
                }

                BentoSectionHeader(Icons.Rounded.WbSunny, "At a Glance / Smartspace")
                BentoGroup {
                    BentoSwitchItem("Show At a Glance", "Date, weather, battery & alarm", !settings.hideAtAGlance, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(hideAtAGlance = !it))
                    }
                    BentoSwitchItem("Outline / high-contrast text", "Boost readability on bright walls", settings.atAGlanceOutline, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(atAGlanceOutline = it))
                    }
                    BentoSwitchItem("Frosted glass pill", "Wrap Smartspace in Liquid Glass", settings.atAGlanceGlass, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(atAGlanceGlass = it))
                    }
                    BentoSwitchItem("Show battery %", "Include live charge level", settings.atAGlanceShowBattery, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(atAGlanceShowBattery = it))
                    }
                    BentoSwitchItem("Show next alarm", "Display scheduled alarm time", settings.atAGlanceShowAlarm, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(atAGlanceShowAlarm = it))
                    }
                }

                BentoSectionHeader(Icons.Rounded.DashboardCustomize, "Home & Layout")
                BentoGroup {
                    BentoSwitchItem("Lock home layout", "Prevent accidental moves/edits", settings.layoutLock, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(layoutLock = it))
                    }
                    BentoSwitchItem("Hide page indicator dots", "Clean gap above dock", settings.hidePageIndicator, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(hidePageIndicator = it))
                    }
                    BentoSwitchItem("Hide top gradient shadow", "Best when wallpaper top is dark", settings.hideTopShadow, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(hideTopShadow = it))
                    }
                    BentoSwitchItem("Disable wallpaper zoom", "Keep wallpaper scale fixed", settings.disableWallpaperZoom, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(disableWallpaperZoom = it))
                    }
                    BentoSwitchItem("Disable App Drawer mode", "Keep swipe-up free for custom action", settings.disableAppDrawerMode, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(disableAppDrawerMode = it))
                    }
                    BentoSwitchItem("Force dark status bar icons", "Useful for light wallpapers", settings.forceDarkStatusBarIcons, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(forceDarkStatusBarIcons = it))
                    }
                    BentoSwitchItem("Battery Saver solid mode", "Drop AGSL blur automatically in Battery Saver", settings.batterySaverSolidMode, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(batterySaverSolidMode = it))
                    }
                    BentoCardSurface(BentoPos.BOTTOM) {
                        Column {
                            Text("Page transition", color = Color.White, fontSize = 15.5.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PageTransitionStyle.entries.forEach { st ->
                                    FilterChip(
                                        selected = settings.pageTransitionStyle == st,
                                        onClick = { onUpdateSettings(settings.copy(pageTransitionStyle = st)) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Dock, "Dock Style & Margins")
                BentoGroup {
                    BentoCardSurface(BentoPos.TOP) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DockStyleMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.dockStyle == mode,
                                    onClick = { onUpdateSettings(settings.copy(dockStyle = mode)) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                    BentoSliderItem("Dock corner radius", settings.dockCornerRadiusDp, 0f..36f, 30f, "${settings.dockCornerRadiusDp.toInt()} dp", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(dockCornerRadiusDp = it))
                    }
                    BentoSliderItem("Dock bottom margin", settings.dockBottomMarginDp, 0f..28f, 10f, "${settings.dockBottomMarginDp.toInt()} dp", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(dockBottomMarginDp = it))
                    }
                    BentoSwitchItem("Remove bottom nav pill space", "Tighten dock down to screen bottom", settings.hideGesturePillSpace, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(hideGesturePillSpace = it))
                    }
                }

                BentoSectionHeader(Icons.Rounded.Folder, "Folders")
                BentoGroup {
                    BentoSwitchItem("Folder Cover Mode", "Tap launches 1st app; swipe up opens folder", settings.folderCoverMode, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(folderCoverMode = it))
                    }
                    BentoSliderItem("Folder background opacity", settings.folderBgOpacity, 0.08f..0.72f, 0.26f, "${(settings.folderBgOpacity * 100).toInt()}%", BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(folderBgOpacity = it))
                    }
                    BentoSliderItem("Expanded folder columns", settings.folderExpandedColumns.toFloat(), 3f..4f, 3f, "${settings.folderExpandedColumns} cols", BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(folderExpandedColumns = it.toInt()))
                    }
                }

                BentoSectionHeader(Icons.Rounded.Circle, "Icon Shape, Labels & Badges")
                BentoGroup {
                    BentoCardSurface(BentoPos.TOP) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconShapePreset.entries.forEach { shape ->
                                FilterChip(
                                    selected = settings.iconShape == shape,
                                    onClick = { onUpdateSettings(settings.copy(iconShape = shape)) },
                                    label = { Text(shape.label) }
                                )
                            }
                        }
                    }
                    BentoCardSurface(BentoPos.MIDDLE) {
                        Column {
                            Text("Notification dots", color = Color.White, fontSize = 15.5.sp)
                            Text(
                                if (notifGranted) "Notification Listener connected" else "Grant Notification Access for live badges",
                                color = Color(0xFF9A9AA0),
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BadgeStyle.entries.forEach { bs ->
                                    FilterChip(
                                        selected = settings.badgeStyle == bs,
                                        onClick = { onUpdateSettings(settings.copy(badgeStyle = bs)) },
                                        label = { Text(bs.label) }
                                    )
                                }
                            }
                        }
                    }
                    BentoSwitchItem("Multi-line app labels", "Wrap long app names onto 2 lines", settings.multiLineLabels, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(multiLineLabels = it))
                    }
                    BentoSwitchItem("Per-icon swipe-up shortcuts", "Configure app in icon Edit App dialog", settings.enablePerIconGestures, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(enablePerIconGestures = it))
                    }
                }

                BentoSectionHeader(Icons.Rounded.Apps, "App Drawer Extras")
                BentoGroup {
                    BentoSwitchItem("AI app suggestions row", "Top row sorted by on-device launches", settings.showDrawerSuggestions, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(showDrawerSuggestions = it))
                    }
                    BentoSwitchItem("Move category bar to bottom", "Horizontal pill bar at drawer bottom", settings.drawerTabsBottom, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(drawerTabsBottom = it))
                    }
                    BentoSwitchItem("Hide drawer search bar", "Reclaim top space in popup", settings.hideDrawerSearchBar, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(hideDrawerSearchBar = it))
                    }
                    BentoSwitchItem("Quick Launch sole match", "Auto-open app when 1 search result remains", settings.quickLaunchSoleMatch, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(quickLaunchSoleMatch = it))
                    }
                    BentoSliderItem("Row height multiplier", settings.drawerRowHeightMultiplier, 0.85f..1.40f, 1.0f, "%.2f×".format(settings.drawerRowHeightMultiplier), BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(drawerRowHeightMultiplier = it))
                    }
                    BentoActionItem(
                        title = "App Vault (PIN-locked hidden apps)",
                        subtitle = "${settings.hiddenApps.size} hidden app(s)",
                        icon = Icons.Rounded.Lock,
                        position = BentoPos.BOTTOM,
                        onClick = onOpenVault
                    )
                }

                BentoSectionHeader(Icons.Rounded.Memory, "Live RAM Pill & Pinch Gestures")
                BentoGroup {
                    BentoSwitchItem("Show live RAM / ZRAM pill", "Reads /proc/meminfo without root", settings.showRamPill, BentoPos.TOP) {
                        onUpdateSettings(settings.copy(showRamPill = it))
                    }
                    BentoSwitchItem("Include ZRAM swap", "Show swap usage beside RAM", settings.ramPillShowZram, BentoPos.MIDDLE) {
                        onUpdateSettings(settings.copy(ramPillShowZram = it))
                    }
                    BentoCardSurface(BentoPos.BOTTOM) {
                        Column {
                            GesturePicker("Pinch In", settings.pinchInAction) { onUpdateSettings(settings.copy(pinchInAction = it)) }
                            GesturePicker("Pinch Out", settings.pinchOutAction) { onUpdateSettings(settings.copy(pinchOutAction = it)) }
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Backup, "Independent Backup & Debug Report")
                BentoCardSurface(BentoPos.SINGLE) {
                    var statusText by remember { mutableStateOf("") }
                    var importText by remember { mutableStateOf("") }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    clipboard.setText(AnnotatedString(onExportHomeJson()))
                                    statusText = "Home backup JSON copied!"
                                }
                            ) { Text("Copy Home", fontSize = 12.sp) }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    clipboard.setText(AnnotatedString(onExportDrawerJson()))
                                    statusText = "Drawer backup JSON copied!"
                                }
                            ) { Text("Copy Drawer", fontSize = 12.sp) }
                        }
                        OutlinedTextField(
                            value = importText,
                            onValueChange = { importText = it },
                            label = { Text("Paste Home or Drawer Backup JSON") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 4
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = { statusText = if (onImportHomeJson(importText)) "Home restored!" else "Invalid Home JSON." }
                            ) { Text("Restore Home", fontSize = 12.sp) }
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = { statusText = if (onImportDrawerJson(importText)) "Drawer restored!" else "Invalid Drawer JSON." }
                            ) { Text("Restore Drawer", fontSize = 12.sp) }
                        }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                clipboard.setText(AnnotatedString(debugReportProvider()))
                                statusText = "Debug report copied to clipboard!"
                            }
                        ) { Text("Copy Debug Report") }
                        if (statusText.isNotEmpty()) {
                            Text(statusText, color = MaterialTheme.colorScheme.primary, fontSize = 12.5.sp)
                        }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Info, "Android OS Scope Note")
                BentoCardSurface(BentoPos.SINGLE) {
                    Text(
                        "Standalone launchers can't replace Android's privileged SystemUI Recents (Scale/Kami/iOS/OxygenOS overview layouts, OCR Select, App Pairs, Bubble Bar), Google's signed Discover feed bridge, or OS Work Profile/Private Space APIs — those require root/Xposed hooks inside Pixel Launcher itself. Kill App & Lock Screen use root (su) when available and fall back safely otherwise.",
                        color = Color(0xFFB4B4BC),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            SettingsCategory.GESTURES_SYSTEM -> {
                BentoSectionHeader(Icons.Rounded.TouchApp, "Gestures")
                BentoCardSurface(BentoPos.SINGLE) {
                    Column {
                        GesturePicker("Swipe up", settings.swipeUpAction) { onUpdateSettings(settings.copy(swipeUpAction = it)) }
                        GesturePicker("Swipe down", settings.swipeDownAction) { onUpdateSettings(settings.copy(swipeDownAction = it)) }
                        GesturePicker("Double tap", settings.doubleTapAction) { onUpdateSettings(settings.copy(doubleTapAction = it)) }
                    }
                }

                BentoSectionHeader(Icons.Rounded.Widgets, "Home pages & custom widgets")
                BentoGroup {
                    BentoSliderItem(
                        title = "Home screen pages",
                        value = settings.homePageCount.toFloat(),
                        range = 2f..5f,
                        defaultValue = 2f,
                        valueText = "${settings.homePageCount} pages",
                        position = BentoPos.TOP
                    ) { onUpdateSettings(settings.copy(homePageCount = it.toInt())) }
                    BentoActionItem(
                        title = "Add custom widget from app",
                        subtitle = "${hostedWidgetIds.size} Android widget(s) hosted",
                        icon = Icons.Rounded.Add,
                        position = BentoPos.MIDDLE,
                        onClick = onAddAndroidWidget
                    )
                    BentoSwitchItem(
                        title = "Show built-in Music card",
                        subtitle = "Off by default (use external music app widget)",
                        checked = settings.showMusicWidget,
                        position = BentoPos.MIDDLE
                    ) { onUpdateSettings(settings.copy(showMusicWidget = it)) }
                    BentoSwitchItem(
                        title = "Show built-in Quote card",
                        subtitle = "Off by default (use external note/quote widget)",
                        checked = settings.showQuoteWidget,
                        position = BentoPos.MIDDLE
                    ) { onUpdateSettings(settings.copy(showQuoteWidget = it)) }
                    BentoSwitchItem(
                        title = "Auto-add newly installed apps",
                        subtitle = "Live BroadcastReceiver syncs installs & removals",
                        checked = settings.autoAddNewApps,
                        position = BentoPos.BOTTOM
                    ) { onUpdateSettings(settings.copy(autoAddNewApps = it)) }
                    BentoSwitchItem("Hide status bar", "Edge-to-edge full screen", settings.hideStatusBar, BentoPos.BOTTOM) {
                        onUpdateSettings(settings.copy(hideStatusBar = it))
                    }
                }
                if (hostedWidgetIds.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    hostedWidgetIds.forEach { wid ->
                        BentoCardSurface(BentoPos.SINGLE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Widget #$wid", color = Color.White)
                                TextButton(onClick = { onRemoveAndroidWidget(wid) }) {
                                    Text("Remove", color = Color(0xFFFF8A80))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                BentoSectionHeader(Icons.Rounded.Backup, "Backup & restore")
                BentoCardSurface(BentoPos.SINGLE) {
                    var statusText by remember { mutableStateOf("") }
                    var importInput by remember { mutableStateOf("") }
                    Column {
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(onExportJson()))
                                statusText = "Backup JSON copied!"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Copy Backup JSON") }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = importInput,
                            onValueChange = { importInput = it },
                            label = { Text("Paste Backup JSON") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 4
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { statusText = if (onImportJson(importInput)) "Restored!" else "Invalid JSON." },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Restore") }
                        if (statusText.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(statusText, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private enum class BentoPos { TOP, MIDDLE, BOTTOM, SINGLE }

private fun bentoShape(pos: BentoPos): RoundedCornerShape = when (pos) {
    BentoPos.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    BentoPos.MIDDLE -> RoundedCornerShape(6.dp)
    BentoPos.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    BentoPos.SINGLE -> RoundedCornerShape(24.dp)
}

@Composable
private fun BentoSectionHeader(icon: ImageVector, title: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp, start = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BentoGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
}

@Composable
private fun BentoCardSurface(pos: BentoPos, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bentoShape(pos))
            .background(Color(0xFF111216))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        content()
    }
}

@Composable
private fun BentoSwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    position: BentoPos,
    onCheckedChange: (Boolean) -> Unit
) {
    BentoCardSurface(position) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                Text(title, color = Color.White, fontSize = 15.5.sp)
                Text(subtitle, color = Color(0xFF9A9AA0), fontSize = 12.5.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = if (checked) {
                    { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(14.dp)) }
                } else null
            )
        }
    }
}

@Composable
private fun BentoActionItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    position: BentoPos,
    onClick: () -> Unit
) {
    BentoCardSurface(position) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.5.sp)
                Text(subtitle, color = Color(0xFF9A9AA0), fontSize = 12.5.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF7A7A82))
        }
    }
}

@Composable
private fun BentoSliderItem(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    valueText: String,
    position: BentoPos,
    onChange: (Float) -> Unit
) {
    var widthPx by remember { mutableStateOf(1f) }
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)

    BentoCardSurface(position) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 15.5.sp)
                    Text(valueText, color = Color(0xFF9A9AA0), fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(0.28f), RoundedCornerShape(16.dp))
                        .clickable { onChange(defaultValue) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text("Default", color = Color.White.copy(0.85f), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(range) {
                        detectTapGestures { offset ->
                            val f = (offset.x / widthPx).coerceIn(0f, 1f)
                            onChange(range.start + f * (range.endInclusive - range.start))
                        }
                    }
                    .pointerInput(range) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val f = (change.position.x / widthPx).coerceIn(0f, 1f)
                            onChange(range.start + f * (range.endInclusive - range.start))
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF3E3F44))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.92f))
                    )
                }
            }
        }
    }
}

@Composable
private fun PackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 15.sp)
    }
}

@Composable
private fun GesturePicker(title: String, current: GestureAction, onSelect: (GestureAction) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GestureAction.entries.forEach { action ->
                FilterChip(
                    selected = current == action,
                    onClick = { onSelect(action) },
                    label = { Text(action.label) }
                )
            }
        }
    }
}
