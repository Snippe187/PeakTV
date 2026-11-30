package de.peaktv.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Profile(
    val id: String,
    var name: String,
    var color: Int,
    var pin: String? = null,
    var kids: Boolean = false,
    val favorites: MutableList<String> = mutableListOf(),
    val hidden: MutableSet<String> = mutableSetOf(),
    val allowed: MutableSet<String> = mutableSetOf(),
    val recents: MutableList<String> = mutableListOf(),
    val order: MutableList<String> = mutableListOf(),
    val folders: MutableList<Folder> = mutableListOf()

) {
    val start: MutableMap<String, Long> = mutableMapOf()
    val known: MutableSet<String> = mutableSetOf()
    var seeded = false

    fun toJson() = JSONObject().put("id", id).put("name", name).put("color", color)
        .put("pin", pin ?: "").put("kids", kids)
        .put("fav", JSONArray(favorites)).put("hid", JSONArray(hidden))
        .put("allow", JSONArray(allowed)).put("rec", JSONArray(recents))
        .put("order", JSONArray(order))
        .put("seeded", seeded).put("known", JSONArray(known))
        .put("start", JSONObject().also { o -> start.forEach { (k, v) -> o.put(k, v) } })
        .put("folders", JSONArray().also { a -> folders.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("apps", JSONArray(it.apps))) } })

    companion object {
        private fun JSONArray.strs(): List<String> = (0 until length()).map { getString(it) }
        fun fromJson(o: JSONObject) = Profile(
            o.getString("id"), o.getString("name"), o.getInt("color"),
            o.optString("pin").ifEmpty { null }, o.optBoolean("kids"),
            o.getJSONArray("fav").strs().toMutableList(),
            o.getJSONArray("hid").strs().toMutableSet(),
            o.getJSONArray("allow").strs().toMutableSet(),
            o.getJSONArray("rec").strs().toMutableList(),
            o.optJSONArray("order")?.strs()?.toMutableList() ?: mutableListOf(),
            o.optJSONArray("folders")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { f -> Folder(f.getString("id"), f.getString("name"), f.getJSONArray("apps").strs().toMutableList()) } }.toMutableList() } ?: mutableListOf()
        ).also { p ->
            p.seeded = o.optBoolean("seeded")
            o.optJSONArray("known")?.strs()?.let { p.known.addAll(it) }
            o.optJSONObject("start")?.let { s -> s.keys().forEach { k -> val key = k as String; p.start[key] = s.getLong(key) } }
        }
    }
}

object ProfileStore {
    val COLORS = intArrayOf(0xFF4F8CFF.toInt(), 0xFFFF5C7A.toInt(), 0xFF3DDC97.toInt(),
        0xFFFFB84D.toInt(), 0xFFB07CFF.toInt(), 0xFF2EC4D6.toInt())
    private const val PREFS = "peaktv"
    private var list: MutableList<Profile>? = null
    var current: Profile? = null

    /** Changes whenever the box reboots. */
    private fun bootId(): String = try { java.io.File("/proc/sys/kernel/random/boot_id").readText().trim() } catch (e: Exception) { "" }

    /** Chooses (or clears) the profile and remembers it until the next reboot. */
    fun select(c: Context, p: Profile?) {
        current = p
        prefs(c).edit().putString("sel_id", p?.id ?: "").putString("sel_boot", bootId()).apply()
    }

    /** After the app process was killed: same boot, same profile, no "Wer schaut?" again. */
    fun restore(c: Context): Profile? {
        current?.let { return it }
        val boot = bootId()
        if (boot.isNotEmpty() && prefs(c).getString("sel_boot", "") == boot) {
            val id = prefs(c).getString("sel_id", "")
            current = all(c).firstOrNull { it.id == id && it.pin == null }
        }
        return current
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(c: Context): MutableList<Profile> {
        list?.let { return it }
        val raw = prefs(c).getString("profiles", null)
        val l = mutableListOf<Profile>()
        if (raw != null) {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) l.add(Profile.fromJson(a.getJSONObject(i)))
        }
        if (l.isEmpty()) l.add(Profile("p1", "Ich", COLORS[0]))
        list = l
        return l
    }

    fun save(c: Context) {
        val a = JSONArray()
        all(c).forEach { a.put(it.toJson()) }
        prefs(c).edit().putString("profiles", a.toString()).apply()
    }

    fun add(c: Context, name: String, color: Int, kids: Boolean): Profile {
        val p = Profile("p" + System.currentTimeMillis(), name, color, null, kids)
        all(c).add(p); save(c); return p
    }
}
