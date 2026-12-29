package com.devpratyush.liquidlauncher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LayoutStore(private val context: Context) {
    private val foldersFile get() = File(context.filesDir, "launcher_folders.json")
    private val categoriesFile get() = File(context.filesDir, "launcher_custom_categories.json")
    private val blocksFile get() = File(context.filesDir, "launcher_blocks.json")
    private val overridesFile get() = File(context.filesDir, "app_overrides.json")
    private val usageFile get() = File(context.filesDir, "app_usage_counts.json")
    private val prefs get() = context.getSharedPreferences("liquid_prefs_v43", Context.MODE_PRIVATE)

    fun saveSettings(s: LauncherSettings) {
        prefs.edit()
            .putString("settings_json", settingsToJson(s).toString())
            .putBoolean("v45_migrated", true)
            .putBoolean("v46_migrated", true)
            .putBoolean("v47_migrated", true)
            .apply()
    }

    fun loadSettings(): LauncherSettings {
        val raw = prefs.getString("settings_json", null) ?: return LauncherSettings()
        var parsed = runCatching { jsonToSettings(JSONObject(raw)) }.getOrDefault(LauncherSettings())
        if (!prefs.getBoolean("v45_migrated", false)) {
            parsed = parsed.copy(
                activePreset = GlassPreset.IOS_CLEAR,
                glassStyle = GlassStyle.fromPreset(GlassPreset.IOS_CLEAR),
                drawerOpacity = 0.80f,
                iconGlassOpacity = 0.36f
            )
        }
        if (!prefs.getBoolean("v47_migrated", false)) {
            parsed = parsed.copy(
                useSmartCategories = true,
                showVerticalIndexer = false,
                drawerSortMode = DrawerSortMode.AZ,
                drawerColumns = 4,
                drawerOpacity = 0.80f
            )
        }
        if (!prefs.getBoolean("v61_migrated", false)) {
            parsed = parsed.copy(
                monochromeGlassIcons = false,
                showMusicWidget = false,
                showQuoteWidget = false,
                autoAddNewApps = true
            )
            prefs.edit().putBoolean("v61_migrated", true).apply()
            saveSettings(parsed)
        }
        return parsed
    }

    fun exportBackupJson(s: LauncherSettings): String = settingsToJson(s).toString(2)

    fun importBackupJson(raw: String): LauncherSettings? = runCatching {
        val parsed = jsonToSettings(JSONObject(raw))
        saveSettings(parsed)
        parsed
    }.getOrNull()

    fun exportHomeBackupJson(
        s: LauncherSettings,
        folders: List<FolderData>,
        page1: List<String>,
        page2: List<String>,
        dock: List<String>,
        blocks: List<HomeBlock>
    ): String {
        val root = JSONObject()
            .put("backupScope", "home")
            .put("settings", JSONObject()
                .put("homePageCount", s.homePageCount)
                .put("gridColumns", s.gridColumns)
                .put("clockSizeDp", s.clockSizeDp)
                .put("clockOffsetX", s.clockOffsetX)
                .put("clockOffsetY", s.clockOffsetY)
                .put("customQuote", s.customQuote)
                .put("dockStyle", s.dockStyle.name)
                .put("dockIconCount", s.dockIconCount)
                .put("dockCornerRadiusDp", s.dockCornerRadiusDp)
                .put("dockBottomMarginDp", s.dockBottomMarginDp)
                .put("dockHorizontalMarginDp", s.dockHorizontalMarginDp)
                .put("showSearchBar", s.showSearchBar)
                .put("searchBelowDock", s.searchBelowDock)
                .put("hideAtAGlance", s.hideAtAGlance)
                .put("atAGlanceOutline", s.atAGlanceOutline)
                .put("atAGlanceGlass", s.atAGlanceGlass)
                .put("folderCoverMode", s.folderCoverMode)
                .put("folderBgOpacity", s.folderBgOpacity)
                .put("folderExpandedColumns", s.folderExpandedColumns)
                .put("layoutLock", s.layoutLock)
            )
            .put("page1Keys", JSONArray(page1))
            .put("page2Keys", JSONArray(page2))
            .put("dockKeys", JSONArray(dock))
            .put("folders", foldersToJsonArray(folders))
            .put("blocks", blocksToJsonArray(blocks))
        return root.toString(2)
    }

    fun importHomeBackupJson(raw: String, currentSettings: LauncherSettings): LauncherSettings? = runCatching {
        val root = JSONObject(raw)
        if (root.optString("backupScope") != "home") return null
        val so = root.optJSONObject("settings")
        val updated = if (so != null) {
            currentSettings.copy(
                homePageCount = so.optInt("homePageCount", currentSettings.homePageCount).coerceIn(2, 5),
                gridColumns = so.optInt("gridColumns", currentSettings.gridColumns).coerceIn(4, 6),
                clockSizeDp = so.optDouble("clockSizeDp", currentSettings.clockSizeDp.toDouble()).toFloat(),
                clockOffsetX = so.optDouble("clockOffsetX", currentSettings.clockOffsetX.toDouble()).toFloat(),
                clockOffsetY = so.optDouble("clockOffsetY", currentSettings.clockOffsetY.toDouble()).toFloat(),
                customQuote = so.optString("customQuote", currentSettings.customQuote),
                dockStyle = runCatching { DockStyleMode.valueOf(so.optString("dockStyle")) }.getOrDefault(currentSettings.dockStyle),
                dockIconCount = so.optInt("dockIconCount", currentSettings.dockIconCount).coerceIn(4, 6),
                dockCornerRadiusDp = so.optDouble("dockCornerRadiusDp", currentSettings.dockCornerRadiusDp.toDouble()).toFloat(),
                dockBottomMarginDp = so.optDouble("dockBottomMarginDp", currentSettings.dockBottomMarginDp.toDouble()).toFloat(),
                dockHorizontalMarginDp = so.optDouble("dockHorizontalMarginDp", currentSettings.dockHorizontalMarginDp.toDouble()).toFloat(),
                showSearchBar = so.optBoolean("showSearchBar", currentSettings.showSearchBar),
                searchBelowDock = so.optBoolean("searchBelowDock", currentSettings.searchBelowDock),
                hideAtAGlance = so.optBoolean("hideAtAGlance", currentSettings.hideAtAGlance),
                atAGlanceOutline = so.optBoolean("atAGlanceOutline", currentSettings.atAGlanceOutline),
                atAGlanceGlass = so.optBoolean("atAGlanceGlass", currentSettings.atAGlanceGlass),
                folderCoverMode = so.optBoolean("folderCoverMode", currentSettings.folderCoverMode),
                folderBgOpacity = so.optDouble("folderBgOpacity", currentSettings.folderBgOpacity.toDouble()).toFloat(),
                folderExpandedColumns = so.optInt("folderExpandedColumns", currentSettings.folderExpandedColumns).coerceIn(3, 4),
                layoutLock = so.optBoolean("layoutLock", currentSettings.layoutLock)
            )
        } else currentSettings
        saveSettings(updated)
        root.optJSONArray("page1Keys")?.let { arr -> savePage1Apps(List(arr.length()) { arr.getString(it) }) }
        root.optJSONArray("page2Keys")?.let { arr -> savePage2Apps(List(arr.length()) { arr.getString(it) }) }
        root.optJSONArray("dockKeys")?.let { arr -> saveDock(List(arr.length()) { arr.getString(it) }) }
        root.optJSONArray("folders")?.let { arr -> saveFolders(parseFoldersArray(arr)) }
        root.optJSONArray("blocks")?.let { arr -> saveHomeBlocks(parseBlocksArray(arr)) }
        updated
    }.getOrNull()

    fun exportDrawerBackupJson(
        s: LauncherSettings,
        customCategories: List<CustomCategory>,
        overrides: Map<String, AppOverride>
    ): String {
        val catsArr = JSONArray()
        customCategories.forEach { c ->
            catsArr.put(JSONObject().put("id", c.id).put("title", c.title).put("iconKey", c.iconKey).put("apps", JSONArray(c.apps)))
        }
        val ovObj = JSONObject()
        overrides.forEach { (k, ov) ->
            ovObj.put(k, JSONObject().put("customLabel", ov.customLabel).put("hideBadge", ov.hideBadge).put("swipeUpPackage", ov.swipeUpPackage))
        }
        return JSONObject()
            .put("backupScope", "drawer")
            .put("useSmartCategories", s.useSmartCategories)
            .put("showVerticalIndexer", s.showVerticalIndexer)
            .put("drawerSortMode", s.drawerSortMode.name)
            .put("drawerColumns", s.drawerColumns)
            .put("drawerOpacity", s.drawerOpacity)
            .put("hideDragHandle", s.hideDragHandle)
            .put("hiddenApps", JSONArray(s.hiddenApps))
            .put("showDrawerSuggestions", s.showDrawerSuggestions)
            .put("drawerRowHeightMultiplier", s.drawerRowHeightMultiplier)
            .put("drawerScrollFade", s.drawerScrollFade)
            .put("hideDrawerScrollbar", s.hideDrawerScrollbar)
            .put("hideDrawerSearchBar", s.hideDrawerSearchBar)
            .put("drawerTabsBottom", s.drawerTabsBottom)
            .put("quickLaunchSoleMatch", s.quickLaunchSoleMatch)
            .put("customCategories", catsArr)
            .put("overrides", ovObj)
            .toString(2)
    }

    fun importDrawerBackupJson(raw: String, currentSettings: LauncherSettings): LauncherSettings? = runCatching {
        val root = JSONObject(raw)
        if (root.optString("backupScope") != "drawer") return null
        val hiddenArr = root.optJSONArray("hiddenApps")
        val hidden = if (hiddenArr != null) List(hiddenArr.length()) { hiddenArr.getString(it) } else currentSettings.hiddenApps
        val updated = currentSettings.copy(
            useSmartCategories = root.optBoolean("useSmartCategories", currentSettings.useSmartCategories),
            showVerticalIndexer = root.optBoolean("showVerticalIndexer", currentSettings.showVerticalIndexer),
            drawerSortMode = runCatching { DrawerSortMode.valueOf(root.optString("drawerSortMode")) }.getOrDefault(currentSettings.drawerSortMode),
            drawerColumns = root.optInt("drawerColumns", currentSettings.drawerColumns).coerceIn(4, 5),
            drawerOpacity = root.optDouble("drawerOpacity", currentSettings.drawerOpacity.toDouble()).toFloat(),
            hideDragHandle = root.optBoolean("hideDragHandle", currentSettings.hideDragHandle),
            hiddenApps = hidden,
            showDrawerSuggestions = root.optBoolean("showDrawerSuggestions", currentSettings.showDrawerSuggestions),
            drawerRowHeightMultiplier = root.optDouble("drawerRowHeightMultiplier", currentSettings.drawerRowHeightMultiplier.toDouble()).toFloat().coerceIn(0.85f, 1.4f),
            drawerScrollFade = root.optBoolean("drawerScrollFade", currentSettings.drawerScrollFade),
            hideDrawerScrollbar = root.optBoolean("hideDrawerScrollbar", currentSettings.hideDrawerScrollbar),
            hideDrawerSearchBar = root.optBoolean("hideDrawerSearchBar", currentSettings.hideDrawerSearchBar),
            drawerTabsBottom = root.optBoolean("drawerTabsBottom", currentSettings.drawerTabsBottom),
            quickLaunchSoleMatch = root.optBoolean("quickLaunchSoleMatch", currentSettings.quickLaunchSoleMatch)
        )
        saveSettings(updated)
        root.optJSONArray("customCategories")?.let { arr ->
            val list = List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val aa = o.optJSONArray("apps")
                CustomCategory(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    iconKey = o.optString("iconKey", "star"),
                    apps = if (aa != null) List(aa.length()) { aa.getString(it) } else emptyList()
                )
            }
            saveCustomCategories(list)
        }
        root.optJSONObject("overrides")?.let { ovObj ->
            val map = HashMap<String, AppOverride>()
            val keys = ovObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = ovObj.getJSONObject(k)
                map[k] = AppOverride(k, o.optString("customLabel", ""), o.optBoolean("hideBadge", false), o.optString("swipeUpPackage", ""))
            }
            saveAppOverrides(map)
        }
        updated
    }.getOrNull()

    private fun settingsToJson(s: LauncherSettings): JSONObject {
        val g = s.glassStyle
        val glassObj = JSONObject()
            .put("blurIntensity", g.blurIntensity)
            .put("transparency", g.transparency)
            .put("tintColorLong", g.tintColorLong)
            .put("refractionStrength", g.refractionStrength)
            .put("dispersionStrength", g.dispersionStrength)
            .put("highlightStrength", g.highlightStrength)
            .put("borderOpacity", g.borderOpacity)
            .put("borderThickness", g.borderThickness)
            .put("cornerRadius", g.cornerRadius)
            .put("shadowIntensity", g.shadowIntensity)
            .put("backgroundDimming", g.backgroundDimming)

        return JSONObject()
            .put("homePageCount", s.homePageCount)
            .put("gridColumns", s.gridColumns)
            .put("showLabels", s.showLabels)
            .put("labelSizeSp", s.labelSizeSp)
            .put("clockSizeDp", s.clockSizeDp)
            .put("clockOpacity", s.clockOpacity)
            .put("clockOffsetX", s.clockOffsetX)
            .put("clockOffsetY", s.clockOffsetY)
            .put("customQuote", s.customQuote)
            .put("selectedIconPack", s.selectedIconPack ?: "")
            .put("monochromeGlassIcons", s.monochromeGlassIcons)
            .put("iconSizeDp", s.iconSizeDp)
            .put("iconCornerRadiusDp", s.iconCornerRadiusDp)
            .put("iconForegroundScale", s.iconForegroundScale)
            .put("iconGlassOpacity", s.iconGlassOpacity)
            .put("iconBorderThickness", s.iconBorderThickness)
            .put("showNotificationBadges", s.showNotificationBadges)
            .put("useSmartCategories", s.useSmartCategories)
            .put("showVerticalIndexer", s.showVerticalIndexer)
            .put("drawerSortMode", s.drawerSortMode.name)
            .put("drawerColumns", s.drawerColumns)
            .put("drawerOpacity", s.drawerOpacity)
            .put("hideDragHandle", s.hideDragHandle)
            .put("hiddenApps", JSONArray(s.hiddenApps))
            .put("disableDock", s.disableDock)
            .put("dockIconCount", s.dockIconCount)
            .put("dockHeightDp", s.dockHeightDp)
            .put("showSearchBar", s.showSearchBar)
            .put("searchBelowDock", s.searchBelowDock)
            .put("folderPillStyle", s.folderPillStyle)
            .put("dragCreatesFolder", s.dragCreatesFolder)
            .put("widgetOpacity", s.widgetOpacity)
            .put("widgetCornerRadius", s.widgetCornerRadius)
            .put("widgetPaddingDp", s.widgetPaddingDp)
            .put("showMusicWidget", s.showMusicWidget)
            .put("showQuoteWidget", s.showQuoteWidget)
            .put("autoAddNewApps", s.autoAddNewApps)
            .put("swipeUpAction", s.swipeUpAction.name)
            .put("swipeDownAction", s.swipeDownAction.name)
            .put("doubleTapAction", s.doubleTapAction.name)
            .put("animationDurationMs", s.animationDurationMs)
            .put("hideStatusBar", s.hideStatusBar)
            .put("spatial3DEnabled", s.spatial3DEnabled)
            .put("spatialGyroIntensity", s.spatialGyroIntensity)
            .put("spatialSwipeParallax", s.spatialSwipeParallax)
            .put("spatialClockBehindSubject", s.spatialClockBehindSubject)
            .put("spatialClockFace", s.spatialClockFace.name)
            .put("spatialClockDualTone", s.spatialClockDualTone)
            .put("spatialClock3DTilt", s.spatialClock3DTilt)
            .put("spatialClockShowWidgetOnPage2", s.spatialClockShowWidgetOnPage2)
            .put("spatialClockWidgetGlassBg", s.spatialClockWidgetGlassBg)
            .put("activePreset", s.activePreset.name)
            .put("glassStyle", glassObj)
            // v6.0 fields
            .put("iconicPixelApplied", s.iconicPixelApplied)
            .put("hideAtAGlance", s.hideAtAGlance)
            .put("atAGlanceOutline", s.atAGlanceOutline)
            .put("atAGlanceGlass", s.atAGlanceGlass)
            .put("atAGlanceShowBattery", s.atAGlanceShowBattery)
            .put("atAGlanceShowAlarm", s.atAGlanceShowAlarm)
            .put("forceDarkStatusBarIcons", s.forceDarkStatusBarIcons)
            .put("layoutLock", s.layoutLock)
            .put("hidePageIndicator", s.hidePageIndicator)
            .put("hideTopShadow", s.hideTopShadow)
            .put("endlessLoopScroll", s.endlessLoopScroll)
            .put("disableWallpaperZoom", s.disableWallpaperZoom)
            .put("disableAppDrawerMode", s.disableAppDrawerMode)
            .put("pageTransitionStyle", s.pageTransitionStyle.name)
            .put("hideGesturePillSpace", s.hideGesturePillSpace)
            .put("batterySaverSolidMode", s.batterySaverSolidMode)
            .put("dockStyle", s.dockStyle.name)
            .put("dockCornerRadiusDp", s.dockCornerRadiusDp)
            .put("dockBottomMarginDp", s.dockBottomMarginDp)
            .put("dockHorizontalMarginDp", s.dockHorizontalMarginDp)
            .put("folderCoverMode", s.folderCoverMode)
            .put("folderBgOpacity", s.folderBgOpacity)
            .put("folderExpandedColumns", s.folderExpandedColumns)
            .put("iconShape", s.iconShape.name)
            .put("multiLineLabels", s.multiLineLabels)
            .put("badgeStyle", s.badgeStyle.name)
            .put("themedIconsInDrawer", s.themedIconsInDrawer)
            .put("forceThemedIcons", s.forceThemedIcons)
            .put("showDrawerSuggestions", s.showDrawerSuggestions)
            .put("drawerRowHeightMultiplier", s.drawerRowHeightMultiplier)
            .put("drawerScrollFade", s.drawerScrollFade)
            .put("hideDrawerScrollbar", s.hideDrawerScrollbar)
            .put("hideDrawerSearchBar", s.hideDrawerSearchBar)
            .put("drawerTabsBottom", s.drawerTabsBottom)
            .put("quickLaunchSoleMatch", s.quickLaunchSoleMatch)
            .put("vaultPinHash", s.vaultPinHash)
            .put("pinchInAction", s.pinchInAction.name)
            .put("pinchOutAction", s.pinchOutAction.name)
            .put("showRamPill", s.showRamPill)
            .put("ramPillShowZram", s.ramPillShowZram)
            .put("enablePerIconGestures", s.enablePerIconGestures)
            .put("developerOptionsUnlocked", s.developerOptionsUnlocked)
    }

    private fun jsonToSettings(o: JSONObject): LauncherSettings {
        val g = o.optJSONObject("glassStyle")
        val glass = if (g != null) {
            GlassStyle(
                blurIntensity = g.optDouble("blurIntensity", 0.52).toFloat(),
                transparency = g.optDouble("transparency", 0.12).toFloat(),
                tintColorLong = g.optLong("tintColorLong", 0xFFF2F6FF),
                refractionStrength = g.optDouble("refractionStrength", 0.75).toFloat(),
                dispersionStrength = g.optDouble("dispersionStrength", 0.45).toFloat(),
                highlightStrength = g.optDouble("highlightStrength", 0.80).toFloat(),
                borderOpacity = g.optDouble("borderOpacity", 0.68).toFloat(),
                borderThickness = g.optDouble("borderThickness", 0.7).toFloat(),
                cornerRadius = g.optDouble("cornerRadius", 26.0).toFloat(),
                shadowIntensity = g.optDouble("shadowIntensity", 0.0).toFloat(),
                backgroundDimming = g.optDouble("backgroundDimming", 0.06).toFloat()
            )
        } else GlassStyle()

        val hiddenArr = o.optJSONArray("hiddenApps")
        val hidden = if (hiddenArr != null) List(hiddenArr.length()) { hiddenArr.getString(it) } else emptyList()
        val pack = o.optString("selectedIconPack", "").ifBlank { null }

        return LauncherSettings(
            homePageCount = o.optInt("homePageCount", 2).coerceIn(2, 5),
            gridColumns = o.optInt("gridColumns", 5).coerceIn(4, 6),
            showLabels = o.optBoolean("showLabels", true),
            labelSizeSp = o.optDouble("labelSizeSp", 11.5).toFloat(),
            clockSizeDp = o.optDouble("clockSizeDp", 216.0).toFloat(),
            clockOpacity = o.optDouble("clockOpacity", 0.14).toFloat(),
            clockOffsetX = o.optDouble("clockOffsetX", 0.0).toFloat(),
            clockOffsetY = o.optDouble("clockOffsetY", 0.0).toFloat(),
            customQuote = o.optString("customQuote", "\"Work hard, study well, and eat and sleep plenty.\"\n~Master Roshi"),
            selectedIconPack = pack,
            monochromeGlassIcons = o.optBoolean("monochromeGlassIcons", false),
            iconSizeDp = o.optDouble("iconSizeDp", 56.0).toFloat(),
            iconCornerRadiusDp = o.optDouble("iconCornerRadiusDp", 18.0).toFloat(),
            iconForegroundScale = o.optDouble("iconForegroundScale", 0.72).toFloat(),
            iconGlassOpacity = o.optDouble("iconGlassOpacity", 0.36).toFloat(),
            iconBorderThickness = o.optDouble("iconBorderThickness", 0.65).toFloat(),
            showNotificationBadges = o.optBoolean("showNotificationBadges", true),
            useSmartCategories = o.optBoolean("useSmartCategories", true),
            showVerticalIndexer = o.optBoolean("showVerticalIndexer", false),
            drawerSortMode = runCatching { DrawerSortMode.valueOf(o.optString("drawerSortMode")) }.getOrDefault(DrawerSortMode.AZ),
            drawerColumns = o.optInt("drawerColumns", 4).coerceIn(4, 5),
            drawerOpacity = o.optDouble("drawerOpacity", 0.80).toFloat(),
            hideDragHandle = o.optBoolean("hideDragHandle", false),
            hiddenApps = hidden,
            disableDock = o.optBoolean("disableDock", false),
            dockIconCount = o.optInt("dockIconCount", 5).coerceIn(4, 6),
            dockHeightDp = o.optDouble("dockHeightDp", 72.0).toFloat(),
            showSearchBar = o.optBoolean("showSearchBar", true),
            searchBelowDock = o.optBoolean("searchBelowDock", true),
            folderPillStyle = o.optBoolean("folderPillStyle", true),
            dragCreatesFolder = o.optBoolean("dragCreatesFolder", true),
            widgetOpacity = o.optDouble("widgetOpacity", 0.16).toFloat(),
            widgetCornerRadius = o.optDouble("widgetCornerRadius", 26.0).toFloat(),
            widgetPaddingDp = o.optDouble("widgetPaddingDp", 16.0).toFloat(),
            showMusicWidget = o.optBoolean("showMusicWidget", false),
            showQuoteWidget = o.optBoolean("showQuoteWidget", false),
            autoAddNewApps = o.optBoolean("autoAddNewApps", true),
            swipeUpAction = runCatching { GestureAction.valueOf(o.optString("swipeUpAction")) }.getOrDefault(GestureAction.OPEN_DRAWER),
            swipeDownAction = runCatching { GestureAction.valueOf(o.optString("swipeDownAction")) }.getOrDefault(GestureAction.EXPAND_NOTIFICATIONS),
            doubleTapAction = runCatching { GestureAction.valueOf(o.optString("doubleTapAction")) }.getOrDefault(GestureAction.OPEN_SETTINGS),
            animationDurationMs = o.optInt("animationDurationMs", 175),
            hideStatusBar = o.optBoolean("hideStatusBar", false),
            spatial3DEnabled = o.optBoolean("spatial3DEnabled", true),
            spatialGyroIntensity = o.optDouble("spatialGyroIntensity", 0.55).toFloat(),
            spatialSwipeParallax = o.optDouble("spatialSwipeParallax", 0.45).toFloat(),
            spatialClockBehindSubject = o.optBoolean("spatialClockBehindSubject", true),
            spatialClockFace = runCatching { SpatialClockFace.valueOf(o.optString("spatialClockFace")) }.getOrDefault(SpatialClockFace.FLUX_TALL),
            spatialClockDualTone = o.optBoolean("spatialClockDualTone", true),
            spatialClock3DTilt = o.optBoolean("spatialClock3DTilt", true),
            spatialClockShowWidgetOnPage2 = o.optBoolean("spatialClockShowWidgetOnPage2", true),
            spatialClockWidgetGlassBg = o.optBoolean("spatialClockWidgetGlassBg", false),
            activePreset = runCatching { GlassPreset.valueOf(o.optString("activePreset")) }.getOrDefault(GlassPreset.IOS_CLEAR),
            glassStyle = glass,
            // v6.0 fields
            iconicPixelApplied = o.optBoolean("iconicPixelApplied", false),
            hideAtAGlance = o.optBoolean("hideAtAGlance", false),
            atAGlanceOutline = o.optBoolean("atAGlanceOutline", false),
            atAGlanceGlass = o.optBoolean("atAGlanceGlass", false),
            atAGlanceShowBattery = o.optBoolean("atAGlanceShowBattery", false),
            atAGlanceShowAlarm = o.optBoolean("atAGlanceShowAlarm", true),
            forceDarkStatusBarIcons = o.optBoolean("forceDarkStatusBarIcons", false),
            layoutLock = o.optBoolean("layoutLock", false),
            hidePageIndicator = o.optBoolean("hidePageIndicator", false),
            hideTopShadow = o.optBoolean("hideTopShadow", false),
            endlessLoopScroll = o.optBoolean("endlessLoopScroll", false),
            disableWallpaperZoom = o.optBoolean("disableWallpaperZoom", false),
            disableAppDrawerMode = o.optBoolean("disableAppDrawerMode", false),
            pageTransitionStyle = runCatching { PageTransitionStyle.valueOf(o.optString("pageTransitionStyle")) }.getOrDefault(PageTransitionStyle.SLIDE),
            hideGesturePillSpace = o.optBoolean("hideGesturePillSpace", false),
            batterySaverSolidMode = o.optBoolean("batterySaverSolidMode", true),
            dockStyle = runCatching { DockStyleMode.valueOf(o.optString("dockStyle")) }.getOrDefault(DockStyleMode.FLOATING),
            dockCornerRadiusDp = o.optDouble("dockCornerRadiusDp", 30.0).toFloat(),
            dockBottomMarginDp = o.optDouble("dockBottomMarginDp", 10.0).toFloat(),
            dockHorizontalMarginDp = o.optDouble("dockHorizontalMarginDp", 12.0).toFloat(),
            folderCoverMode = o.optBoolean("folderCoverMode", false),
            folderBgOpacity = o.optDouble("folderBgOpacity", 0.26).toFloat(),
            folderExpandedColumns = o.optInt("folderExpandedColumns", 3).coerceIn(3, 4),
            iconShape = runCatching { IconShapePreset.valueOf(o.optString("iconShape")) }.getOrDefault(IconShapePreset.SQUIRCLE),
            multiLineLabels = o.optBoolean("multiLineLabels", false),
            badgeStyle = runCatching { BadgeStyle.valueOf(o.optString("badgeStyle")) }.getOrDefault(BadgeStyle.DOT),
            themedIconsInDrawer = o.optBoolean("themedIconsInDrawer", true),
            forceThemedIcons = o.optBoolean("forceThemedIcons", true),
            showDrawerSuggestions = o.optBoolean("showDrawerSuggestions", true),
            drawerRowHeightMultiplier = o.optDouble("drawerRowHeightMultiplier", 1.0).toFloat().coerceIn(0.85f, 1.4f),
            drawerScrollFade = o.optBoolean("drawerScrollFade", false),
            hideDrawerScrollbar = o.optBoolean("hideDrawerScrollbar", false),
            hideDrawerSearchBar = o.optBoolean("hideDrawerSearchBar", false),
            drawerTabsBottom = o.optBoolean("drawerTabsBottom", false),
            quickLaunchSoleMatch = o.optBoolean("quickLaunchSoleMatch", false),
            vaultPinHash = o.optString("vaultPinHash", ""),
            pinchInAction = runCatching { GestureAction.valueOf(o.optString("pinchInAction")) }.getOrDefault(GestureAction.OPEN_SETTINGS),
            pinchOutAction = runCatching { GestureAction.valueOf(o.optString("pinchOutAction")) }.getOrDefault(GestureAction.OPEN_DRAWER),
            showRamPill = o.optBoolean("showRamPill", false),
            ramPillShowZram = o.optBoolean("ramPillShowZram", true),
            enablePerIconGestures = o.optBoolean("enablePerIconGestures", false),
            developerOptionsUnlocked = o.optBoolean("developerOptionsUnlocked", false)
        )
    }

    private fun foldersToJsonArray(folders: List<FolderData>): JSONArray {
        val arr = JSONArray()
        folders.forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("title", f.title)
                    .put("isPill", f.isPill)
                    .put("page", f.page)
                    .put("spanCols", f.spanCols)
                    .put("spanRows", f.spanRows)
                    .put("apps", JSONArray(f.apps))
            )
        }
        return arr
    }

    private fun parseFoldersArray(arr: JSONArray): List<FolderData> = List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        val appsArr = obj.getJSONArray("apps")
        val isPill = obj.optBoolean("isPill", true)
        FolderData(
            id = obj.getString("id"),
            title = obj.getString("title"),
            isPill = isPill,
            page = obj.optInt("page", 1).coerceIn(0, 4),
            spanCols = obj.optInt("spanCols", if (isPill) 2 else 1).coerceIn(1, 3),
            spanRows = obj.optInt("spanRows", 1).coerceIn(1, 3),
            apps = List(appsArr.length()) { j -> appsArr.getString(j) }
        )
    }

    fun saveFolders(folders: List<FolderData>) {
        foldersFile.writeText(foldersToJsonArray(folders).toString())
    }

    fun loadFolders(): List<FolderData> {
        if (!foldersFile.exists()) return emptyList()
        return runCatching { parseFoldersArray(JSONArray(foldersFile.readText())) }.getOrDefault(emptyList())
    }

    fun saveCustomCategories(list: List<CustomCategory>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().put("id", c.id).put("title", c.title).put("iconKey", c.iconKey).put("apps", JSONArray(c.apps)))
        }
        categoriesFile.writeText(arr.toString())
    }

    fun loadCustomCategories(): List<CustomCategory> {
        if (!categoriesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(categoriesFile.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val appsArr = o.optJSONArray("apps")
                CustomCategory(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    iconKey = o.optString("iconKey", "star"),
                    apps = if (appsArr != null) List(appsArr.length()) { j -> appsArr.getString(j) } else emptyList()
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveAppOverrides(map: Map<String, AppOverride>) {
        val obj = JSONObject()
        map.forEach { (k, ov) ->
            obj.put(k, JSONObject().put("customLabel", ov.customLabel).put("hideBadge", ov.hideBadge).put("swipeUpPackage", ov.swipeUpPackage))
        }
        overridesFile.writeText(obj.toString())
    }

    fun loadAppOverrides(): Map<String, AppOverride> {
        if (!overridesFile.exists()) return emptyMap()
        return runCatching {
            val obj = JSONObject(overridesFile.readText())
            val out = HashMap<String, AppOverride>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = obj.getJSONObject(k)
                out[k] = AppOverride(k, o.optString("customLabel", ""), o.optBoolean("hideBadge", false), o.optString("swipeUpPackage", ""))
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun loadAppUsageCounts(): Map<String, Int> {
        if (!usageFile.exists()) return emptyMap()
        return runCatching {
            val obj = JSONObject(usageFile.readText())
            val out = HashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optInt(k, 0)
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveAppUsageCounts(counts: Map<String, Int>) {
        val obj = JSONObject()
        counts.forEach { (k, v) -> obj.put(k, v) }
        usageFile.writeText(obj.toString())
    }

    fun saveStringList(key: String, keys: List<String>) {
        prefs.edit().putString(key, JSONArray(keys).toString()).apply()
    }

    fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }
        }.getOrDefault(emptyList())
    }

    fun saveDock(keys: List<String>) = saveStringList("dock_keys", keys)
    fun loadDock(): List<String> = loadStringList("dock_keys")

    fun savePage1Apps(keys: List<String>) = saveStringList("page1_keys", keys)
    fun loadPage1Apps(): List<String> = loadStringList("page1_keys")

    fun savePage2Apps(keys: List<String>) = saveStringList("page2_keys", keys)
    fun loadPage2Apps(): List<String> = loadStringList("page2_keys")

    fun saveExtraPageApps(pageIndex: Int, keys: List<String>) = saveStringList("page_${pageIndex}_keys", keys)
    fun loadExtraPageApps(pageIndex: Int): List<String> = loadStringList("page_${pageIndex}_keys")

    fun saveWidgetIds(ids: List<Int>) {
        prefs.edit().putString("widget_ids", JSONArray(ids).toString()).apply()
    }

    fun loadWidgetIds(): List<Int> {
        val raw = prefs.getString("widget_ids", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getInt(i) }
        }.getOrDefault(emptyList())
    }

    fun defaultHomeBlocks(widgetIds: List<Int>): List<HomeBlock> {
        val base = mutableListOf(
            HomeBlock("clock_widget", HomeBlockType.SPATIAL_CLOCK),
            HomeBlock("app_row_1", HomeBlockType.APP_ROW_1),
            HomeBlock("app_row_2", HomeBlockType.APP_ROW_2),
            HomeBlock("music_player", HomeBlockType.MUSIC_PLAYER),
            HomeBlock("folder_row", HomeBlockType.FOLDER_ROW),
            HomeBlock("quote_row", HomeBlockType.QUOTE_ROW)
        )
        widgetIds.forEach { wid ->
            base.add(HomeBlock("android_widget_$wid", HomeBlockType.ANDROID_WIDGET, widgetId = wid, heightDp = 160f))
        }
        return base
    }

    private fun blocksToJsonArray(blocks: List<HomeBlock>): JSONArray {
        val arr = JSONArray()
        blocks.forEach { b ->
            arr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("type", b.type.name)
                    .put("widgetId", b.widgetId)
                    .put("offsetX", b.offsetX)
                    .put("offsetY", b.offsetY)
                    .put("heightDp", b.heightDp)
            )
        }
        return arr
    }

    private fun parseBlocksArray(arr: JSONArray): List<HomeBlock> = List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        HomeBlock(
            id = o.getString("id"),
            type = HomeBlockType.valueOf(o.getString("type")),
            widgetId = o.optInt("widgetId", -1),
            offsetX = o.optDouble("offsetX", 0.0).toFloat(),
            offsetY = o.optDouble("offsetY", 0.0).toFloat(),
            heightDp = o.optDouble("heightDp", 0.0).toFloat()
        )
    }

    fun saveHomeBlocks(blocks: List<HomeBlock>) {
        blocksFile.writeText(blocksToJsonArray(blocks).toString())
    }

    fun loadHomeBlocks(widgetIds: List<Int>): List<HomeBlock> {
        if (!blocksFile.exists()) return defaultHomeBlocks(widgetIds)
        val parsed = runCatching { parseBlocksArray(JSONArray(blocksFile.readText())) }.getOrDefault(emptyList())
        if (parsed.isEmpty()) return defaultHomeBlocks(widgetIds)
        val filtered = parsed.filter { it.type != HomeBlockType.ANDROID_WIDGET || it.widgetId in widgetIds }.toMutableList()
        val existingWidgetIds = filtered.filter { it.type == HomeBlockType.ANDROID_WIDGET }.map { it.widgetId }.toSet()
        widgetIds.forEach { wid ->
            if (wid !in existingWidgetIds) {
                filtered.add(HomeBlock("android_widget_$wid", HomeBlockType.ANDROID_WIDGET, widgetId = wid, heightDp = 160f))
            }
        }
        return filtered
    }
}
