package de.peaktv.launcher

/**
 * Which apps are on the start screen (the user's own list). Everything else lives in "Versteckte Apps".
 * New installs show up on the start screen; apps unused for 30 days move back (not the initial five,
 * favorites or apps in folders).
 */
object StartList {
    val INITIAL = listOf("com.google.android.youtube", "com.android.vending", "de.peaktv.cast",
        "ru.iptvremote.android.iptv", "com.mxtech.videoplayer.ad")
    private const val EXPIRY = 30L * 24 * 60 * 60 * 1000
    /** Older timestamps mean the box clock was not set yet. */
    private const val SANE = 1_790_000_000_000L

    /** @return true if the profile changed. */
    fun update(p: Profile, installed: Set<String>, now: Long): Boolean {
        if (installed.isEmpty()) return false
        var changed = false
        if (!p.seeded) {
            INITIAL.filter { it in installed && it !in p.hidden }.forEach { p.start[it] = now }
            p.known.addAll(installed); p.seeded = true
            return true
        }
        val fresh = installed - p.known
        fresh.forEach { p.start[it] = now }
        if (fresh.isNotEmpty() || p.known.size != installed.size) { p.known.clear(); p.known.addAll(installed); changed = true }
        if (now < SANE) return changed
        val keep = INITIAL.toHashSet() + p.favorites + p.folders.flatMap { it.apps }
        for (pkg in p.start.keys.toList()) {
            val t = p.start.getValue(pkg)
            if (t < SANE) { p.start[pkg] = now; changed = true }
            else if (pkg !in keep && now - t > EXPIRY) { p.start.remove(pkg); changed = true }
        }
        return changed
    }

    /** One time: PeakTV Cast takes the place of the old Miracast tile. True if the profile changed. */
    fun replaceMiracast(p: Profile, installed: Set<String>): Boolean {
        if ("de.peaktv.cast" !in installed || "com.amlogic.miracast" !in p.start) return false
        remove(p, "com.amlogic.miracast")
        if ("de.peaktv.cast" !in p.start) p.start["de.peaktv.cast"] = System.currentTimeMillis()
        return true
    }

    fun isOnStart(p: Profile, pkg: String) =
        pkg in p.start || pkg in p.favorites || p.folders.any { pkg in it.apps }

    fun add(p: Profile, pkg: String, now: Long) { p.start[pkg] = now }

    fun remove(p: Profile, pkg: String) {
        p.start.remove(pkg); p.favorites.remove(pkg); Layout.putInFolder(p.folders, pkg, null)
    }
}
