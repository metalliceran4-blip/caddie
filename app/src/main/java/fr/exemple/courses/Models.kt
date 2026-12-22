package fr.exemple.courses

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

val RAYONS = listOf("Fruits", "Légumes", "Laitier", "Pain", "Viande", "Épicerie", "Boissons", "Autre")

data class Item(
    val id: String,
    var name: String,
    var qty: Int,
    var rayon: Int,
    var done: Boolean,
    var t: Long,
    var deleted: Boolean = false,
    var price: Double = 0.0,
    var src: String = ""
)

object Store {
    private lateinit var sp: SharedPreferences
    private val items = mutableListOf<Item>()

    @Synchronized
    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("caddie", Context.MODE_PRIVATE)
        val arr = JSONArray(sp.getString("items", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            items.add(Item(o.getString("id"), o.getString("n"), o.optInt("q", 1), o.optInt("r", 7),
                o.optBoolean("d"), o.optLong("t"), o.optBoolean("x"), o.optDouble("p", 0.0), o.optString("s")))
        }
    }

    fun pref(key: String, def: String = ""): String = sp.getString("p_" + key, def) ?: def
    fun setPref(key: String, v: String) { sp.edit().putString("p_" + key, v).apply() }

    @Synchronized
    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("n", it.name).put("q", it.qty)
                .put("r", it.rayon).put("d", it.done).put("t", it.t).put("x", it.deleted).put("p", it.price).put("s", it.src))
        }
        sp.edit().putString("items", arr.toString()).apply()
    }

    @Synchronized
    fun visible(): List<Item> = items.filter { !it.deleted }
        .sortedWith(compareBy({ it.done }, { it.rayon }, { it.name.lowercase() })).map { it.copy() }

    @Synchronized fun snapshot(): List<Item> = items.map { it.copy() }
    @Synchronized fun find(id: String): Item? = items.firstOrNull { it.id == id }

    @Synchronized
    fun add(name: String, rayon: Int, src: String = "", price: Double = 0.0): Item {
        val ex = items.firstOrNull { !it.deleted && !it.done && it.name.equals(name, true) }
        if (ex != null) { ex.qty += 1; if (price > 0) ex.price = price; if (ex.src.isBlank()) ex.src = src
            ex.t = System.currentTimeMillis(); save(); return ex }
        val it = Item(UUID.randomUUID().toString(), name, 1, rayon, false, System.currentTimeMillis(), false, price, src)
        items.add(it); save(); return it
    }

    @Synchronized
    fun update(id: String, f: (Item) -> Unit) {
        val i = items.firstOrNull { it.id == id } ?: return
        f(i); i.t = System.currentTimeMillis(); save()
    }

    @Synchronized
    fun clearDone() {
        items.filter { it.done && !it.deleted }.forEach { it.deleted = true; it.t = System.currentTimeMillis() }
        save()
    }

    @Synchronized
    fun clearAll() {
        items.filter { !it.deleted }.forEach { it.deleted = true; it.t = System.currentTimeMillis() }
        save()
    }

    @Synchronized
    fun put(i: Item) {
        val idx = items.indexOfFirst { it.id == i.id }
        if (idx >= 0) items[idx] = i else items.add(i)
        save()
    }
}
