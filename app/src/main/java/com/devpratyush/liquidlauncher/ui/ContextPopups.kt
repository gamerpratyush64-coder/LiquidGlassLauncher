package com.devpratyush.liquidlauncher.ui

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devpratyush.liquidlauncher.data.AppEntry
import com.devpratyush.liquidlauncher.data.DrawerSortMode
import com.devpratyush.liquidlauncher.data.LauncherSettings
import com.devpratyush.liquidlauncher.glass.LocalGlassBackdrop
import com.devpratyush.liquidlauncher.glass.PresetWallpaperGenerator
import kotlin.math.roundToInt

data class LoadedShortcut(
    val id: String,
    val label: String,
    val pkg: String,
    val icon: ImageBitmap?,
    val info: ShortcutInfo
)

fun queryAppShortcuts(context: Context, packageName: String): List<LoadedShortcut> = runCatching {
    val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
    if (!la.hasShortcutHostPermission()) return emptyList()
    val query = LauncherApps.ShortcutQuery()
        .setPackage(packageName)
        .setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
        )
    val shortcuts = la.getShortcuts(query, Process.myUserHandle()) ?: return emptyList()
    shortcuts.take(4).map { sc ->
        val d: Drawable? = runCatching { la.getShortcutIconDrawable(sc, 160) }.getOrNull()
        val bmp = d?.let { drawableToShortBitmap(it, 72)?.asImageBitmap() }
        LoadedShortcut(
            id = sc.id,
            label = (sc.shortLabel ?: sc.longLabel ?: "Shortcut").toString(),
            pkg = sc.`package`,
            icon = bmp,
            info = sc
        )
    }
}.getOrDefault(emptyList())

private fun drawableToShortBitmap(d: Drawable, size: Int): android.graphics.Bitmap? = runCatching {
    val b = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    d.setBounds(0, 0, size, size)
    d.draw(c)
    b
}.getOrNull()

fun openAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}

fun uninstallApp(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE).apply {
        data = Uri.fromParts("package", packageName, null)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}

fun launchShortcut(context: Context, shortcut: LoadedShortcut) {
    runCatching {
        val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
        la.startShortcut(shortcut.pkg, shortcut.id, null, null, Process.myUserHandle())
    }
}

@Composable
fun IconContextMenuPopup(
    app: AppEntry,
    anchorRect: Rect?,
    isInDock: Boolean,
    settings: LauncherSettings,
    onEditLayout: (() -> Unit)? = null,
    onEditApp: (() -> Unit)? = null,
    onKillApp: (() -> Unit)? = null,
    onOpenWidgets: () -> Unit,
    onToggleDock: () -> Unit,
    onHideApp: () -> Unit,
    onRemoveFromFolder: (() -> Unit)? = null,
    onReplaceSlot: (() -> Unit)? = null,
    onAddToHome: (() -> Unit)? = null,
    onAddToFolder: (() -> Unit)? = null,
    onMoveToNextPage: (() -> Unit)? = null,
    onMoveToPrevPage: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val screenWPx = with(density) { cfg.screenWidthDp.dp.toPx() }
    val screenHPx = with(density) { cfg.screenHeightDp.dp.toPx() }

    val shortcuts = remember(app.packageName) { queryAppShortcuts(context, app.packageName) }

    val scaleAnim = remember { Animatable(0.86f) }
    LaunchedEffect(app.componentKey) {
        scaleAnim.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
    }

    val extraRows = (if (onEditLayout != null) 1 else 0) +
        (if (onEditApp != null) 1 else 0) +
        (if (onKillApp != null) 1 else 0) +
        (if (onReplaceSlot != null) 1 else 0) +
        (if (onAddToHome != null) 1 else 0) +
        (if (onAddToFolder != null) 1 else 0) +
        (if (onMoveToNextPage != null || onMoveToPrevPage != null) 1 else 0) +
        (if (onRemoveFromFolder != null || isInDock) 1 else 0)
    val menuWidthDp = 236.dp
    val menuWidthPx = with(density) { menuWidthDp.toPx() }
    val estimatedHeightPx = with(density) {
        (158 + extraRows * 46 + (if (shortcuts.isNotEmpty()) shortcuts.size * 50 + 16 else 0)).dp.toPx()
    }
    val padPx = with(density) { 14.dp.toPx() }

    val anchor = anchorRect ?: Rect(
        left = (screenWPx - 100f) / 2f,
        top = screenHPx * 0.35f,
        right = (screenWPx + 100f) / 2f,
        bottom = screenHPx * 0.35f + 100f
    )

    val posX = anchor.left.coerceIn(padPx, (screenWPx - menuWidthPx - padPx).coerceAtLeast(padPx))
    val openAbove = (anchor.bottom + estimatedHeightPx + padPx > screenHPx)
    val minY = with(density) { 48.dp.toPx() }
    val maxY = (screenHPx - estimatedHeightPx - padPx).coerceAtLeast(minY)
    val posY = if (openAbove) {
        (anchor.top - estimatedHeightPx - with(density) { 10.dp.toPx() }).coerceIn(minY, maxY)
    } else {
        (anchor.bottom + with(density) { 10.dp.toPx() }).coerceIn(minY, maxY)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Column(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .width(menuWidthDp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = scaleAnim.value.coerceIn(0f, 1f)
                },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Card 1: Quick Action Glass Pill Bar (App Info | Pin/Unpin Dock | Uninstall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .popupGlassSurface(cornerRadius = 25.dp, fillAlpha = 0.88f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickIconButton(Icons.Rounded.Info, "App Info") {
                    onDismiss()
                    openAppInfo(context, app.packageName)
                }
                QuickIconButton(
                    if (isInDock) Icons.Rounded.BookmarkRemove else Icons.Rounded.PushPin,
                    if (isInDock) "Unpin" else "Pin to dock"
                ) {
                    onToggleDock()
                    onDismiss()
                }
                QuickIconButton(Icons.Rounded.DeleteOutline, "Uninstall") {
                    onDismiss()
                    uninstallApp(context, app.packageName)
                }
            }

            // Card 2: Move / Widgets / Replace / Hide / Remove
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .popupGlassSurface(cornerRadius = 24.dp, fillAlpha = 0.88f)
                    .padding(vertical = 4.dp)
            ) {
                if (onEditApp != null) {
                    MenuActionRow(Icons.Rounded.Edit, "Edit app") {
                        onDismiss()
                        onEditApp()
                    }
                    GlassHairlineDivider()
                }
                if (onKillApp != null) {
                    MenuActionRow(Icons.Rounded.PowerSettingsNew, "Force stop") {
                        onDismiss()
                        onKillApp()
                    }
                    GlassHairlineDivider()
                }
                if (onEditLayout != null) {
                    MenuActionRow(Icons.Rounded.OpenWith, "Edit layout") {
                        onDismiss()
                        onEditLayout()
                    }
                    GlassHairlineDivider()
                }
                if (onReplaceSlot != null) {
                    MenuActionRow(Icons.Rounded.SwapHoriz, "Change app") {
                        onDismiss()
                        onReplaceSlot()
                    }
                    GlassHairlineDivider()
                }
                if (onAddToHome != null) {
                    MenuActionRow(Icons.Rounded.AddToHomeScreen, "Add to Home") {
                        onDismiss()
                        onAddToHome()
                    }
                    GlassHairlineDivider()
                }
                if (onAddToFolder != null) {
                    MenuActionRow(Icons.Rounded.CreateNewFolder, "Add to folder") {
                        onDismiss()
                        onAddToFolder()
                    }
                    GlassHairlineDivider()
                }
                if (onMoveToNextPage != null) {
                    MenuActionRow(Icons.Rounded.DriveFileMove, "Next page") {
                        onDismiss()
                        onMoveToNextPage()
                    }
                    GlassHairlineDivider()
                }
                if (onMoveToPrevPage != null) {
                    MenuActionRow(Icons.Rounded.ChevronLeft, "Previous page") {
                        onDismiss()
                        onMoveToPrevPage()
                    }
                    GlassHairlineDivider()
                }
                MenuActionRow(Icons.Rounded.Widgets, "Widgets") {
                    onDismiss()
                    onOpenWidgets()
                }
                GlassHairlineDivider()
                MenuActionRow(Icons.Rounded.VisibilityOff, "Hide app") {
                    onHideApp()
                    onDismiss()
                }
                if (onRemoveFromFolder != null) {
                    GlassHairlineDivider()
                    MenuActionRow(Icons.Rounded.Close, "Remove from folder") {
                        onRemoveFromFolder()
                        onDismiss()
                    }
                } else if (isInDock) {
                    GlassHairlineDivider()
                    MenuActionRow(Icons.Rounded.Close, "Remove from dock") {
                        onToggleDock()
                        onDismiss()
                    }
                }
            }

            // Card 3: Real Android App Shortcuts
            if (shortcuts.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .popupGlassSurface(cornerRadius = 24.dp, fillAlpha = 0.88f)
                        .padding(vertical = 4.dp)
                ) {
                    shortcuts.forEach { sc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    launchShortcut(context, sc)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(0.92f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sc.icon != null) {
                                    Image(bitmap = sc.icon, contentDescription = sc.label, modifier = Modifier.size(22.dp))
                                } else {
                                    Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF1F2229), modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = sc.label,
                                color = Color.White,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.85f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = Color(0xFF1B1D24), modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlankSpaceContextPopup(
    pressPoint: Offset,
    settings: LauncherSettings,
    hasCustomSpatialBg: Boolean,
    onEditLayout: () -> Unit,
    onToggleLayoutLock: () -> Unit,
    onAddFolder: () -> Unit,
    onAddHomePage: () -> Unit,
    onApplyPresetWallpaper: (PresetWallpaperGenerator.Preset) -> Unit,
    onPickGalleryWallpaper: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val backdrop = LocalGlassBackdrop.current

    val screenWPx = with(density) { cfg.screenWidthDp.dp.toPx() }
    val screenHPx = with(density) { cfg.screenHeightDp.dp.toPx() }
    val menuWidthDp = 310.dp
    val menuWidthPx = with(density) { menuWidthDp.toPx() }
    val estHeightPx = with(density) { 430.dp.toPx() }
    val padPx = with(density) { 16.dp.toPx() }

    val posX = (pressPoint.x - menuWidthPx / 2f).coerceIn(padPx, (screenWPx - menuWidthPx - padPx).coerceAtLeast(padPx))
    val minPosY = with(density) { 64.dp.toPx() }
    val maxPosY = (screenHPx - estHeightPx - with(density) { 96.dp.toPx() }).coerceAtLeast(minPosY)
    val posY = (pressPoint.y - estHeightPx * 0.45f).coerceIn(minPosY, maxPosY)

    val scaleAnim = remember { Animatable(0.88f) }
    LaunchedEffect(pressPoint) {
        scaleAnim.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
    }

    val thumbs = remember {
        PresetWallpaperGenerator.Preset.entries.map { it to PresetWallpaperGenerator.renderThumbnail(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Column(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .width(menuWidthDp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = scaleAnim.value.coerceIn(0f, 1f)
                }
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.88f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(106.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF282B33))
                        .border(1.dp, Color.White.copy(0.35f), RoundedCornerShape(18.dp))
                        .clickable {
                            onDismiss()
                            onPickGalleryWallpaper()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (backdrop.sharpBitmap != null) {
                        Image(
                            bitmap = backdrop.sharpBitmap.asImageBitmap(),
                            contentDescription = "Current wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = "Pick wallpaper",
                            tint = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.88f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Color(0xFF1A1C22), modifier = Modifier.size(18.dp))
                    }
                }

                thumbs.forEach { (preset, thumb) ->
                    Box(
                        modifier = Modifier
                            .width(66.dp)
                            .height(106.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(0.6.dp, Color.White.copy(0.24f), RoundedCornerShape(18.dp))
                            .clickable {
                                onApplyPresetWallpaper(preset)
                                onDismiss()
                            }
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

            MenuActionRow(
                if (settings.layoutLock) Icons.Rounded.Lock else Icons.Rounded.OpenWith,
                if (settings.layoutLock) "Unlock layout" else "Edit layout"
            ) {
                onDismiss()
                if (settings.layoutLock) onToggleLayoutLock() else onEditLayout()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.CreateNewFolder, "Add folder") {
                onDismiss()
                onAddFolder()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.Palette, "Wallpaper") {
                onDismiss()
                onPickGalleryWallpaper()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.Widgets, "Widgets") {
                onDismiss()
                onOpenWidgets()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.AddToHomeScreen, "Add home page") {
                onDismiss()
                onAddHomePage()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.Apps, "App drawer") {
                onDismiss()
                onOpenAppDrawer()
            }
            GlassHairlineDivider()
            MenuActionRow(Icons.Rounded.Settings, "Settings") {
                onDismiss()
                onOpenSettings()
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun VerticalSortPickerPopup(
    currentMode: DrawerSortMode,
    settings: LauncherSettings,
    onSelectMode: (DrawerSortMode) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val scaleAnim = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        scaleAnim.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle dim scrim so underlying drawer apps never compete with sort menu text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .width(276.dp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = scaleAnim.value.coerceIn(0f, 1f)
                }
                .popupGlassSurface(cornerRadius = 26.dp, fillAlpha = 0.92f)
                .padding(vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Sort, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Sort apps",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(4.dp))
            GlassHairlineDivider()

            DrawerSortMode.entries.forEachIndexed { idx, mode ->
                val isSelected = mode == currentMode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .clickable {
                            onSelectMode(mode)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = sortModeIcon(mode),
                        contentDescription = null,
                        tint = if (isSelected) Color(0xFFB3D1FF) else Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = mode.subtitle,
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color(0xFFB3D1FF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < DrawerSortMode.entries.lastIndex) {
                    GlassHairlineDivider()
                }
            }
        }
    }
}

private fun sortModeIcon(mode: DrawerSortMode): ImageVector = when (mode) {
    DrawerSortMode.SMART_GROUPS -> Icons.Rounded.ViewAgenda
    DrawerSortMode.AZ -> Icons.Rounded.SortByAlpha
    DrawerSortMode.ZA -> Icons.Rounded.SwapVert
    DrawerSortMode.CATEGORY -> Icons.Rounded.Category
    DrawerSortMode.RECENTLY_UPDATED -> Icons.Rounded.Update
    DrawerSortMode.NEWEST_INSTALLED -> Icons.Rounded.NewReleases
}

@Composable
fun AppPageOptionsPopup(
    settings: LauncherSettings,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onOpenSortMenu: () -> Unit,
    sortLabel: String,
    onAddFolder: () -> Unit,
    onAddCategory: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAllSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dark dim scrim prevents underlying drawer grid icons from bleeding through!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .popupGlassSurface(cornerRadius = 22.dp, fillAlpha = 0.94f)
                    .clickable {
                        onDismiss()
                        onOpenAllSettings()
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Show all settings", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.94f)
                    .padding(vertical = 14.dp, horizontal = 18.dp)
            ) {
                Text("App page", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))

                // Quick action row: Add folder & Add category (inspired by 3977.png)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable {
                                onDismiss()
                                onAddFolder()
                            }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, "Add folder", tint = Color(0xFF8AB4F8), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Add folder", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable {
                                onDismiss()
                                onAddCategory()
                            }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.LibraryAdd, "Add category", tint = Color(0xFF8AB4F8), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Add category", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                GlassHairlineDivider()
                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings(settings.copy(useSmartCategories = !settings.useSmartCategories)) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Category, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Category bar", color = Color.White, fontSize = 15.5.sp)
                    }
                    Switch(
                        checked = settings.useSmartCategories,
                        onCheckedChange = { onUpdateSettings(settings.copy(useSmartCategories = it)) }
                    )
                }

                GlassHairlineDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings(settings.copy(showVerticalIndexer = !settings.showVerticalIndexer)) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LinearScale, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Vertical A–Z sorter", color = Color.White, fontSize = 15.5.sp)
                    }
                    Switch(
                        checked = settings.showVerticalIndexer,
                        onCheckedChange = { onUpdateSettings(settings.copy(showVerticalIndexer = it)) }
                    )
                }

                GlassHairlineDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenSortMenu()
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sort, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Sorting", color = Color.White, fontSize = 15.5.sp)
                    }
                    Text(sortLabel, color = Color(0xFFB3D1FF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                }

                GlassHairlineDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings(settings.copy(hideDragHandle = !settings.hideDragHandle)) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DragHandle, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Drag handle", color = Color.White, fontSize = 15.5.sp)
                    }
                    Switch(
                        checked = !settings.hideDragHandle,
                        onCheckedChange = { onUpdateSettings(settings.copy(hideDragHandle = !it)) }
                    )
                }

                GlassHairlineDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val nextCols = if (settings.drawerColumns == 5) 4 else 5
                            onUpdateSettings(settings.copy(drawerColumns = nextCols))
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GridView, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Grid columns", color = Color.White, fontSize = 15.5.sp)
                    }
                    Text("${settings.drawerColumns} cols", color = Color(0xFFB3D1FF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                }

                GlassHairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenVault()
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("App Vault (PIN)", color = Color.White, fontSize = 15.5.sp)
                    }
                    Text("${settings.hiddenApps.size} hidden", color = Color(0xFFB3D1FF), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickIconButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MenuActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = Color.White.copy(0.92f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GlassHairlineDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}
