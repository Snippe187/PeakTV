package de.peaktv.launcher

/** Own icons in PeakTV style (design/export-icons.ps1). Apps not listed here, and YouTube, keep their original icon. */
object Icons {
    private val own = mapOf(
        "de.peaktv.cast" to R.drawable.ic_cast,
        "ru.iptvremote.android.iptv" to R.drawable.ic_iptv,
        "com.android.vending" to R.drawable.ic_playstore,
        "com.mxtech.videoplayer.ad" to R.drawable.ic_mxplayer,
        "org.xbmc.kodi" to R.drawable.ic_kodi,
        "org.smarttube.stable" to R.drawable.ic_smarttube,
        "com.amlogic.miracast" to R.drawable.ic_miracast,
        "com.mbx.settingsmbox" to R.drawable.ic_settings,
        "com.android.settings" to R.drawable.ic_settings
    )

    fun of(pkg: String): Int? = own[pkg]
}
