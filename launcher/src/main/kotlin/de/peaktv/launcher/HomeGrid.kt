package de.peaktv.launcher

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.GridView

/** One cell of the home grid: either an app or a folder. */
class Cell(val key: String, val app: AppEntry? = null, val folder: Folder? = null, val hiddenCount: Int = -1) {
    companion object { const val HIDDEN = "hidden:" }
}

/** GridView set up for D-pad, mouse and touch: selection, OK and long press go through item listeners. */
object HomeGrid {
    fun create(c: Context, columns: Int): GridView {
        val d = c.resources.displayMetrics.density
        return GridView(c).apply {
            numColumns = columns; verticalSpacing = (14 * d).toInt(); horizontalSpacing = (14 * d).toInt()
            clipChildren = false; clipToPadding = false
            setPadding((8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt(), (10 * d).toInt())
            selector = android.graphics.drawable.ColorDrawable(0)
            setOnFocusChangeListener { _, focused ->
                for (i in 0 until childCount) (getChildAt(i) as? TileView)?.highlight(focused && getPositionForView(getChildAt(i)) == selectedItemPosition)
            }
        }
    }

    class Adapter(private val c: Context, private val cells: () -> List<Cell>, private val accent: Int,
                  private val appsByPkg: () -> Map<String, AppEntry>) : BaseAdapter() {
        override fun getCount() = cells().size
        override fun getItem(i: Int) = cells()[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, parent: ViewGroup): View {
            val d = c.resources.displayMetrics.density
            val cell = cells()[i]
            val t = TileView(c)
            t.accent = accent
            t.asGridItem()
            t.layoutParams = AbsListView.LayoutParams((120 * d).toInt(), (108 * d).toInt())
            val f = cell.folder
            if (cell.hiddenCount >= 0) t.bind(c.resources.getDrawable(R.drawable.ic_hidden), "Versteckte Apps (${cell.hiddenCount})")
            else if (f != null) t.bind(FolderIcon.make(c, f.apps.mapNotNull { appsByPkg()[it] }), "${f.name} (${f.apps.count { it in appsByPkg() }})")
            else t.bind(cell.app!!)
            return t
        }
    }
}
