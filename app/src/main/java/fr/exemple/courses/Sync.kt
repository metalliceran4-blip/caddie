package fr.exemple.courses

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Sync {
    private const val FILE = "caddie.json"

    fun enabled(): Boolean = BuildConfig.GIST_TOKEN.isNotEmpty() && BuildConfig.GIST_ID.isNotEmpty()

    private fun req(method: String, body: String?): String? {
        return try {
            val c = URL("https://api.github.com/gists/" + BuildConfig.GIST_ID).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.connectTimeout = 10000; c.readTimeout = 10000
            c.setRequestProperty("Authorization", "Bearer " + BuildConfig.GIST_TOKEN)
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Caddie")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            if (c.responseCode !in 200..299) null else c.inputStream.bufferedReader().readText()
        } catch (e: Exception) { null }
    }

    fun run(): List<String>? {
        if (!enabled()) return null
        val txt = req("GET", null) ?: return null
        val remote = mutableMapOf<String, Item>()
        try {
            val f = JSONObject(txt).getJSONObject("files").optJSONObject(FILE)
            val content = f?.optString("content") ?: ""
            if (content.isNotBlank()) {
                val items = JSONObject(content).optJSONObject("items")
                if (items != null) for (k in items.keys()) {
                    val j = items.getJSONObject(k)
                    remote[k] = Item(k, j.optString("n"), j.optInt("q", 1), j.optInt("r", 7),
                        j.optBoolean("d"), j.optLong("t"), j.optBoolean("x"), j.optDouble("p", 0.0), j.optString("s"))
                }
            }
        } catch (e: Exception) { return null }
        val added = mutableListOf<String>()
        for ((id, ri) in remote) {
            val l = Store.find(id)
            if (l == null) { Store.put(ri); if (!ri.deleted) added.add(ri.name) }
            else if (ri.t > l.t) Store.put(ri)
        }
        var push = false
        val doc = JSONObject()
        for (l in Store.snapshot()) {
            val ri = remote[l.id]
            if (ri == null || l.t > ri.t) push = true
            doc.put(l.id, JSONObject().put("n", l.name).put("q", l.qty).put("r", l.rayon)
                .put("d", l.done).put("t", l.t).put("x", l.deleted).put("p", l.price).put("s", l.src))
        }
        if (push) {
            val content = JSONObject().put("items", doc).toString()
            val body = JSONObject().put("files", JSONObject().put(FILE, JSONObject().put("content", content)))
            req("PATCH", body.toString())
        }
        return added
    }
}
