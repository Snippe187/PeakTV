package de.peaktv.launcher

import android.content.Context

object Prefs {
    const val DEFAULT_UPDATE_URL = "https://api.github.com/repos/Snippe187/PeakTV/releases/latest"
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("peaktv_settings", Context.MODE_PRIVATE)
    fun standbyMinutes(c: Context) = p(c).getInt("standby_min", 60)
    fun setStandbyMinutes(c: Context, v: Int) = p(c).edit().putInt("standby_min", v).apply()
    fun perfOverlay(c: Context) = p(c).getBoolean("perf", false)
    fun updateUrl(c: Context) = p(c).getString("update_url", "")?.ifEmpty { null } ?: DEFAULT_UPDATE_URL
    fun setUpdateUrl(c: Context, v: String) = p(c).edit().putString("update_url", v.trim()).apply()
    fun setPerfOverlay(c: Context, v: Boolean) = p(c).edit().putBoolean("perf", v).apply()
}
