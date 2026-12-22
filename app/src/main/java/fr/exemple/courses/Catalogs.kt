package fr.exemple.courses

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class Place(val label: String, val url: String, val address: String)
class Shop(val name: String, val url: String, val domain: String, val color: Int, val places: List<Place>, val parseLocal: Boolean = false)
data class Cat(val title: String, val dates: String, val url: String, val offer: Boolean = false)

object Catalogs {
    const val CP = "02430"
    const val VILLE = "Gauchy"
    val shops = listOf(
        Shop("E.Leclerc", "https://www.e.leclerc/prospectus", "e.leclerc", 0xFF0066B3.toInt(), listOf(
            Place("Gauchy", "https://www.e.leclerc/mag/e-leclerc-gauchy", "02430 Gauchy"),
            Place("Harly", "https://www.e.leclerc/mag/e-leclerc-harly", "Zac Le Contoy, Rte de Guise, 02100 Harly"),
            Place("Saint-Quentin", "https://www.e.leclerc/mag/e-leclerc-saint-quentin", "02100 Saint-Quentin"))),
        Shop("Intermarché", "https://www.intermarche.com/catalogues", "intermarche.com", 0xFFE2001A.toInt(), listOf(
            Place("Gauchy", "https://www.intermarche.com/magasin?pdvref=01309", "Rue Auguste Delaune, 02430 Gauchy"))),
        Shop("Grand Frais", "https://www.grandfrais.com", "grandfrais.com", 0xFF1B8A3E.toInt(), listOf(
            Place("Gauchy", "https://www.grandfrais.com/index.php/magasins/gauchy", "02430 Gauchy"),
            Place("Harly", "https://www.grandfrais.com/index.php/magasins/harly", "02100 Harly"),
            Place("Saint-Quentin", "https://www.grandfrais.com/index.php/magasins/saint-quentin", "12 Bd de Verdun, 02100 Saint-Quentin")), true)
    )
    val chosen = MutableList(shops.size) { 0 }

    fun place(i: Int): Place = shops[i].places[chosen[i].coerceIn(0, shops[i].places.size - 1)]
    fun mainUrl(i: Int): String = if (shops[i].parseLocal) place(i).url else shops[i].url

    private fun exists(p: Place): Boolean {
        return try {
            val c = URL(p.url).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
            val code = c.responseCode
            val seg = URL(p.url).path.trimEnd('/').substringAfterLast('/')
            if (code == 404 || code == 410) false
            else if (code in 200..299) c.url.toString().contains(seg) else true
        } catch (e: java.net.UnknownHostException) { throw e } catch (e: Exception) { true }
    }

    private fun resolve(i: Int) {
        val ps = shops[i].places
        if (ps.size < 2) return
        try {
            for (k in ps.indices) {
                if (k == ps.size - 1 || exists(ps[k])) { chosen[i] = k; Store.setPref("loc_$i", k.toString()); return }
            }
        } catch (e: Exception) { }
    }
    val data = MutableList(shops.size) { emptyList<Cat>() }
    val status = MutableList(shops.size) { "" }
    val logos = mutableMapOf<String, Bitmap>()

    private val dateRe = Regex("^Du \\d{1,2} \\p{L}+\\.?(?: \\d{4})? au \\d{1,2} \\p{L}+\\.? \\d{4}$")

    @Synchronized
    fun load() {
        for (i in shops.indices) chosen[i] = Store.pref("loc_$i", "0").toIntOrNull() ?: 0
        for (i in shops.indices) {
            try {
                val arr = JSONArray(Store.pref("cat_$i", "[]"))
                data[i] = (0 until arr.length()).map {
                    val o = arr.getJSONObject(it); Cat(o.getString("t"), o.getString("d"), o.getString("u"), o.optBoolean("o"))
                }
                status[i] = Store.pref("cat_s_$i", "")
            } catch (e: Exception) { }
        }
    }

    @Synchronized
    private fun set(i: Int, list: List<Cat>?, st: String) {
        if (list != null) {
            data[i] = list
            val arr = JSONArray()
            list.forEach { arr.put(JSONObject().put("t", it.title).put("d", it.dates).put("u", it.url).put("o", it.offer)) }
            Store.setPref("cat_$i", arr.toString())
        }
        status[i] = st
        Store.setPref("cat_s_$i", st)
    }

    fun refreshAll(done: () -> Unit) {
        for (i in shops.indices) {
            Thread {
                val hour = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
                try {
                    resolve(i)
                    val list = parse(get(mainUrl(i)), mainUrl(i))
                    set(i, list, "Mis à jour à $hour")
                } catch (e: Exception) {
                    set(i, null, if (data[i].isEmpty()) "Site injoignable, ouvre-le directement" else "Site injoignable, dernière version affichée")
                }
                done()
            }.start()
        }
    }

    fun loadLogos(done: () -> Unit) {
        for (s in shops) {
            if (logos.containsKey(s.domain)) continue
            Thread {
                try {
                    val u = URL("https://www.google.com/s2/favicons?domain=" + s.domain + "&sz=128")
                    val c = u.openConnection() as HttpURLConnection
                    c.connectTimeout = 6000; c.readTimeout = 6000
                    val bmp = BitmapFactory.decodeStream(c.inputStream)
                    if (bmp != null) { synchronized(logos) { logos[s.domain] = bmp }; done() }
                } catch (e: Exception) { }
            }.start()
        }
    }

    private fun get(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = true
        c.connectTimeout = 10000; c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36")
        c.setRequestProperty("Accept-Language", "fr-FR,fr;q=0.9")
        if (c.responseCode != 200) throw Exception("HTTP " + c.responseCode)
        return c.inputStream.bufferedReader().readText()
    }

    private fun decode(s: String): String {
        var t = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&#039;", "'").replace("&#x27;", "'")
            .replace("&apos;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
        t = Regex("&#(\\d+);").replace(t) { m -> m.groupValues[1].toInt().toChar().toString() }
        return t.replace('\u00A0', ' ')
    }

    private fun month(m: String): Int {
        val n = Foods.norm(m)
        return when {
            n.startsWith("jan") -> 1; n.startsWith("fev") -> 2; n.startsWith("mar") -> 3
            n.startsWith("avr") -> 4; n == "mai" -> 5; n.startsWith("juin") -> 6
            n.startsWith("juil") -> 7; n.startsWith("aou") -> 8; n.startsWith("sep") -> 9
            n.startsWith("oct") -> 10; n.startsWith("nov") -> 11; n.startsWith("dec") -> 12
            else -> 0
        }
    }

    private fun expired(dates: String): Boolean {
        val m = Regex("au (\\d{1,2}) (\\p{L}+)\\.? (\\d{4})").find(dates) ?: return false
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
        val end = m.groupValues[3].toInt() * 10000 + month(m.groupValues[2]) * 100 + m.groupValues[1].toInt()
        return end < today
    }

    private fun parse(html: String, base: String): List<Cat> {
        val clean = html.replace(Regex("(?s)<(script|style|noscript)[^>]*>.*?</\\1>"), "")
        val lines = decode(clean.replace(Regex("<[^>]+>"), "\n")).lines().map { it.trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<Cat>()
        for (i in lines.indices) {
            if (!dateRe.matches(lines[i])) continue
            val title = lines.getOrNull(i - 1) ?: continue
            if (dateRe.matches(title) || title.length > 80) continue
            if (expired(lines[i])) continue
            out.add(Cat(title, lines[i], link(html, title, base)))
        }
        val offers = mutableListOf<Cat>()
        val dm = Regex("^Du (\\d{2})/(\\d{2}) au (\\d{2})/(\\d{2})$")
        val bad = Regex("^(origine|ue |france|dans la limite|soit|le kg|la bouteille|au lieu|l'abus|a consommer|[0-9])")
        for (i in lines.indices) {
            val m = dm.matchEntire(lines[i]) ?: continue
            if (offerExpired(m.groupValues[2].toInt(), m.groupValues[3].toInt(), m.groupValues[4].toInt())) continue
            val t = lines.drop(i + 1).take(5).firstOrNull { l ->
                val letters = l.count { it.isLetter() }
                letters >= 3 && l.length <= 60 && letters.toFloat() / l.length >= 0.6f && !bad.containsMatchIn(Foods.norm(l))
            } ?: continue
            val name = t.replace("\"", "").replace("*", "").trim()
            offers.add(Cat(name, lines[i], base, true))
        }
        return (out + offers).distinctBy { it.title + it.dates }.take(15)
    }

    private fun offerExpired(sm: Int, ed: Int, em: Int): Boolean {
        val c = Calendar.getInstance()
        val y = c.get(Calendar.YEAR)
        val tm = c.get(Calendar.MONTH) + 1
        val td = c.get(Calendar.DAY_OF_MONTH)
        val ey = if (em < sm) (if (tm < sm) y else y + 1) else y
        return ey * 10000 + em * 100 + ed < y * 10000 + tm * 100 + td
    }

    private fun link(html: String, title: String, base: String): String {
        return try {
            val m = Regex("(?s)<a[^>]+href=\"([^\"]+)\"[^>]*>(?:(?!</a>).){0,800}?" + Regex.escape(title)).find(html)
            if (m != null) URL(URL(base), m.groupValues[1].replace("&amp;", "&")).toString() else base
        } catch (e: Exception) { base }
    }
}
