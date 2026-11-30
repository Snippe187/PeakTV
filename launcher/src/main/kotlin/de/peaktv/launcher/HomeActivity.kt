package de.peaktv.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.text.format.DateFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import java.util.Date

class HomeActivity : Activity() {
    private lateinit var clock: TextView
    private lateinit var favRow: LinearLayout
    private lateinit var recRow: LinearLayout
    private lateinit var grid: GridView
    private lateinit var title: TextView
    private lateinit var bg: BackgroundView
    private lateinit var favBox: View
    private lateinit var recBox: View
    private lateinit var moveHint: TextView
    private val handler = Handler()
    private var apps: List<AppEntry> = emptyList()
    private var byPkg: Map<String, AppEntry> = emptyMap()
    private var cells: List<Cell> = emptyList()
    private var gridAdapter: HomeGrid.Adapter? = null
    private var movingKey: String? = null
    private var movingFav = false
    private val tick = object : Runnable {
        override fun run() {
            handler.removeCallbacks(this)
            val now = Date()
            val day = (if (Weather.text.isEmpty()) "" else Weather.text + "   ") +
                java.text.SimpleDateFormat("EE, d. MMM", java.util.Locale.GERMANY).format(now) + "   "
            // weather and date in sand colour, the time larger, bold and white
            clock.text = android.text.SpannableString(day + DateFormat.format("HH:mm", now)).apply {
                setSpan(android.text.style.ForegroundColorSpan(Retro.SAND), 0, day.length, 0)
                setSpan(android.text.style.RelativeSizeSpan(1.3f), day.length, length, 0)
                setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), day.length, length, 0)
            }
            handler.postDelayed(this, 20_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (32 * d).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, 0) }
        val top = RelativeLayout(this)
        title = TextView(this).apply { textSize = 22f; setTextColor(Color.WHITE) }
        clock = TextView(this).apply { textSize = 19f; setTextColor(Color.WHITE) }
        title.setTypeface(null, android.graphics.Typeface.BOLD)
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(this@HomeActivity).apply { setImageResource(R.drawable.ic_peaktv_plain) }, LinearLayout.LayoutParams((56 * d).toInt(), (56 * d).toInt()))
            addView(title, LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = (8 * d).toInt() })
        }
        top.addView(brand, RelativeLayout.LayoutParams(-2, -2).also { it.addRule(RelativeLayout.ALIGN_PARENT_LEFT) })
        top.addView(clock, RelativeLayout.LayoutParams(-2, -2).also { it.addRule(RelativeLayout.ALIGN_PARENT_RIGHT) })
        root.addView(top)
        favRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        favBox = box("Favoriten", favRow); recBox = box("Zuletzt genutzt", recRow)
        root.addView(favBox); root.addView(recBox)
        root.addView(section("Meine Apps"))
        grid = HomeGrid.create(this, 6)
        grid.setOnItemClickListener { _, _, i, _ -> onCellClick(i) }
        grid.setOnItemLongClickListener { _, _, i, _ -> onCellLongClick(i); true }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        bg = BackgroundView(this).apply { retro = true }
        moveHint = TextView(this).apply {
            text = "Verschieben: Pfeiltasten – OK oder Zurück = fertig"; textSize = 16f; setTextColor(Color.WHITE)
            setBackgroundColor(0xEE1E2230.toInt()); setPadding(pad, (10 * d).toInt(), pad, (10 * d).toInt())
            visibility = View.GONE
            setOnClickListener { endMove() }
        }
        val frame = FrameLayout(this)
        frame.addView(bg)
        frame.addView(root, FrameLayout.LayoutParams(-1, -1))
        frame.addView(moveHint, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).also { it.bottomMargin = (16 * d).toInt() })
        setContentView(frame)
    }

    private fun box(t: String, row: LinearLayout) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(section(t))
        addView(HorizontalScrollView(this@HomeActivity).apply { isHorizontalScrollBarEnabled = false; addView(row) })
    }

    /** Orange capitals followed by a fine line. */
    private fun section(t: String) = LinearLayout(this).apply {
        val d = resources.displayMetrics.density
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, (14 * d).toInt(), 0, (6 * d).toInt())
        addView(TextView(this@HomeActivity).apply {
            text = t.toUpperCase(java.util.Locale.GERMANY); textSize = 14f; setTextColor(Retro.SAND)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }, LinearLayout.LayoutParams((188 * d).toInt(), -2))
        addView(View(this@HomeActivity).apply { setBackgroundColor(0x5AFF5E62) }, LinearLayout.LayoutParams(0, maxOf(1, d.toInt()), 1f))
    }

    override fun onResume() {
        super.onResume()
        Standby.enforce(this)
        startService(Intent(this, DockService::class.java))
        val p = ProfileStore.restore(this)
        if (p == null) { startActivity(Intent(this, ProfileActivity::class.java)); return }
        title.text = p.name
        PerfOverlayService.sync(this)
        handler.post(tick)
        Weather.refresh { tick.run() }
        val installed = AppRepo.load(this)
        apps = if (p.kids) installed.filter { it.pkg in p.allowed } else installed
        val flags = getSharedPreferences("peaktv_migrations", MODE_PRIVATE)
        val done = flags.getStringSet("miracast", emptySet())!!
        if (!p.kids && p.seeded && p.id !in done && installed.any { it.pkg == "de.peaktv.cast" }) {
            if (StartList.replaceMiracast(p, installed.map { it.pkg }.toHashSet())) ProfileStore.save(this)
            flags.edit().putStringSet("miracast", done + p.id).apply()
        }
        if (!p.kids && StartList.update(p, installed.map { it.pkg }.toHashSet(), System.currentTimeMillis())) ProfileStore.save(this)
        byPkg = apps.associateBy { it.pkg }
        gridAdapter = HomeGrid.Adapter(this, { cells }, p.color) { byPkg }
        buildCells(p)
        grid.adapter = gridAdapter
        fillRows(p)
    }

    override fun onPause() { super.onPause(); endMove(); handler.removeCallbacks(tick) }

    /** Kids profiles get a flat list: no folders, no editing. */
    private fun buildCells(p: Profile) {
        val folders = if (p.kids) emptyList<Folder>() else p.folders.filter { f -> f.apps.any { it in byPkg } }
        val inFolder = folders.flatMap { it.apps }.toHashSet()
        val map = LinkedHashMap<String, Cell>()
        folders.forEach { map[it.key] = Cell(it.key, folder = it) }
        apps.filter { it.pkg !in inFolder && (p.kids || StartList.isOnStart(p, it.pkg)) }.forEach { map[it.pkg] = Cell(it.pkg, app = it) }
        val sorted = Layout.sort(map.keys.toList(), p.order).map { map.getValue(it) }
        // the hidden-apps tile is always last
        cells = if (p.kids) sorted else sorted + Cell(Cell.HIDDEN, hiddenCount = hiddenApps(p).size)
    }

    private fun hiddenApps(p: Profile) = apps.filter { !StartList.isOnStart(p, it.pkg) }

    private fun openHidden(p: Profile) {
        val content = hiddenApps(p).map { Cell(it.pkg, app = it) }
        if (content.isEmpty()) { toast("Keine versteckten Apps"); return }
        val g = HomeGrid.create(this, 5)
        g.adapter = HomeGrid.Adapter(this, { content }, p.color) { byPkg }
        val dlg = dialog().setTitle("Versteckte Apps – lange drücken: auf den Start holen").setView(g).create()
        g.setOnItemClickListener { _, _, i, _ -> dlg.dismiss(); launch(content[i].app!!, p) }
        g.setOnItemLongClickListener { _, _, i, _ ->
            val a = content[i].app!!
            dialog().setTitle(a.label).setItems(arrayOf("Auf den Start holen", "Zu Favoriten")) { _, w ->
                dlg.dismiss()
                StartList.add(p, a.pkg, System.currentTimeMillis())
                if (w == 1) p.favorites.add(a.pkg)
                save(a.pkg)
            }.showRetro()
            true
        }
        dlg.show()
        dlg.retro()
        val m = resources.displayMetrics
        dlg.window?.setLayout((m.widthPixels * 0.85f).toInt(), (m.heightPixels * 0.85f).toInt())
        g.requestFocus()
    }

    private fun fillRows(p: Profile) {
        fill(favRow, p.favorites.mapNotNull { byPkg[it] }, p, true)
        fill(recRow, p.recents.mapNotNull { byPkg[it] }.take(8), p, false)
        favBox.visibility = if (favRow.childCount == 0) View.GONE else View.VISIBLE
        recBox.visibility = if (recRow.childCount == 0) View.GONE else View.VISIBLE
    }

    private fun fill(row: LinearLayout, list: List<AppEntry>, p: Profile, isFav: Boolean) {
        val d = resources.displayMetrics.density
        row.removeAllViews()
        list.forEach { a ->
            val t = TileView(this).apply {
                accent = p.color; bind(a); tag = a.pkg
                setOnClickListener { if (movingKey != null) endMove() else launch(a, p) }
                if (!p.kids) setOnLongClickListener { appMenu(a, p, isFav); true }
            }
            row.addView(t, LinearLayout.LayoutParams((120 * d).toInt(), (108 * d).toInt()).also {
                it.setMargins((8 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), (10 * d).toInt()) })
        }
    }

    private fun onCellClick(i: Int) {
        if (movingKey != null) { endMove(); return }
        val p = ProfileStore.current ?: return
        val cell = cells.getOrNull(i) ?: return
        val f = cell.folder
        if (cell.hiddenCount >= 0) openHidden(p) else if (f != null) openFolder(f, p) else launch(cell.app!!, p)
    }

    private fun onCellLongClick(i: Int) {
        val p = ProfileStore.current ?: return
        if (p.kids || movingKey != null) return
        val cell = cells.getOrNull(i) ?: return
        if (cell.hiddenCount >= 0) return
        val f = cell.folder
        if (f != null) folderMenu(f, p) else appMenu(cell.app!!, p, false)
    }

    private fun launch(a: AppEntry, p: Profile) {
        p.recents.remove(a.pkg); p.recents.add(0, a.pkg)
        while (p.recents.size > 12) p.recents.removeAt(p.recents.size - 1)
        if (a.pkg in p.start) p.start[a.pkg] = System.currentTimeMillis() // keeps it on the start screen
        ProfileStore.save(this)
        try { startActivity(a.intent) } catch (e: Exception) { toast("Kann nicht gestartet werden") }
    }

    private fun dialog() = retroDialog(this)

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun save(selectKey: String? = null) {
        val p = ProfileStore.current ?: return
        ProfileStore.save(this)
        buildCells(p); gridAdapter?.notifyDataSetChanged(); fillRows(p)
        val i = cells.indexOfFirst { it.key == selectKey }
        if (i >= 0) { grid.requestFocus(); grid.setSelection(i) }
    }

    private fun appMenu(a: AppEntry, p: Profile, fromFavRow: Boolean) {
        val fav = a.pkg in p.favorites
        val items = arrayOf("Verschieben", if (fav) "Aus Favoriten entfernen" else "Zu Favoriten", "In Ordner packen", "In versteckte Apps")
        if (!StartList.isOnStart(p, a.pkg)) {
            // a hidden app shown in "Zuletzt genutzt"
            dialog().setTitle(a.label).setItems(arrayOf("Auf den Start holen")) { _, _ -> StartList.add(p, a.pkg, System.currentTimeMillis()); save(a.pkg) }.showRetro()
            return
        }
        dialog().setTitle(a.label).setItems(items) { _, w ->
            when (w) {
                0 -> startMove(a.pkg, fromFavRow)
                1 -> {
                    // removing a favorite must not hide the app
                    if (fav) { p.favorites.remove(a.pkg); if (a.pkg !in p.start) StartList.add(p, a.pkg, System.currentTimeMillis()) } else p.favorites.add(a.pkg)
                    save()
                }
                2 -> chooseFolder(a, p)
                3 -> { StartList.remove(p, a.pkg); save() }
            }
        }.showRetro()
    }

    private fun chooseFolder(a: AppEntry, p: Profile) {
        val names = p.folders.map { it.name } + "+ Neuer Ordner"
        dialog().setTitle("In Ordner packen").setItems(names.toTypedArray()) { _, w ->
            if (w < p.folders.size) { val f = p.folders[w]; Layout.putInFolder(p.folders, a.pkg, f); save(f.key) }
            else askName("Neuer Ordner", "") { name ->
                val f = Folder("f" + System.currentTimeMillis(), name)
                // the new folder takes the app's place in the grid
                val keys = cells.map { it.key }.toMutableList()
                val at = keys.indexOf(a.pkg)
                if (at >= 0) keys.add(at, f.key) else keys.add(f.key)
                p.order.clear(); p.order.addAll(keys)
                Layout.putInFolder(p.folders, a.pkg, f); save(f.key)
            }
        }.showRetro()
    }

    private fun askName(titleText: String, preset: String, done: (String) -> Unit) {
        val builder = dialog()
        val et = EditText(builder.context).apply { setText(preset); hint = "Name"; setSingleLine() }
        builder.setTitle(titleText).setView(et)
            .setPositiveButton("OK") { _, _ -> val n = et.text.toString().trim(); done(if (n.isEmpty()) "Ordner" else n) }
            .setNegativeButton("Abbrechen", null).showRetro()
    }

    private fun folderMenu(f: Folder, p: Profile) {
        dialog().setTitle(f.name).setItems(arrayOf("Verschieben", "Umbenennen", "Ordner auflösen")) { _, w ->
            when (w) {
                0 -> startMove(f.key, false)
                1 -> askName("Ordner umbenennen", f.name) { f.name = it; save(f.key) }
                2 -> { f.apps.forEach { StartList.add(p, it, System.currentTimeMillis()) }; p.folders.remove(f); save() }
            }
        }.showRetro()
    }

    private fun openFolder(f: Folder, p: Profile) {
        val d = resources.displayMetrics.density
        val content = f.apps.mapNotNull { byPkg[it] }.map { Cell(it.pkg, app = it) }
        val g = HomeGrid.create(this, 4)
        g.adapter = HomeGrid.Adapter(this, { content }, p.color) { byPkg }
        g.minimumHeight = (260 * d).toInt()
        val dlg = dialog().setTitle(f.name).setView(g).create()
        g.setOnItemClickListener { _, _, i, _ -> dlg.dismiss(); launch(content[i].app!!, p) }
        g.setOnItemLongClickListener { _, _, i, _ ->
            val a = content[i].app!!
            dialog().setTitle(a.label).setItems(arrayOf("Aus Ordner nehmen")) { _, _ ->
                dlg.dismiss(); StartList.add(p, a.pkg, System.currentTimeMillis()); Layout.putInFolder(p.folders, a.pkg, null); save(a.pkg)
            }.showRetro()
            true
        }
        dlg.show()
        dlg.retro()
        dlg.window?.setLayout((600 * d).toInt(), -2)
        g.requestFocus()
    }

    // ---- move mode ----

    private fun startMove(key: String, inFavRow: Boolean) {
        movingKey = key; movingFav = inFavRow
        moveHint.visibility = View.VISIBLE
        focusMoving()
    }

    private fun endMove() {
        if (movingKey == null) return
        movingKey = null
        moveHint.visibility = View.GONE
        ProfileStore.save(this)
    }

    private fun focusMoving() {
        val key = movingKey ?: return
        if (movingFav) favRow.post { favRow.findViewWithTag<View>(key)?.requestFocus() }
        else {
            val i = cells.indexOfFirst { it.key == key }
            if (i >= 0) { grid.requestFocus(); grid.setSelection(i) }
        }
    }

    private fun moveBy(delta: Int) {
        val p = ProfileStore.current ?: return
        val key = movingKey ?: return
        if (movingFav) {
            Layout.move(p.favorites, key, delta)
            fillRows(p)
        } else {
            val keys = cells.map { it.key }.filter { it != Cell.HIDDEN }.toMutableList()
            Layout.move(keys, key, delta)
            p.order.clear(); p.order.addAll(keys)
            buildCells(p); gridAdapter?.notifyDataSetChanged()
        }
        focusMoving()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (movingKey == null) return super.dispatchKeyEvent(event)
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (down) moveBy(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) moveBy(1)
            KeyEvent.KEYCODE_DPAD_UP -> if (down && !movingFav) moveBy(-grid.numColumns)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (down && !movingFav) moveBy(grid.numColumns)
            // finish on release, and only for a press that started in move mode
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK ->
                if (!down && !event.isCanceled) endMove()
            else -> return super.dispatchKeyEvent(event)
        }
        return true
    }

    override fun onBackPressed() { /* Home: nicht schliessen */ }
}
