package com.devpratyush.liquidlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import com.devpratyush.liquidlauncher.data.AppEntry
import com.devpratyush.liquidlauncher.data.AppOverride
import com.devpratyush.liquidlauncher.data.CustomCategory
import com.devpratyush.liquidlauncher.data.FolderData
import com.devpratyush.liquidlauncher.data.LauncherSettings
import com.devpratyush.liquidlauncher.utils.SystemBridge
import kotlin.math.roundToInt

val CUSTOM_CATEGORY_ICONS: List<Pair<String, ImageVector>> = listOf(
    "star" to Icons.Rounded.Star,
    "favorite" to Icons.Rounded.Favorite,
    "bolt" to Icons.Rounded.Bolt,
    "code" to Icons.Rounded.Code,
    "school" to Icons.Rounded.School,
    "work" to Icons.Rounded.Work,
    "music" to Icons.Rounded.MusicNote,
    "camera" to Icons.Rounded.PhotoCamera,
    "wallet" to Icons.Rounded.AccountBalanceWallet,
    "travel" to Icons.Rounded.DirectionsCar,
    "health" to Icons.Rounded.FitnessCenter,
    "folder" to Icons.Rounded.Folder
)

fun customCategoryIcon(iconKey: String): ImageVector {
    return CUSTOM_CATEGORY_ICONS.firstOrNull { it.first == iconKey }?.second ?: Icons.Rounded.Folder
}

private val FOLDER_SIZE_PRESETS = listOf(
    1 to 1,
    2 to 1,
    3 to 1,
    2 to 2,
    3 to 2,
    3 to 3
)

/**
 * Resizable Home Screen Folder matching 3996.png & 3995.png:
 * - 1x1 ("Root"): rounded square glass tile with 2x2 mini icon preview
 * - 2x1 / 3x1 ("Food" / "Audio"): horizontal pill capsule with direct-launch icons
 * - 2x2 / 3x2 / 3x3 ("Jee??"): large glass card with direct-launch icons + overflow 2x2 mini grid
 * - Diagonal resize arrow handle (Icons.Rounded.OpenInFull): drag to resize cols/rows live OR tap to cycle presets!
 * - In Edit Mode: drag body to carry folder across screens (edge auto-scrolls pager) OR use ◀/▶ quick move buttons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResizableHomeFolder(
    folder: FolderData,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    isEditMode: Boolean,
    isHiddenByMorph: Boolean,
    isDropHovered: Boolean,
    isBeingDragged: Boolean,
    pageCount: Int,
    modifier: Modifier = Modifier,
    onBoundsChanged: (Rect) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenFolder: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onResizeFolder: (cols: Int, rows: Int) -> Unit,
    onMoveToPage: (targetPage: Int) -> Unit,
    onStartFolderDrag: (Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val folderApps = remember(folder.apps, appMap) { folder.apps.mapNotNull { appMap[it] } }

    val cols = folder.spanCols.coerceIn(1, 3)
    val rows = folder.spanRows.coerceIn(1, 3)
    val isPillShape = (rows == 1 && cols >= 2 && folder.isPill)

    val unitW = 68f
    val unitH = 68f
    val cardW = when {
        cols == 1 -> 62f
        isPillShape -> if (cols == 2) 144f else 212f
        else -> (cols * unitW + (cols - 1) * 8f)
    }.dp
    val cardH = when {
        rows == 1 && cols == 1 -> 62f
        isPillShape -> 60f
        else -> (rows * unitH + (rows - 1) * 8f)
    }.dp
    val cornerDp = if (isPillShape) (cardH / 2f) else if (cols == 1 && rows == 1) settings.iconCornerRadiusDp.dp else 26.dp

    var dragAccumX by remember(folder.id) { mutableFloatStateOf(0f) }
    var dragAccumY by remember(folder.id) { mutableFloatStateOf(0f) }
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }
    val stepPx = with(density) { 56.dp.toPx() }
    val latestCols by rememberUpdatedState(cols)
    val latestRows by rememberUpdatedState(rows)
    val latestResize by rememberUpdatedState(onResizeFolder)

    Column(
        modifier = modifier
            .alpha(if (isHiddenByMorph) 0f else if (isBeingDragged) 0.28f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(cardW)
                .height(cardH)
                .onGloballyPositioned { coords ->
                    val r = Rect(coords.positionInRoot(), coords.size.toSize())
                    onBoundsChanged(r)
                    dragOrigin = r.center
                }
                .then(
                    if (isDropHovered) {
                        Modifier.border(2.2.dp, Color(0xFF8AB4F8), RoundedCornerShape(cornerDp))
                    } else if (isEditMode) {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(cornerDp))
                    } else Modifier
                )
        ) {
            // Glass folder container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlass(
                        style = settings.glassStyle,
                        cornerOverride = cornerDp,
                        alphaOverride = if (isDropHovered) 0.34f else if (cols >= 2 || rows >= 2) settings.folderBgOpacity.coerceIn(0.08f, 0.72f) else settings.iconGlassOpacity
                    )
                    .then(
                        if (isEditMode) {
                            Modifier.pointerInput(folder.id) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onStartFolderDrag(dragOrigin)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        onFolderDragDelta(amount)
                                    },
                                    onDragEnd = { onFolderDragEnd() },
                                    onDragCancel = { onFolderDragEnd() }
                                )
                            }
                        } else if (settings.folderCoverMode && folderApps.isNotEmpty()) {
                            Modifier
                                .pointerInput(folder.id) {
                                    var dy = 0f
                                    detectVerticalDragGestures(
                                        onDragEnd = { dy = 0f },
                                        onDragCancel = { dy = 0f }
                                    ) { _, amount ->
                                        dy += amount
                                        if (dy < -32f) {
                                            dy = 0f
                                            onOpenFolder()
                                        }
                                    }
                                }
                                .combinedClickable(
                                    onClick = { onLaunchApp(folderApps.first()) },
                                    onLongClick = onOpenFolder
                                )
                        } else {
                            Modifier.combinedClickable(
                                onClick = onOpenFolder,
                                onLongClick = onEditFolder
                            )
                        }
                    )
                    .padding(horizontal = if (isPillShape) 10.dp else if (cols == 1 && rows == 1) 7.dp else 10.dp, vertical = if (isPillShape) 6.dp else 10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (settings.folderCoverMode && !isEditMode && folderApps.isNotEmpty() && cols == 1 && rows == 1) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassAppIcon(app = folderApps.first(), settings = settings, sizeOverride = 48f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8AB4F8))
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                } else when {
                    // 1×1 Compact Folder ("Root" style in 3996.png)
                    cols == 1 && rows == 1 -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            for (r in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    for (c in 0..1) {
                                        val app = folderApps.getOrNull(r * 2 + c)
                                        if (app != null) {
                                            GlassAppIcon(app = app, settings = settings, sizeOverride = 20f)
                                        } else {
                                            Spacer(Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2×1 or 3×1 Horizontal Pill Folder ("Food" / "Audio" style in 3996.png & 3995.png)
                    isPillShape -> {
                        val capacity = if (cols == 2) 3 else 4
                        val showOverflow = folderApps.size > capacity
                        val directCount = if (showOverflow) capacity - 1 else capacity
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            folderApps.take(directCount).forEach { app ->
                                Box(
                                    modifier = Modifier.clickable(enabled = !isEditMode) { onLaunchApp(app) }
                                ) {
                                    GlassAppIcon(app = app, settings = settings, sizeOverride = 34f)
                                }
                            }
                            if (showOverflow) {
                                MiniOverflowCluster(
                                    apps = folderApps.drop(directCount).take(4),
                                    settings = settings,
                                    clusterSizeDp = 34f,
                                    onClick = { if (!isEditMode) onOpenFolder() }
                                )
                            }
                        }
                    }

                    // 2×2 / 3×2 / 3×3 / 1×2 / 1×3 Large Resizable Folder ("Jee??" style in 3996.png)
                    else -> {
                        val totalSlots = cols * rows
                        val showOverflow = folderApps.size > totalSlots
                        val directCount = if (showOverflow) totalSlots - 1 else totalSlots
                        val iconSize = when {
                            cols >= 3 && rows >= 3 -> 48f
                            cols >= 2 && rows >= 2 -> 48f
                            else -> 40f
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (c in 0 until cols) {
                                        val slotIndex = r * cols + c
                                        if (showOverflow && slotIndex == totalSlots - 1) {
                                            MiniOverflowCluster(
                                                apps = folderApps.drop(directCount).take(4),
                                                settings = settings,
                                                clusterSizeDp = iconSize,
                                                onClick = { if (!isEditMode) onOpenFolder() }
                                            )
                                        } else {
                                            val app = folderApps.getOrNull(slotIndex)
                                            if (app != null) {
                                                Box(
                                                    modifier = Modifier.clickable(enabled = !isEditMode) { onLaunchApp(app) }
                                                ) {
                                                    GlassAppIcon(app = app, settings = settings, sizeOverride = iconSize)
                                                }
                                            } else {
                                                Spacer(Modifier.size(iconSize.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // "Drop to add" pill overlay while dragging an icon over this folder
            if (isDropHovered) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-12).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF4C8DF6))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Add to ${folder.title}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            // Edit Mode controls on folder:
            // Top-left: Quick Size Label & Edit/Delete buttons
            if (isEditMode) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-4).dp, y = (-12).dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE8161922))
                        .border(0.6.dp, Color.White.copy(0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = folder.sizeLabel,
                        color = Color(0xFFB3D1FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (folder.page > 0) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            "Move to previous screen",
                            tint = Color.White,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onMoveToPage(folder.page - 1) }
                        )
                    }
                    if (folder.page < 4) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            "Move to next screen",
                            tint = Color.White,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onMoveToPage((folder.page + 1).coerceAtMost(4)) }
                        )
                    }
                    Icon(
                        Icons.Rounded.Edit,
                        "Edit folder",
                        tint = Color.White,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onEditFolder() }
                    )
                    Icon(
                        Icons.Rounded.Close,
                        "Delete folder",
                        tint = Color(0xFFFF8A80),
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onDeleteFolder() }
                    )
                }

                // Bottom-right: RESIZABLE ARROW ICON HANDLE (drag diagonally to resize OR tap to cycle!)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 8.dp, y = 8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4C8DF6))
                        .border(1.5.dp, Color.White, CircleShape)
                        .clickable {
                            val idx = FOLDER_SIZE_PRESETS.indexOfFirst { it.first == cols && it.second == rows }
                            val next = FOLDER_SIZE_PRESETS[(idx + 1) % FOLDER_SIZE_PRESETS.size]
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResizeFolder(next.first, next.second)
                        }
                        .pointerInput(folder.id) {
                            detectDragGestures(
                                onDragStart = {
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragAccumX += amount.x
                                    dragAccumY += amount.y
                                    var targetCols = latestCols
                                    var targetRows = latestRows
                                    if (dragAccumX > stepPx && targetCols < 3) {
                                        targetCols++
                                        dragAccumX = 0f
                                    } else if (dragAccumX < -stepPx && targetCols > 1) {
                                        targetCols--
                                        dragAccumX = 0f
                                    }
                                    if (dragAccumY > stepPx && targetRows < 3) {
                                        targetRows++
                                        dragAccumY = 0f
                                    } else if (dragAccumY < -stepPx && targetRows > 1) {
                                        targetRows--
                                        dragAccumY = 0f
                                    }
                                    if (targetCols != latestCols || targetRows != latestRows) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestResize(targetCols, targetRows)
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Resize folder",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (settings.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = folder.title,
                color = Color.White.copy(0.95f),
                fontSize = settings.labelSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniOverflowCluster(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    clusterSizeDp: Float,
    onClick: () -> Unit
) {
    val miniSize = (clusterSizeDp * 0.44f).coerceAtLeast(13f)
    Box(
        modifier = Modifier
            .size(clusterSizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0..1) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0..1) {
                        val a = apps.getOrNull(r * 2 + c)
                        if (a != null) {
                            GlassAppIcon(app = a, settings = settings, sizeOverride = miniSize)
                        } else {
                            Spacer(Modifier.size(miniSize.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateEditFolderDialog(
    initialFolder: FolderData?,
    isNew: Boolean = (initialFolder == null),
    defaultPage: Int,
    pageCount: Int,
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    onSave: (FolderData) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var title by remember(initialFolder) { mutableStateOf(initialFolder?.title ?: "Folder") }
    var page by remember(initialFolder) { mutableIntStateOf(initialFolder?.page ?: defaultPage) }
    var spanCols by remember(initialFolder) { mutableIntStateOf(initialFolder?.spanCols ?: 2) }
    var spanRows by remember(initialFolder) { mutableIntStateOf(initialFolder?.spanRows ?: 1) }
    var isPill by remember(initialFolder) { mutableStateOf(initialFolder?.isPill ?: true) }
    val selected = remember(initialFolder) {
        mutableStateListOf(*(initialFolder?.apps ?: emptyList()).toTypedArray())
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.95f)
                .padding(18.dp)
        ) {
            Text(
                text = if (isNew) "Add Folder" else "Edit Folder",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Folder name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Text("Size", color = Color.White.copy(0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FOLDER_SIZE_PRESETS.forEach { (c, r) ->
                    FilterChip(
                        selected = (spanCols == c && spanRows == r),
                        onClick = {
                            spanCols = c
                            spanRows = r
                            isPill = (r == 1 && c >= 2)
                        },
                        label = { Text("${c}×${r}") }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("Home screen page", color = Color.White.copy(0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val maxChoices = (pageCount + 1).coerceAtMost(5)
                repeat(maxChoices) { p ->
                    FilterChip(
                        selected = page == p,
                        onClick = { page = p },
                        label = { Text("Page ${p + 1}") }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Apps (${selected.size} selected)",
                color = Color.White.copy(0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allApps, key = { it.componentKey }) { app ->
                    val isIn = app.componentKey in selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isIn) Color(0xFF4C8DF6).copy(alpha = 0.36f) else Color.Transparent)
                            .border(
                                width = if (isIn) 1.dp else 0.dp,
                                color = if (isIn) Color(0xFF8AB4F8) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (isIn) selected.remove(app.componentKey) else selected.add(app.componentKey)
                            }
                            .padding(6.dp)
                    ) {
                        GlassAppIcon(app = app, settings = settings, sizeOverride = 38f)
                        Spacer(Modifier.height(3.dp))
                        Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = Color(0xFFFF8A80))
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val id = initialFolder?.id ?: "folder_${System.currentTimeMillis()}"
                            onSave(
                                FolderData(
                                    id = id,
                                    title = title.trim().ifBlank { "Folder" },
                                    apps = selected.toList(),
                                    isPill = isPill,
                                    page = page,
                                    spanCols = spanCols,
                                    spanRows = spanRows
                                )
                            )
                        }
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun CreateEditCategoryDialog(
    initialCategory: CustomCategory?,
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    onSave: (CustomCategory) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var title by remember(initialCategory) { mutableStateOf(initialCategory?.title ?: "") }
    var iconKey by remember(initialCategory) { mutableStateOf(initialCategory?.iconKey ?: "star") }
    val selected = remember(initialCategory) {
        mutableStateListOf(*(initialCategory?.apps ?: emptyList()).toTypedArray())
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.95f)
                .padding(18.dp)
        ) {
            Text(
                text = if (initialCategory == null) "Add Category" else "Edit Category",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Category name (e.g. Study, Root)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Text("Icon", color = Color.White.copy(0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CUSTOM_CATEGORY_ICONS.forEach { (key, vec) ->
                    val chosen = key == iconKey
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (chosen) Color(0xFF4C8DF6) else Color.White.copy(0.12f))
                            .border(
                                width = if (chosen) 1.5.dp else 0.6.dp,
                                color = if (chosen) Color.White else Color.White.copy(0.24f),
                                shape = CircleShape
                            )
                            .clickable { iconKey = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(vec, key, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Apps in category (${selected.size})",
                color = Color.White.copy(0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allApps, key = { it.componentKey }) { app ->
                    val isIn = app.componentKey in selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isIn) Color(0xFF4C8DF6).copy(alpha = 0.36f) else Color.Transparent)
                            .border(
                                width = if (isIn) 1.dp else 0.dp,
                                color = if (isIn) Color(0xFF8AB4F8) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (isIn) selected.remove(app.componentKey) else selected.add(app.componentKey)
                            }
                            .padding(6.dp)
                    ) {
                        GlassAppIcon(app = app, settings = settings, sizeOverride = 38f)
                        Spacer(Modifier.height(3.dp))
                        Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = Color(0xFFFF8A80))
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = title.trim().isNotEmpty(),
                        onClick = {
                            val id = initialCategory?.id ?: "cat_${System.currentTimeMillis()}"
                            onSave(
                                CustomCategory(
                                    id = id,
                                    title = title.trim(),
                                    iconKey = iconKey,
                                    apps = selected.toList()
                                )
                            )
                        }
                    ) { Text("Save") }
                }
            }
        }
    }
}


@Composable
fun EditAppOverrideDialog(
    app: AppEntry,
    existing: AppOverride?,
    allApps: List<AppEntry>,
    onSave: (AppOverride) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var customLabel by remember(app.componentKey) { mutableStateOf(existing?.customLabel ?: app.label) }
    var hideBadge by remember(app.componentKey) { mutableStateOf(existing?.hideBadge ?: false) }
    var swipeUpPkg by remember(app.componentKey) { mutableStateOf(existing?.swipeUpPackage ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.95f)
                .padding(18.dp)
        ) {
            Text("Edit app", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = customLabel,
                onValueChange = { customLabel = it },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hide notification dot", color = Color.White, fontSize = 14.5.sp)
                Switch(checked = hideBadge, onCheckedChange = { hideBadge = it })
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Swipe-up shortcut app (optional)",
                color = Color.White.copy(0.76f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = swipeUpPkg.isEmpty(),
                    onClick = { swipeUpPkg = "" },
                    label = { Text("None") }
                )
                allApps.take(24).forEach { target ->
                    FilterChip(
                        selected = swipeUpPkg == target.packageName,
                        onClick = { swipeUpPkg = target.packageName },
                        label = { Text(target.label, maxLines = 1) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onReset) { Text("Reset", color = Color(0xFFFFB4AB)) }
                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
                    Spacer(Modifier.width(6.dp))
                    Button(onClick = {
                        val trimmed = customLabel.trim()
                        val storeLabel = if (trimmed == app.label) "" else trimmed
                        onSave(
                            AppOverride(
                                componentKey = app.componentKey,
                                customLabel = storeLabel,
                                hideBadge = hideBadge,
                                swipeUpPackage = swipeUpPkg
                            )
                        )
                    }) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun AppVaultPinDialog(
    existingHash: String,
    onUnlocked: () -> Unit,
    onSetNewPinHash: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isSettingUp = existingHash.isEmpty()
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.95f)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Lock, null, tint = Color(0xFF8AB4F8), modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isSettingUp) "Set App Vault PIN" else "Unlock App Vault",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isSettingUp) "Choose a 4+ digit PIN to protect hidden apps" else "Enter your PIN to access hidden apps",
                color = Color.White.copy(0.68f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { pin = it; errorMsg = "" } },
                label = { Text("PIN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(errorMsg, color = Color(0xFFFF8A80), fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    if (isSettingUp) {
                        if (pin.length < 4) {
                            errorMsg = "Enter at least 4 digits"
                        } else {
                            onSetNewPinHash(SystemBridge.sha256(pin))
                            onUnlocked()
                        }
                    } else {
                        if (SystemBridge.sha256(pin) == existingHash) {
                            onUnlocked()
                        } else {
                            errorMsg = "Incorrect PIN"
                            pin = ""
                        }
                    }
                }) { Text(if (isSettingUp) "Save & Open" else "Unlock") }
            }
        }
    }
}

@Composable
fun AppVaultDialog(
    hiddenApps: List<AppEntry>,
    settings: LauncherSettings,
    onLaunch: (AppEntry) -> Unit,
    onUnhide: (AppEntry) -> Unit,
    onClearPin: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.95f)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LockOpen, null, tint = Color(0xFF8AB4F8), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("App Vault (${hiddenApps.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onClearPin) {
                    Text("Reset PIN", color = Color(0xFFFFB4AB), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (hiddenApps.isEmpty()) {
                Text(
                    "No hidden apps yet. Long-press any app and choose \"Hide app\" to store it in your Vault.",
                    color = Color.White.copy(0.68f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(hiddenApps, key = { it.componentKey }) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onLaunch(app) }
                                .padding(4.dp)
                        ) {
                            GlassAppIcon(app = app, settings = settings, sizeOverride = 44f)
                            Spacer(Modifier.height(4.dp))
                            Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Unhide",
                                color = Color(0xFF8AB4F8),
                                fontSize = 9.5.sp,
                                modifier = Modifier.clickable { onUnhide(app) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
            }
        }
    }
}
