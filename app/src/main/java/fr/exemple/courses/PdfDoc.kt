package fr.exemple.courses

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object Pdfs {
    fun download(dir: File, url: String): File {
        val f = File(dir, "cat_" + Integer.toHexString(url.hashCode()) + ".pdf")
        if (f.exists() && f.length() > 1000) { f.setLastModified(System.currentTimeMillis()); return f }
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = true
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
        if (c.responseCode != 200) throw Exception("HTTP " + c.responseCode)
        val tmp = File(dir, f.name + ".tmp")
        c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        val head = tmp.inputStream().use { s -> val b = ByteArray(4); s.read(b); String(b) }
        if (head != "%PDF") { tmp.delete(); throw Exception("Ce n'est pas un PDF") }
        tmp.renameTo(f)
        return f
    }

    private fun natKey(s: String): String = Regex("\\d+").replace(s) { it.value.padStart(8, '0') }

    fun downloadPages(dir: File, urls: List<String>, referer: String): List<File> {
        val out = mutableListOf<File>()
        for (u in urls.sortedBy { natKey(it) }.take(120)) {
            try {
                val f = File(dir, "img_" + Integer.toHexString(u.hashCode()))
                if (!f.exists() || f.length() < 1000) {
                    val c = URL(u).openConnection() as HttpURLConnection
                    c.instanceFollowRedirects = true
                    c.connectTimeout = 10000; c.readTimeout = 20000
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
                    c.setRequestProperty("Referer", referer)
                    if (c.responseCode != 200) continue
                    if (!(c.contentType ?: "").startsWith("image/")) continue
                    if (c.contentLength > 12000000) continue
                    c.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, o)
                if (o.outWidth < 500 || o.outHeight < 500) continue
                val r = o.outHeight.toFloat() / o.outWidth
                if ((r >= 1.15f && r <= 1.8f) || (r >= 0.55f && r <= 0.8f)) out.add(f)
            } catch (e: Exception) { }
        }
        return out
    }

    fun cleanup(dir: File) {
        val limit = System.currentTimeMillis() - 14L * 24 * 3600 * 1000
        dir.listFiles()?.filter { (it.name.startsWith("cat_") || it.name.startsWith("img_")) && it.lastModified() < limit }?.forEach { it.delete() }
    }
}

interface PageSource {
    val count: Int
    fun ratio(i: Int): Float
    fun render(i: Int, width: Int): Bitmap
    fun close()
}

class PdfDoc(file: File) : PageSource {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val r = PdfRenderer(pfd)
    override val count: Int get() = r.pageCount

    @Synchronized
    override fun ratio(i: Int): Float {
        val p = r.openPage(i)
        try { return p.height.toFloat() / p.width } finally { p.close() }
    }

    @Synchronized
    override fun render(i: Int, width: Int): Bitmap {
        val p = r.openPage(i)
        try {
            val h = (width.toFloat() * p.height / p.width).toInt()
            val b = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
            b.eraseColor(Color.WHITE)
            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return b
        } finally { p.close() }
    }

    @Synchronized
    override fun close() { try { r.close(); pfd.close() } catch (e: Exception) { } }
}

class PdfAdapter(private val doc: PageSource, private val width: () -> Int) : RecyclerView.Adapter<PdfAdapter.VH>() {
    class VH(val iv: ImageView) : RecyclerView.ViewHolder(iv)

    private val cache = object : LruCache<Int, Bitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    }
    private val ex = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val iv = ImageView(parent.context)
        iv.scaleType = ImageView.ScaleType.FIT_XY
        iv.setBackgroundColor(Color.WHITE)
        return VH(iv)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val w = width()
        val ratio = try { doc.ratio(pos) } catch (e: Exception) { 1.4f }
        val lp = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (w * ratio).toInt())
        lp.bottomMargin = 12
        h.iv.layoutParams = lp
        h.iv.tag = pos
        val c = cache.get(pos)
        if (c != null && c.width == w) { h.iv.setImageBitmap(c); return }
        h.iv.setImageDrawable(null)
        ex.execute {
            try {
                val b = doc.render(pos, w)
                cache.put(pos, b)
                ui.post { if (h.iv.tag == pos) h.iv.setImageBitmap(b) }
            } catch (e: Exception) { }
        }
    }

    override fun getItemCount(): Int = doc.count

    fun reset() { cache.evictAll(); notifyDataSetChanged() }
    fun shutdown() { ex.shutdownNow() }
}

class ImgDoc(private val files: List<File>) : PageSource {
    private val dims = files.map { f ->
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        Pair(maxOf(o.outWidth, 1), maxOf(o.outHeight, 1))
    }
    override val count: Int get() = files.size
    override fun ratio(i: Int): Float = dims[i].second.toFloat() / dims[i].first
    override fun render(i: Int, width: Int): Bitmap {
        val w = dims[i].first
        val h = dims[i].second
        var s = 1
        while (w / (s * 2) >= width) s *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = s }
        val b = BitmapFactory.decodeFile(files[i].path, o) ?: throw Exception("image illisible")
        val th = (width.toFloat() * h / w).toInt()
        return if (b.width == width) b else Bitmap.createScaledBitmap(b, width, th, true)
    }
    override fun close() {}
}
