package de.peaktv.launcher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File

/**
 * Update source (Prefs.updateUrl) returns either a GitHub "releases/latest" JSON, where the APKs are named
 * PeakTV-V.<n>.apk and PeakTV-Cast-V.<n>.apk, or a NAS file {"version":"V.20","url":"http://.../peaktv.apk"}
 * (PeakTV only).
 */
object Updater {
    private class App(val pkg: String, val title: String, val asset: Regex)
    private class Update(val title: String, val version: String, val url: String)

    private val apps = listOf(
        App("de.peaktv.launcher", "PeakTV", Regex("^PeakTV-(V[.][0-9.]+)[.]apk$")),
        App("de.peaktv.cast", "PeakTV Cast", Regex("^PeakTV-Cast-(V[.][0-9.]+)[.]apk$"))
    )

    private fun ver(s: String) = s.trim().trimStart('v', 'V').trimStart('.').split('.').map { it.toIntOrNull() ?: 0 }
    private fun newer(a: String, b: String): Boolean {
        val x = ver(a); val y = ver(b)
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return false
    }

    private fun installed(act: Activity, pkg: String): String? =
        try { act.packageManager.getPackageInfo(pkg, 0).versionName } catch (e: Exception) { null }

    private fun find(act: Activity, j: JSONObject): List<Update> {
        val found = mutableListOf<Update>()
        if (j.has("tag_name")) {
            val assets = j.getJSONArray("assets")
            for (app in apps) {
                val cur = installed(act, app.pkg) ?: continue
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val v = app.asset.find(a.getString("name"))?.groupValues?.get(1) ?: continue
                    if (newer(v, cur)) found.add(Update(app.title, v, a.getString("browser_download_url")))
                }
            }
        } else {
            val v = j.getString("version")
            if (newer(v, installed(act, apps[0].pkg) ?: "0")) found.add(Update(apps[0].title, v, j.getString("url")))
        }
        // PeakTV last: installing it closes the launcher
        return found.sortedBy { if (it.title == apps[0].title) 1 else 0 }
    }

    private fun versions(act: Activity) =
        apps.mapNotNull { a -> installed(act, a.pkg)?.let { "${a.title} $it" } }.joinToString("\n")

    fun check(act: Activity) {
        val src = Prefs.updateUrl(act)
        Thread {
            try {
                val found = find(act, JSONObject(Net.get(src, act)))
                if (found.isEmpty()) msg(act, "Alles ist aktuell.\n\n" + versions(act))
                else ui {
                    retroDialog(act).setTitle(if (found.size == 1) "Update verfügbar" else "Updates verfügbar – antippen zum Installieren")
                        .setItems(found.map { "${it.title} ${it.version} installieren" }.toTypedArray()) { _, i -> download(act, found[i]) }
                        .setNegativeButton("Später", null).showRetro()
                }
            } catch (e: java.io.FileNotFoundException) { msg(act, "Auf der Update-Quelle liegt noch keine Veröffentlichung.") }
            catch (e: Exception) {
                android.util.Log.w("PeakTVUpdate", e)
                msg(act, "Update-Prüfung fehlgeschlagen: ${e.message}")
            }
        }.start()
    }

    private fun download(act: Activity, u: Update) {
        msg(act, "Lade ${u.title} ${u.version} herunter …")
        Thread {
            try {
                // external storage: the system installer cannot read the app's private folder
                val f = File(act.getExternalFilesDir(null) ?: act.cacheDir, "update.apk")
                Net.open(u.url, act).inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                ui { try { shown?.dismiss() } catch (e: Exception) {}; act.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(f), "application/vnd.android.package-archive")) }
            } catch (e: Exception) {
                android.util.Log.w("PeakTVUpdate", e)
                msg(act, "Download fehlgeschlagen: ${e.message}")
            }
        }.start()
    }

    private fun ui(r: () -> Unit) { Handler(Looper.getMainLooper()).post(r) }
    private var shown: android.app.AlertDialog? = null
    private fun msg(act: Activity, t: String) {
        ui {
            if (act.isFinishing) return@ui
            try { shown?.dismiss() } catch (e: Exception) {}
            val d = retroDialog(act).setMessage(t).setPositiveButton("OK", null).create()
            shown = d; d.show(); d.retro()
        }
    }
}
