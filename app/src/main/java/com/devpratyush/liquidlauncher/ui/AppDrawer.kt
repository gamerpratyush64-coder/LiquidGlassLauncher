package com.devpratyush.liquidlauncher.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.devpratyush.liquidlauncher.data.AppCategory
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import com.devpratyush.liquidlauncher.data.AppEntry
import com.devpratyush.liquidlauncher.data.AppOverride
import com.devpratyush.liquidlauncher.data.BadgeStyle
import com.devpratyush.liquidlauncher.data.IconShapePreset
import com.devpratyush.liquidlauncher.data.CustomCategory
import com.devpratyush.liquidlauncher.data.DrawerSortMode
import com.devpratyush.liquidlauncher.data.LauncherSettings
import kotlinx.coroutines.launch

val LocalBadgeCounts = compositionLocalOf<Map<String, Int>> { emptyMap() }
val LocalAppOverrides = compositionLocalOf<Map<String, AppOverride>> { emptyMap() }

private enum class DrawerSnapState(val fraction: Float) {
    COMPACT(0.45f),
    DEFAULT(0.55f),
    EXPANDED(0.75f)
}

private data class CategorySection(
    val category: AppCategory,
    val apps: List<AppEntry>
)

private data class IndexMarker(
    val shortText: String,
    val bubbleText: String,
    val targetIndex: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartAppDrawerOverlay(
    apps: List<AppEntry>,
    suggestedApps: List<AppEntry>,
    badgeCounts: Map<String, Int>,
    appOverrides: Map<String, AppOverride>,
    customCategories: List<CustomCategory>,
    dockKeys: List<String>,
    settings: LauncherSettings,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    onAddToHome: (AppEntry) -> Unit,
    onAddToFolder: (AppEntry) -> Unit,
    onEditApp: (AppEntry) -> Unit,
    onKillApp: (AppEntry) -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (CustomCategory) -> Unit,
    onAddFolder: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(AppCategory.ALL) }
    var selectedCustomCategoryId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAppPageOptions by remember { mutableStateOf(false) }

    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    var menuRect by remember { mutableStateOf<Rect?>(null) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }

    var activeScrubLabel by remember { mutableStateOf<String?>(null) }
    var activeScrubFraction by remember { mutableFloatStateOf(0f) }

    val sortMode = settings.drawerSortMode
    val anyPopupOpen = (menuApp != null || showSortMenu || showAppPageOptions)

    // Smoothly fade + blur underlying drawer contents when any modal popup opens (fixes 3984.png overlapping!)
    val contentDimAlpha by animateFloatAsState(
        targetValue = if (anyPopupOpen) 0.16f else 1f,
        animationSpec = tween(150),
        label = "drawerPopupDim"
    )

    BackHandler {
        when {
            menuApp != null -> menuApp = null
            showSortMenu -> showSortMenu = false
            showAppPageOptions -> showAppPageOptions = false
            else -> onDismiss()
        }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val screenHeightPx = with(density) { screenHeightDp.toPx() }.coerceAtLeast(1f)
    val heightFraction = remember { Animatable(DrawerSnapState.DEFAULT.fraction) }

    val visibleApps = remember(apps, settings.hiddenApps) {
        apps.filterNot { it.componentKey in settings.hiddenApps }
    }

    val availableCategories = remember(visibleApps) {
        AppCategory.entries.filter { cat ->
            cat == AppCategory.ALL || visibleApps.any { it.category == cat }
        }
    }

    LaunchedEffect(availableCategories, customCategories) {
        if (selectedCustomCategoryId != null && customCategories.none { it.id == selectedCustomCategoryId }) {
            selectedCustomCategoryId = null
        }
        if (selectedCategory !in availableCategories) {
            selectedCategory = AppCategory.ALL
        }
    }

    val activeCustomCategory = remember(customCategories, selectedCustomCategoryId) {
        customCategories.firstOrNull { it.id == selectedCustomCategoryId }
    }

    val showLeftRail = settings.useSmartCategories && !settings.drawerTabsBottom && searchQuery.isBlank()
    val showBottomTabs = settings.useSmartCategories && settings.drawerTabsBottom && searchQuery.isBlank()
    val useGroupedSections = showLeftRail &&
        activeCustomCategory == null &&
        selectedCategory == AppCategory.ALL &&
        sortMode == DrawerSortMode.SMART_GROUPS

    val flatDisplayedApps = remember(visibleApps, selectedCategory, activeCustomCategory, searchQuery, sortMode, settings.useSmartCategories) {
        val base = when {
            searchQuery.isNotBlank() -> visibleApps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.category.title.contains(searchQuery, ignoreCase = true)
            }
            !settings.useSmartCategories -> visibleApps
            activeCustomCategory != null -> visibleApps.filter { it.componentKey in activeCustomCategory.apps }
            selectedCategory == AppCategory.ALL -> visibleApps
            else -> visibleApps.filter { it.category == selectedCategory }
        }
        when (sortMode) {
            DrawerSortMode.AZ -> base.sortedBy { it.label.lowercase() }
            DrawerSortMode.ZA -> base.sortedByDescending { it.label.lowercase() }
            DrawerSortMode.SMART_GROUPS,
            DrawerSortMode.CATEGORY -> base.sortedWith(
                compareBy<AppEntry> { it.category.ordinal }.thenBy { it.label.lowercase() }
            )
            DrawerSortMode.RECENTLY_UPDATED -> base.sortedWith(
                compareByDescending<AppEntry> { it.lastUpdateTime }.thenBy { it.label.lowercase() }
            )
            DrawerSortMode.NEWEST_INSTALLED -> base.sortedWith(
                compareByDescending<AppEntry> { it.firstInstallTime }.thenBy { it.label.lowercase() }
            )
        }
    }

    val groupedSections = remember(visibleApps, useGroupedSections) {
        if (!useGroupedSections) {
            emptyList()
        } else {
            AppCategory.entries
                .filter { it != AppCategory.ALL }
                .mapNotNull { cat ->
                    val list = visibleApps
                        .filter { it.category == cat }
                        .sortedBy { it.label.lowercase() }
                    if (list.isEmpty()) null else CategorySection(cat, list)
                }
        }
    }

    val indexMarkers = remember(useGroupedSections, groupedSections, flatDisplayedApps, sortMode, searchQuery, selectedCategory) {
        if (searchQuery.isNotBlank()) {
            emptyList()
        } else if (useGroupedSections) {
            val markers = ArrayList<IndexMarker>()
            var cursor = 0
            groupedSections.forEach { sec ->
                markers.add(
                    IndexMarker(
                        shortText = sec.category.title.take(1).uppercase(),
                        bubbleText = sec.category.title,
                        targetIndex = cursor
                    )
                )
                cursor += 1 + sec.apps.size
            }
            markers
        } else when (sortMode) {
            DrawerSortMode.AZ, DrawerSortMode.ZA -> {
                val seen = LinkedHashSet<String>()
                val markers = ArrayList<IndexMarker>()
                flatDisplayedApps.forEachIndexed { idx, app ->
                    val first = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
                    val key = if (first in 'A'..'Z') first.toString() else "#"
                    if (seen.add(key)) {
                        markers.add(IndexMarker(shortText = key, bubbleText = key, targetIndex = idx))
                    }
                }
                markers
            }
            DrawerSortMode.CATEGORY, DrawerSortMode.SMART_GROUPS -> {
                if (selectedCategory != AppCategory.ALL) {
                    val seen = LinkedHashSet<String>()
                    val markers = ArrayList<IndexMarker>()
                    flatDisplayedApps.forEachIndexed { idx, app ->
                        val first = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
                        val key = if (first in 'A'..'Z') first.toString() else "#"
                        if (seen.add(key)) {
                            markers.add(IndexMarker(shortText = key, bubbleText = key, targetIndex = idx))
                        }
                    }
                    markers
                } else {
                    val seen = LinkedHashSet<AppCategory>()
                    val markers = ArrayList<IndexMarker>()
                    flatDisplayedApps.forEachIndexed { idx, app ->
                        if (seen.add(app.category)) {
                            markers.add(
                                IndexMarker(
                                    shortText = app.category.title.take(1).uppercase(),
                                    bubbleText = app.category.title,
                                    targetIndex = idx
                                )
                            )
                        }
                    }
                    markers
                }
            }
            DrawerSortMode.RECENTLY_UPDATED, DrawerSortMode.NEWEST_INSTALLED -> {
                if (flatDisplayedApps.size > 12) {
                    val mid = flatDisplayedApps.size / 2
                    val end = (flatDisplayedApps.size - 1).coerceAtLeast(0)
                    listOf(
                        IndexMarker("↑", "Newest", 0),
                        IndexMarker("•", "Middle", mid),
                        IndexMarker("↓", "Oldest", end)
                    )
                } else emptyList()
            }
        }
    }

    val showRightRail = settings.showVerticalIndexer && indexMarkers.size >= 2

    val totalDisplayedCount = if (useGroupedSections) {
        groupedSections.sumOf { it.apps.size }
    } else {
        flatDisplayedApps.size
    }

    val headerTitle = when {
        searchQuery.isNotBlank() -> "Search"
        activeCustomCategory != null -> activeCustomCategory.title
        showLeftRail -> selectedCategory.title
        else -> "All Apps"
    }

    val drawerIconSize = when {
        showLeftRail && settings.drawerColumns >= 5 -> settings.iconSizeDp.coerceAtMost(45f)
        showRightRail && showLeftRail -> settings.iconSizeDp.coerceAtMost(48f)
        else -> settings.iconSizeDp.coerceAtMost(54f)
    }

    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val sheetBgAlpha = settings.drawerOpacity.coerceIn(0.38f, 0.94f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Transparent outside click-to-dismiss layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        // Half-Screen Floating Popup Sheet with crisp dark frosted glass backing (matches 3952_2.png aesthetic)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(screenHeightDp * heightFraction.value)
                .clip(sheetShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1E2027).copy(alpha = (sheetBgAlpha * 0.92f).coerceAtMost(0.92f)),
                            Color(0xFF13151B).copy(alpha = sheetBgAlpha),
                            Color(0xFF0E1015).copy(alpha = (sheetBgAlpha + 0.08f).coerceAtMost(0.96f))
                        )
                    ),
                    shape = sheetShape
                )
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    ),
                    shape = sheetShape
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .then(
                    if (anyPopupOpen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(10.dp)
                    } else Modifier
                )
                .graphicsLayer { alpha = contentDimAlpha }
        ) {
            // Draggable Header (Compact 45% / Default 55% / Expanded 75% / Swipe down dismiss)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                val deltaFraction = -dragAmount / screenHeightPx
                                val target = (heightFraction.value + deltaFraction).coerceIn(0.18f, 0.78f)
                                scope.launch { heightFraction.snapTo(target) }
                            },
                            onDragEnd = {
                                val current = heightFraction.value
                                if (current < 0.34f) {
                                    onDismiss()
                                } else {
                                    val snapTarget = when {
                                        current < 0.50f -> DrawerSnapState.COMPACT.fraction
                                        current < 0.65f -> DrawerSnapState.DEFAULT.fraction
                                        else -> DrawerSnapState.EXPANDED.fraction
                                    }
                                    scope.launch {
                                        heightFraction.animateTo(
                                            targetValue = snapTarget,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    heightFraction.animateTo(
                                        DrawerSnapState.DEFAULT.fraction,
                                        spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        )
                    }
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = { showAppPageOptions = true }
                    )
                    .padding(top = 10.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!settings.hideDragHandle) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.38f))
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$totalDisplayedCount apps",
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 11.5.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Sort pill button
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                                .clickable { showSortMenu = true }
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SwapVert, "Sort Apps", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when (sortMode) {
                                    DrawerSortMode.SMART_GROUPS -> "Groups"
                                    DrawerSortMode.RECENTLY_UPDATED -> "Updated"
                                    DrawerSortMode.NEWEST_INSTALLED -> "Newest"
                                    else -> sortMode.label
                                },
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Options button (⋮)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.11f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable { showAppPageOptions = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MoreVert, "App page options", tint = Color.White, modifier = Modifier.size(18.dp))
                        }

                        // Settings gear button (matches 3952_2.png)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.11f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable {
                                    onDismiss()
                                    onOpenSettings()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Settings, "Launcher Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Optional Search Bar (reclaims top space when hideDrawerSearchBar is ON)
            if (!settings.hideDrawerSearchBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(Color(0xFF1E2027).copy(alpha = 0.72f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(23.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.76f), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("Search apps, settings, web...", color = Color.White.copy(alpha = 0.56f), fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { q ->
                                searchQuery = q
                                if (settings.quickLaunchSoleMatch && q.length >= 2) {
                                    val matches = visibleApps.filter { it.label.contains(q, ignoreCase = true) }
                                    if (matches.size == 1) {
                                        val target = matches.first()
                                        searchQuery = ""
                                        onDismiss()
                                        onLaunchApp(target)
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.5.sp),
                            cursorBrush = SolidColor(Color(0xFF8AB4F8)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (flatDisplayedApps.isNotEmpty()) {
                                        val first = flatDisplayedApps.first()
                                        searchQuery = ""
                                        onDismiss()
                                        onLaunchApp(first)
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                        )
                    }
                }

                // Universal Search shortcuts (Quick Settings, Play Store, Web, Contacts) while typing
                if (searchQuery.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    UniversalSearchBarRow(
                        query = searchQuery,
                        context = context,
                        onDismissDrawer = onDismiss
                    )
                }

                Spacer(Modifier.height(10.dp))
            }

            // Optional AI App Suggestions top row (based on on-device launch history)
            if (settings.showDrawerSuggestions && searchQuery.isBlank() && activeCustomCategory == null && selectedCategory == AppCategory.ALL && suggestedApps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    suggestedApps.take(settings.drawerColumns.coerceIn(4, 5)).forEach { app ->
                        DrawerAppTile(
                            app = app,
                            settings = settings,
                            badgeCount = if (appOverrides[app.componentKey]?.hideBadge == true) 0 else (badgeCounts[app.packageName] ?: 0),
                            iconSize = (drawerIconSize - 4f).coerceAtLeast(38f),
                            onBounds = { itemBounds["sug_${app.componentKey}"] = it },
                            onLaunch = {
                                onDismiss()
                                onLaunchApp(app)
                            },
                            onLongPress = {
                                menuRect = itemBounds["sug_${app.componentKey}"]
                                menuApp = app
                            }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .height(0.6.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )
            }

            // Main Body matching 3952_2.png:
            // [Left icon-only vertical glass pill category rail] | [Spacious 4-column grid] | [Optional right A-Z rail]
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (showLeftRail) {
                        Column(
                            modifier = Modifier
                                .width(54.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(27.dp))
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF2E313B).copy(alpha = 0.58f),
                                            Color(0xFF1A1C23).copy(alpha = 0.44f)
                                        )
                                    )
                                )
                                .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(27.dp))
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            availableCategories.forEach { cat ->
                                val isSelected = activeCustomCategory == null && selectedCategory == cat
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent
                                        )
                                        .clickable {
                                            selectedCustomCategoryId = null
                                            selectedCategory = cat
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            scope.launch { gridState.scrollToItem(0) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(cat),
                                        contentDescription = cat.title,
                                        tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.62f),
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            if (customCategories.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(0.8.dp)
                                        .background(Color.White.copy(alpha = 0.22f))
                                )
                            }

                            customCategories.forEach { custom ->
                                val isSelected = selectedCustomCategoryId == custom.id
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color(0xFF4C8DF6).copy(alpha = 0.50f) else Color.Transparent
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                selectedCustomCategoryId = custom.id
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                scope.launch { gridState.scrollToItem(0) }
                                            },
                                            onLongClick = { onEditCategory(custom) }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = customCategoryIcon(custom.iconKey),
                                        contentDescription = custom.title,
                                        tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Add custom category (+) button at the bottom of the vertical Smart Category rail
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                    .clickable { onAddCategory() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add category",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                    }

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(settings.drawerColumns.coerceIn(4, 5)),
                        verticalArrangement = Arrangement.spacedBy((16f * settings.drawerRowHeightMultiplier.coerceIn(0.85f, 1.4f)).dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        if (useGroupedSections) {
                            groupedSections.forEach { sec ->
                                item(
                                    key = "header_${sec.category.name}",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = categoryIcon(sec.category),
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = sec.category.title,
                                            color = Color.White.copy(alpha = 0.90f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${sec.apps.size}",
                                            color = Color.White.copy(alpha = 0.50f),
                                            fontSize = 11.sp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(0.6.dp)
                                                .background(Color.White.copy(alpha = 0.16f))
                                        )
                                    }
                                }
                                items(
                                    items = sec.apps,
                                    key = { "${sec.category.name}_${it.componentKey}" }
                                ) { app ->
                                    DrawerAppTile(
                                        app = app,
                                        settings = settings,
                                        badgeCount = if (appOverrides[app.componentKey]?.hideBadge == true) 0 else (badgeCounts[app.packageName] ?: 0),
                                        iconSize = drawerIconSize,
                                        onBounds = { itemBounds[app.componentKey] = it },
                                        onLaunch = {
                                            onDismiss()
                                            onLaunchApp(app)
                                        },
                                        onLongPress = {
                                            menuRect = itemBounds[app.componentKey]
                                            menuApp = app
                                        }
                                    )
                                }
                            }
                        } else {
                            items(
                                items = flatDisplayedApps,
                                key = { it.componentKey }
                            ) { app ->
                                DrawerAppTile(
                                    app = app,
                                    settings = settings,
                                    badgeCount = if (appOverrides[app.componentKey]?.hideBadge == true) 0 else (badgeCounts[app.packageName] ?: 0),
                                    iconSize = drawerIconSize,
                                    onBounds = { itemBounds[app.componentKey] = it },
                                    onLaunch = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onLongPress = {
                                        menuRect = itemBounds[app.componentKey]
                                        menuApp = app
                                    }
                                )
                            }
                        }
                    }

                    if (showRightRail) {
                        Spacer(Modifier.width(6.dp))
                        VerticalIndexScrubberRail(
                            markers = indexMarkers,
                            activeLabel = activeScrubLabel,
                            modifier = Modifier.width(20.dp).fillMaxHeight(),
                            onScrub = { marker, fraction ->
                                if (activeScrubLabel != marker.bubbleText) {
                                    activeScrubLabel = marker.bubbleText
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { gridState.scrollToItem(marker.targetIndex) }
                                }
                                activeScrubFraction = fraction
                            },
                            onScrubEnd = { activeScrubLabel = null }
                        )
                    }
                }

                activeScrubLabel?.let { label ->
                    BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(end = 30.dp, top = 8.dp, bottom = 16.dp)
                    ) {
                        val offsetY = ((maxHeight - 40.dp) * activeScrubFraction).coerceAtLeast(0.dp)
                        Box(
                            modifier = Modifier
                                .offset(y = offsetY)
                                .heightIn(min = 38.dp)
                                .widthIn(min = 38.dp)
                                .popupGlassSurface(cornerRadius = 19.dp, fillAlpha = 0.94f)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = if (label.length == 1) 18.sp else 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (showBottomTabs) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF232630).copy(alpha = 0.72f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableCategories.take(5).forEach { cat ->
                        val isSel = activeCustomCategory == null && selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isSel) Color.White.copy(0.22f) else Color.Transparent)
                                .clickable {
                                    selectedCustomCategoryId = null
                                    selectedCategory = cat
                                    scope.launch { gridState.scrollToItem(0) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(categoryIcon(cat), cat.title, tint = if (isSel) Color.White else Color.White.copy(0.6f), modifier = Modifier.size(20.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.12f))
                            .clickable { onAddCategory() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, "Add category", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Vertical Sort Menu Popup (high-contrast frosted, zero overlap bleed!)
        if (showSortMenu) {
            VerticalSortPickerPopup(
                currentMode = sortMode,
                settings = settings,
                onSelectMode = { mode ->
                    onUpdateSettings(settings.copy(drawerSortMode = mode))
                    scope.launch { gridState.scrollToItem(0) }
                },
                onDismiss = { showSortMenu = false }
            )
        }

        // Icon Context Menu inside App Drawer (includes Add to Home!)
        menuApp?.let { app ->
            IconContextMenuPopup(
                app = app,
                anchorRect = menuRect,
                isInDock = app.componentKey in dockKeys,
                settings = settings,
                onOpenWidgets = {
                    onDismiss()
                    onOpenWidgets()
                },
                onToggleDock = { onToggleDock(app) },
                onHideApp = { onHideApp(app) },
                onAddToHome = {
                    onAddToHome(app)
                    onDismiss()
                },
                onAddToFolder = {
                    onAddToFolder(app)
                    onDismiss()
                },
                onEditApp = { onEditApp(app) },
                onKillApp = { onKillApp(app) },
                onDismiss = { menuApp = null }
            )
        }

        // App page options popup (high-contrast frosted, zero overlap bleed!)
        if (showAppPageOptions) {
            AppPageOptionsPopup(
                settings = settings,
                onUpdateSettings = onUpdateSettings,
                onOpenSortMenu = { showSortMenu = true },
                sortLabel = sortMode.label,
                onAddFolder = {
                    onDismiss()
                    onAddFolder()
                },
                onAddCategory = {
                    onDismiss()
                    onAddCategory()
                },
                onOpenVault = {
                    onDismiss()
                    onOpenVault()
                },
                onOpenAllSettings = {
                    onDismiss()
                    onOpenSettings()
                },
                onDismiss = { showAppPageOptions = false }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppTile(
    app: AppEntry,
    settings: LauncherSettings,
    badgeCount: Int = 0,
    iconSize: Float,
    onBounds: (Rect) -> Unit,
    onLaunch: () -> Unit,
    onLongPress: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                onBounds(Rect(coords.positionInRoot(), coords.size.toSize()))
            }
            .combinedClickable(
                onClick = onLaunch,
                onLongClick = onLongPress
            )
    ) {
        GlassAppIcon(app = app, settings = settings, sizeOverride = iconSize, badgeCount = badgeCount)
        if (settings.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                color = Color.White.copy(0.95f),
                fontSize = settings.labelSizeSp.coerceAtMost(11.5f).sp,
                maxLines = if (settings.multiLineLabels) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerticalIndexScrubberRail(
    markers: List<IndexMarker>,
    activeLabel: String?,
    modifier: Modifier = Modifier,
    onScrub: (IndexMarker, Float) -> Unit,
    onScrubEnd: () -> Unit
) {
    var railHeightPx by remember { mutableFloatStateOf(1f) }
    val latestMarkers by rememberUpdatedState(markers)

    fun handleY(y: Float) {
        val list = latestMarkers
        if (list.isEmpty()) return
        val frac = (y / railHeightPx).coerceIn(0f, 1f)
        val idx = (frac * list.size).toInt().coerceIn(0, list.lastIndex)
        onScrub(list[idx], frac)
    }

    val visibleStep = if (markers.size > 16) 2 else 1

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    handleY(offset.y)
                    onScrubEnd()
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> handleY(offset.y) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        handleY(change.position.y)
                    },
                    onDragEnd = { onScrubEnd() },
                    onDragCancel = { onScrubEnd() }
                )
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        markers.forEachIndexed { idx, marker ->
            if (idx % visibleStep == 0 || idx == markers.lastIndex) {
                val isActive = activeLabel == marker.bubbleText
                Text(
                    text = marker.shortText,
                    color = if (isActive) Color(0xFFB3D1FF) else Color.White.copy(alpha = 0.72f),
                    fontSize = if (isActive) 10.5.sp else 9.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun GlassAppIcon(
    app: AppEntry,
    settings: LauncherSettings,
    sizeOverride: Float? = null,
    badgeCount: Int = -1
) {
    val liveBadges = LocalBadgeCounts.current
    val liveOverrides = LocalAppOverrides.current
    val resolvedBadge = if (badgeCount >= 0) badgeCount else {
        if (liveOverrides[app.componentKey]?.hideBadge == true) 0
        else (liveBadges[app.packageName] ?: 0)
    }
    val size = (sizeOverride ?: settings.iconSizeDp).dp
    val usesExternalPack = !settings.selectedIconPack.isNullOrBlank()
    val clipShape = when (settings.iconShape) {
        IconShapePreset.CIRCLE -> CircleShape
        IconShapePreset.ROUNDED_SQUARE -> RoundedCornerShape(12.dp)
        IconShapePreset.TEARDROP -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 28.dp, bottomEnd = 8.dp)
        IconShapePreset.SQUIRCLE -> RoundedCornerShape(settings.iconCornerRadiusDp.dp)
    }
    val showBadge = settings.showNotificationBadges && settings.badgeStyle != BadgeStyle.OFF && resolvedBadge > 0

    Box(modifier = Modifier.size(size)) {
        if (usesExternalPack) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize().clip(clipShape)
            )
        } else if (settings.monochromeGlassIcons) {
            val cornerOverrideDp = when (settings.iconShape) {
                IconShapePreset.CIRCLE -> size * 0.5f
                IconShapePreset.ROUNDED_SQUARE -> 12.dp
                IconShapePreset.TEARDROP -> size * 0.44f
                IconShapePreset.SQUIRCLE -> settings.iconCornerRadiusDp.dp
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(clipShape)
                    .glassIconTile(settings.copy(iconCornerRadiusDp = cornerOverrideDp.value))
                    .padding(((1f - settings.iconForegroundScale) * 28f).coerceIn(6f, 14f).dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showBadge) {
            if (settings.badgeStyle == BadgeStyle.COUNT) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .heightIn(min = 16.dp)
                        .widthIn(min = 16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF90CAF9))
                        .border(1.dp, Color(0xFF101218), CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (resolvedBadge > 99) "99+" else "$resolvedBadge",
                        color = Color(0xFF0E1117),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-1).dp, y = 1.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEAF0FF))
                        .border(1.2.dp, Color(0xFF14161D), CircleShape)
                )
            }
        }
    }
}

private fun categoryIcon(category: AppCategory): ImageVector = when (category) {
    AppCategory.ALL -> Icons.Rounded.Apps
    AppCategory.COMMUNICATION -> Icons.Rounded.Forum
    AppCategory.INTERNET -> Icons.Rounded.Public
    AppCategory.GAMES -> Icons.Rounded.SportsEsports
    AppCategory.MEDIA -> Icons.Rounded.PlayCircle
    AppCategory.PRODUCTIVITY -> Icons.Rounded.EditNote
    AppCategory.UTILITIES -> Icons.Rounded.Build
    AppCategory.SHOPPING -> Icons.Rounded.ShoppingBag
}
