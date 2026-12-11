import com.udyneos.browserm.*

fun check(name: String, ok: Boolean) { println((if (ok) "ok   " else "FAIL ") + name); if (!ok) System.exit(1) }

fun main() {
    val full = assess(3, false, setOf("storage", "runtime"), setOf("storage", "activeTab"), true)
    check("clean content-script extension is FULL", full.support == Support.FULL && full.reasons.isEmpty())

    val sw = assess(3, true, setOf("runtime"), setOf("storage"), true)
    check("service worker + content script is PARTIAL", sw.support == Support.PARTIAL && sw.reasons.size == 1 && sw.reasons[0].contains("service worker"))

    val swOnly = assess(3, true, setOf("runtime"), emptySet(), false)
    check("service worker and nothing runnable is NONE", swOnly.support == Support.NONE && swOnly.reasons.last().contains("Tidak ada content script"))

    val dnr = assess(3, false, setOf("declarativeNetRequest"), setOf("declarativeNetRequest", "storage"), false)
    check("DNR-only blocker is NONE and names the API once", dnr.support == Support.NONE && dnr.reasons.any { it.endsWith("declarativeNetRequest") })

    val perm = assess(3, false, emptySet(), setOf("contextMenus", "alarms"), true)
    check("unsupported permissions make PARTIAL", perm.support == Support.PARTIAL && perm.reasons[0].contains("alarms, contextMenus"))

    val mv2 = assess(2, false, emptySet(), emptySet(), true)
    check("manifest v2 is PARTIAL", mv2.support == Support.PARTIAL && mv2.reasons[0].startsWith("Manifest V2"))

    val api = assess(3, false, setOf("tabs", "webRequest"), emptySet(), true)
    check("used unsupported API is reported", api.support == Support.PARTIAL && api.reasons[0].contains("webRequest"))
    check("labels", supportLabel(Support.FULL) == "Didukung" && supportLabel(Support.NONE) == "Tidak didukung")
    println("ALL PASSED")
}
