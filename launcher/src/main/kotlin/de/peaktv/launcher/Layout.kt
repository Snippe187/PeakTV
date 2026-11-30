package de.peaktv.launcher

/** A folder on the home grid. */
class Folder(val id: String, var name: String, val apps: MutableList<String> = mutableListOf()) {
    val key get() = PREFIX + id
    companion object { const val PREFIX = "folder:" }
}

/** Pure ordering/folder logic for the home grid. Keys are package names or Folder.key. */
object Layout {
    /** Saved order first; anything new keeps the incoming (alphabetical) order at the end. */
    fun sort(keys: List<String>, order: List<String>): List<String> {
        val present = keys.toHashSet()
        val saved = order.filter { it in present }.distinct()
        val known = saved.toHashSet()
        return saved + keys.filter { it !in known }
    }

    fun move(list: MutableList<String>, key: String, delta: Int): Int {
        val from = list.indexOf(key)
        if (from < 0) return -1
        val to = (from + delta).coerceIn(0, list.size - 1)
        list.removeAt(from); list.add(to, key)
        return to
    }

    /** Puts an app into a folder (removing it from any other); empty folders are dropped. */
    fun putInFolder(folders: MutableList<Folder>, pkg: String, target: Folder?) {
        folders.forEach { it.apps.remove(pkg) }
        if (target != null) { target.apps.add(pkg); if (target !in folders) folders.add(target) }
        folders.removeAll { it.apps.isEmpty() }
    }
}
