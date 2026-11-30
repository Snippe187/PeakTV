package de.peaktv.launcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

class AppEntry(val pkg: String, val label: String, val icon: Drawable, val intent: Intent)

object AppRepo {
    fun load(c: Context): List<AppEntry> {
        val pm = c.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val tv = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_LAUNCHER")
        val infos = pm.queryIntentActivities(q, 0) + pm.queryIntentActivities(tv, 0)
        return infos.filter { it.activityInfo.packageName != c.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map {
                val pkg = it.activityInfo.packageName
                val i = pm.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_MAIN)
                    .setClassName(pkg, it.activityInfo.name)
                AppEntry(pkg, it.loadLabel(pm).toString(), Icons.of(pkg)?.let { id -> c.resources.getDrawable(id) } ?: it.loadIcon(pm), i)
            }.sortedBy { it.label.lowercase() }
    }
}
