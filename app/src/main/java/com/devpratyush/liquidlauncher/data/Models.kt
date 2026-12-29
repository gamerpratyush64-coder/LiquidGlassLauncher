package com.devpratyush.liquidlauncher.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

enum class AppCategory(val title: String, val shortLabel: String) {
    ALL("All Apps", "All"),
    COMMUNICATION("Communication", "Chat"),
    INTERNET("Internet", "Web"),
    GAMES("Games", "Games"),
    MEDIA("Media", "Media"),
    PRODUCTIVITY("Productivity", "Work"),
    UTILITIES("Utilities", "Tools"),
    SHOPPING("Shopping", "Shop")
}

@Immutable
data class CustomCategory(
    val id: String,
    val title: String,
    val iconKey: String = "star",
    val apps: List<String> = emptyList()
)

@Immutable
data class AppOverride(
    val componentKey: String,
    val customLabel: String = "",
    val hideBadge: Boolean = false,
    val swipeUpPackage: String = ""
)

enum class DrawerSortMode(val label: String, val subtitle: String) {
    AZ("A → Z", "Alphabetical order"),
    ZA("Z → A", "Reverse alphabetical order"),
    SMART_GROUPS("Smart Groups", "Grouped under category headers"),
    CATEGORY("Category", "Flat list ordered by category"),
    RECENTLY_UPDATED("Recently Updated", "Latest app updates first"),
    NEWEST_INSTALLED("Newest Installed", "Most recently installed first")
}

enum class IconShapePreset(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded"),
    TEARDROP("Teardrop")
}

enum class DockStyleMode(val label: String) {
    FLOATING("Floating Glass"),
    ATTACHED("Attached Pixel")
}

enum class BadgeStyle(val label: String) {
    DOT("Minimal Dot"),
    COUNT("Unread Count"),
    OFF("Hidden")
}

enum class PageTransitionStyle(val label: String) {
    SLIDE("Slide"),
    FADE("Fade"),
    DEPTH("Depth Zoom"),
    CUBE("Cube Tilt")
}

enum class HomeBlockType {
    SPATIAL_CLOCK,
    APP_ROW_1,
    APP_ROW_2,
    MUSIC_PLAYER,
    FOLDER_ROW,
    QUOTE_ROW,
    ANDROID_WIDGET
}

@Immutable
data class HomeBlock(
    val id: String,
    val type: HomeBlockType,
    val widgetId: Int = -1,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val heightDp: Float = 0f
)

@Immutable
data class AppEntry(
    val label: String,
    val packageName: String,
    val className: String,
    val componentKey: String,
    val icon: ImageBitmap,
    val category: AppCategory,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L
)

@Immutable
data class FolderData(
    val id: String,
    val title: String,
    val apps: List<String>,
    val isPill: Boolean = true,
    val page: Int = 1,
    val spanCols: Int = 2,
    val spanRows: Int = 1
) {
    val sizeLabel: String get() = "${spanCols}×${spanRows}"
}

@Immutable
data class IconPackInfo(
    val label: String,
    val packageName: String
)

@Immutable
data class IconSlotRef(
    val zone: String,
    val index: Int
)

@Immutable
data class ActiveIconDrag(
    val source: IconSlotRef,
    val app: AppEntry,
    val pointerPos: Offset,
    val hoveredSlot: IconSlotRef? = null,
    val hoveredFolderId: String? = null
)

@Immutable
data class ActiveFolderDrag(
    val folderId: String,
    val title: String,
    val pointerPos: Offset
)

enum class GlassPreset(val label: String) {
    IOS_CLEAR("iOS Clear"),
    COLOROS_AQUA("ColorOS Aqua"),
    FROSTED("Frosted"),
    CRYSTAL("Crystal Prism"),
    SMOKY("Smoky"),
    ULTRA_CLEAR("Ultra Clear")
}

@Immutable
data class GlassStyle(
    val blurIntensity: Float = 0.52f,
    val transparency: Float = 0.14f,
    val tintColorLong: Long = 0xFFEAF0FA,
    val refractionStrength: Float = 0.72f,
    val dispersionStrength: Float = 0.58f,
    val highlightStrength: Float = 0.75f,
    val borderOpacity: Float = 0.65f,
    val borderThickness: Float = 0.7f,
    val cornerRadius: Float = 26f,
    val shadowIntensity: Float = 0.0f,
    val backgroundDimming: Float = 0.08f
) {
    companion object {
        fun fromPreset(preset: GlassPreset): GlassStyle = when (preset) {
            GlassPreset.IOS_CLEAR -> GlassStyle(0.52f, 0.12f, 0xFFF2F6FF, 0.75f, 0.45f, 0.80f, 0.68f, 0.7f, 26f, 0f, 0.06f)
            GlassPreset.COLOROS_AQUA -> GlassStyle(0.62f, 0.16f, 0xFFE4F1FF, 0.88f, 0.72f, 0.85f, 0.75f, 0.8f, 28f, 0f, 0.08f)
            GlassPreset.FROSTED -> GlassStyle(0.85f, 0.22f, 0xFFF0F2F7, 0.42f, 0.28f, 0.60f, 0.55f, 0.7f, 26f, 0f, 0.10f)
            GlassPreset.CRYSTAL -> GlassStyle(0.34f, 0.10f, 0xFFDCEBFF, 0.96f, 0.92f, 0.92f, 0.82f, 0.9f, 28f, 0f, 0.05f)
            GlassPreset.SMOKY -> GlassStyle(0.58f, 0.26f, 0xFF1E222B, 0.68f, 0.50f, 0.65f, 0.52f, 0.7f, 26f, 0f, 0.20f)
            GlassPreset.ULTRA_CLEAR -> GlassStyle(0.18f, 0.06f, 0xFFFFFFFF, 0.82f, 0.60f, 0.72f, 0.58f, 0.6f, 26f, 0f, 0.02f)
        }
    }
}

enum class SpatialClockFace(val label: String) {
    FLUX_TALL("Flux Tall"),
    SPLIT_OUTLINE("Split Outline"),
    EXTRUDE_3D("3D Extrude"),
    CHROMATIC_3D("Chromatic 3D"),
    LIQUID_PILL("Liquid Glass Pill"),
    DOT_MATRIX("Nothing Dot"),
    RETRO_FLIP("Retro Flip"),
    FROSTED_ROUND("Frosted Round")
}

enum class GestureAction(val label: String) {
    OPEN_DRAWER("App Drawer"),
    OPEN_SETTINGS("Settings"),
    OPEN_SEARCH("Google Search"),
    EXPAND_NOTIFICATIONS("Notifications"),
    LOCK_SCREEN("Lock Screen"),
    OPEN_APP_VAULT("App Vault"),
    TOGGLE_AT_A_GLANCE("Toggle Smartspace"),
    OPEN_RAM_INFO("RAM Info"),
    NONE("None")
}

@Immutable
data class LauncherSettings(
    // Existing v5.0 Home Screen Settings
    val homePageCount: Int = 2,
    val gridColumns: Int = 5,
    val showLabels: Boolean = true,
    val labelSizeSp: Float = 11.5f,
    val clockSizeDp: Float = 216f,
    val clockOpacity: Float = 0.14f,
    val clockOffsetX: Float = 0f,
    val clockOffsetY: Float = 0f,
    val customQuote: String = "\"Work hard, study well, and eat and sleep plenty.\"\n~Master Roshi",

    // Existing v5.0 Icons
    val selectedIconPack: String? = null,
    val monochromeGlassIcons: Boolean = false,
    val iconSizeDp: Float = 56f,
    val iconCornerRadiusDp: Float = 18f,
    val iconForegroundScale: Float = 0.72f,
    val iconGlassOpacity: Float = 0.36f,
    val iconBorderThickness: Float = 0.65f,
    val showNotificationBadges: Boolean = true,

    // Existing v5.0 App Drawer
    val useSmartCategories: Boolean = true,
    val showVerticalIndexer: Boolean = false,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.AZ,
    val drawerColumns: Int = 4,
    val drawerOpacity: Float = 0.80f,
    val hideDragHandle: Boolean = false,
    val hiddenApps: List<String> = emptyList(),

    // Existing v5.0 Dock & Search
    val disableDock: Boolean = false,
    val dockIconCount: Int = 5,
    val dockHeightDp: Float = 72f,
    val showSearchBar: Boolean = true,
    val searchBelowDock: Boolean = true,

    // Existing v5.0 Folders
    val folderPillStyle: Boolean = true,
    val dragCreatesFolder: Boolean = true,

    // Existing v5.0 Widgets
    val widgetOpacity: Float = 0.16f,
    val widgetCornerRadius: Float = 26f,
    val widgetPaddingDp: Float = 16f,
    val showMusicWidget: Boolean = false,
    val showQuoteWidget: Boolean = false,
    val autoAddNewApps: Boolean = true,

    // Existing v5.0 Gestures
    val swipeUpAction: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.EXPAND_NOTIFICATIONS,
    val doubleTapAction: GestureAction = GestureAction.OPEN_SETTINGS,

    // Existing v5.0 Animations & Status Bar
    val animationDurationMs: Int = 175,
    val hideStatusBar: Boolean = false,

    // Existing v5.0 Spatial 3D Depth & Clock Engine
    val spatial3DEnabled: Boolean = true,
    val spatialGyroIntensity: Float = 0.55f,
    val spatialSwipeParallax: Float = 0.45f,
    val spatialClockBehindSubject: Boolean = true,
    val spatialClockFace: SpatialClockFace = SpatialClockFace.FLUX_TALL,
    val spatialClockDualTone: Boolean = true,
    val spatialClock3DTilt: Boolean = true,
    val spatialClockShowWidgetOnPage2: Boolean = true,
    val spatialClockWidgetGlassBg: Boolean = false,

    // Existing v5.0 Real-Time Optical Liquid Glass Engine
    val activePreset: GlassPreset = GlassPreset.IOS_CLEAR,
    val glassStyle: GlassStyle = GlassStyle.fromPreset(GlassPreset.IOS_CLEAR),

    // ---- NEW v6.0 Stock Pixel + PLenhanced Additive Options (Defaults Preserve v5.0!) ----
    val iconicPixelApplied: Boolean = false,
    // Smartspace / At a Glance
    val hideAtAGlance: Boolean = false,
    val atAGlanceOutline: Boolean = false,
    val atAGlanceGlass: Boolean = false,
    val atAGlanceShowBattery: Boolean = false,
    val atAGlanceShowAlarm: Boolean = true,
    val forceDarkStatusBarIcons: Boolean = false,
    // Layout, Scroll & Performance
    val layoutLock: Boolean = false,
    val hidePageIndicator: Boolean = false,
    val hideTopShadow: Boolean = false,
    val endlessLoopScroll: Boolean = false,
    val disableWallpaperZoom: Boolean = false,
    val disableAppDrawerMode: Boolean = false,
    val pageTransitionStyle: PageTransitionStyle = PageTransitionStyle.SLIDE,
    val hideGesturePillSpace: Boolean = false,
    val batterySaverSolidMode: Boolean = true,
    // Dock Customization
    val dockStyle: DockStyleMode = DockStyleMode.FLOATING,
    val dockCornerRadiusDp: Float = 30f,
    val dockBottomMarginDp: Float = 10f,
    val dockHorizontalMarginDp: Float = 12f,
    // Folder Customization
    val folderCoverMode: Boolean = false,
    val folderBgOpacity: Float = 0.26f,
    val folderExpandedColumns: Int = 3,
    // Icons & Badges Customization
    val iconShape: IconShapePreset = IconShapePreset.SQUIRCLE,
    val multiLineLabels: Boolean = false,
    val badgeStyle: BadgeStyle = BadgeStyle.DOT,
    val themedIconsInDrawer: Boolean = true,
    val forceThemedIcons: Boolean = true,
    // App Drawer Customization
    val showDrawerSuggestions: Boolean = true,
    val drawerRowHeightMultiplier: Float = 1.0f,
    val drawerScrollFade: Boolean = false,
    val hideDrawerScrollbar: Boolean = false,
    val hideDrawerSearchBar: Boolean = false,
    val drawerTabsBottom: Boolean = false,
    val quickLaunchSoleMatch: Boolean = false,
    val vaultPinHash: String = "",
    // Gestures, RAM Pill & Dev Options
    val pinchInAction: GestureAction = GestureAction.OPEN_SETTINGS,
    val pinchOutAction: GestureAction = GestureAction.OPEN_DRAWER,
    val showRamPill: Boolean = false,
    val ramPillShowZram: Boolean = true,
    val enablePerIconGestures: Boolean = false,
    val developerOptionsUnlocked: Boolean = false
) {
    /**
     * Applies the exact Iconic Pixel Style baseline without deleting user's apps, folders, or widgets.
     */
    fun withIconicPixelPreset(): LauncherSettings = copy(
        iconicPixelApplied = true,
        gridColumns = 5,
        showLabels = true,
        multiLineLabels = false,
        hideAtAGlance = false,
        atAGlanceOutline = false,
        atAGlanceGlass = false,
        disableDock = false,
        dockStyle = DockStyleMode.ATTACHED,
        dockIconCount = 5,
        dockCornerRadiusDp = 0f,
        dockBottomMarginDp = 0f,
        dockHorizontalMarginDp = 0f,
        showSearchBar = true,
        searchBelowDock = true,
        folderCoverMode = false,
        folderExpandedColumns = 3,
        hidePageIndicator = false,
        hideTopShadow = false,
        endlessLoopScroll = false,
        disableWallpaperZoom = false,
        pageTransitionStyle = PageTransitionStyle.SLIDE,
        drawerColumns = 5,
        drawerRowHeightMultiplier = 1.0f,
        hideDrawerSearchBar = false,
        hideGesturePillSpace = false,
        iconShape = IconShapePreset.CIRCLE,
        iconSizeDp = 56f,
        monochromeGlassIcons = true,
        themedIconsInDrawer = true,
        forceThemedIcons = true,
        showNotificationBadges = true,
        badgeStyle = BadgeStyle.DOT
    )

    fun withLiquidGlassDefaults(): LauncherSettings = copy(
        iconicPixelApplied = false,
        dockStyle = DockStyleMode.FLOATING,
        dockCornerRadiusDp = 30f,
        dockBottomMarginDp = 10f,
        dockHorizontalMarginDp = 12f,
        iconShape = IconShapePreset.SQUIRCLE,
        drawerColumns = 4,
        folderCoverMode = false,
        activePreset = GlassPreset.IOS_CLEAR,
        glassStyle = GlassStyle.fromPreset(GlassPreset.IOS_CLEAR)
    )
}
