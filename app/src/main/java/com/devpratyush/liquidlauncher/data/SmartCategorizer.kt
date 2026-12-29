package com.devpratyush.liquidlauncher.data

import android.content.pm.ApplicationInfo

object SmartCategorizer {
    fun classify(appInfo: ApplicationInfo?, label: String, pkg: String): AppCategory {
        val text = "${pkg.lowercase()} ${label.lowercase()}"

        if (matchesAny(
                text,
                "whatsapp", "telegram", "messenger", "discord", "instagram", "snapchat",
                "dialer", "phone", "contacts", "truecaller", "gmail", "mail", "sms",
                "messaging", "signal", "slack", "teams", "zoom", "meet", "bcr"
            )
        ) {
            return AppCategory.COMMUNICATION
        }
        if (matchesAny(
                text,
                "brave", "chrome", "firefox", "browser", "opera", "edge", "duckduckgo",
                "googlequicksearchbox", "gemini", "chatgpt", "perplexity", "claude",
                "reddit", "twitter", "news", "wikipedia", "github", "kiwibrowser"
            )
        ) {
            return AppCategory.INTERNET
        }
        if (matchesAny(
                text,
                "game", "freefire", "pubg", "bgmi", "minecraft", "valorant", "ppsspp",
                "sudachi", "eden", "aether", "aps3e", "ax360e", "gamehub", "bannerhub",
                "dolphin", "retroarch", "steam", "supercell", "roblox", "gta", "asphalt",
                "grid", "chess", "clash", "nfs", "batman"
            )
        ) {
            return AppCategory.GAMES
        }
        if (matchesAny(
                text,
                "youtube", "spotify", "poweramp", "music", "audio", "podcast", "gallery",
                "photos", "camera", "hotstar", "netflix", "primevideo", "crunchyroll", "vlc",
                "mxplayer", "video", "media", "radio", "equalizer", "recorder", "jiosaavn",
                "gaana", "wynk", "snapseed", "capcut", "lightroom", "inshot", "picsart"
            )
        ) {
            return AppCategory.MEDIA
        }
        if (matchesAny(
                text,
                "obsidian", "markor", "notion", "keep", "notes", "calendar", "drive",
                "docs", "sheets", "slides", "office", "word", "excel", "pdf", "reader",
                "study", "jee", "cengage", "selfstudys", "calculator", "clock", "alarm",
                "translate", "dictionary", "scanner", "anki", "geogebra", "desmos",
                "reminder", "todo", "task"
            )
        ) {
            return AppCategory.PRODUCTIVITY
        }
        if (matchesAny(
                text,
                "amazon", "blinkit", "flipkart", "myntra", "zomato", "swiggy", "zepto",
                "instamart", "shop", "store", "domino", "pizza", "paytm", "phonepe",
                "gpay", "upi", "bank", "cred", "meesho", "ajio", "nykaa", "bigbasket",
                "uber", "ola", "rapido"
            )
        ) {
            return AppCategory.SHOPPING
        }

        if (appInfo != null) {
            @Suppress("DEPRECATION")
            if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
                return AppCategory.GAMES
            }
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.COMMUNICATION
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.INTERNET
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.UTILITIES
            }
        }

        return AppCategory.UTILITIES
    }

    private fun matchesAny(source: String, vararg keys: String): Boolean {
        return keys.any { source.contains(it) }
    }
}
