package com.udyneos.browser

/** How much of an extension the Udyneos runtime can run. Pure logic, no Android types. */
enum class Support { FULL, PARTIAL, NONE }

data class Assessment(val support: Support, val reasons: List<String>)

/** chrome.* namespaces the runtime implements. */
val SUPPORTED_APIS = setOf("runtime", "storage", "downloads", "tabs", "scripting", "i18n", "extension")

/** Permissions that need APIs the runtime does not have yet. */
val UNSUPPORTED_PERMISSIONS = setOf(
    "declarativeNetRequest", "declarativeNetRequestWithHostAccess", "declarativeNetRequestFeedback",
    "webRequest", "webRequestBlocking", "nativeMessaging", "proxy", "debugger", "offscreen", "sidePanel",
    "contextMenus", "alarms", "cookies", "history", "bookmarks", "webNavigation", "notifications",
    "identity", "declarativeContent",
)

/**
 * FULL: nothing known to break.
 * PARTIAL: something needs an API that is missing, but a content script or popup can still run.
 * NONE: something is missing and there is nothing left that can run.
 */
fun assess(
    manifestVersion: Int,
    background: Boolean,
    usedApis: Set<String>,
    permissions: Set<String>,
    runnable: Boolean,
): Assessment {
    val reasons = ArrayList<String>()
    if (background) reasons.add("Needs a background service worker. Not supported yet.")
    if (manifestVersion != 3) reasons.add("Manifest V2. Only basic features work.")
    val missing = (usedApis.filter { it !in SUPPORTED_APIS } + permissions.filter { it in UNSUPPORTED_PERMISSIONS }).toSortedSet()
    if (missing.isNotEmpty()) reasons.add("Uses APIs that do not work yet: " + missing.joinToString(", "))
    val support = when {
        reasons.isEmpty() -> Support.FULL
        runnable -> Support.PARTIAL
        else -> Support.NONE
    }
    if (support == Support.NONE) reasons.add("No content script or popup that can run without them.")
    return Assessment(support, reasons)
}

fun supportLabel(s: Support) = when (s) {
    Support.FULL -> "Supported"
    Support.PARTIAL -> "Partly supported"
    Support.NONE -> "Not supported"
}
