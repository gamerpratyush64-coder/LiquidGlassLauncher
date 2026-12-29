package com.devpratyush.liquidlauncher

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.TransformOrigin
import android.view.View
import android.app.ActivityOptions
import android.speech.RecognizerIntent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.devpratyush.liquidlauncher.data.*
import kotlinx.coroutines.flow.collectLatest
import com.devpratyush.liquidlauncher.glass.*
import com.devpratyush.liquidlauncher.media.MediaNotificationListener
import com.devpratyush.liquidlauncher.media.MediaPlaybackState
import com.devpratyush.liquidlauncher.media.MediaSessionRepository
import com.devpratyush.liquidlauncher.spatial.Spatial3DController
import com.devpratyush.liquidlauncher.spatial.Spatial3DStorage
import com.devpratyush.liquidlauncher.utils.SystemBridge
import com.devpratyush.liquidlauncher.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val PAGE2_SLOT_COUNT = 14
private const val MAX_HOME_PAGES = 5

class MainActivity : ComponentActivity() {
    companion object {
        private const val APPWIDGET_HOST_ID = 1024
    }

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private lateinit var store: LayoutStore
    private lateinit var mediaRepo: MediaSessionRepository
    private lateinit var spatialController: Spatial3DController
    private lateinit var spatialStorage: Spatial3DStorage

    private val hostedWidgetIdsState = mutableStateOf<List<Int>>(emptyList())
    private val spatialRefreshTrigger = mutableIntStateOf(0)

    private fun handlePickedWallpaper(uri: Uri?) {
        if (uri == null) return
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                spatialStorage.saveBackgroundResult(uri)
            }
            result.onSuccess {
                spatialRefreshTrigger.intValue++
                Toast.makeText(this@MainActivity, "Liquid Glass wallpaper applied", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@MainActivity,
                    "Wallpaper failed: ${err.message ?: "unreadable image"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun handlePickedForeground(uri: Uri?) {
        if (uri == null) return
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                spatialStorage.saveForegroundResult(uri)
            }
            result.onSuccess {
                spatialRefreshTrigger.intValue++
                Toast.makeText(this@MainActivity, "Foreground cutout applied", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@MainActivity,
                    "Cutout failed: ${err.message ?: "unreadable image"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private val requestWallpaperPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        spatialRefreshTrigger.intValue++
    }

    private val smartspaceRefreshTrigger = mutableIntStateOf(0)

    private val requestSmartspacePermsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        smartspaceRefreshTrigger.intValue++
    }

    // Modern Android Photo Picker (requires ZERO storage permission, reliable on Android 13–17!)
    private val pickBgPhotoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedWallpaper(uri) }

    // Fallback document picker (if Photo Picker isn't available or user needs direct files)
    private val pickBgDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedWallpaper(uri) }

    // OpenDocument preserves PNG alpha channel for foreground cutouts!
    private val pickFgDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedForeground(uri) }

    private fun launchWallpaperPicker() {
        val launched = runCatching {
            pickBgPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.isSuccess
        if (!launched) {
            runCatching {
                pickBgDocumentLauncher.launch(arrayOf("image/*"))
            }.onFailure {
                Toast.makeText(this, "No image picker available on device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchForegroundPicker() {
        runCatching {
            pickFgDocumentLauncher.launch(arrayOf("image/png", "image/*"))
        }.onFailure {
            Toast.makeText(this, "No file picker available on device", Toast.LENGTH_SHORT).show()
        }
    }

    private val pickWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@registerForActivityResult
        val widgetId = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            if (info == null) {
                Toast.makeText(this, "Widget could not be bound on this ROM", Toast.LENGTH_SHORT).show()
                appWidgetHost.deleteAppWidgetId(widgetId)
            } else if (info.configure != null) {
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                runCatching { configureWidgetLauncher.launch(cfgIntent) }
                    .onFailure { addHostedWidget(widgetId) }
            } else {
                addHostedWidget(widgetId)
            }
        } else if (widgetId != -1) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            addHostedWidget(widgetId)
        } else if (widgetId != -1) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
    }

    private fun addHostedWidget(widgetId: Int) {
        val info = appWidgetManager.getAppWidgetInfo(widgetId)
        val updated = (hostedWidgetIdsState.value + widgetId).distinct()
        hostedWidgetIdsState.value = updated
        store.saveWidgetIds(updated)
        val label = info?.loadLabel(packageManager) ?: "Widget"
        Toast.makeText(this, "Added $label to Page 2", Toast.LENGTH_SHORT).show()
    }

    private fun removeHostedWidget(widgetId: Int) {
        appWidgetHost.deleteAppWidgetId(widgetId)
        val updated = hostedWidgetIdsState.value.filterNot { it == widgetId }
        hostedWidgetIdsState.value = updated
        store.saveWidgetIds(updated)
    }

    private fun launchWidgetPicker() {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        pickWidgetLauncher.launch(pickIntent)
    }

    private fun requestWallpaperReadAccess() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        requestWallpaperPermLauncher.launch(perm)
    }

    private fun applyEdgeToEdgeCutout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        @Suppress("DEPRECATION")
        run {
            window.clearFlags(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION or
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND
            )
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.setDimAmount(0f)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = window.attributes
            params.dimAmount = 0f
            params.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.attributes = params
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
    }

    private fun applyStatusBarVisibility(hide: Boolean, darkIcons: Boolean = false) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = darkIcons
        if (hide) controller.hide(WindowInsetsCompat.Type.statusBars())
        else controller.show(WindowInsetsCompat.Type.statusBars())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdgeCutout()

        store = LayoutStore(this)
        mediaRepo = MediaSessionRepository(this)
        spatialController = Spatial3DController(this)
        spatialStorage = Spatial3DStorage(this)
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)
        hostedWidgetIdsState.value = store.loadWidgetIds()

        setContent {
            val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(this)
            } else {
                darkColorScheme()
            }
            MaterialTheme(colorScheme = colorScheme) {
                LauncherScreen(
                    store = store,
                    mediaRepo = mediaRepo,
                    spatialController = spatialController,
                    spatialStorage = spatialStorage,
                    spatialRefreshKey = spatialRefreshTrigger.intValue,
                    smartspaceRefreshKey = smartspaceRefreshTrigger.intValue,
                    onRefreshSmartspace = { smartspaceRefreshTrigger.intValue++ },
                    onRequestSmartspacePermissions = { perms -> requestSmartspacePermsLauncher.launch(perms) },
                    appWidgetManager = appWidgetManager,
                    appWidgetHost = appWidgetHost,
                    hostedWidgetIds = hostedWidgetIdsState.value,
                    onPickSpatialBg = { launchWallpaperPicker() },
                    onPickSpatialFg = { launchForegroundPicker() },
                    onClearSpatial = {
                        spatialStorage.clearAll()
                        spatialRefreshTrigger.intValue++
                        Toast.makeText(this, "Reset to system wallpaper", Toast.LENGTH_SHORT).show()
                    },
                    onApplyPresetWallpaper = { preset ->
                        lifecycleScope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                PresetWallpaperGenerator.savePresetToSpatialBg(this@MainActivity, preset)
                            }
                            if (ok) {
                                spatialRefreshTrigger.intValue++
                                Toast.makeText(this@MainActivity, "${preset.title} applied", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@MainActivity, "Could not save preset wallpaper", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onRequestWallpaperPerm = { requestWallpaperReadAccess() },
                    onAddWidget = { launchWidgetPicker() },
                    onRemoveWidget = { removeHostedWidget(it) },
                    onStatusBarChange = { hide, dark -> applyStatusBarVisibility(hide, dark) },
                    onRestart = { recreate() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        mediaRepo.refresh()
        spatialController.start()
        // Only reload automatically when using system wallpaper (avoids clobbering freshly picked custom image!)
        if (!spatialStorage.hasBackground()) {
            spatialRefreshTrigger.intValue++
        }
    }

    override fun onPause() {
        super.onPause()
        spatialController.stop()
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(
    store: LayoutStore,
    mediaRepo: MediaSessionRepository,
    spatialController: Spatial3DController,
    spatialStorage: Spatial3DStorage,
    spatialRefreshKey: Int,
    smartspaceRefreshKey: Int = 0,
    onRefreshSmartspace: () -> Unit = {},
    onRequestSmartspacePermissions: (Array<String>) -> Unit = {},
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    hostedWidgetIds: List<Int>,
    onPickSpatialBg: () -> Unit,
    onPickSpatialFg: () -> Unit,
    onClearSpatial: () -> Unit,
    onApplyPresetWallpaper: (PresetWallpaperGenerator.Preset) -> Unit,
    onRequestWallpaperPerm: () -> Unit,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onStatusBarChange: (Boolean, Boolean) -> Unit,
    onRestart: () -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val iconManager = remember { IconPackManager(context) }
    val density = LocalDensity.current
    val config = LocalConfiguration.current

    var settings by remember { mutableStateOf(store.loadSettings()) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var appListRefreshTick by remember { mutableIntStateOf(0) }
    var folders by remember { mutableStateOf(store.loadFolders()) }
    var customCategories by remember { mutableStateOf(store.loadCustomCategories()) }
    var appOverrides by remember { mutableStateOf(store.loadAppOverrides()) }
    var usageCounts by remember { mutableStateOf(store.loadAppUsageCounts()) }
    val badgeCounts by MediaNotificationListener.badgeCounts.collectAsState()
    var editAppTarget by remember { mutableStateOf<AppEntry?>(null) }
    var showVaultPinPrompt by remember { mutableStateOf(false) }
    var showVaultDialog by remember { mutableStateOf(false) }
    var batterySaverActive by remember { mutableStateOf(SystemBridge.isBatterySaverOn(context)) }
    var dockKeys by remember { mutableStateOf(store.loadDock()) }
    var page1Keys by remember { mutableStateOf(store.loadPage1Apps()) }
    var page2Keys by remember { mutableStateOf(store.loadPage2Apps()) }
    val extraPagesMap = remember {
        mutableStateMapOf<Int, List<String>>().apply {
            for (p in 2 until MAX_HOME_PAGES) {
                put(p, store.loadExtraPageApps(p))
            }
        }
    }
    var homeBlocks by remember { mutableStateOf(store.loadHomeBlocks(hostedWidgetIds)) }

    LaunchedEffect(hostedWidgetIds) {
        val synced = store.loadHomeBlocks(hostedWidgetIds)
        homeBlocks = synced
        store.saveHomeBlocks(synced)
    }

    // Dynamic page count (at least 2, auto-grows when folders or icons occupy higher pages up to 5)
    val highestUsedPage = maxOf(
        1,
        folders.maxOfOrNull { it.page } ?: 1,
        extraPagesMap.entries.filter { it.value.isNotEmpty() }.maxOfOrNull { it.key } ?: 1
    )
    val pageCount = maxOf(settings.homePageCount, highestUsedPage + 1).coerceIn(2, MAX_HOME_PAGES)

    var showDrawer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }

    // Folder & Custom Category Dialogs
    var editingFolder by remember { mutableStateOf<FolderData?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var createFolderSeedApp by remember { mutableStateOf<AppEntry?>(null) }
    var editingCategory by remember { mutableStateOf<CustomCategory?>(null) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var replaceSlotTarget by remember { mutableStateOf<IconSlotRef?>(null) }

    // Live Drag State (Icons & Folders, including across-screen edge auto-turn!)
    var activeIconDrag by remember { mutableStateOf<ActiveIconDrag?>(null) }
    var activeFolderDrag by remember { mutableStateOf<ActiveFolderDrag?>(null) }
    var edgeHoverSide by remember { mutableStateOf<Int?>(null) } // -1 left, +1 right
    val slotBoundsMap = remember { mutableStateMapOf<IconSlotRef, Rect>() }
    val folderBoundsMap = remember { mutableStateMapOf<String, Rect>() }

    // Long-press contextual popups
    var iconMenuApp by remember { mutableStateOf<AppEntry?>(null) }
    var iconMenuRect by remember { mutableStateOf<Rect?>(null) }
    var iconMenuSlot by remember { mutableStateOf<IconSlotRef?>(null) }
    var iconMenuFromFolderId by remember { mutableStateOf<String?>(null) }
    var blankMenuOffset by remember { mutableStateOf<Offset?>(null) }

    // Anchored folder morph expansion state
    var activeFolder by remember { mutableStateOf<FolderData?>(null) }
    var activeFolderBounds by remember { mutableStateOf<Rect?>(null) }
    val folderProgress = remember { Animatable(0f) }

    var spatialBg by remember { mutableStateOf<ImageBitmap?>(null) }
    var spatialFg by remember { mutableStateOf<ImageBitmap?>(null) }
    var glassBackdrop by remember { mutableStateOf(LiquidGlassBackdrop()) }
    val glassLiveState = remember { GlassLiveState() }

    val mediaState by mediaRepo.state.collectAsState()
    val gyroTilt by spatialController.tilt.collectAsState()

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    val screenWPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHPx = with(density) { config.screenHeightDp.dp.toPx() }
    val edgeThresholdPx = with(density) { 40.dp.toPx() }

    BackHandler(enabled = isEditMode) { isEditMode = false }

    // Auto-scroll HorizontalPager when dragging an icon OR folder near screen edge (~480ms dwell)
    LaunchedEffect(edgeHoverSide, activeIconDrag != null, activeFolderDrag != null) {
        val side = edgeHoverSide ?: return@LaunchedEffect
        if (activeIconDrag == null && activeFolderDrag == null) return@LaunchedEffect
        delay(480L)
        val cur = pagerState.currentPage
        if (side < 0 && cur > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(cur - 1)
        } else if (side > 0) {
            if (cur < pageCount - 1) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pagerState.animateScrollToPage(cur + 1)
            } else if (pageCount < MAX_HOME_PAGES) {
                val updated = settings.copy(homePageCount = pageCount + 1)
                settings = updated
                store.saveSettings(updated)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(60L)
                pagerState.animateScrollToPage(cur + 1)
            }
        }
        edgeHoverSide = null
    }

    fun updateSettings(next: LauncherSettings) {
        settings = next
        store.saveSettings(next)
    }

    fun saveFoldersList(next: List<FolderData>) {
        folders = next
        store.saveFolders(next)
    }

    fun saveCategoriesList(next: List<CustomCategory>) {
        customCategories = next
        store.saveCustomCategories(next)
    }

    fun openFolderAnimated(folder: FolderData) {
        activeFolder = folder
        activeFolderBounds = folderBoundsMap[folder.id]
        scope.launch {
            folderProgress.snapTo(0f)
            folderProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
            )
        }
    }

    fun closeFolderAnimated(afterClosed: (() -> Unit)? = null) {
        scope.launch {
            folderProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 560f)
            )
            activeFolder = null
            afterClosed?.invoke()
        }
    }

    fun getSlotKey(ref: IconSlotRef): String? = when (ref.zone) {
        "p1" -> page1Keys.getOrNull(ref.index)
        "p2" -> page2Keys.getOrNull(ref.index)
        "dock" -> dockKeys.getOrNull(ref.index)
        else -> if (ref.zone.startsWith("px_")) {
            val p = ref.zone.removePrefix("px_").toIntOrNull() ?: return null
            extraPagesMap[p]?.getOrNull(ref.index)
        } else null
    }

    fun setSlotKey(ref: IconSlotRef, newKey: String) {
        when (ref.zone) {
            "p1" -> {
                val m = page1Keys.toMutableList()
                if (ref.index in m.indices) {
                    m[ref.index] = newKey; page1Keys = m; store.savePage1Apps(m)
                }
            }
            "p2" -> {
                val m = page2Keys.toMutableList()
                if (ref.index in m.indices) {
                    m[ref.index] = newKey; page2Keys = m; store.savePage2Apps(m)
                }
            }
            "dock" -> {
                val m = dockKeys.toMutableList()
                if (ref.index in m.indices) {
                    m[ref.index] = newKey; dockKeys = m; store.saveDock(m)
                }
            }
            else -> if (ref.zone.startsWith("px_")) {
                val p = ref.zone.removePrefix("px_").toIntOrNull() ?: return
                val m = (extraPagesMap[p] ?: emptyList()).toMutableList()
                if (ref.index in m.indices) {
                    m[ref.index] = newKey
                    extraPagesMap[p] = m
                    store.saveExtraPageApps(p, m)
                }
            }
        }
    }

    fun removeSlotKey(ref: IconSlotRef) {
        when (ref.zone) {
            "p1" -> {
                val m = page1Keys.toMutableList()
                if (ref.index in m.indices) {
                    m.removeAt(ref.index); page1Keys = m; store.savePage1Apps(m)
                }
            }
            "p2" -> {
                val m = page2Keys.toMutableList()
                if (ref.index in m.indices) {
                    m.removeAt(ref.index); page2Keys = m; store.savePage2Apps(m)
                }
            }
            "dock" -> {
                val m = dockKeys.toMutableList()
                if (ref.index in m.indices) {
                    m.removeAt(ref.index); dockKeys = m; store.saveDock(m)
                }
            }
            else -> if (ref.zone.startsWith("px_")) {
                val p = ref.zone.removePrefix("px_").toIntOrNull() ?: return
                val m = (extraPagesMap[p] ?: emptyList()).toMutableList()
                if (ref.index in m.indices) {
                    m.removeAt(ref.index)
                    extraPagesMap[p] = m
                    store.saveExtraPageApps(p, m)
                }
            }
        }
    }

    fun addAppToPage(pageIdx: Int, appKey: String) {
        when (pageIdx) {
            0 -> {
                if (appKey !in page1Keys) {
                    val m = (page1Keys + appKey).take(settings.gridColumns.coerceIn(4, 6))
                    page1Keys = m; store.savePage1Apps(m)
                }
            }
            1 -> {
                if (appKey !in page2Keys) {
                    val m = (page2Keys + appKey).take(PAGE2_SLOT_COUNT)
                    page2Keys = m; store.savePage2Apps(m)
                }
            }
            else -> {
                val cur = extraPagesMap[pageIdx] ?: emptyList()
                if (appKey !in cur) {
                    val m = cur + appKey
                    extraPagesMap[pageIdx] = m
                    store.saveExtraPageApps(pageIdx, m)
                }
                if (pageIdx >= settings.homePageCount) {
                    updateSettings(settings.copy(homePageCount = (pageIdx + 1).coerceAtMost(MAX_HOME_PAGES)))
                }
            }
        }
    }

    fun swapSlots(a: IconSlotRef, b: IconSlotRef) {
        if (a == b) return
        val keyA = getSlotKey(a) ?: return
        val keyB = getSlotKey(b) ?: return
        setSlotKey(a, keyB)
        setSlotKey(b, keyA)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun zoneToPageIndex(zone: String): Int = when {
        zone == "p1" -> 0
        zone == "p2" -> 1
        zone.startsWith("px_") -> zone.removePrefix("px_").toIntOrNull() ?: 1
        else -> pagerState.currentPage
    }

    fun createFolderFromTwoIcons(source: IconSlotRef, target: IconSlotRef) {
        val keyA = getSlotKey(source) ?: return
        val keyB = getSlotKey(target) ?: return
        if (keyA == keyB) return

        val appA = apps.firstOrNull { it.componentKey == keyA }
        val appB = apps.firstOrNull { it.componentKey == keyB }
        val autoName = if (appA != null && appB != null && appA.category == appB.category) {
            appA.category.title
        } else {
            "Folder"
        }

        val targetPage = zoneToPageIndex(target.zone)
        val newFolder = FolderData(
            id = "folder_${System.currentTimeMillis()}",
            title = autoName,
            apps = listOf(keyB, keyA),
            isPill = true,
            page = targetPage,
            spanCols = 2,
            spanRows = 1
        )
        saveFoldersList(folders + newFolder)

        // Remove both merged icons from their home slots (keep Dock apps safely if dragged from dock)
        val toRemove = listOf(source, target)
            .filter { it.zone != "dock" }
            .sortedWith(compareByDescending<IconSlotRef> { it.zone }.thenByDescending { it.index })
        toRemove.forEach { removeSlotKey(it) }

        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        Toast.makeText(context, "Created folder \"$autoName\"", Toast.LENGTH_SHORT).show()
    }

    fun addIconToExistingFolder(source: IconSlotRef, folderId: String) {
        val key = getSlotKey(source) ?: return
        val updated = folders.map { f ->
            if (f.id == folderId && key !in f.apps) {
                f.copy(apps = f.apps + key)
            } else f
        }
        saveFoldersList(updated)
        if (source.zone != "dock") {
            removeSlotKey(source)
        }
        val title = updated.firstOrNull { it.id == folderId }?.title ?: "folder"
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        Toast.makeText(context, "Added to $title", Toast.LENGTH_SHORT).show()
    }

    fun moveFolderToPage(folderId: String, targetPage: Int) {
        val clamped = targetPage.coerceIn(0, MAX_HOME_PAGES - 1)
        val updated = folders.map { f ->
            if (f.id == folderId) f.copy(page = clamped) else f
        }
        saveFoldersList(updated)
        if (clamped >= settings.homePageCount) {
            updateSettings(settings.copy(homePageCount = (clamped + 1).coerceAtMost(MAX_HOME_PAGES)))
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            delay(50L)
            pagerState.animateScrollToPage(clamped)
        }
    }

    fun resizeFolder(folderId: String, cols: Int, rows: Int) {
        val updated = folders.map { f ->
            if (f.id == folderId) {
                f.copy(
                    spanCols = cols.coerceIn(1, 3),
                    spanRows = rows.coerceIn(1, 3),
                    isPill = (rows == 1 && cols >= 2)
                )
            } else f
        }
        saveFoldersList(updated)
    }

    fun deleteFolder(folderId: String) {
        saveFoldersList(folders.filterNot { it.id == folderId })
        folderBoundsMap.remove(folderId)
        if (activeFolder?.id == folderId) activeFolder = null
    }

    fun moveSlotToPage(source: IconSlotRef, targetPage: Int) {
        val key = getSlotKey(source) ?: return
        val clamped = targetPage.coerceIn(0, MAX_HOME_PAGES - 1)
        addAppToPage(clamped, key)
        if (source.zone != "dock" && zoneToPageIndex(source.zone) != clamped) {
            removeSlotKey(source)
        }
        scope.launch {
            delay(40L)
            pagerState.animateScrollToPage(clamped)
        }
    }

    fun updateEdgeHover(pointerX: Float) {
        edgeHoverSide = when {
            pointerX < edgeThresholdPx -> -1
            pointerX > screenWPx - edgeThresholdPx -> 1
            else -> null
        }
    }

    fun findHoveredSlot(pointer: Offset, excluding: IconSlotRef): IconSlotRef? {
        return slotBoundsMap.entries.firstOrNull { (ref, rect) ->
            val onCurrentOrDock = (ref.zone == "dock") || (zoneToPageIndex(ref.zone) == pagerState.currentPage)
            onCurrentOrDock && ref != excluding && rect.inflate(14f).contains(pointer)
        }?.key
    }

    fun findHoveredFolder(pointer: Offset): String? {
        return folderBoundsMap.entries.firstOrNull { (id, rect) ->
            val f = folders.firstOrNull { it.id == id }
            f != null && f.page == pagerState.currentPage && rect.inflate(10f).contains(pointer)
        }?.key
    }

    fun startIconDrag(source: IconSlotRef, app: AppEntry, localStart: Offset = Offset.Unspecified) {
        val rect = slotBoundsMap[source]
        val origin = if (rect != null && localStart != Offset.Unspecified) {
            rect.topLeft + localStart
        } else {
            rect?.center ?: Offset.Zero
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        activeIconDrag = ActiveIconDrag(source, app, origin)
    }

    fun updateIconDrag(delta: Offset) {
        val cur = activeIconDrag ?: return
        val nextPos = cur.pointerPos + delta
        updateEdgeHover(nextPos.x)
        val hoveredFolder = findHoveredFolder(nextPos)
        val hoveredSlot = if (hoveredFolder == null) findHoveredSlot(nextPos, cur.source) else null
        activeIconDrag = cur.copy(
            pointerPos = nextPos,
            hoveredSlot = hoveredSlot,
            hoveredFolderId = hoveredFolder
        )
    }

    fun endIconDrag() {
        val cur = activeIconDrag ?: return
        edgeHoverSide = null
        val droppedFolder = cur.hoveredFolderId
        val droppedSlot = cur.hoveredSlot
        val curPage = pagerState.currentPage

        when {
            droppedFolder != null -> addIconToExistingFolder(cur.source, droppedFolder)
            droppedSlot != null -> {
                if (settings.dragCreatesFolder && droppedSlot.zone != "dock") {
                    createFolderFromTwoIcons(cur.source, droppedSlot)
                } else {
                    swapSlots(cur.source, droppedSlot)
                }
            }
            cur.source.zone != "dock" && zoneToPageIndex(cur.source.zone) != curPage -> {
                // Dragged onto another screen's open space -> move straight onto that page!
                moveSlotToPage(cur.source, curPage)
                Toast.makeText(context, "Moved ${cur.app.label} to Page ${curPage + 1}", Toast.LENGTH_SHORT).show()
            }
        }
        activeIconDrag = null
    }

    fun startFolderDrag(folder: FolderData, origin: Offset) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        activeFolderDrag = ActiveFolderDrag(folder.id, folder.title, origin)
    }

    fun updateFolderDrag(delta: Offset) {
        val cur = activeFolderDrag ?: return
        val nextPos = cur.pointerPos + delta
        updateEdgeHover(nextPos.x)
        activeFolderDrag = cur.copy(pointerPos = nextPos)
    }

    fun endFolderDrag() {
        val cur = activeFolderDrag ?: return
        edgeHoverSide = null
        val f = folders.firstOrNull { it.id == cur.folderId }
        val curPage = pagerState.currentPage
        if (f != null && f.page != curPage) {
            moveFolderToPage(f.id, curPage)
            Toast.makeText(context, "Moved ${f.title} to Page ${curPage + 1}", Toast.LENGTH_SHORT).show()
        }
        activeFolderDrag = null
    }

    fun moveHomeBlock(blockId: String, deltaIndex: Int) {
        val m = homeBlocks.toMutableList()
        val idx = m.indexOfFirst { it.id == blockId }
        if (idx == -1) return
        val target = (idx + deltaIndex).coerceIn(0, m.lastIndex)
        if (target == idx) return
        val item = m.removeAt(idx)
        m.add(target, item)
        homeBlocks = m
        store.saveHomeBlocks(m)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun updateHomeBlock(blockId: String, transform: (HomeBlock) -> HomeBlock) {
        val updated = homeBlocks.map { if (it.id == blockId) transform(it) else it }
        homeBlocks = updated
        store.saveHomeBlocks(updated)
    }

    fun resetFullLayout() {
        val cols = settings.gridColumns.coerceIn(4, 6)
        if (apps.isNotEmpty()) {
            val p1 = apps.take(cols).map { it.componentKey }
            val p2 = apps.drop(cols).take(PAGE2_SLOT_COUNT).map { it.componentKey }
            val dk = apps.take(settings.dockIconCount).map { it.componentKey }
            page1Keys = p1; store.savePage1Apps(p1)
            page2Keys = p2; store.savePage2Apps(p2)
            dockKeys = dk; store.saveDock(dk)
        }
        val defBlocks = store.defaultHomeBlocks(hostedWidgetIds)
        homeBlocks = defBlocks
        store.saveHomeBlocks(defBlocks)
        updateSettings(settings.copy(clockOffsetX = 0f, clockOffsetY = 0f))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun toggleAppInDock(app: AppEntry) {
        val updated = if (app.componentKey in dockKeys) {
            dockKeys.filterNot { it == app.componentKey }
        } else {
            (listOf(app.componentKey) + dockKeys.filterNot { it == app.componentKey }).take(settings.dockIconCount)
        }
        dockKeys = updated
        store.saveDock(updated)
    }

    fun hideApp(app: AppEntry) {
        updateSettings(settings.copy(hiddenApps = (settings.hiddenApps + app.componentKey).distinct()))
    }

    LaunchedEffect(spatialRefreshKey) {
        withContext(Dispatchers.IO) {
            val rawBg: Bitmap? = spatialStorage.loadBackgroundBitmap()
            val fg = spatialStorage.loadForeground()
            val loadedBackdrop = LiquidGlassBackdropLoader.load(context, rawBg, spatialRefreshKey)
            spatialBg = rawBg?.asImageBitmap()
            spatialFg = fg
            glassBackdrop = loadedBackdrop
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            mediaRepo.refresh()
            batterySaverActive = SystemBridge.isBatterySaverOn(context)
            delay(2000L)
        }
    }

    LaunchedEffect(settings.hideStatusBar, settings.forceDarkStatusBarIcons) {
        onStatusBarChange(settings.hideStatusBar, settings.forceDarkStatusBarIcons)
    }

    LaunchedEffect(Unit) {
        PackageChangeReceiver.events.collectLatest { ev ->
            if (ev == null) return@collectLatest
            appListRefreshTick++
            if (ev.action == Intent.ACTION_PACKAGE_ADDED && settings.autoAddNewApps) {
                val keyPrefix = ev.packageName + "/"
                if (page2Keys.none { it.startsWith(keyPrefix) }) {
                    val pm = context.packageManager
                    val launchIntent = pm.getLaunchIntentForPackage(ev.packageName)
                    val cls = launchIntent?.component?.className
                    if (cls != null) {
                        val compKey = "${ev.packageName}/$cls"
                        val nextP2 = (listOf(compKey) + page2Keys).take(PAGE2_SLOT_COUNT)
                        page2Keys = nextP2
                        store.savePage2Apps(nextP2)
                    }
                }
            }
        }
    }

    LaunchedEffect(settings.selectedIconPack, settings.monochromeGlassIcons, appListRefreshTick) {
        val loaded = withContext(Dispatchers.IO) {
            iconManager.loadIconPack(settings.selectedIconPack)
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != context.packageName }
                .map { ri ->
                    val pkg = ri.activityInfo.packageName
                    val cls = ri.activityInfo.name
                    val label = ri.loadLabel(pm).toString()
                    val appInfo = ri.activityInfo.applicationInfo
                    @Suppress("DEPRECATION")
                    val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
                    AppEntry(
                        label = label,
                        packageName = pkg,
                        className = cls,
                        componentKey = "$pkg/$cls",
                        icon = iconManager.getIcon(pkg, cls, ri.loadIcon(pm), settings.monochromeGlassIcons),
                        category = SmartCategorizer.classify(appInfo, label, pkg),
                        firstInstallTime = pkgInfo?.firstInstallTime ?: 0L,
                        lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L
                    )
                }
                .sortedBy { it.label.lowercase() }
        }
        apps = loaded
        val validKeys = loaded.map { it.componentKey }.toSet()
        val cols = settings.gridColumns.coerceIn(4, 6)

        if (page1Keys.isEmpty() && loaded.isNotEmpty()) {
            val seed = loaded.take(cols).map { it.componentKey }
            page1Keys = seed
            store.savePage1Apps(seed)
        } else if (loaded.isNotEmpty()) {
            val cleaned = page1Keys.filter { it in validKeys }
            if (cleaned != page1Keys) {
                page1Keys = cleaned
                store.savePage1Apps(cleaned)
            }
        }

        if (page2Keys.isEmpty() && loaded.isNotEmpty()) {
            val seed = loaded.drop(cols).take(PAGE2_SLOT_COUNT).map { it.componentKey }
            page2Keys = seed
            store.savePage2Apps(seed)
        } else if (loaded.isNotEmpty()) {
            val cleaned = page2Keys.filter { it in validKeys }
            if (cleaned != page2Keys) {
                page2Keys = cleaned
                store.savePage2Apps(cleaned)
            }
        }

        if (folders.isEmpty() && loaded.isNotEmpty()) {
            val mediaApps = loaded.filter { it.category == AppCategory.MEDIA }.take(4)
            val seedApps = if (mediaApps.isNotEmpty()) mediaApps else loaded.take(4)
            val audioFolder = FolderData(
                id = "audio_folder",
                title = "Audio",
                apps = seedApps.map { it.componentKey },
                isPill = true,
                page = 1,
                spanCols = 2,
                spanRows = 1
            )
            saveFoldersList(listOf(audioFolder))
        }

        if (dockKeys.isEmpty() && loaded.isNotEmpty()) {
            val seed = loaded.take(5).map { it.componentKey }
            dockKeys = seed
            store.saveDock(seed)
        }
    }

    fun handleGesture(action: GestureAction) {
        when (action) {
            GestureAction.OPEN_DRAWER -> if (!settings.disableAppDrawerMode) showDrawer = true
            GestureAction.OPEN_SETTINGS -> showSettings = true
            GestureAction.OPEN_SEARCH -> openGoogleSearch(context)
            GestureAction.EXPAND_NOTIFICATIONS -> expandNotificationShade(context)
            GestureAction.LOCK_SCREEN -> {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { SystemBridge.lockScreenViaRoot() }
                    if (!ok) Toast.makeText(context, "Lock screen needs root (su)", Toast.LENGTH_SHORT).show()
                }
            }
            GestureAction.OPEN_APP_VAULT -> showVaultPinPrompt = true
            GestureAction.TOGGLE_AT_A_GLANCE -> updateSettings(settings.copy(hideAtAGlance = !settings.hideAtAGlance))
            GestureAction.OPEN_RAM_INFO -> {
                val r = SystemBridge.readRamStats()
                Toast.makeText(
                    context,
                    "RAM: ${r.usedRamMb}/${r.totalRamMb} MB | ZRAM: ${r.usedSwapMb}/${r.totalSwapMb} MB",
                    Toast.LENGTH_SHORT
                ).show()
            }
            GestureAction.NONE -> {}
        }
    }

    val effectiveApps = remember(apps, appOverrides) {
        if (appOverrides.isEmpty()) apps
        else apps.map { app ->
            val ov = appOverrides[app.componentKey]
            if (ov != null && ov.customLabel.isNotBlank()) app.copy(label = ov.customLabel) else app
        }
    }
    val appMap = remember(effectiveApps) { effectiveApps.associateBy { it.componentKey } }
    val suggestedApps = remember(effectiveApps, usageCounts, settings.hiddenApps) {
        val visible = effectiveApps.filterNot { it.componentKey in settings.hiddenApps }
        if (usageCounts.isEmpty()) visible.take(5)
        else visible.sortedWith(
            compareByDescending<AppEntry> { usageCounts[it.componentKey] ?: 0 }.thenBy { it.label.lowercase() }
        ).take(5)
    }

    val homeBottomAlpha by animateFloatAsState(
        targetValue = if (showDrawer) 0f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "homeBottomAlpha"
    )
    val homeBottomScale by animateFloatAsState(
        targetValue = if (showDrawer) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "homeBottomScale"
    )

    val gyroScale = if (settings.spatial3DEnabled) settings.spatialGyroIntensity else 0f
    val swipeScale = if (settings.spatial3DEnabled) settings.spatialSwipeParallax else 0f
    val pageProgress = pagerState.currentPage + pagerState.currentPageOffsetFraction

    val pX = if (spatialBg != null) (-gyroTilt.x * 28f * gyroScale) - ((pageProgress - 0.5f) * 44f * swipeScale) else 0f
    val pY = if (spatialBg != null) (-gyroTilt.y * 28f * gyroScale) else 0f
    val zoom = if (spatialBg != null && !settings.disableWallpaperZoom) 1.12f else 1.0f

    SideEffect {
        val lx = (-0.58f + gyroTilt.x * 0.75f)
        val ly = (-0.81f + gyroTilt.y * 0.75f)
        val len = hypot(lx, ly).coerceAtLeast(0.001f)
        val nlx = lx / len
        val nly = ly / len
        val changed = (glassLiveState.screenW != screenWPx) ||
            (glassLiveState.screenH != screenHPx) ||
            (kotlin.math.abs(glassLiveState.parallaxX - pX) > 0.25f) ||
            (kotlin.math.abs(glassLiveState.parallaxY - pY) > 0.25f) ||
            (glassLiveState.zoomScale != zoom) ||
            (kotlin.math.abs(glassLiveState.lightX - nlx) > 0.004f) ||
            (kotlin.math.abs(glassLiveState.lightY - nly) > 0.004f)
        if (changed) {
            glassLiveState.screenW = screenWPx
            glassLiveState.screenH = screenHPx
            glassLiveState.parallaxX = pX
            glassLiveState.parallaxY = pY
            glassLiveState.zoomScale = zoom
            glassLiveState.lightX = nlx
            glassLiveState.lightY = nly
            glassLiveState.tick++
        }
    }

    CompositionLocalProvider(
        LocalGlassBackdrop provides glassBackdrop,
        LocalGlassLiveState provides glassLiveState,
        LocalBatterySaverSolid provides (settings.batterySaverSolidMode && batterySaverActive),
        LocalBadgeCounts provides badgeCounts,
        LocalAppOverrides provides appOverrides
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // LAYER 0: Spatial 3D Edge-to-Edge Background Wallpaper
            if (settings.spatial3DEnabled && spatialBg != null) {
                Image(
                    bitmap = spatialBg!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pX
                            translationY = pY
                        }
                )
            }

            // LAYER 1: Home Screen Pages
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .then(if (settings.hideGesturePillSpace) Modifier else Modifier.navigationBarsPadding())
                    .then(
                        if (!isEditMode && activeIconDrag == null && activeFolderDrag == null) {
                            Modifier
                                .pointerInput(settings.swipeUpAction, settings.swipeDownAction) {
                                    var dragSum = 0f
                                    detectVerticalDragGestures(
                                        onDragEnd = { dragSum = 0f },
                                        onDragCancel = { dragSum = 0f }
                                    ) { _, dragAmount ->
                                        dragSum += dragAmount
                                        if (dragSum < -55f) {
                                            dragSum = 0f
                                            handleGesture(settings.swipeUpAction)
                                        } else if (dragSum > 75f) {
                                            dragSum = 0f
                                            handleGesture(settings.swipeDownAction)
                                        }
                                    }
                                }
                                .pointerInput(settings.pinchInAction, settings.pinchOutAction) {
                                    awaitPointerEventScope {
                                        var startDist = -1f
                                        var triggered = false
                                        while (true) {
                                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.size == 2) {
                                                val p0 = pressed[0].position
                                                val p1 = pressed[1].position
                                                val d = hypot(p1.x - p0.x, p1.y - p0.y)
                                                if (startDist < 0f) {
                                                    startDist = d
                                                    triggered = false
                                                } else if (!triggered) {
                                                    if (d - startDist > 120f) {
                                                        triggered = true
                                                        handleGesture(settings.pinchOutAction)
                                                    } else if (startDist - d > 120f) {
                                                        triggered = true
                                                        handleGesture(settings.pinchInAction)
                                                    }
                                                }
                                            } else {
                                                startDist = -1f
                                                triggered = false
                                            }
                                        }
                                    }
                                }
                                .pointerInput(settings.doubleTapAction) {
                                    detectTapGestures(
                                        onDoubleTap = { handleGesture(settings.doubleTapAction) },
                                        onLongPress = { offset -> blankMenuOffset = offset }
                                    )
                                }
                        } else Modifier
                    )
            ) {
                if (!settings.hideTopShadow) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent)
                                )
                            )
                    )
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    // Edit Layout Toolbar: Group/Swap toggle + Add Folder + Reset + Done
                    AnimatedVisibility(visible = isEditMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .popupGlassSurface(cornerRadius = 22.dp, fillAlpha = 0.92f)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Toggle drop action: Group (creates folder) vs Swap (reorders icons)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF4C8DF6).copy(alpha = if (settings.dragCreatesFolder) 0.40f else 0.14f))
                                        .clickable { updateSettings(settings.copy(dragCreatesFolder = !settings.dragCreatesFolder)) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (settings.dragCreatesFolder) Icons.Rounded.CreateNewFolder else Icons.Rounded.SwapHoriz,
                                        null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (settings.dragCreatesFolder) "Group" else "Swap",
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // + Folder quick button
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            createFolderSeedApp = null
                                            showCreateFolderDialog = true
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Folder", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Reset",
                                    color = Color(0xFFFFB4AB),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { resetFullLayout() }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .clickable { isEditMode = false }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text("Done", color = Color(0xFF101216), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = activeIconDrag == null && activeFolderDrag == null,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { page ->
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                        Box(
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                when (settings.pageTransitionStyle) {
                                    PageTransitionStyle.FADE -> {
                                        alpha = (1f - kotlin.math.abs(pageOffset)).coerceIn(0f, 1f)
                                    }
                                    PageTransitionStyle.DEPTH -> {
                                        val s = 1f - (kotlin.math.abs(pageOffset) * 0.12f)
                                        scaleX = s; scaleY = s
                                        alpha = (1f - kotlin.math.abs(pageOffset) * 0.45f).coerceIn(0f, 1f)
                                    }
                                    PageTransitionStyle.CUBE -> {
                                        rotationY = pageOffset * -18f
                                        cameraDistance = 14f * density.density
                                        alpha = (1f - kotlin.math.abs(pageOffset) * 0.25f).coerceIn(0f, 1f)
                                    }
                                    PageTransitionStyle.SLIDE -> {}
                                }
                            }
                        ) {
                        when (page) {
                            0 -> {
                                HomePageClock(
                                    page1Keys = page1Keys,
                                    pageFolders = folders.filter { it.page == 0 },
                                    appMap = appMap,
                                    settings = settings,
                                    pageCount = pageCount,
                                    isEditMode = isEditMode,
                                    hiddenFolderId = if (folderProgress.value > 0.02f) activeFolder?.id else null,
                                    activeIconDrag = activeIconDrag,
                                    activeFolderDrag = activeFolderDrag,
                                    gyroTilt = gyroTilt,
                                    gyroScale = gyroScale,
                                    spatialFg = if (settings.spatial3DEnabled && settings.spatialClockBehindSubject) spatialFg else null,
                                    favoritesAlpha = homeBottomAlpha,
                                    onClockDrag = { dxDp, dyDp ->
                                        updateSettings(
                                            settings.copy(
                                                clockOffsetX = (settings.clockOffsetX + dxDp).coerceIn(-120f, 120f),
                                                clockOffsetY = (settings.clockOffsetY + dyDp).coerceIn(-120f, 220f)
                                            )
                                        )
                                    },
                                    onSlotBounds = { ref, rect -> slotBoundsMap[ref] = rect },
                                    onFolderBounds = { id, rect -> folderBoundsMap[id] = rect },
                                    onLaunchApp = { app ->
        val nextCounts = usageCounts.toMutableMap()
        nextCounts[app.componentKey] = (nextCounts[app.componentKey] ?: 0) + 1
        usageCounts = nextCounts
        store.saveAppUsageCounts(nextCounts)
        launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView)
    },
                                    onLongPressApp = { ref, app ->
                                        iconMenuFromFolderId = null
                                        iconMenuSlot = ref
                                        iconMenuRect = slotBoundsMap[ref]
                                        iconMenuApp = app
                                    },
                                    onOpenFolder = { openFolderAnimated(it) },
                                    onEditFolder = { editingFolder = it },
                                    onDeleteFolder = { deleteFolder(it) },
                                    onResizeFolder = { id, c, r -> resizeFolder(id, c, r) },
                                    onMoveFolderPage = { id, p -> moveFolderToPage(id, p) },
                                    onStartDrag = { ref, app -> startIconDrag(ref, app) },
                                    onDragDelta = { delta -> updateIconDrag(delta) },
                                    onDragEnd = { endIconDrag() },
                                    onStartFolderDrag = { f, origin -> startFolderDrag(f, origin) },
                                    onFolderDragDelta = { d -> updateFolderDrag(d) },
                                    onFolderDragEnd = { endFolderDrag() },
                                    smartspaceRefreshKey = smartspaceRefreshKey,
                                    onRefreshSmartspace = onRefreshSmartspace,
                                    onRequestSmartspacePermissions = onRequestSmartspacePermissions
                                )
                            }

                            1 -> {
                                if (!showDrawer) { HomePageMain(
                                    homeBlocks = homeBlocks,
                                    page2Keys = page2Keys,
                                    pageFolders = folders.filter { it.page == 1 },
                                    appMap = appMap,
                                    hiddenFolderId = if (folderProgress.value > 0.02f) activeFolder?.id else null,
                                    mediaState = mediaState,
                                    gyroTilt = gyroTilt,
                                    settings = settings,
                                    pageCount = pageCount,
                                    isEditMode = isEditMode,
                                    activeIconDrag = activeIconDrag,
                                    activeFolderDrag = activeFolderDrag,
                                    appWidgetManager = appWidgetManager,
                                    appWidgetHost = appWidgetHost,
                                    contentAlpha = homeBottomAlpha,
                                    onEnterEditMode = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isEditMode = true
                                    },
                                    onMoveBlock = { id, dir -> moveHomeBlock(id, dir) },
                                    onUpdateBlock = { id, fn -> updateHomeBlock(id, fn) },
                                    onRemoveAndroidWidget = onRemoveWidget,
                                    onSlotBounds = { ref, rect -> slotBoundsMap[ref] = rect },
                                    onFolderBoundsChanged = { id, rect -> folderBoundsMap[id] = rect },
                                    onLaunchApp = { app ->
        val nextCounts = usageCounts.toMutableMap()
        nextCounts[app.componentKey] = (nextCounts[app.componentKey] ?: 0) + 1
        usageCounts = nextCounts
        store.saveAppUsageCounts(nextCounts)
        launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView)
    },
                                    onLongPressApp = { ref, app ->
                                        iconMenuFromFolderId = null
                                        iconMenuSlot = ref
                                        iconMenuRect = slotBoundsMap[ref]
                                        iconMenuApp = app
                                    },
                                    onStartDrag = { ref, app -> startIconDrag(ref, app) },
                                    onDragDelta = { delta -> updateIconDrag(delta) },
                                    onDragEnd = { endIconDrag() },
                                    onOpenFolder = { openFolderAnimated(it) },
                                    onEditFolder = { editingFolder = it },
                                    onDeleteFolder = { deleteFolder(it) },
                                    onResizeFolder = { id, c, r -> resizeFolder(id, c, r) },
                                    onMoveFolderPage = { id, p -> moveFolderToPage(id, p) },
                                    onStartFolderDrag = { f, origin -> startFolderDrag(f, origin) },
                                    onFolderDragDelta = { d -> updateFolderDrag(d) },
                                    onFolderDragEnd = { endFolderDrag() },
                                    onPlayPause = { mediaRepo.playPause() },
                                    onPrevious = { mediaRepo.skipPrevious() },
                                    onNext = { mediaRepo.skipNext() },
                                    onRequestMediaPermission = { MediaNotificationListener.openPermissionSettings(context) }
                                ) }
                            }

                            else -> {
                                if (!showDrawer) { ExtraHomePage(
                                    pageIndex = page,
                                    pageKeys = extraPagesMap[page] ?: emptyList(),
                                    pageFolders = folders.filter { it.page == page },
                                    appMap = appMap,
                                    settings = settings,
                                    pageCount = pageCount,
                                    isEditMode = isEditMode,
                                    hiddenFolderId = if (folderProgress.value > 0.02f) activeFolder?.id else null,
                                    activeIconDrag = activeIconDrag,
                                    activeFolderDrag = activeFolderDrag,
                                    contentAlpha = homeBottomAlpha,
                                    onSlotBounds = { ref, rect -> slotBoundsMap[ref] = rect },
                                    onFolderBounds = { id, rect -> folderBoundsMap[id] = rect },
                                    onLaunchApp = { app ->
        val nextCounts = usageCounts.toMutableMap()
        nextCounts[app.componentKey] = (nextCounts[app.componentKey] ?: 0) + 1
        usageCounts = nextCounts
        store.saveAppUsageCounts(nextCounts)
        launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView)
    },
                                    onLongPressApp = { ref, app ->
                                        iconMenuFromFolderId = null
                                        iconMenuSlot = ref
                                        iconMenuRect = slotBoundsMap[ref]
                                        iconMenuApp = app
                                    },
                                    onStartDrag = { ref, app -> startIconDrag(ref, app) },
                                    onDragDelta = { delta -> updateIconDrag(delta) },
                                    onDragEnd = { endIconDrag() },
                                    onOpenFolder = { openFolderAnimated(it) },
                                    onEditFolder = { editingFolder = it },
                                    onDeleteFolder = { deleteFolder(it) },
                                    onResizeFolder = { id, c, r -> resizeFolder(id, c, r) },
                                    onMoveFolderPage = { id, p -> moveFolderToPage(id, p) },
                                    onStartFolderDrag = { f, origin -> startFolderDrag(f, origin) },
                                    onFolderDragDelta = { d -> updateFolderDrag(d) },
                                    onFolderDragEnd = { endFolderDrag() },
                                    onAddFolder = {
                                        createFolderSeedApp = null
                                        showCreateFolderDialog = true
                                    }
                                ) }
                            }
                        }
                        }
                    }

                    // Page Indicator Dots + Unified Liquid Glass Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = homeBottomAlpha
                                scaleX = homeBottomScale
                                scaleY = homeBottomScale
                            }
                    ) {
                        if (settings.showRamPill) {
                            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                                LiveRamPill(showZram = settings.ramPillShowZram) {
                                    handleGesture(GestureAction.OPEN_RAM_INFO)
                                }
                            }
                        }
                        if (!settings.hidePageIndicator) Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(pageCount) { idx ->
                                val active = pagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .width(if (active) 14.dp else 6.dp)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (active) 0.92f else 0.35f))
                                )
                            }
                        }

                        if (!settings.disableDock) {
                            val isAttached = settings.dockStyle == DockStyleMode.ATTACHED
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isAttached) 0.dp else settings.dockHorizontalMarginDp.dp)
                                    .padding(bottom = if (isAttached) 0.dp else settings.dockBottomMarginDp.dp)
                                    .then(
                                        if (isAttached) Modifier.background(Color.Transparent)
                                        else Modifier.liquidGlass(settings.glassStyle, cornerOverride = settings.dockCornerRadiusDp.dp)
                                    )
                                    .padding(horizontal = if (isAttached) 12.dp else 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (settings.showSearchBar && !settings.searchBelowDock) {
                                    PixelGoogleSearchBar(
                                        onOpenDrawer = { showDrawer = true },
                                        onOpenGoogle = { openGoogleSearch(context) },
                                        onOpenVoice = { openVoiceSearch(context) },
                                        onOpenLens = { openGoogleLens(context) }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    dockKeys.take(settings.dockIconCount).forEachIndexed { idx, key ->
                                        val entry = appMap[key] ?: return@forEachIndexed
                                        val ref = IconSlotRef("dock", idx)
                                        val isBeingDragged = activeIconDrag?.source == ref
                                        val isHovered = activeIconDrag?.hoveredSlot == ref
                                        Box(
                                            modifier = Modifier
                                                .onGloballyPositioned { coords ->
                                                    slotBoundsMap[ref] = Rect(coords.positionInRoot(), coords.size.toSize())
                                                }
                                                .then(
                                                    Modifier
                                                        .then(
                                                            if (isHovered) Modifier.border(2.dp, Color(0xFFB3D1FF), RoundedCornerShape(settings.iconCornerRadiusDp.dp))
                                                            else Modifier
                                                        )
                                                        .alpha(if (isBeingDragged) 0.28f else 1f)
                                                        .pointerInput(ref, entry.componentKey, settings.layoutLock) {
                                                            awaitEachGesture {
                                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                                val longPress = awaitLongPressOrCancellation(down.id)
                                                                if (longPress == null) {
                                                                    val upEvent = currentEvent.changes.firstOrNull { it.id == down.id }
                                                                    if (upEvent != null && !upEvent.isConsumed) {
                                                                        if ((upEvent.position - down.position).getDistance() < viewConfiguration.touchSlop * 1.5f) {
                                                                            upEvent.consume()
                                                                            launchApp(context, entry, slotBoundsMap[ref], hostView)
                                                                        }
                                                                    }
                                                                } else {
                                                                    var dragging = false
                                                                    var lastPos = longPress.position
                                                                    val slop = viewConfiguration.touchSlop
                                                                    while (true) {
                                                                        val ev = awaitPointerEvent()
                                                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                                        if (!ch.pressed) {
                                                                            if (dragging) {
                                                                                endIconDrag()
                                                                            } else {
                                                                                iconMenuFromFolderId = null
                                                                                iconMenuSlot = ref
                                                                                iconMenuRect = slotBoundsMap[ref]
                                                                                iconMenuApp = entry
                                                                            }
                                                                            break
                                                                        }
                                                                        val delta = ch.position - lastPos
                                                                        if (!dragging && (ch.position - longPress.position).getDistance() > slop) {
                                                                            if (!settings.layoutLock) {
                                                                                dragging = true
                                                                                startIconDrag(ref, entry, longPress.position)
                                                                                ch.consume()
                                                                                updateIconDrag(delta)
                                                                            }
                                                                        } else if (dragging) {
                                                                            ch.consume()
                                                                            updateIconDrag(delta)
                                                                        }
                                                                        lastPos = ch.position
                                                                    }
                                                                }
                                                            }
                                                        }
                                                )
                                        ) {
                                            GlassAppIcon(app = entry, settings = settings, badgeCount = if (appOverrides[entry.componentKey]?.hideBadge == true) 0 else (badgeCounts[entry.packageName] ?: 0))
                                        }
                                    }
                                }

                                if (settings.showSearchBar && settings.searchBelowDock) {
                                    PixelGoogleSearchBar(
                                        onOpenDrawer = { showDrawer = true },
                                        onOpenGoogle = { openGoogleSearch(context) },
                                        onOpenVoice = { openVoiceSearch(context) },
                                        onOpenLens = { openGoogleLens(context) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Glowing Edge Auto-Page-Turn Indicator Strip when dragging icon/folder near left or right edge
                edgeHoverSide?.let { side ->
                    val label = when {
                        side < 0 && pagerState.currentPage > 0 -> "◀"
                        side > 0 && pagerState.currentPage < pageCount - 1 -> "▶"
                        side > 0 && pageCount < MAX_HOME_PAGES -> "+"
                        else -> null
                    }
                    if (label != null) {
                        Box(
                            modifier = Modifier
                                .align(if (side < 0) Alignment.CenterStart else Alignment.CenterEnd)
                                .width(34.dp)
                                .height(160.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = if (side > 0) 20.dp else 0.dp,
                                        bottomStart = if (side > 0) 20.dp else 0.dp,
                                        topEnd = if (side < 0) 20.dp else 0.dp,
                                        bottomEnd = if (side < 0) 20.dp else 0.dp
                                    )
                                )
                                .background(Color(0xFF4C8DF6).copy(alpha = 0.55f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.65f),
                                    RoundedCornerShape(20.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Floating Ghost Icon following user's finger during drag
            activeIconDrag?.let { drag ->
                val ghostPx = with(density) { (settings.iconSizeDp * 1.16f).dp.toPx() }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.offset {
                        IntOffset(
                            (drag.pointerPos.x - ghostPx / 2f).roundToInt(),
                            (drag.pointerPos.y - ghostPx / 2f).roundToInt()
                        )
                    }
                ) {
                    if (drag.hoveredFolderId != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF4C8DF6))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Add to folder", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else if (drag.hoveredSlot != null) {
                        val hint = if (settings.dragCreatesFolder && drag.hoveredSlot.zone != "dock") "Create folder" else "Swap"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF4C8DF6))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(hint, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            alpha = 0.94f
                        }
                    ) {
                        GlassAppIcon(app = drag.app, settings = settings)
                    }
                }
            }

            // Floating Ghost Pill when dragging a Folder across screens
            activeFolderDrag?.let { fDrag ->
                Row(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (fDrag.pointerPos.x - 64f).roundToInt(),
                                (fDrag.pointerPos.y - 36f).roundToInt()
                            )
                        }
                        .popupGlassSurface(cornerRadius = 18.dp, fillAlpha = 0.92f)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Folder, null, tint = Color(0xFF8AB4F8), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(fDrag.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // LAYER 2: Anchored Folder Morph Overlay
            val expandedFolder = activeFolder
            if (expandedFolder != null) {
                BackHandler { closeFolderAnimated() }
                AnchoredFolderMorphOverlay(
                    folder = expandedFolder,
                    originRect = activeFolderBounds,
                    progress = folderProgress.value,
                    appMap = appMap,
                    settings = settings,
                    onLaunchApp = { app -> closeFolderAnimated { launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView) } },
                    onLongPressApp = { app, rect ->
                        iconMenuFromFolderId = expandedFolder.id
                        iconMenuSlot = null
                        iconMenuRect = rect
                        iconMenuApp = app
                    },
                    onEditFolder = { closeFolderAnimated { editingFolder = expandedFolder } },
                    onDismiss = { closeFolderAnimated() }
                )
            }

            // LAYER 3: Half-Screen Floating Smart App Drawer
            val animMs = settings.animationDurationMs.coerceIn(60, 350)
            AnimatedVisibility(
                visible = showDrawer,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it }
                ) + fadeIn(tween(140)),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    targetOffsetY = { it }
                ) + fadeOut(tween(120))
            ) {
                SmartAppDrawerOverlay(
                    apps = effectiveApps,
                    suggestedApps = suggestedApps,
                    badgeCounts = badgeCounts,
                    appOverrides = appOverrides,
                    customCategories = customCategories,
                    dockKeys = dockKeys,
                    settings = settings,
                    onUpdateSettings = { updateSettings(it) },
                    onLaunchApp = { app ->
        val nextCounts = usageCounts.toMutableMap()
        nextCounts[app.componentKey] = (nextCounts[app.componentKey] ?: 0) + 1
        usageCounts = nextCounts
        store.saveAppUsageCounts(nextCounts)
        launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView)
    },
                    onToggleDock = { toggleAppInDock(it) },
                    onAddToHome = { app ->
                        addAppToPage(pagerState.currentPage, app.componentKey)
                        Toast.makeText(context, "Added ${app.label} to Page ${pagerState.currentPage + 1}", Toast.LENGTH_SHORT).show()
                    },
                    onAddToFolder = { app ->
                        createFolderSeedApp = app
                        showCreateFolderDialog = true
                    },
                    onEditApp = { app -> editAppTarget = app },
                    onKillApp = { app ->
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { SystemBridge.forceStopAppViaRoot(app.packageName) }
                            if (ok) Toast.makeText(context, "Stopped ${app.label}", Toast.LENGTH_SHORT).show()
                            else openAppInfo(context, app.packageName)
                        }
                    },
                    onHideApp = { hideApp(it) },
                    onAddCategory = { showCreateCategoryDialog = true },
                    onEditCategory = { cat -> editingCategory = cat },
                    onAddFolder = {
                        createFolderSeedApp = null
                        showCreateFolderDialog = true
                    },
                    onOpenVault = { showVaultPinPrompt = true },
                    onOpenWidgets = onAddWidget,
                    onOpenSettings = { showSettings = true },
                    onDismiss = { showDrawer = false }
                )
            }

            // LAYER 4: Long-Press App Icon Popup
            iconMenuApp?.let { app ->
                val curSlot = iconMenuSlot
                val curSlotPage = curSlot?.let { zoneToPageIndex(it.zone) } ?: pagerState.currentPage
                val folderRemoveCallback: (() -> Unit)? = iconMenuFromFolderId?.let { fId ->
                    {
                        val updated = folders.map { f ->
                            if (f.id == fId) f.copy(apps = f.apps.filterNot { it == app.componentKey }) else f
                        }
                        saveFoldersList(updated)
                        activeFolder = updated.firstOrNull { it.id == fId }
                    }
                }
                IconContextMenuPopup(
                    app = app,
                    anchorRect = iconMenuRect,
                    isInDock = app.componentKey in dockKeys,
                    settings = settings,
                    onEditLayout = { if (!settings.layoutLock) isEditMode = true else Toast.makeText(context, "Layout is locked", Toast.LENGTH_SHORT).show() },
                    onEditApp = { editAppTarget = app },
                    onKillApp = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { SystemBridge.forceStopAppViaRoot(app.packageName) }
                            if (ok) Toast.makeText(context, "Stopped ${app.label}", Toast.LENGTH_SHORT).show()
                            else openAppInfo(context, app.packageName)
                        }
                    },
                    onOpenWidgets = onAddWidget,
                    onToggleDock = { toggleAppInDock(app) },
                    onHideApp = { hideApp(app) },
                    onRemoveFromFolder = folderRemoveCallback,
                    onReplaceSlot = curSlot?.let { slot -> { replaceSlotTarget = slot } },
                    onAddToFolder = {
                        createFolderSeedApp = app
                        showCreateFolderDialog = true
                    },
                    onMoveToNextPage = if (curSlot != null && curSlot.zone != "dock" && curSlotPage < MAX_HOME_PAGES - 1) {
                        { moveSlotToPage(curSlot, curSlotPage + 1) }
                    } else null,
                    onMoveToPrevPage = if (curSlot != null && curSlot.zone != "dock" && curSlotPage > 0) {
                        { moveSlotToPage(curSlot, curSlotPage - 1) }
                    } else null,
                    onDismiss = { iconMenuApp = null }
                )
            }

            // LAYER 5: Long-Press Blank Space Popup
            blankMenuOffset?.let { offset ->
                BlankSpaceContextPopup(
                    pressPoint = offset,
                    settings = settings,
                    hasCustomSpatialBg = spatialBg != null,
                    onEditLayout = { isEditMode = true },
                    onToggleLayoutLock = {
                        val next = settings.copy(layoutLock = !settings.layoutLock)
                        updateSettings(next)
                        Toast.makeText(context, if (next.layoutLock) "Layout locked" else "Layout unlocked", Toast.LENGTH_SHORT).show()
                    },
                    onAddFolder = {
                        createFolderSeedApp = null
                        showCreateFolderDialog = true
                    },
                    onAddHomePage = {
                        val nextCount = (settings.homePageCount + 1).coerceAtMost(MAX_HOME_PAGES)
                        updateSettings(settings.copy(homePageCount = nextCount))
                        Toast.makeText(context, "Added Page $nextCount", Toast.LENGTH_SHORT).show()
                    },
                    onApplyPresetWallpaper = onApplyPresetWallpaper,
                    onPickGalleryWallpaper = onPickSpatialBg,
                    onOpenWidgets = onAddWidget,
                    onOpenAppDrawer = { showDrawer = true },
                    onOpenSettings = { showSettings = true },
                    onDismiss = { blankMenuOffset = null }
                )
            }

            // LAYER 6: Clean Single-Column Settings Dashboard
            AnimatedVisibility(
                visible = showSettings,
                enter = fadeIn(tween(animMs)),
                exit = fadeOut(tween((animMs * 0.8f).toInt()))
            ) {
                val packs = remember { iconManager.getAvailableIconPacks() }
                PixelEnhancedSettingsScreen(
                    settings = settings,
                    customCategories = customCategories,
                    availablePacks = packs,
                    hostedWidgetIds = hostedWidgetIds,
                    hasSpatialBg = spatialBg != null,
                    hasSpatialFg = spatialFg != null,
                    onUpdateSettings = { updateSettings(it) },
                    onPickSpatialBg = onPickSpatialBg,
                    onPickSpatialFg = onPickSpatialFg,
                    onApplyPresetWallpaper = onApplyPresetWallpaper,
                    onClearSpatial = onClearSpatial,
                    onRequestWallpaperPerm = onRequestWallpaperPerm,
                    onAddCategory = { showCreateCategoryDialog = true },
                    onEditCategory = { cat -> editingCategory = cat },
                    onAddFolder = {
                        createFolderSeedApp = null
                        showCreateFolderDialog = true
                    },
                    onAddAndroidWidget = onAddWidget,
                    onRemoveAndroidWidget = onRemoveWidget,
                    onExportJson = { store.exportBackupJson(settings) },
                    onImportJson = { raw ->
                        val restored = store.importBackupJson(raw)
                        if (restored != null) {
                            settings = restored
                            true
                        } else false
                    },
                    onExportHomeJson = { store.exportHomeBackupJson(settings, folders, page1Keys, page2Keys, dockKeys, homeBlocks) },
                    onImportHomeJson = { raw ->
                        val restored = store.importHomeBackupJson(raw, settings)
                        if (restored != null) {
                            settings = restored
                            page1Keys = store.loadPage1Apps()
                            page2Keys = store.loadPage2Apps()
                            dockKeys = store.loadDock()
                            folders = store.loadFolders()
                            homeBlocks = store.loadHomeBlocks(hostedWidgetIds)
                            true
                        } else false
                    },
                    onExportDrawerJson = { store.exportDrawerBackupJson(settings, customCategories, appOverrides) },
                    onImportDrawerJson = { raw ->
                        val restored = store.importDrawerBackupJson(raw, settings)
                        if (restored != null) {
                            settings = restored
                            customCategories = store.loadCustomCategories()
                            appOverrides = store.loadAppOverrides()
                            true
                        } else false
                    },
                    onOpenVault = { showVaultPinPrompt = true },
                    debugReportProvider = {
                        SystemBridge.buildDebugReport(
                            context = context,
                            settings = settings,
                            appCount = apps.size,
                            folderCount = folders.size,
                            customCategoryCount = customCategories.size,
                            widgetCount = hostedWidgetIds.size,
                            backdropLabel = glassBackdrop.sourceLabel,
                            notifGranted = MediaNotificationListener.isPermissionGranted(context)
                        )
                    },
                    onRestartLauncher = {
                        showSettings = false
                        onRestart()
                    },
                    onDismiss = { showSettings = false }
                )
            }

            // Replace App Slot Picker Dialog
            replaceSlotTarget?.let { targetSlot ->
                Dialog(onDismissRequest = { replaceSlotTarget = null }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 480.dp)
                            .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.94f)
                            .padding(18.dp)
                    ) {
                        Text("Choose app for slot", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(12.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(apps, key = { it.componentKey }) { app ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            setSlotKey(targetSlot, app.componentKey)
                                            replaceSlotTarget = null
                                        }
                                        .padding(6.dp)
                                ) {
                                    GlassAppIcon(app = app, settings = settings, sizeOverride = 44f)
                                    Spacer(Modifier.height(4.dp))
                                    Text(app.label, color = Color.White, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { replaceSlotTarget = null }) { Text("Cancel", color = Color.White) }
                        }
                    }
                }
            }

            // Create Folder Dialog
            if (showCreateFolderDialog) {
                val seedList = createFolderSeedApp?.let { listOf(it.componentKey) } ?: emptyList()
                val seedDraft = FolderData(
                    id = "folder_${System.currentTimeMillis()}",
                    title = createFolderSeedApp?.category?.title ?: "New Folder",
                    apps = seedList,
                    isPill = true,
                    page = pagerState.currentPage,
                    spanCols = 2,
                    spanRows = 1
                )
                CreateEditFolderDialog(
                    initialFolder = seedDraft,
                    isNew = true,
                    defaultPage = pagerState.currentPage,
                    pageCount = pageCount,
                    allApps = apps,
                    settings = settings,
                    onSave = { saved ->
                        saveFoldersList(folders + saved)
                        if (saved.page >= settings.homePageCount) {
                            updateSettings(settings.copy(homePageCount = (saved.page + 1).coerceAtMost(MAX_HOME_PAGES)))
                        }
                        showCreateFolderDialog = false
                        createFolderSeedApp = null
                        scope.launch { pagerState.animateScrollToPage(saved.page) }
                    },
                    onDismiss = {
                        showCreateFolderDialog = false
                        createFolderSeedApp = null
                    }
                )
            }

            // Edit Existing Folder Dialog
            editingFolder?.let { folder ->
                CreateEditFolderDialog(
                    initialFolder = folder,
                    defaultPage = folder.page,
                    pageCount = pageCount,
                    allApps = apps,
                    settings = settings,
                    onSave = { saved ->
                        val updated = folders.map { if (it.id == folder.id) saved else it }
                        saveFoldersList(updated)
                        if (saved.page >= settings.homePageCount) {
                            updateSettings(settings.copy(homePageCount = (saved.page + 1).coerceAtMost(MAX_HOME_PAGES)))
                        }
                        editingFolder = null
                    },
                    onDelete = {
                        deleteFolder(folder.id)
                        editingFolder = null
                    },
                    onDismiss = { editingFolder = null }
                )
            }

            // Create Custom Category Dialog
            if (showCreateCategoryDialog) {
                CreateEditCategoryDialog(
                    initialCategory = null,
                    allApps = apps,
                    settings = settings,
                    onSave = { saved ->
                        saveCategoriesList(customCategories + saved)
                        showCreateCategoryDialog = false
                        Toast.makeText(context, "Added category \"${saved.title}\"", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = { showCreateCategoryDialog = false }
                )
            }

            // Edit Custom Category Dialog
            editingCategory?.let { cat ->
                CreateEditCategoryDialog(
                    initialCategory = cat,
                    allApps = apps,
                    settings = settings,
                    onSave = { saved ->
                        saveCategoriesList(customCategories.map { if (it.id == cat.id) saved else it })
                        editingCategory = null
                    },
                    onDelete = {
                        saveCategoriesList(customCategories.filterNot { it.id == cat.id })
                        editingCategory = null
                    },
                    onDismiss = { editingCategory = null }
                )
            }

            // Per-App Edit Dialog (Custom Label, Hide Badge, Swipe-Up App)
            editAppTarget?.let { targetApp ->
                EditAppOverrideDialog(
                    app = targetApp,
                    existing = appOverrides[targetApp.componentKey],
                    allApps = effectiveApps,
                    onSave = { ov ->
                        val next = appOverrides.toMutableMap()
                        next[ov.componentKey] = ov
                        appOverrides = next
                        store.saveAppOverrides(next)
                        editAppTarget = null
                    },
                    onReset = {
                        val next = appOverrides.toMutableMap()
                        next.remove(targetApp.componentKey)
                        appOverrides = next
                        store.saveAppOverrides(next)
                        editAppTarget = null
                    },
                    onDismiss = { editAppTarget = null }
                )
            }

            // PIN Prompt & Hidden App Vault
            if (showVaultPinPrompt) {
                AppVaultPinDialog(
                    existingHash = settings.vaultPinHash,
                    onUnlocked = {
                        showVaultPinPrompt = false
                        showVaultDialog = true
                    },
                    onSetNewPinHash = { h -> updateSettings(settings.copy(vaultPinHash = h)) },
                    onDismiss = { showVaultPinPrompt = false }
                )
            }
            if (showVaultDialog) {
                val hiddenList = effectiveApps.filter { it.componentKey in settings.hiddenApps }
                AppVaultDialog(
                    hiddenApps = hiddenList,
                    settings = settings,
                    onLaunch = { app ->
                        showVaultDialog = false
                        launchApp(context, app, slotBoundsMap.entries.firstOrNull { getSlotKey(it.key) == app.componentKey }?.value, hostView)
                    },
                    onUnhide = { app ->
                        updateSettings(settings.copy(hiddenApps = settings.hiddenApps.filterNot { it == app.componentKey }))
                    },
                    onClearPin = {
                        updateSettings(settings.copy(vaultPinHash = ""))
                        showVaultDialog = false
                    },
                    onDismiss = { showVaultDialog = false }
                )
            }
        }
    }
}

@Composable
private fun AnchoredFolderMorphOverlay(
    folder: FolderData,
    originRect: Rect?,
    progress: Float,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry, Rect?) -> Unit,
    onEditFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenWPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHPx = with(density) { config.screenHeightDp.dp.toPx() }
    val padPx = with(density) { 14.dp.toPx() }
    val safeTopPx = with(density) { 48.dp.toPx() }
    val safeBottomPx = with(density) { 36.dp.toPx() }

    val folderApps = remember(folder.apps, appMap) { folder.apps.mapNotNull { appMap[it] } }
    val cols = settings.folderExpandedColumns.coerceIn(3, 4)
    val rows = ceil(folderApps.size.coerceAtLeast(1) / cols.toFloat()).toInt().coerceIn(1, 4)

    val targetWDp = 286.dp
    val targetHDp = (rows * 96 + 56).dp
    val targetWPx = with(density) { targetWDp.toPx() }.coerceAtMost(screenWPx - padPx * 2f)
    val targetHPx = with(density) { targetHDp.toPx() }.coerceAtMost(screenHPx * 0.56f)

    val startRect = originRect ?: Rect(
        left = (screenWPx - 140f) / 2f,
        top = (screenHPx - 120f) / 2f,
        right = (screenWPx + 140f) / 2f,
        bottom = (screenHPx + 120f) / 2f
    )

    val targetLeft = (startRect.center.x - targetWPx / 2f)
        .coerceIn(padPx, (screenWPx - padPx - targetWPx).coerceAtLeast(padPx))
    val targetTop = (startRect.center.y - targetHPx * 0.55f)
        .coerceIn(safeTopPx, (screenHPx - safeBottomPx - targetHPx).coerceAtLeast(safeTopPx))

    // Pure GPU transform: container stays at fixed target size so LazyVerticalGrid never re-lays out mid-animation
    val p = progress.coerceIn(0f, 1.08f)
    val clampedP = progress.coerceIn(0f, 1f)
    val targetCenterX = targetLeft + targetWPx / 2f
    val targetCenterY = targetTop + targetHPx / 2f
    val startScaleX = (startRect.width / targetWPx.coerceAtLeast(1f)).coerceIn(0.18f, 1f)
    val startScaleY = (startRect.height / targetHPx.coerceAtLeast(1f)).coerceIn(0.14f, 1f)
    val curScaleX = lerp(startScaleX, 1f, p).coerceAtLeast(0.15f)
    val curScaleY = lerp(startScaleY, 1f, p).coerceAtLeast(0.12f)
    val curTransX = lerp(startRect.center.x - targetCenterX, 0f, p)
    val curTransY = lerp(startRect.center.y - targetCenterY, 0f, p)
    val cardAlpha = (clampedP * 6.0f).coerceIn(0f, 1f)
    val contentAlpha = (clampedP * 2.2f).coerceIn(0f, 1f)
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Light scrim fades smoothly without flickering
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f * clampedP))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(targetLeft.roundToInt(), targetTop.roundToInt()) }
                .size(
                    width = with(density) { targetWPx.toDp() },
                    height = with(density) { targetHPx.toDp() }
                )
                .graphicsLayer {
                    scaleX = curScaleX
                    scaleY = curScaleY
                    translationX = curTransX
                    translationY = curTransY
                    alpha = cardAlpha
                    transformOrigin = TransformOrigin.Center
                }
                .popupGlassSurface(cornerRadius = 28.dp, fillAlpha = 0.88f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(folderApps, key = { it.componentKey }) { app ->
                        AppGridItem(
                            app = app,
                            settings = settings,
                            onBounds = { rect -> itemBounds[app.componentKey] = rect },
                            onClick = { onLaunchApp(app) },
                            onLongClick = { onLongPressApp(app, itemBounds[app.componentKey]) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = folder.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEditFolder() }
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun PixelGoogleSearchBar(
    onOpenDrawer: () -> Unit,
    onOpenGoogle: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenLens: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1A1D24).copy(alpha = 0.42f))
            .clickable { onOpenDrawer() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier.size(24.dp).clickable { onOpenGoogle() },
            contentAlignment = Alignment.Center
        ) {
            GoogleColorG(modifier = Modifier.size(20.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, "App Search", tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp).clickable { onOpenDrawer() })
            Icon(Icons.Rounded.Mic, "Voice Search", tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp).clickable { onOpenVoice() })
            Icon(Icons.Rounded.CenterFocusWeak, "Google Lens", tint = Color.White.copy(0.90f), modifier = Modifier.size(20.dp).clickable { onOpenLens() })
        }
    }
}

@Composable
fun GoogleColorG(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.22f, cap = StrokeCap.Butt)
        val inset = size.minDimension * 0.12f
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFFEA4335), startAngle = -145f, sweepAngle = 105f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawArc(Color(0xFFFBBC05), startAngle = 145f, sweepAngle = 70f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawArc(Color(0xFF4285F4), startAngle = -5f, sweepAngle = 55f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.90f, size.height * 0.50f),
            strokeWidth = size.minDimension * 0.21f
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomePageClock(
    page1Keys: List<String>,
    pageFolders: List<FolderData>,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    pageCount: Int,
    isEditMode: Boolean,
    hiddenFolderId: String?,
    activeIconDrag: ActiveIconDrag?,
    activeFolderDrag: ActiveFolderDrag?,
    gyroTilt: Offset,
    gyroScale: Float,
    spatialFg: ImageBitmap?,
    favoritesAlpha: Float,
    onClockDrag: (Float, Float) -> Unit,
    onSlotBounds: (IconSlotRef, Rect) -> Unit,
    onFolderBounds: (String, Rect) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (IconSlotRef, AppEntry) -> Unit,
    onOpenFolder: (FolderData) -> Unit,
    onEditFolder: (FolderData) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onResizeFolder: (String, Int, Int) -> Unit,
    onMoveFolderPage: (String, Int) -> Unit,
    onStartDrag: (IconSlotRef, AppEntry) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onStartFolderDrag: (FolderData, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit,
    smartspaceRefreshKey: Int = 0,
    onRefreshSmartspace: () -> Unit = {},
    onRequestSmartspacePermissions: (Array<String>) -> Unit = {}
) {
    val density = LocalDensity.current
    val dateText = remember { SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date()) }
    val latestOnClockDrag by rememberUpdatedState(onClockDrag)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!settings.hideAtAGlance) {
                val ctx = LocalContext.current
                val (battPct, charging) = remember { SystemBridge.readBatteryStatus(ctx) }
                val nextAlarm = remember { if (settings.atAGlanceShowAlarm) SystemBridge.readNextAlarmText(ctx) else null }
                val textColor = Color.White
                val baseMod = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                Column(
                    modifier = if (settings.atAGlanceGlass) {
                        baseMod
                            .liquidGlass(settings.glassStyle, cornerOverride = 22.dp, alphaOverride = 0.22f)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    } else baseMod,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = dateText,
                        color = textColor,
                        fontSize = 21.sp,
                        fontWeight = if (settings.atAGlanceOutline) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clickable { SystemBridge.openCalendar(ctx) }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val weather by produceState(initialValue = SmartspaceProvider.getCachedWeather(ctx), smartspaceRefreshKey) {
                        value = withContext(Dispatchers.IO) { SmartspaceProvider.fetchWeather(ctx) }
                    }
                    val nextEvent by produceState<CalendarEventSummary?>(initialValue = null, smartspaceRefreshKey) {
                        value = withContext(Dispatchers.IO) { SmartspaceProvider.queryNextCalendarEvent(ctx) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                if (!SmartspaceProvider.hasLocationPermission(ctx)) {
                                    onRequestSmartspacePermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.READ_CALENDAR))
                                } else {
                                    onRefreshSmartspace()
                                }
                            }
                        ) {
                            Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(Color(0xFFFFB300)))
                            Spacer(Modifier.width(7.dp))
                            val wLabel = weather?.let { "${it.tempC}°C • ${it.condition}" } ?: "25°C"
                            Text(wLabel, color = textColor.copy(0.95f), fontSize = 15.sp, maxLines = 1)
                        }
                        if (nextEvent != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { SystemBridge.openCalendar(ctx) }
                            ) {
                                Icon(Icons.Rounded.Event, null, tint = Color(0xFF90CAF9), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${nextEvent!!.title} • ${nextEvent!!.timeLabel}", color = textColor.copy(0.90f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else if (!SmartspaceProvider.hasCalendarPermission(ctx)) {
                            Text(
                                text = "Sync calendar",
                                color = Color(0xFF90CAF9),
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    onRequestSmartspacePermissions(arrayOf(Manifest.permission.READ_CALENDAR))
                                }
                            )
                        }
                    }
                        if (settings.atAGlanceShowBattery && battPct >= 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                    null, tint = textColor.copy(0.9f), modifier = Modifier.size(15.dp)
                                )
                                Text("$battPct%", color = textColor.copy(0.9f), fontSize = 13.5.sp)
                            }
                        }
                        if (nextAlarm != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { SystemBridge.openClockApp(ctx) }
                            ) {
                                Icon(Icons.Rounded.Alarm, null, tint = textColor.copy(0.85f), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(nextAlarm, color = textColor.copy(0.88f), fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .offset(x = settings.clockOffsetX.dp, y = settings.clockOffsetY.dp)
                    .graphicsLayer {
                        translationX = gyroTilt.x * 16f * gyroScale
                        translationY = gyroTilt.y * 16f * gyroScale
                    }
                    .then(
                        if (isEditMode) {
                            Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.2.dp, Color(0xFFB3D1FF).copy(alpha = 0.72f), RoundedCornerShape(24.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        latestOnClockDrag(dragAmount.x / density.density, dragAmount.y / density.density)
                                    }
                                }
                                .padding(6.dp)
                        } else Modifier
                    )
            ) {
                Spatial3DClockHero(
                    face = settings.spatialClockFace,
                    sizeDp = settings.clockSizeDp,
                    glassStyle = settings.glassStyle,
                    clockOpacity = settings.clockOpacity,
                    dualTone = settings.spatialClockDualTone,
                    enable3DTilt = settings.spatial3DEnabled && settings.spatialClock3DTilt && !isEditMode,
                    gyroTilt = gyroTilt
                )
            }

            // Resizable folders dragged onto Page 1
            if (pageFolders.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().alpha(favoritesAlpha),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pageFolders.forEach { folder ->
                        ResizableHomeFolder(
                            folder = folder,
                            appMap = appMap,
                            settings = settings,
                            isEditMode = isEditMode,
                            isHiddenByMorph = hiddenFolderId == folder.id,
                            isDropHovered = activeIconDrag?.hoveredFolderId == folder.id,
                            isBeingDragged = activeFolderDrag?.folderId == folder.id,
                            pageCount = pageCount,
                            onBoundsChanged = { r -> onFolderBounds(folder.id, r) },
                            onLaunchApp = onLaunchApp,
                            onOpenFolder = { onOpenFolder(folder) },
                            onEditFolder = { onEditFolder(folder) },
                            onDeleteFolder = { onDeleteFolder(folder.id) },
                            onResizeFolder = { c, r -> onResizeFolder(folder.id, c, r) },
                            onMoveToPage = { p -> onMoveFolderPage(folder.id, p) },
                            onStartFolderDrag = { origin -> onStartFolderDrag(folder, origin) },
                            onFolderDragDelta = onFolderDragDelta,
                            onFolderDragEnd = onFolderDragEnd
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
        }

        if (spatialFg != null) {
            Image(
                bitmap = spatialFg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                        translationX = gyroTilt.x * 36f * gyroScale
                        translationY = gyroTilt.y * 36f * gyroScale
                    }
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .alpha(favoritesAlpha),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            page1Keys.take(settings.gridColumns.coerceIn(4, 6)).forEachIndexed { idx, key ->
                val app = appMap[key] ?: return@forEachIndexed
                val ref = IconSlotRef("p1", idx)
                EditableIconSlot(
                    ref = ref,
                    app = app,
                    settings = settings,
                    isEditMode = isEditMode,
                    isBeingDragged = activeIconDrag?.source == ref,
                    isHovered = activeIconDrag?.hoveredSlot == ref,
                    isFolderMergeHint = settings.dragCreatesFolder,
                    modifier = Modifier.weight(1f),
                    onBounds = { r -> onSlotBounds(ref, r) },
                    onClick = { onLaunchApp(app) },
                    onLongClick = { onLongPressApp(ref, app) },
                    onStartDrag = { onStartDrag(ref, app) },
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HomePageMain(
    homeBlocks: List<HomeBlock>,
    page2Keys: List<String>,
    pageFolders: List<FolderData>,
    appMap: Map<String, AppEntry>,
    hiddenFolderId: String?,
    mediaState: MediaPlaybackState,
    gyroTilt: Offset,
    settings: LauncherSettings,
    pageCount: Int,
    isEditMode: Boolean,
    activeIconDrag: ActiveIconDrag?,
    activeFolderDrag: ActiveFolderDrag?,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    contentAlpha: Float,
    onEnterEditMode: () -> Unit,
    onMoveBlock: (String, Int) -> Unit,
    onUpdateBlock: (String, (HomeBlock) -> HomeBlock) -> Unit,
    onRemoveAndroidWidget: (Int) -> Unit,
    onSlotBounds: (IconSlotRef, Rect) -> Unit,
    onFolderBoundsChanged: (String, Rect) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (IconSlotRef, AppEntry) -> Unit,
    onStartDrag: (IconSlotRef, AppEntry) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onOpenFolder: (FolderData) -> Unit,
    onEditFolder: (FolderData) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onResizeFolder: (String, Int, Int) -> Unit,
    onMoveFolderPage: (String, Int) -> Unit,
    onStartFolderDrag: (FolderData, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRequestMediaPermission: () -> Unit
) {
    val density = LocalDensity.current
    val cols = settings.gridColumns.coerceIn(4, 6)
    val primaryFolder = pageFolders.firstOrNull()
    val extraFolders = if (pageFolders.size > 1) pageFolders.drop(1) else emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .alpha(contentAlpha)
            .verticalScroll(rememberScrollState(), enabled = activeIconDrag == null && activeFolderDrag == null)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        homeBlocks.forEachIndexed { blockIdx, block ->
            val canMoveUp = blockIdx > 0
            val canMoveDown = blockIdx < homeBlocks.lastIndex
            val isWidgetBlock = block.type == HomeBlockType.SPATIAL_CLOCK ||
                block.type == HomeBlockType.MUSIC_PLAYER ||
                block.type == HomeBlockType.QUOTE_ROW ||
                block.type == HomeBlockType.ANDROID_WIDGET

            if (block.type == HomeBlockType.SPATIAL_CLOCK && !settings.spatialClockShowWidgetOnPage2) {
                return@forEachIndexed
            }
            if (block.type == HomeBlockType.MUSIC_PLAYER && !settings.showMusicWidget) {
                return@forEachIndexed
            }
            if (block.type == HomeBlockType.QUOTE_ROW && !settings.showQuoteWidget) {
                return@forEachIndexed
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(x = block.offsetX.dp, y = block.offsetY.dp)
                    .then(
                        if (isEditMode && isWidgetBlock) {
                            Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, Color(0xFFB3D1FF).copy(alpha = 0.58f), RoundedCornerShape(24.dp))
                                .padding(6.dp)
                        } else if (!isEditMode && isWidgetBlock) {
                            Modifier.combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = onEnterEditMode
                            )
                        } else Modifier
                    )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isEditMode && isWidgetBlock) {
                        WidgetEditToolbar(
                            label = when (block.type) {
                                HomeBlockType.SPATIAL_CLOCK -> "Clock"
                                HomeBlockType.MUSIC_PLAYER -> "Music"
                                HomeBlockType.QUOTE_ROW -> "Quote"
                                HomeBlockType.ANDROID_WIDGET -> "Widget"
                                else -> "Block"
                            },
                            canMoveUp = canMoveUp,
                            canMoveDown = canMoveDown,
                            showResize = block.type == HomeBlockType.ANDROID_WIDGET,
                            showRemove = block.type == HomeBlockType.ANDROID_WIDGET,
                            onMoveUp = { onMoveBlock(block.id, -1) },
                            onMoveDown = { onMoveBlock(block.id, 1) },
                            onFreeDrag = { dxPx, dyPx ->
                                onUpdateBlock(block.id) { cur ->
                                    cur.copy(
                                        offsetX = (cur.offsetX + dxPx / density.density).coerceIn(-120f, 120f),
                                        offsetY = (cur.offsetY + dyPx / density.density).coerceIn(-220f, 220f)
                                    )
                                }
                            },
                            onResizeDelta = { dH ->
                                onUpdateBlock(block.id) { cur ->
                                    val baseH = if (cur.heightDp > 0f) cur.heightDp else 160f
                                    cur.copy(heightDp = (baseH + dH).coerceIn(80f, 360f))
                                }
                            },
                            onResetOffset = { onUpdateBlock(block.id) { it.copy(offsetX = 0f, offsetY = 0f) } },
                            onRemove = { if (block.widgetId != -1) onRemoveAndroidWidget(block.widgetId) }
                        )
                    }

                    when (block.type) {
                        HomeBlockType.SPATIAL_CLOCK -> {
                            Spatial3DClockWidgetCard(
                                face = settings.spatialClockFace,
                                glassStyle = settings.glassStyle,
                                dualTone = settings.spatialClockDualTone,
                                enable3DTilt = settings.spatial3DEnabled && settings.spatialClock3DTilt && !isEditMode,
                                useGlassContainer = settings.spatialClockWidgetGlassBg,
                                gyroTilt = gyroTilt
                            )
                        }

                        HomeBlockType.APP_ROW_1 -> {
                            Page2AppRow(
                                startIdx = 0,
                                count = cols,
                                page2Keys = page2Keys,
                                appMap = appMap,
                                settings = settings,
                                isEditMode = isEditMode,
                                activeIconDrag = activeIconDrag,
                                onSlotBounds = onSlotBounds,
                                onLaunchApp = onLaunchApp,
                                onLongPressApp = onLongPressApp,
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onDragEnd = onDragEnd
                            )
                        }

                        HomeBlockType.APP_ROW_2 -> {
                            Page2AppRow(
                                startIdx = cols,
                                count = cols,
                                page2Keys = page2Keys,
                                appMap = appMap,
                                settings = settings,
                                isEditMode = isEditMode,
                                activeIconDrag = activeIconDrag,
                                onSlotBounds = onSlotBounds,
                                onLaunchApp = onLaunchApp,
                                onLongPressApp = onLongPressApp,
                                onStartDrag = onStartDrag,
                                onDragDelta = onDragDelta,
                                onDragEnd = onDragEnd
                            )
                        }

                        HomeBlockType.MUSIC_PLAYER -> {
                            GlassMusicWidget(
                                media = mediaState,
                                glassStyle = settings.glassStyle,
                                onPlayPause = onPlayPause,
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onRequestPermission = onRequestMediaPermission
                            )
                        }

                        HomeBlockType.FOLDER_ROW -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (primaryFolder != null) {
                                        ResizableHomeFolder(
                                            folder = primaryFolder,
                                            appMap = appMap,
                                            settings = settings,
                                            isEditMode = isEditMode,
                                            isHiddenByMorph = hiddenFolderId == primaryFolder.id,
                                            isDropHovered = activeIconDrag?.hoveredFolderId == primaryFolder.id,
                                            isBeingDragged = activeFolderDrag?.folderId == primaryFolder.id,
                                            pageCount = pageCount,
                                            onBoundsChanged = { r -> onFolderBoundsChanged(primaryFolder.id, r) },
                                            onLaunchApp = onLaunchApp,
                                            onOpenFolder = { onOpenFolder(primaryFolder) },
                                            onEditFolder = { onEditFolder(primaryFolder) },
                                            onDeleteFolder = { onDeleteFolder(primaryFolder.id) },
                                            onResizeFolder = { c, r -> onResizeFolder(primaryFolder.id, c, r) },
                                            onMoveToPage = { p -> onMoveFolderPage(primaryFolder.id, p) },
                                            onStartFolderDrag = { origin -> onStartFolderDrag(primaryFolder, origin) },
                                            onFolderDragDelta = onFolderDragDelta,
                                            onFolderDragEnd = onFolderDragEnd
                                        )
                                    }
                                    (10 until 13).forEach { slotIdx ->
                                        val key = page2Keys.getOrNull(slotIdx) ?: return@forEach
                                        val app = appMap[key] ?: return@forEach
                                        val ref = IconSlotRef("p2", slotIdx)
                                        EditableIconSlot(
                                            ref = ref,
                                            app = app,
                                            settings = settings,
                                            isEditMode = isEditMode,
                                            isBeingDragged = activeIconDrag?.source == ref,
                                            isHovered = activeIconDrag?.hoveredSlot == ref,
                                            isFolderMergeHint = settings.dragCreatesFolder,
                                            modifier = Modifier.weight(1f),
                                            onBounds = { r -> onSlotBounds(ref, r) },
                                            onClick = { onLaunchApp(app) },
                                            onLongClick = { onLongPressApp(ref, app) },
                                            onStartDrag = { onStartDrag(ref, app) },
                                            onDragDelta = onDragDelta,
                                            onDragEnd = onDragEnd
                                        )
                                    }
                                }

                                // Any extra resizable folders (1×1, 2×1, 2×2, 3×2, 3×3) created on Page 2!
                                if (extraFolders.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        extraFolders.forEach { folder ->
                                            ResizableHomeFolder(
                                                folder = folder,
                                                appMap = appMap,
                                                settings = settings,
                                                isEditMode = isEditMode,
                                                isHiddenByMorph = hiddenFolderId == folder.id,
                                                isDropHovered = activeIconDrag?.hoveredFolderId == folder.id,
                                                isBeingDragged = activeFolderDrag?.folderId == folder.id,
                                                pageCount = pageCount,
                                                onBoundsChanged = { r -> onFolderBoundsChanged(folder.id, r) },
                                                onLaunchApp = onLaunchApp,
                                                onOpenFolder = { onOpenFolder(folder) },
                                                onEditFolder = { onEditFolder(folder) },
                                                onDeleteFolder = { onDeleteFolder(folder.id) },
                                                onResizeFolder = { c, r -> onResizeFolder(folder.id, c, r) },
                                                onMoveToPage = { p -> onMoveFolderPage(folder.id, p) },
                                                onStartFolderDrag = { origin -> onStartFolderDrag(folder, origin) },
                                                onFolderDragDelta = onFolderDragDelta,
                                                onFolderDragEnd = onFolderDragEnd
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HomeBlockType.QUOTE_ROW -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(4f)
                                        .liquidGlass(
                                            settings.glassStyle,
                                            cornerOverride = settings.widgetCornerRadius.dp,
                                            alphaOverride = settings.widgetOpacity
                                        )
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Text("Remember", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = settings.customQuote,
                                        color = Color.White.copy(0.90f),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 17.sp
                                    )
                                }
                                val key = page2Keys.getOrNull(13)
                                val app = key?.let { appMap[it] }
                                if (app != null) {
                                    val ref = IconSlotRef("p2", 13)
                                    EditableIconSlot(
                                        ref = ref,
                                        app = app,
                                        settings = settings,
                                        isEditMode = isEditMode,
                                        isBeingDragged = activeIconDrag?.source == ref,
                                        isHovered = activeIconDrag?.hoveredSlot == ref,
                                        isFolderMergeHint = settings.dragCreatesFolder,
                                        modifier = Modifier.weight(1f),
                                        onBounds = { r -> onSlotBounds(ref, r) },
                                        onClick = { onLaunchApp(app) },
                                        onLongClick = { onLongPressApp(ref, app) },
                                        onStartDrag = { onStartDrag(ref, app) },
                                        onDragDelta = onDragDelta,
                                        onDragEnd = onDragEnd
                                    )
                                }
                            }
                        }

                        HomeBlockType.ANDROID_WIDGET -> {
                            val info = remember(block.widgetId) { appWidgetManager.getAppWidgetInfo(block.widgetId) }
                            if (info != null) {
                                val widgetHeight = (if (block.heightDp > 0f) block.heightDp else 180f).dp
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(widgetHeight)
                                        .liquidGlass(
                                            settings.glassStyle,
                                            cornerOverride = settings.widgetCornerRadius.dp,
                                            alphaOverride = settings.widgetOpacity
                                        )
                                        .padding(settings.widgetPaddingDp.dp)
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            appWidgetHost.createView(ctx, block.widgetId, info).apply {
                                                setAppWidget(block.widgetId, info)
                                            }
                                        },
                                        update = { view ->
                                            runCatching {
                                                val wDp = view.width / ctxDensity(view.context)
                                                if (wDp > 0f) {
                                                    view.updateAppWidgetSize(
                                                        null,
                                                        wDp.toInt(),
                                                        widgetHeight.value.toInt(),
                                                        wDp.toInt(),
                                                        widgetHeight.value.toInt()
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtraHomePage(
    pageIndex: Int,
    pageKeys: List<String>,
    pageFolders: List<FolderData>,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    pageCount: Int,
    isEditMode: Boolean,
    hiddenFolderId: String?,
    activeIconDrag: ActiveIconDrag?,
    activeFolderDrag: ActiveFolderDrag?,
    contentAlpha: Float,
    onSlotBounds: (IconSlotRef, Rect) -> Unit,
    onFolderBounds: (String, Rect) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (IconSlotRef, AppEntry) -> Unit,
    onStartDrag: (IconSlotRef, AppEntry) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onOpenFolder: (FolderData) -> Unit,
    onEditFolder: (FolderData) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onResizeFolder: (String, Int, Int) -> Unit,
    onMoveFolderPage: (String, Int) -> Unit,
    onStartFolderDrag: (FolderData, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit,
    onAddFolder: () -> Unit
) {
    val zone = "px_$pageIndex"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .alpha(contentAlpha)
            .verticalScroll(rememberScrollState(), enabled = activeIconDrag == null && activeFolderDrag == null)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (pageFolders.isEmpty() && pageKeys.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 120.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.AddToHomeScreen, null, tint = Color.White.copy(0.45f), modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Page ${pageIndex + 1}", color = Color.White.copy(0.75f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("Drag icons or folders here, or tap below", color = Color.White.copy(0.50f), fontSize = 12.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .liquidGlass(settings.glassStyle, cornerOverride = 18.dp, alphaOverride = 0.25f)
                            .clickable { onAddFolder() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add folder", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }

        if (pageFolders.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                pageFolders.forEach { folder ->
                    ResizableHomeFolder(
                        folder = folder,
                        appMap = appMap,
                        settings = settings,
                        isEditMode = isEditMode,
                        isHiddenByMorph = hiddenFolderId == folder.id,
                        isDropHovered = activeIconDrag?.hoveredFolderId == folder.id,
                        isBeingDragged = activeFolderDrag?.folderId == folder.id,
                        pageCount = pageCount,
                        onBoundsChanged = { r -> onFolderBounds(folder.id, r) },
                        onLaunchApp = onLaunchApp,
                        onOpenFolder = { onOpenFolder(folder) },
                        onEditFolder = { onEditFolder(folder) },
                        onDeleteFolder = { onDeleteFolder(folder.id) },
                        onResizeFolder = { c, r -> onResizeFolder(folder.id, c, r) },
                        onMoveToPage = { p -> onMoveFolderPage(folder.id, p) },
                        onStartFolderDrag = { origin -> onStartFolderDrag(folder, origin) },
                        onFolderDragDelta = onFolderDragDelta,
                        onFolderDragEnd = onFolderDragEnd
                    )
                }
            }
        }

        if (pageKeys.isNotEmpty()) {
            val cols = settings.gridColumns.coerceIn(4, 6)
            val rows = pageKeys.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEachIndexed { rIdx, slice ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        slice.forEachIndexed { cIdx, key ->
                            val idx = rIdx * cols + cIdx
                            val app = appMap[key]
                            if (app != null) {
                                val ref = IconSlotRef(zone, idx)
                                EditableIconSlot(
                                    ref = ref,
                                    app = app,
                                    settings = settings,
                                    isEditMode = isEditMode,
                                    isBeingDragged = activeIconDrag?.source == ref,
                                    isHovered = activeIconDrag?.hoveredSlot == ref,
                                    isFolderMergeHint = settings.dragCreatesFolder,
                                    modifier = Modifier.weight(1f),
                                    onBounds = { r -> onSlotBounds(ref, r) },
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onLongPressApp(ref, app) },
                                    onStartDrag = { onStartDrag(ref, app) },
                                    onDragDelta = onDragDelta,
                                    onDragEnd = onDragEnd
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        repeat(cols - slice.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Page2AppRow(
    startIdx: Int,
    count: Int,
    page2Keys: List<String>,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    isEditMode: Boolean,
    activeIconDrag: ActiveIconDrag?,
    onSlotBounds: (IconSlotRef, Rect) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (IconSlotRef, AppEntry) -> Unit,
    onStartDrag: (IconSlotRef, AppEntry) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    smartspaceRefreshTrigger: MutableState<Int> = remember { mutableIntStateOf(0) }
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (startIdx until (startIdx + count)).forEach { slotIdx ->
            val key = page2Keys.getOrNull(slotIdx)
            val app = key?.let { appMap[it] }
            if (app != null) {
                val ref = IconSlotRef("p2", slotIdx)
                EditableIconSlot(
                    ref = ref,
                    app = app,
                    settings = settings,
                    isEditMode = isEditMode,
                    isBeingDragged = activeIconDrag?.source == ref,
                    isHovered = activeIconDrag?.hoveredSlot == ref,
                    isFolderMergeHint = settings.dragCreatesFolder,
                    modifier = Modifier.weight(1f),
                    onBounds = { r -> onSlotBounds(ref, r) },
                    onClick = { onLaunchApp(app) },
                    onLongClick = { onLongPressApp(ref, app) },
                    onStartDrag = { onStartDrag(ref, app) },
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WidgetEditToolbar(
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    showResize: Boolean,
    showRemove: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onFreeDrag: (Float, Float) -> Unit,
    onResizeDelta: (Float) -> Unit,
    onResetOffset: () -> Unit,
    onRemove: () -> Unit
) {
    val latestFreeDrag by rememberUpdatedState(onFreeDrag)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .popupGlassSurface(cornerRadius = 16.dp, fillAlpha = 0.88f)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        latestFreeDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.OpenWith, "Drag", tint = Color(0xFFB3D1FF), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ArrowUpward, "Move Up", tint = if (canMoveUp) Color.White else Color.White.copy(0.28f), modifier = Modifier.size(22.dp).clickable(enabled = canMoveUp) { onMoveUp() }.padding(2.dp))
            Icon(Icons.Rounded.ArrowDownward, "Move Down", tint = if (canMoveDown) Color.White else Color.White.copy(0.28f), modifier = Modifier.size(22.dp).clickable(enabled = canMoveDown) { onMoveDown() }.padding(2.dp))
            if (showResize) {
                Icon(Icons.Rounded.Remove, "Shorter", tint = Color.White, modifier = Modifier.size(22.dp).clickable { onResizeDelta(-20f) }.padding(2.dp))
                Icon(Icons.Rounded.Add, "Taller", tint = Color.White, modifier = Modifier.size(22.dp).clickable { onResizeDelta(20f) }.padding(2.dp))
            }
            Icon(Icons.Rounded.CenterFocusStrong, "Reset Position", tint = Color.White.copy(0.85f), modifier = Modifier.size(22.dp).clickable { onResetOffset() }.padding(2.dp))
            if (showRemove) {
                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = Color(0xFFFF8A80), modifier = Modifier.size(22.dp).clickable { onRemove() }.padding(2.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditableIconSlot(
    ref: IconSlotRef,
    app: AppEntry,
    settings: LauncherSettings,
    isEditMode: Boolean,
    isBeingDragged: Boolean,
    isHovered: Boolean,
    isFolderMergeHint: Boolean,
    modifier: Modifier = Modifier,
    onBounds: (Rect) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onStartDrag: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    smartspaceRefreshTrigger: MutableState<Int> = remember { mutableIntStateOf(0) }
) {
    val latestOnStartDrag by rememberUpdatedState(onStartDrag)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                onBounds(Rect(coords.positionInRoot(), coords.size.toSize()))
            }
            .then(
                Modifier
                    .then(
                        if (isHovered) Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isFolderMergeHint) Color(0xFF4C8DF6).copy(alpha = 0.25f) else Color.Transparent)
                            .border(2.2.dp, Color(0xFF8AB4F8), RoundedCornerShape(16.dp))
                        else Modifier
                    )
                    .alpha(if (isBeingDragged) 0.25f else 1f)
            )
            .pointerInput(ref, app.componentKey, settings.layoutLock) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress == null) {
                        // Finger lifted before long-press timeout -> treat as tap if still within slop
                        val upEvent = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (upEvent != null && !upEvent.isConsumed) {
                            val dist = (upEvent.position - down.position).getDistance()
                            if (dist < viewConfiguration.touchSlop * 1.5f) {
                                upEvent.consume()
                                latestOnClick()
                            }
                        }
                    } else {
                        // Long-press triggered! Wait to see if user moves (drag) or lifts (context menu)
                        var dragging = false
                        var lastPos = longPress.position
                        val slop = viewConfiguration.touchSlop
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                if (dragging) {
                                    latestOnDragEnd()
                                } else {
                                    latestOnLongClick()
                                }
                                break
                            }
                            val delta = ch.position - lastPos
                            if (!dragging && (ch.position - longPress.position).getDistance() > slop) {
                                if (!settings.layoutLock) {
                                    dragging = true
                                    latestOnStartDrag()
                                    ch.consume()
                                    latestOnDragDelta(delta)
                                }
                            } else if (dragging) {
                                ch.consume()
                                latestOnDragDelta(delta)
                            }
                            lastPos = ch.position
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassAppIcon(app = app, settings = settings)
        if (settings.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                color = Color.White.copy(0.95f),
                fontSize = settings.labelSizeSp.sp,
                maxLines = if (settings.multiLineLabels) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppGridItem(
    app: AppEntry,
    settings: LauncherSettings,
    modifier: Modifier = Modifier,
    onBounds: ((Rect) -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .then(
                if (onBounds != null) {
                    Modifier.onGloballyPositioned { coords ->
                        onBounds(Rect(coords.positionInRoot(), coords.size.toSize()))
                    }
                } else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassAppIcon(app = app, settings = settings)
        if (settings.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                color = Color.White.copy(0.95f),
                fontSize = settings.labelSizeSp.sp,
                maxLines = if (settings.multiLineLabels) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun ctxDensity(context: Context): Float = context.resources.displayMetrics.density.coerceAtLeast(1f)

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

private fun launchApp(
    context: Context,
    app: AppEntry,
    originRect: Rect? = null,
    hostView: View? = null
) {
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName(app.packageName, app.className)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    }
    val options = if (hostView != null && originRect != null && originRect.width > 4f && originRect.height > 4f) {
        val x = originRect.left.roundToInt().coerceAtLeast(0)
        val y = originRect.top.roundToInt().coerceAtLeast(0)
        val w = originRect.width.roundToInt().coerceAtLeast(1)
        val h = originRect.height.roundToInt().coerceAtLeast(1)
        runCatching {
            ActivityOptions.makeScaleUpAnimation(hostView, x, y, w, h).toBundle()
        }.getOrNull()
    } else if (hostView != null) {
        val cx = (hostView.width / 2).coerceAtLeast(1)
        val cy = (hostView.height / 2).coerceAtLeast(1)
        runCatching {
            ActivityOptions.makeScaleUpAnimation(hostView, cx - 24, cy - 24, 48, 48).toBundle()
        }.getOrNull()
    } else null

    runCatching {
        if (options != null) context.startActivity(intent, options)
        else context.startActivity(intent)
    }
}

private fun openGoogleSearch(context: Context) {
    val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}

private fun openVoiceSearch(context: Context) {
    val intent = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}

private fun openGoogleLens(context: Context) {
    val lens = context.packageManager.getLaunchIntentForPackage("com.google.ar.lens")
        ?: Intent(Intent.ACTION_VIEW).apply { setPackage("com.google.android.googlequicksearchbox") }
    lens.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(lens) }
}

private fun expandNotificationShade(context: Context) {
    runCatching {
        val service = context.getSystemService("statusbar")
        val clazz = Class.forName("android.app.StatusBarManager")
        clazz.getMethod("expandNotificationsPanel").invoke(service)
    }
}
