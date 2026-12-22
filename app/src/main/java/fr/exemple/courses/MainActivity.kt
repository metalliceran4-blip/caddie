package fr.exemple.courses

import android.Manifest
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import android.webkit.WebResourceResponse
import androidx.recyclerview.widget.LinearLayoutManager
import java.io.File
import kotlin.math.abs
import android.webkit.JavascriptInterface
import android.graphics.Paint
import android.graphics.Rect
import android.text.InputType
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.graphics.Bitmap
import android.graphics.Canvas
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.KeyEvent
import android.view.Window
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import android.app.Dialog
import android.graphics.Color
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var pal: Palette
    private val handler = Handler(Looper.getMainLooper())
    private var filter = -1
    private val tiles = TileAdapter()
    private lateinit var bigCount: TextView
    private lateinit var subCount: TextView
    private lateinit var barBox: LinearLayout
    private lateinit var chips: LinearLayout
    private lateinit var suggBox: LinearLayout
    private lateinit var input: EditText
    private var online: List<Food> = emptyList()
    private var catBox: LinearLayout? = null
    private var cartBox: LinearLayout? = null
    private var cartMode = 0
    private var curSource = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat()
    }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        pal = paletteFor(this, Store.pref("theme", THEMES[0]))
        window.statusBarColor = pal.bg
        window.navigationBarColor = pal.bg
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("courses", "Ajouts de courses", NotificationManager.IMPORTANCE_DEFAULT))
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        buildUi()
        refresh()
        Catalogs.load()
        Catalogs.refreshAll { runOnUiThread { catBox?.let { renderCatalogs(it) } } }
        Catalogs.loadLogos { runOnUiThread { catBox?.let { renderCatalogs(it) } } }
        Updater.check(this)
        Pdfs.cleanup(cacheDir)
        showWhatsNew()
        syncNow()
    }

    private val poll = object : Runnable {
        override fun run() { syncNow(); handler.postDelayed(this, 20000) }
    }

    override fun onResume() { super.onResume(); handler.postDelayed(poll, 20000) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(poll) }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pal.bg)
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv("Courses", 30f, pal.text, true))
        val date = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(Date())
        col.addView(tv(date.replaceFirstChar { it.uppercase() }, 14f, pal.sub))
        head.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val gear = tv("⚙", 22f, pal.onAccent).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 24)
            setOnClickListener { settings() }
        }
        val promo = tv("🏷", 20f, pal.onAccent).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 24)
            setOnClickListener { showCatalogs() }
        }
        val cartBtn = tv("🛒", 20f, pal.onAccent).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 24)
            setOnClickListener { showCart() }
        }
        head.addView(cartBtn, LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(8) })
        head.addView(promo, LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(8) })
        head.addView(gear, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(head, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(pal.g1, pal.g2)).apply { cornerRadius = dp(28).toFloat() }
            setPadding(dp(20), dp(14), dp(20), dp(16))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bigCount = tv("0", 48f, pal.head, true)
        subCount = tv("", 14f, pal.head)
        row.addView(bigCount)
        val lab = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        lab.addView(tv("à acheter", 18f, pal.head, true)); lab.addView(subCount)
        row.addView(lab)
        card.addView(row)
        barBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = rounded(0x55FFFFFF, 6) }
        card.addView(barBox, LinearLayout.LayoutParams(MATCH_PARENT, dp(10)).apply { topMargin = dp(8) })
        root.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })

        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        hs.addView(chips)
        root.addView(hs, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })

        val rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 2)
            adapter = tiles
            clipToPadding = false
        }
        root.addView(rv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) })

        suggBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(pal.card, 20)
            visibility = View.GONE
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        root.addView(suggBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "Ajouter un article…"; setHintTextColor(pal.sub); setTextColor(pal.text)
            isSingleLine = true; background = rounded(pal.card, 28)
            setPadding(dp(20), dp(12), dp(20), dp(12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { onTyping(s?.toString() ?: "") }
        })
        input.setOnEditorActionListener { _, _, _ -> addFromInput(); true }
        val add = tv("+ Ajouter", 15f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 26)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { addFromInput() }
        }
        bar.addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(add, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = dp(8) })
        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        setContentView(root)
    }

    private fun refresh() {
        val all = Store.visible()
        val left = all.count { !it.done }
        bigCount.text = left.toString()
        subCount.text = "sur " + all.size + " article" + (if (all.size > 1) "s" else "")
        barBox.removeAllViews()
        val ratio = if (all.isEmpty()) 0f else (all.size - left).toFloat() / all.size
        val fill = View(this).apply { background = rounded(pal.head, 6) }
        barBox.addView(fill, LinearLayout.LayoutParams(0, MATCH_PARENT, ratio))
        barBox.addView(View(this), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f - ratio))
        chips.removeAllViews()
        val names = listOf("Tout") + RAYONS
        names.forEachIndexed { i, n ->
            val sel = (i - 1) == filter
            val t = tv(n, 14f, if (sel) pal.onAccent else pal.text, true).apply {
                background = rounded(if (sel) pal.accent else pal.card, 22)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener { filter = i - 1; refresh() }
            }
            chips.addView(t, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(6) })
        }
        tiles.data = all.filter { filter < 0 || it.rayon == filter }
        tiles.notifyDataSetChanged()
    }

    inner class TileAdapter : RecyclerView.Adapter<TileAdapter.VH>() {
        var data: List<Item> = emptyList()

        inner class VH(val box: LinearLayout, val label: TextView, val badge: TextView,
                       val name: TextView, val info: TextView) : RecyclerView.ViewHolder(box)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val box = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(dp(5), dp(5), dp(5), dp(5)) }
            }
            val top = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            val label = tv("", 11f, 0, true)
            val badge = tv("", 16f, 0, true)
            top.addView(label, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            top.addView(badge)
            val name = tv("", 20f, 0, true).apply { setPadding(0, dp(10), 0, 0) }
            val info = tv("", 12f, 0)
            box.addView(top); box.addView(name); box.addView(info)
            return VH(box, label, badge, name, info)
        }

        override fun getItemCount() = data.size

        override fun onBindViewHolder(h: VH, pos: Int) {
            val it = data[pos]
            h.box.background = rounded(pal.tileBg(it.rayon, it.done), 26)
            h.label.text = RAYONS[it.rayon].uppercase()
            h.label.setTextColor(pal.label(it.rayon, it.done))
            h.badge.text = if (it.done) "✓" else "○"
            h.badge.setTextColor(pal.label(it.rayon, it.done))
            h.name.text = if (it.qty > 1) it.name + "  ×" + it.qty else it.name
            h.name.setTextColor(pal.nameColor(it.done))
            h.name.paintFlags = if (it.done) h.name.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                                else h.name.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            val k = Foods.match(it.name)?.kcal
            h.info.text = if (k != null) "≈ $k kcal / 100 g" else ""
            h.info.setTextColor(pal.label(it.rayon, it.done))
            h.box.setOnClickListener { _ ->
                Store.update(it.id) { x -> x.done = !x.done }; refresh(); syncNow()
            }
            h.box.setOnLongClickListener { _ -> itemMenu(it); true }
        }
    }

    private fun onTyping(text: String) {
        handler.removeCallbacks(onlineRunnable)
        val local = Foods.search(text)
        if (text.isBlank()) { showSuggestions(emptyList()); return }
        showSuggestions(local)
        if (local.isEmpty() && text.trim().length >= 3) handler.postDelayed(onlineRunnable, 800)
    }

    private val onlineRunnable = Runnable {
        val q = input.text.toString().trim()
        Thread {
            val res = mutableListOf<Food>()
            try {
                val u = "https://world.openfoodfacts.org/cgi/search.pl?search_terms=" + URLEncoder.encode(q, "UTF-8") +
                    "&search_simple=1&action=process&json=1&page_size=6&fields=product_name,nutriments"
                val c = URL(u).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Caddie/1.0 (Android)")
                c.connectTimeout = 6000; c.readTimeout = 6000
                val arr = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("products")
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONObject(i)
                    val n = p.optString("product_name")
                    if (n.isBlank()) continue
                    val k = p.optJSONObject("nutriments")?.optDouble("energy-kcal_100g", Double.NaN)
                    res.add(Food(n, if (k == null || k.isNaN()) null else k.toInt(), 7))
                }
            } catch (e: Exception) { }
            runOnUiThread { if (input.text.toString().trim() == q) showSuggestions(res) }
        }.start()
    }

    private fun showSuggestions(list: List<Food>) {
        suggBox.removeAllViews()
        if (list.isEmpty()) { suggBox.visibility = View.GONE; return }
        suggBox.visibility = View.VISIBLE
        list.forEach { f ->
            val k = if (f.kcal != null) "   ·   ${f.kcal} kcal/100 g" else ""
            val t = tv(f.name + k, 16f, pal.text).apply {
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener { addItem(f.name, f.rayon); input.setText("") }
            }
            suggBox.addView(t)
        }
    }

    private fun addFromInput() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        val f = Foods.match(t)
        addItem(f?.name ?: t.replaceFirstChar { it.uppercase() }, f?.rayon ?: 7)
        input.setText("")
    }

    private fun addItem(name: String, rayon: Int, src: String = "", price: Double = 0.0) {
        Store.add(name, rayon, src, price)
        notifyAdded("Ajouté : $name")
        refresh(); syncNow()
    }

    private fun notifyAdded(msg: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(this, "courses")
            .setSmallIcon(android.R.drawable.ic_input_add)
            .setContentTitle("Caddie").setContentText(msg).setAutoCancel(true).build()
        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), n)
    }

    private fun syncNow() {
        if (!Sync.enabled()) return
        Thread {
            val added = Sync.run()
            runOnUiThread {
                if (added != null && !isFinishing) {
                    added.forEach { notifyAdded("Ajouté depuis un autre téléphone : $it") }
                    refresh()
                }
            }
        }.start()
    }

    private fun itemMenu(it: Item) {
        val opts = arrayOf("Quantité +", "Quantité −", "Changer de rayon", "Comparer les prix (Open Prices)",
            "Chercher chez Aldi", "Chercher chez E.Leclerc", "Chercher chez Intermarché", "Supprimer")
        AlertDialog.Builder(this).setTitle(it.name).setItems(opts) { _, w ->
            when (w) {
                0 -> Store.update(it.id) { x -> x.qty += 1 }
                1 -> Store.update(it.id) { x -> if (x.qty > 1) x.qty -= 1 }
                2 -> { rayonDialog(it); return@setItems }
                3 -> { comparePrices(it.name); return@setItems }
                4 -> { price(it.name, "aldi.fr"); return@setItems }
                5 -> { price(it.name, "e.leclerc"); return@setItems }
                6 -> { price(it.name, "intermarche.com"); return@setItems }
                7 -> Store.update(it.id) { x -> x.deleted = true }
            }
            refresh(); syncNow()
        }.show()
    }

    private fun comparePrices(name: String) {
        Toast.makeText(this, "Recherche des prix…", Toast.LENGTH_SHORT).show()
        Thread {
            val sb = StringBuilder()
            for (s in listOf("Aldi", "Leclerc", "Intermarché")) sb.append(priceLine(name, s)).append("\n\n")
            sb.append("Source : Open Prices (Open Food Facts), prix relevés par des contributeurs, licence ODbL.")
            runOnUiThread {
                if (!isFinishing) AlertDialog.Builder(this).setTitle("Prix : $name").setMessage(sb.toString())
                    .setPositiveButton("OK", null).show()
            }
        }.start()
    }

    private fun priceLine(name: String, store: String): String {
        val keys = listOf("product__product_name__like", "product_name__like", "product_name")
        val want = Foods.norm(name)
        for (k in keys) {
            try {
                val u = "https://prices.openfoodfacts.org/api/v1/prices?" + k + "=" + URLEncoder.encode(name, "UTF-8") +
                    "&location__osm_name__like=" + URLEncoder.encode(store, "UTF-8") + "&order_by=-date&size=30"
                val c = URL(u).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Caddie/1.0 (Android)")
                c.connectTimeout = 8000; c.readTimeout = 8000
                if (c.responseCode != 200) continue
                val items = JSONObject(c.inputStream.bufferedReader().readText()).optJSONArray("items") ?: continue
                for (n in 0 until items.length()) {
                    val p = items.getJSONObject(n)
                    val pn = p.optString("product_name").ifBlank { p.optJSONObject("product")?.optString("product_name") ?: "" }
                    if (pn.isBlank() || !Foods.norm(pn).contains(want)) continue
                    val loc = p.optJSONObject("location")
                    val city = loc?.optString("osm_address_city") ?: ""
                    val price = String.format(Locale.FRANCE, "%.2f", p.optDouble("price"))
                    val cur = if (p.optString("currency") == "EUR") "€" else p.optString("currency")
                    return "$store : $price $cur - $pn\n($city, relevé le " + p.optString("date") + ")"
                }
            } catch (e: Exception) { }
        }
        return "$store : aucun prix relevé pour cet article"
    }

    private fun rayonDialog(it: Item) {
        AlertDialog.Builder(this).setTitle("Rayon").setItems(RAYONS.toTypedArray()) { _, w ->
            Store.update(it.id) { x -> x.rayon = w }; refresh(); syncNow()
        }.show()
    }

    private fun price(name: String, site: String) {
        val q = URLEncoder.encode("$name prix site:$site", "UTF-8")
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")))
    }

    private fun settings() {
        val v = packageManager.getPackageInfo(packageName, 0).versionName
        val opts = arrayOf("Thème : " + Store.pref("theme", THEMES[0]), "Synchronisation entre téléphones",
            "Catalogues et promotions", "Supprimer les articles cochés", "Rechercher une mise à jour", "Nouveautés",
            "Capture du panier magasin : " + (if (Store.pref("capture", "1") == "1") "activée" else "désactivée"), "Caddie v$v")
        AlertDialog.Builder(this).setTitle("Réglages").setItems(opts) { _, w ->
            when (w) {
                0 -> themeDialog()
                1 -> syncDialog()
                2 -> catalogDialog()
                3 -> { Store.clearDone(); refresh(); syncNow() }
                4 -> Updater.check(this, true)
                5 -> showWhatsNew(true)
                6 -> {
                    val on = Store.pref("capture", "1") == "1"
                    Store.setPref("capture", if (on) "0" else "1")
                    Toast.makeText(this, "Capture du panier magasin " + (if (on) "désactivée" else "activée"), Toast.LENGTH_SHORT).show()
                }
            }
        }.show()
    }

    private fun catalogDialog() {
        val stores = arrayOf("Aldi", "E.Leclerc", "Intermarché", "Carrefour", "Lidl")
        AlertDialog.Builder(this).setTitle("Catalogues et promotions").setItems(stores) { _, w ->
            val q = URLEncoder.encode("catalogue " + stores[w] + " promotions de la semaine", "UTF-8")
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")))
        }.show()
    }

    private var lastCapName = ""
    private var lastCapAt = 0L

    private fun captureCart(name: String, priceStr: String, qty: Int, pageUrl: String?): Boolean {
        if (Store.pref("capture", "1") != "1") return false
        if (curSource.isEmpty()) return false
        val n = name.replace(Regex("\\s+"), " ").trim().take(80)
        if (n.length < 3) return false
        val now = System.currentTimeMillis()
        if (n == lastCapName && now - lastCapAt < 1500) return false
        lastCapName = n; lastCapAt = now
        val f = Foods.find(n) ?: Foods.match(n)
        val price = priceStr.toDoubleOrNull() ?: 0.0
        val q = qty.coerceIn(1, 50)
        val it = Store.add(n, f?.rayon ?: 7, curSource, price)
        if (q > 1) Store.update(it.id) { x -> x.qty += q - 1 }
        notifyAdded("Ajouté : " + n)
        refresh(); syncNow()
        Toast.makeText(this, "Ajouté à Caddie : " + n + (if (price > 0) " (" + eur(price) + ")" else ""), Toast.LENGTH_SHORT).show()
        return true
    }

    private fun openCatalog(title: String, url: String) {
        curSource = title
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pal.bg) }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        bar.addView(tv("←", 24f, pal.text, true).apply {
            setPadding(dp(8), 0, dp(16), 0); setOnClickListener { d.dismiss() }
        })
        bar.addView(tv(title, 16f, pal.text, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(tv("↗", 20f, pal.text, true).apply {
            setPadding(dp(12), 0, dp(4), 0); setOnClickListener { openUrl(url) }
        })
        var pdfUrl: String? = null
        val imgUrls = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
        val resLog = java.util.Collections.synchronizedList(ArrayList<String>())
        val imgTv = tv("🖼", 20f, pal.text, true).apply {
            visibility = View.GONE; setPadding(dp(12), 0, dp(4), 0)
        }
        val pdfTv = tv("📄", 20f, pal.text, true).apply {
            visibility = View.GONE; setPadding(dp(12), 0, dp(4), 0)
        }
        val foundPdf: (String) -> Unit = { u ->
            runOnUiThread {
                if (pdfUrl == null) {
                    pdfUrl = u; pdfTv.visibility = View.VISIBLE
                    Toast.makeText(this, "Version PDF détectée : touche 📄 pour le lecteur intégré", Toast.LENGTH_LONG).show()
                }
            }
        }
        val checkPdf: (WebView) -> Unit = { w ->
            w.evaluateJavascript(PDF_JS) { r ->
                val u = try { JSONArray("[" + (r ?: "null") + "]").optString(0, "") } catch (e: Exception) { "" }
                if (u.startsWith("http")) foundPdf(u)
            }
        }
        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            settings.javaScriptCanOpenWindowsAutomatically = false
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onGeolocationPermissionsShowPrompt(origin: String, cb: GeolocationPermissions.Callback) {
                    cb.invoke(origin, false, false)
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, u: String) {
                    v.evaluateJavascript(TAP_JS, null)
                    v.evaluateJavascript(CAP_JS, null)
                    checkPdf(v)
                    v.postDelayed({ checkPdf(v) }, 2500)
                }
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                    val u = r.url.toString()
                    if (u.startsWith("http") && Regex("\\.pdf(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(u)) foundPdf(u)
                    if (u.startsWith("http")) {
                        if (resLog.size < 600) resLog.add(u)
                        val lu = u.lowercase()
                        if (Regex("\\.(jpe?g|webp|png)(\\?|$)").containsMatchIn(lu) &&
                            listOf("logo", "icon", "sprite", "favicon", "avatar", "banner", "picto").none { k -> lu.contains(k) } &&
                            imgUrls.add(u) && imgUrls.size >= 4) runOnUiThread { imgTv.visibility = View.VISIBLE }
                    }
                    return null
                }
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                    val sc = r.url.scheme ?: ""
                    if (sc == "http" || sc == "https") return false
                    if (sc == "tel" || sc == "mailto" || sc == "geo") openUrl(r.url.toString())
                    return true
                }
                override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                    if (r.isForMainFrame) Toast.makeText(this@MainActivity, "Page non chargée : réessaie ou utilise ↗", Toast.LENGTH_LONG).show()
                }
                override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                    Toast.makeText(this@MainActivity, "La page a planté, rouvre-la ou utilise ↗", Toast.LENGTH_LONG).show()
                    d.dismiss()
                    return true
                }
            }
        }
        web.setDownloadListener { u, _, _, mime, _ ->
            if (mime.contains("pdf", true) || u.contains(".pdf", true)) foundPdf(u) else openUrl(u)
        }
        pdfTv.setOnClickListener { pdfUrl?.let { openPdf(title, it) } }
        bar.addView(pdfTv, bar.childCount - 1)
        imgTv.setOnClickListener {
            openImagePages(title, synchronized(imgUrls) { imgUrls.toList() }, web.url ?: url)
        }
        bar.addView(imgTv, bar.childCount - 1)
        bar.getChildAt(1).setOnLongClickListener {
            shareDiag(title, web.url ?: url, pdfUrl, synchronized(imgUrls) { imgUrls.toList() }, synchronized(resLog) { resLog.toList() })
            true
        }
        var count = 0
        var bridgeShown = false
        val add = tv("+ Ajouter à ma liste", 16f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 28)
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }
        val upd = { add.text = "+ Ajouter à ma liste" + (if (count > 0) " ($count)" else "") }
        add.setOnClickListener {
            web.evaluateJavascript("(window.getSelection() || '').toString()") { r ->
                val sel = try { JSONArray("[" + (r ?: "null") + "]").optString(0, "") } catch (e: Exception) { "" }
                quickAdd(if (sel == "null") "" else sel.replace("\n", " ").trim().take(60)) { _ ->
                    count++; upd()
                }
            }
        }
        val foot = LinearLayout(this).apply { setPadding(dp(16), dp(8), dp(16), dp(12)) }
        val scan = tv("📷 Scanner", 16f, pal.text, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.card, 28)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setOnClickListener { scanPage(web) { n -> count += n; upd() } }
        }
        var tapOn = false
        val tapBtn = tv("👆", 18f, pal.text, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.card, 28); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        tapBtn.setOnClickListener {
            tapOn = !tapOn
            web.evaluateJavascript("window.__cadTap=" + tapOn, null)
            tapBtn.background = rounded(if (tapOn) pal.accent else pal.card, 28)
            Toast.makeText(this, if (tapOn) "Touche un produit pour l'ajouter" else "Navigation normale", Toast.LENGTH_SHORT).show()
        }
        foot.addView(tapBtn, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        foot.addView(scan, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        web.addJavascriptInterface(object {
            @JavascriptInterface
            fun pick(s: String) { runOnUiThread { quickAdd(s.take(80)) { _ -> count++; upd() } } }

            @JavascriptInterface
            fun ready() {
                runOnUiThread {
                    if (!bridgeShown) { bridgeShown = true; Toast.makeText(this@MainActivity, "Capture du panier magasin prête", Toast.LENGTH_SHORT).show() }
                }
            }

            @JavascriptInterface
            fun cart(name: String, price: String, qty: Int) {
                runOnUiThread {
                    if (name.isBlank()) {
                        Toast.makeText(this@MainActivity, "Article détecté mais nom introuvable : saisis-le", Toast.LENGTH_SHORT).show()
                        quickAdd("") { _ -> count++; upd() }
                    } else if (captureCart(name, price, qty, web.url)) { count++; upd() }
                }
            }
        }, "Caddie")
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, CAP_JS, setOf("*"))
            WebViewCompat.addDocumentStartJavaScript(web, TAP_JS, setOf("*"))
        }
        web.loadUrl(url)
        foot.addView(add, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(bar)
        root.addView(web, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(foot)
        d.setContentView(root)
        d.setOnKeyListener { _, k, e ->
            if (k == KeyEvent.KEYCODE_BACK && e.action == KeyEvent.ACTION_UP) {
                if (web.canGoBack()) web.goBack() else d.dismiss()
                true
            } else false
        }
        d.setOnDismissListener { curSource = ""; web.destroy(); refresh() }
        d.show()
    }

    private fun useful(t: String): Boolean {
        val letters = t.count { it.isLetter() }
        return letters >= 3 && letters.toFloat() / t.length >= 0.5f
    }

    private fun cleanName(t: String): String =
        t.replace(Regex("[€*•]"), "").replace(Regex("\\s+"), " ").trim().replaceFirstChar { it.uppercase() }

    private fun scanPage(web: WebView, count: (Int) -> Unit) {
        if (web.width == 0 || web.height == 0) return
        Toast.makeText(this, "Analyse de la page…", Toast.LENGTH_SHORT).show()
        val bmp = try {
            val b = Bitmap.createBitmap(web.width * 2, web.height * 2, Bitmap.Config.ARGB_8888)
            val cv = Canvas(b)
            cv.drawColor(Color.WHITE); cv.scale(2f, 2f); web.draw(cv); b
        } catch (e: Exception) { null }
        if (bmp == null) { Toast.makeText(this, "Capture impossible", Toast.LENGTH_SHORT).show(); return }
        val js = DOM_JS.replace("__W__", web.width.toString())
        web.evaluateJavascript(js) { r ->
            val dom = try { parseDom(r) } catch (e: Exception) { emptyList() }
            if (dom.size >= 3) {
                Toast.makeText(this, "Texte lu directement dans la page", Toast.LENGTH_SHORT).show()
                showOcr(bmp, dom, count)
            } else runOcr(bmp, count)
        }
    }

    private fun parseDom(r: String?): List<OcrBox> {
        val arr = JSONArray(JSONArray("[" + (r ?: "null") + "]").getString(0))
        val out = mutableListOf<OcrBox>()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONArray(i)
            val tx = a.getString(0)
            if (!useful(tx) || tx.length > 80) continue
            val rc = Rect((a.getDouble(1) * 2).toInt(), (a.getDouble(2) * 2).toInt(),
                (a.getDouble(3) * 2).toInt(), (a.getDouble(4) * 2).toInt())
            out.add(OcrBox(rc, tx, false, Foods.find(tx)))
        }
        out.forEach { it.selected = it.food != null }
        return out.distinctBy { it.text + it.rect.top + it.rect.left }
    }

    private fun runOcr(bmp: Bitmap, count: (Int) -> Unit) {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { t ->
                val boxes = t.textBlocks.flatMap { it.lines }.mapNotNull { l ->
                    val r = l.boundingBox ?: return@mapNotNull null
                    val tx = l.text.trim()
                    if (!useful(tx)) null else OcrBox(r, tx, false, Foods.find(tx))
                }
                boxes.forEach { it.selected = it.food != null }
                if (boxes.isEmpty()) Toast.makeText(this, "Aucun texte lisible : zoome sur la zone puis réessaie", Toast.LENGTH_LONG).show()
                else showOcr(bmp, boxes, count)
            }
            .addOnFailureListener { Toast.makeText(this, "Lecture impossible", Toast.LENGTH_SHORT).show() }
    }

    private fun showOcr(bmp: Bitmap, boxes: List<OcrBox>, count: (Int) -> Unit) {
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pal.bg) }
        val info = tv("", 13f, pal.sub).apply { setPadding(dp(16), dp(8), dp(16), dp(4)) }
        fun upd() {
            val n = boxes.count { it.selected }
            info.text = "$n ligne" + (if (n > 1) "s" else "") + " sélectionnée" + (if (n > 1) "s" else "") + " · les produits reconnus sont présélectionnés"
        }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(6)) }
        bar.addView(tv("←", 24f, pal.text, true).apply { setPadding(dp(8), 0, dp(16), 0); setOnClickListener { d.dismiss() } })
        bar.addView(tv("Touche les lignes à ajouter", 16f, pal.text, true))
        val view = OcrView(this, bmp, boxes, pal.accent) { upd() }
        upd()
        fun chosen() = boxes.filter { it.selected }.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
        val foot = LinearLayout(this).apply { setPadding(dp(16), dp(6), dp(16), dp(12)) }
        foot.addView(tv("Fusionner en 1", 15f, pal.text, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.card, 26); setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener {
                val sel = chosen()
                if (sel.isEmpty()) return@setOnClickListener
                val joined = cleanName(sel.joinToString(" ") { it.text })
                d.dismiss()
                quickAdd(joined) { _ -> count(1) }
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        foot.addView(tv("+ Ajouter chaque ligne", 15f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 26); setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener {
                val sel = chosen()
                if (sel.isEmpty()) return@setOnClickListener
                sel.forEach { b -> addItem(b.food?.name ?: cleanName(b.text), b.food?.rayon ?: 7, curSource) }
                count(sel.size)
                Toast.makeText(this@MainActivity, sel.size.toString() + " article(s) ajouté(s)", Toast.LENGTH_SHORT).show()
                d.dismiss()
            }
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(bar)
        root.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(info)
        root.addView(foot)
        d.setContentView(root)
        d.show()
    }

    private fun quickAdd(prefill: String, added: (String) -> Unit) {
        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(pal.card, 28)
            setPadding(dp(20), dp(18), dp(20), dp(14))
        }
        box.addView(tv("Ajouter depuis le catalogue", 18f, pal.text, true))
        box.addView(tv("Astuce : sélectionne du texte dans le catalogue avant d'appuyer sur Ajouter pour le préremplir.", 12f, pal.sub))
        val et = EditText(this).apply {
            setText(prefill); setSelection(text.length)
            hint = "Nom de l'article"; setHintTextColor(pal.sub); setTextColor(pal.text)
            isSingleLine = true; background = rounded(pal.bg, 20); setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        box.addView(et, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        val priceEt = EditText(this).apply {
            hint = "Prix en € (facultatif)"; setHintTextColor(pal.sub); setTextColor(pal.text)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            isSingleLine = true; background = rounded(pal.bg, 20); setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        box.addView(priceEt, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        val sug = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(sug)
        fun update() {
            sug.removeAllViews()
            Foods.search(et.text.toString(), 5).forEach { f ->
                val k = if (f.kcal != null) "   ·   ${f.kcal} kcal/100 g" else ""
                sug.addView(tv(f.name + k, 15f, pal.text).apply {
                    setPadding(dp(8), dp(9), dp(8), dp(9))
                    setOnClickListener { et.setText(f.name); et.setSelection(et.text.length) }
                })
            }
        }
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { update() }
        })
        update()
        val btns = LinearLayout(this).apply { gravity = Gravity.END }
        btns.addView(tv("Fermer", 15f, pal.sub, true).apply {
            setPadding(dp(16), dp(12), dp(16), dp(12)); setOnClickListener { d.dismiss() }
        })
        btns.addView(tv("+ Ajouter", 15f, pal.onAccent, true).apply {
            background = rounded(pal.accent, 22); setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener {
                val t = et.text.toString().trim()
                if (t.isNotEmpty()) {
                    val f = Foods.match(t)
                    val nm = f?.name ?: t.replaceFirstChar { it.uppercase() }
                    addItem(nm, f?.rayon ?: 7, curSource, parsePrice(priceEt.text.toString()))
                    Toast.makeText(this@MainActivity, "Ajouté : $nm", Toast.LENGTH_SHORT).show()
                    added(nm); et.setText(""); priceEt.setText("")
                }
            }
        })
        box.addView(btns, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(0))
        d.window?.setLayout(MATCH_PARENT, WRAP_CONTENT)
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        d.show()
    }

    private fun eur(v: Double) = String.format(Locale.FRANCE, "%.2f €", v)

    private fun parsePrice(s: String): Double = s.replace(',', '.').replace("€", "").trim().toDoubleOrNull() ?: 0.0

    private fun showWhatsNew(force: Boolean = false) {
        val cur = BuildConfig.VERSION_NAME
        val last = Store.pref("seen_version", "")
        Store.setPref("seen_version", cur)
        val list = if (force || last.isEmpty()) Changelog.entries.take(if (force) 3 else 1) else Changelog.since(last, cur)
        if (list.isEmpty()) return
        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(pal.card, 28)
            setPadding(dp(22), dp(20), dp(22), dp(16))
        }
        box.addView(tv("Nouveautés", 22f, pal.text, true))
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.forEach { (v, lines) ->
            inner.addView(tv("Version $v", 15f, pal.accent, true).apply { setPadding(0, dp(12), 0, dp(2)) })
            lines.forEach { inner.addView(tv("• $it", 14f, pal.text).apply { setPadding(0, dp(3), 0, dp(3)) }) }
        }
        val sv = ScrollView(this)
        sv.addView(inner)
        box.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        box.addView(tv("OK", 16f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 24); setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { d.dismiss() }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) })
        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(0))
        d.window?.setLayout(MATCH_PARENT, WRAP_CONTENT)
        d.show()
    }

    private fun showCart() {
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val sv = ScrollView(this).apply { setBackgroundColor(pal.bg) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(24)) }
        sv.addView(box)
        d.setContentView(sv)
        cartBox = box
        d.setOnDismissListener { cartBox = null; refresh() }
        renderCart(box, d)
        d.show()
    }

    private fun renderCart(box: LinearLayout, d: Dialog) {
        box.removeAllViews()
        val all = Store.visible()
        val shown = when (cartMode) { 0 -> all.filter { !it.done }; 1 -> all.filter { it.done }; else -> all }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(tv("←", 24f, pal.text, true).apply { setPadding(0, 0, dp(16), 0); setOnClickListener { d.dismiss() } })
        top.addView(tv("Mon panier", 26f, pal.text, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        top.addView(tv("Partager", 14f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 22); setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { shareCart(shown) }
        })
        box.addView(top)

        val total = shown.sumOf { it.price * it.qty }
        val noPrice = shown.count { it.price <= 0 }
        val units = shown.sumOf { it.qty }
        val sum = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(pal.g1, pal.g2)).apply { cornerRadius = dp(28).toFloat() }
            setPadding(dp(20), dp(14), dp(20), dp(16))
        }
        sum.addView(tv("Total estimé", 13f, pal.head))
        sum.addView(tv(eur(total), 38f, pal.head, true))
        sum.addView(tv(shown.size.toString() + " article(s) · " + units + " unité(s)" +
            (if (noPrice > 0) " · $noPrice sans prix" else ""), 13f, pal.head))
        box.addView(sum, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })

        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("À acheter", "Pris", "Tout").forEachIndexed { i, label ->
            val on = cartMode == i
            chips.addView(tv(label, 14f, if (on) pal.onAccent else pal.text, true).apply {
                gravity = Gravity.CENTER; background = rounded(if (on) pal.accent else pal.card, 22)
                setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener { cartMode = i; renderCart(box, d) }
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        }
        box.addView(chips, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) })

        val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun act(label: String, f: () -> Unit) = tv(label, 14f, pal.text, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.card, 22); setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener { f() }
        }
        acts.addView(act("Sauvegarder") { saveCart() }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        acts.addView(act("Listes") { savedLists { renderCart(box, d) } }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        acts.addView(act("Vider") { clearCart { renderCart(box, d) } }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        box.addView(acts, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })

        if (shown.isEmpty()) box.addView(tv("Rien ici pour l'instant.", 15f, pal.sub).apply { setPadding(0, dp(20), 0, 0) })
        shown.groupBy { it.rayon }.toSortedMap().forEach { (r, list) ->
            box.addView(tv(RAYONS.getOrElse(r) { "Autre" }.uppercase(), 12f, pal.sub, true).apply { setPadding(dp(4), dp(16), 0, dp(4)) })
            list.forEach { x ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(pal.card, 22); setPadding(dp(12), dp(12), dp(14), dp(12))
                    setOnClickListener { editItem(x) { renderCart(box, d) } }
                }
                row.addView(tv(if (x.done) "✓" else "○", 22f, pal.accent, true).apply {
                    setPadding(dp(4), dp(4), dp(14), dp(4))
                    setOnClickListener { Store.update(x.id) { y -> y.done = !y.done }; syncNow(); renderCart(box, d) }
                })
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(x.name, 16f, pal.text, true).apply {
                    if (x.done) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                })
                val sub = StringBuilder("×" + x.qty)
                if (x.price > 0) sub.append(" · " + eur(x.price) + " l'unité")
                if (x.src.isNotBlank()) sub.append(" · " + x.src)
                Foods.match(x.name)?.kcal?.let { sub.append(" · $it kcal/100 g") }
                col.addView(tv(sub.toString(), 12f, pal.sub))
                row.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                row.addView(if (x.price > 0) tv(eur(x.price * x.qty), 16f, pal.text, true) else tv("+ prix", 13f, pal.sub))
                box.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })
            }
        }
    }

    private fun saveCart(): Boolean {
        val items = Store.visible()
        if (items.isEmpty()) { Toast.makeText(this, "Le panier est vide", Toast.LENGTH_SHORT).show(); return false }
        val arr = JSONArray(Store.pref("saved", "[]"))
        val a = JSONArray()
        items.forEach {
            a.put(JSONObject().put("n", it.name).put("q", it.qty).put("r", it.rayon).put("p", it.price).put("s", it.src))
        }
        val name = SimpleDateFormat("d MMM HH:mm", Locale.FRANCE).format(Date()) + " · " + items.size + " article(s)"
        val out = JSONArray()
        out.put(JSONObject().put("name", name).put("items", a))
        for (i in 0 until minOf(arr.length(), 19)) out.put(arr.get(i))
        Store.setPref("saved", out.toString())
        Toast.makeText(this, "Panier sauvegardé", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun clearCart(after: () -> Unit) {
        if (Store.visible().isEmpty()) return
        val opts = arrayOf("Sauvegarder puis vider", "Vider sans sauvegarder", "Annuler")
        AlertDialog.Builder(this).setTitle("Vider le panier ?").setItems(opts) { _, w ->
            if (w == 2) return@setItems
            if (w == 0 && !saveCart()) return@setItems
            Store.clearAll(); refresh(); syncNow(); after()
        }.show()
    }

    private fun savedLists(after: () -> Unit) {
        val arr = JSONArray(Store.pref("saved", "[]"))
        if (arr.length() == 0) { Toast.makeText(this, "Aucune liste sauvegardée", Toast.LENGTH_SHORT).show(); return }
        val names = Array(arr.length()) { arr.getJSONObject(it).getString("name") }
        AlertDialog.Builder(this).setTitle("Listes sauvegardées").setItems(names) { _, w ->
            AlertDialog.Builder(this).setTitle(names[w]).setItems(arrayOf("Restaurer dans le panier", "Supprimer")) { _, a ->
                if (a == 0) {
                    val items = arr.getJSONObject(w).getJSONArray("items")
                    for (i in 0 until items.length()) {
                        val o = items.getJSONObject(i)
                        val it = Store.add(o.getString("n"), o.optInt("r", 7), o.optString("s"), o.optDouble("p", 0.0))
                        val q = o.optInt("q", 1)
                        if (q > 1) Store.update(it.id) { x -> x.qty = q }
                    }
                    refresh(); syncNow(); after()
                    Toast.makeText(this, "Liste restaurée", Toast.LENGTH_SHORT).show()
                } else {
                    val out = JSONArray()
                    for (i in 0 until arr.length()) if (i != w) out.put(arr.get(i))
                    Store.setPref("saved", out.toString())
                }
            }.show()
        }.show()
    }

    private fun shareCart(list: List<Item>) {
        val sb = StringBuilder("Ma liste Caddie\n")
        list.forEach { x ->
            sb.append("- " + x.name + " ×" + x.qty)
            if (x.price > 0) sb.append(" (" + eur(x.price * x.qty) + ")")
            sb.append("\n")
        }
        val total = list.sumOf { it.price * it.qty }
        if (total > 0) sb.append("Total estimé : " + eur(total))
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sb.toString())
        startActivity(Intent.createChooser(i, "Partager la liste"))
    }

    private fun editItem(item: Item, after: () -> Unit) {
        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        var q = item.qty
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(pal.card, 28)
            setPadding(dp(20), dp(18), dp(20), dp(14))
        }
        box.addView(tv(item.name, 20f, pal.text, true))
        if (item.src.isNotBlank()) box.addView(tv("Ajouté depuis : " + item.src, 12f, pal.sub))
        val qtyTv = tv(q.toString(), 22f, pal.text, true).apply { gravity = Gravity.CENTER }
        val qrow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun btn(t: String, f: () -> Unit) = tv(t, 22f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 22); setOnClickListener { f() }
        }
        qrow.addView(btn("−") { if (q > 1) { q--; qtyTv.text = q.toString() } }, LinearLayout.LayoutParams(dp(46), dp(46)))
        qrow.addView(qtyTv, LinearLayout.LayoutParams(dp(60), WRAP_CONTENT))
        qrow.addView(btn("+") { q++; qtyTv.text = q.toString() }, LinearLayout.LayoutParams(dp(46), dp(46)))
        box.addView(qrow, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        val pe = EditText(this).apply {
            hint = "Prix unitaire en €"; setHintTextColor(pal.sub); setTextColor(pal.text)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (item.price > 0) setText(String.format(Locale.FRANCE, "%.2f", item.price))
            isSingleLine = true; background = rounded(pal.bg, 20); setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        box.addView(pe, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        val btns = LinearLayout(this).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        btns.addView(tv("Supprimer", 14f, pal.sub, true).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener { Store.update(item.id) { y -> y.deleted = true }; d.dismiss(); refresh(); syncNow(); after() }
        })
        btns.addView(tv("Prix en magasin", 14f, pal.sub, true).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12)); setOnClickListener { comparePrices(item.name) }
        })
        btns.addView(tv("OK", 15f, pal.onAccent, true).apply {
            background = rounded(pal.accent, 22); setPadding(dp(22), dp(10), dp(22), dp(10))
            setOnClickListener {
                val p = parsePrice(pe.text.toString())
                Store.update(item.id) { y -> y.qty = q; y.price = p }
                d.dismiss(); refresh(); syncNow(); after()
            }
        })
        box.addView(btns, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(0))
        d.window?.setLayout(MATCH_PARENT, WRAP_CONTENT)
        d.show()
    }

    private fun openPdf(title: String, url: String) {
        Toast.makeText(this, "Téléchargement du catalogue…", Toast.LENGTH_SHORT).show()
        Thread {
            val f = try { Pdfs.download(cacheDir, url) } catch (e: Exception) { null }
            runOnUiThread {
                if (f == null) Toast.makeText(this, "Téléchargement impossible : utilise le lecteur web", Toast.LENGTH_LONG).show()
                else showPdf(title, f)
            }
        }.start()
    }

    private fun showPdf(title: String, file: File) {
        val doc = try { PdfDoc(file) } catch (e: Exception) {
            file.delete(); Toast.makeText(this, "PDF illisible", Toast.LENGTH_SHORT).show(); return
        }
        showPages(title, doc)
    }

    private fun openImagePages(title: String, urls: List<String>, referer: String) {
        Toast.makeText(this, "Récupération des pages du catalogue… (peut prendre un moment)", Toast.LENGTH_LONG).show()
        Thread {
            val files = try { Pdfs.downloadPages(cacheDir, urls, referer) } catch (e: Exception) { emptyList() }
            runOnUiThread {
                if (files.size < 2) Toast.makeText(this, "Pages de catalogue non détectées : utilise le lecteur web", Toast.LENGTH_LONG).show()
                else showPages(title, ImgDoc(files))
            }
        }.start()
    }

    private fun shareDiag(title: String, page: String, pdf: String?, imgs: List<String>, res: List<String>) {
        val sb = StringBuilder("Diagnostic Caddie " + BuildConfig.VERSION_NAME + "\nCatalogue : " + title + "\nPage : " + page +
            "\nPDF : " + (pdf ?: "aucun") + "\nImages candidates : " + imgs.size + "\n")
        imgs.take(15).forEach { sb.append(" - ").append(it).append("\n") }
        val api = res.filter { u -> listOf("json", "api", "graphql", "catalog").any { k -> u.contains(k, true) } }.distinct().take(30)
        sb.append("Ressources JSON/API : " + api.size + "\n")
        api.forEach { sb.append(" - ").append(it).append("\n") }
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sb.toString())
        startActivity(Intent.createChooser(i, "Partager le diagnostic"))
    }

    private fun showPages(title: String, doc: PageSource) {
        curSource = title
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pal.bg) }
        val sw = resources.displayMetrics.widthPixels
        val zooms = floatArrayOf(1f, 1.5f, 2f)
        var zi = 0
        fun pw() = (sw * zooms[zi]).toInt()
        val lm = LinearLayoutManager(this)
        val rv = RecyclerView(this).apply { layoutManager = lm; setBackgroundColor(Color.DKGRAY) }
        val adapter = PdfAdapter(doc) { pw() }
        rv.adapter = adapter
        val hs = HorizontalScrollView(this)
        hs.addView(rv, FrameLayout.LayoutParams(pw(), MATCH_PARENT))
        val info = tv("Page 1 / " + doc.count, 13f, pal.sub).apply { setPadding(dp(16), dp(6), dp(16), dp(2)) }
        fun cur(): Int {
            val a = lm.findFirstVisibleItemPosition()
            val b = lm.findLastVisibleItemPosition()
            if (a < 0) return 0
            return (a..b).minByOrNull { i ->
                lm.findViewByPosition(i)?.let { v -> abs((v.top + v.bottom) / 2 - rv.height / 2) } ?: Int.MAX_VALUE
            } ?: a
        }
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(r: RecyclerView, dx: Int, dy: Int) { info.text = "Page " + (cur() + 1) + " / " + doc.count }
        })
        fun zoom(delta: Int) {
            zi = (zi + delta).coerceIn(0, zooms.size - 1)
            rv.layoutParams = FrameLayout.LayoutParams(pw(), MATCH_PARENT)
            adapter.reset()
        }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(10)) }
        bar.addView(tv("←", 24f, pal.text, true).apply { setPadding(dp(8), 0, dp(16), 0); setOnClickListener { d.dismiss() } })
        bar.addView(tv(title, 16f, pal.text, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(tv("−", 24f, pal.text, true).apply { setPadding(dp(14), 0, dp(14), 0); setOnClickListener { zoom(-1) } })
        bar.addView(tv("+", 24f, pal.text, true).apply { setPadding(dp(14), 0, dp(6), 0); setOnClickListener { zoom(1) } })
        val foot = LinearLayout(this).apply { setPadding(dp(16), dp(6), dp(16), dp(12)) }
        foot.addView(tv("📷 Scanner la page", 15f, pal.text, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.card, 26); setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener {
                val p = cur()
                Toast.makeText(this@MainActivity, "Analyse de la page " + (p + 1) + "…", Toast.LENGTH_SHORT).show()
                Thread {
                    val b = try { doc.render(p, 2200) } catch (e: Exception) { null }
                    runOnUiThread {
                        if (b == null) Toast.makeText(this@MainActivity, "Page illisible", Toast.LENGTH_SHORT).show()
                        else runOcr(b) { _ -> }
                    }
                }.start()
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(8) })
        foot.addView(tv("+ Ajouter", 15f, pal.onAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 26); setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener { quickAdd("") { _ -> } }
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(bar)
        root.addView(hs, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(info)
        root.addView(foot)
        d.setContentView(root)
        d.setOnDismissListener { curSource = ""; adapter.shutdown(); doc.close() }
        d.show()
    }

    private fun openUrl(u: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: Exception) { }
    }

    private fun showCatalogs() {
        val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val sv = ScrollView(this).apply { setBackgroundColor(pal.bg) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(24)) }
        sv.addView(box)
        d.setContentView(sv)
        d.setOnDismissListener { catBox = null }
        catBox = box
        renderCatalogs(box)
        d.show()
    }

    private fun renderCatalogs(box: LinearLayout) {
        box.removeAllViews()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val ttl = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ttl.addView(tv("Catalogues", 28f, pal.text, true))
        ttl.addView(tv("Autour de " + Catalogs.VILLE + " (" + Catalogs.CP + "), sinon Harly, puis Saint-Quentin (02100)", 12f, pal.sub))
        top.addView(ttl, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        top.addView(tv("↻", 22f, pal.onAccent).apply {
            gravity = Gravity.CENTER; background = rounded(pal.accent, 24)
            setOnClickListener {
                Catalogs.refreshAll { runOnUiThread { catBox?.let { renderCatalogs(it) } } }
                Toast.makeText(this@MainActivity, "Actualisation…", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        box.addView(top)
        Catalogs.shops.forEachIndexed { i, s ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = rounded(pal.card, 26)
                setPadding(dp(16), dp(14), dp(16), dp(10))
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { openCatalog(s.name, Catalogs.mainUrl(i)) } }
            val logo = ImageView(this).apply {
                background = rounded(Color.WHITE, 24); setPadding(dp(8), dp(8), dp(8), dp(8))
                synchronized(Catalogs.logos) { Catalogs.logos[s.domain]?.let { setImageBitmap(it) } }
            }
            row.addView(logo, LinearLayout.LayoutParams(dp(52), dp(52)))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
            col.addView(tv(s.name, 20f, pal.text, true))
            col.addView(tv(Catalogs.status[i].ifEmpty { "Actualisation…" }, 12f, pal.sub))
            row.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(tv("↗", 18f, s.color, true))
            card.addView(row)
            val list = Catalogs.data[i]
            if (list.isEmpty()) {
                card.addView(tv("Aucun catalogue détecté : appuie pour ouvrir le site", 14f, pal.sub)
                    .apply { setPadding(0, dp(10), 0, dp(6)); setOnClickListener { openCatalog(s.name, Catalogs.mainUrl(i)) } })
            }
            list.forEach { c ->
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, dp(6))
                    setOnClickListener { openCatalog(c.title, c.url) }
                }
                val tcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                tcol.addView(tv(c.title, 16f, pal.text, true))
                tcol.addView(tv(c.dates, 12f, s.color))
                r.addView(tcol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                if (c.offer) r.addView(tv("+", 22f, pal.onAccent, true).apply {
                    gravity = Gravity.CENTER; background = rounded(pal.accent, 22)
                    setOnClickListener {
                        val f = Foods.find(c.title) ?: Foods.match(c.title)
                        addItem(f?.name ?: c.title.replaceFirstChar { x -> x.uppercase() }, f?.rayon ?: 7, s.name)
                        Toast.makeText(this@MainActivity, "Ajouté : " + c.title, Toast.LENGTH_SHORT).show()
                    }
                }, LinearLayout.LayoutParams(dp(40), dp(40)))
                card.addView(r)
            }
            val pl0 = Catalogs.place(i)
            if (!s.parseLocal) {
                val pl = pl0
                card.addView(tv("Mon magasin : " + s.name + " " + pl.label, 13f, s.color, true).apply {
                    setPadding(0, dp(8), 0, dp(6)); setOnClickListener { openCatalog(s.name + " " + pl.label, pl.url) }
                })
            } else card.addView(tv("Mon magasin : " + s.name + " " + Catalogs.place(i).label, 13f, s.color, true).apply {
                setPadding(0, dp(8), 0, dp(6))
            })
            card.addView(tv(pl0.address + "  ·  Itinéraire", 12f, pal.sub).apply {
                setPadding(0, 0, 0, dp(6))
                setOnClickListener { openUrl("geo:0,0?q=" + URLEncoder.encode(s.name + " " + pl0.address, "UTF-8")) }
            })
            box.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        }
    }

    private fun themeDialog() {
        AlertDialog.Builder(this).setTitle("Thème").setItems(THEMES.toTypedArray()) { _, w ->
            Store.setPref("theme", THEMES[w]); recreate()
        }.show()
    }

    private fun syncDialog() {
        val state = if (Sync.enabled()) "Active : tes téléphones partagent la même liste via GitHub."
                    else "Non configurée : relance publier.bat sur le PC pour l'activer."
        AlertDialog.Builder(this).setTitle("Synchronisation").setMessage(state)
            .setPositiveButton("Synchroniser maintenant") { _, _ -> syncNow() }
            .setNegativeButton("Fermer", null).show()
    }

    private fun editPref(title: String, key: String) {
        val e = EditText(this).apply { setText(Store.pref(key)); isSingleLine = true }
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("OK") { _, _ ->
                Store.setPref(key, e.text.toString().trim().removePrefix("Code Caddie : "))
                syncNow()
            }.setNegativeButton("Annuler", null).show()
    }
}
