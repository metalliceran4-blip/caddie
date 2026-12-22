package fr.exemple.courses

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.graphics.Paint
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

data class Item(var name: String, var done: Boolean)

class MainActivity : AppCompatActivity() {
    private val items = mutableListOf<Item>()
    private lateinit var adapter: ArrayAdapter<Item>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        load()
        title = "Caddie v" + packageManager.getPackageInfo(packageName, 0).versionName
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("courses", "Ajouts de courses", NotificationManager.IMPORTANCE_DEFAULT))
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val input = EditText(this).apply { hint = "Ajouter un article"; isSingleLine = true }
        val add = Button(this).apply { text = "+" }
        row.addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(add, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        val list = ListView(this)
        val clear = Button(this).apply { text = "Supprimer les articles cochés" }

        adapter = object : ArrayAdapter<Item>(this, android.R.layout.simple_list_item_multiple_choice, items) {
            override fun getView(p: Int, v: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val tv = super.getView(p, v, parent) as CheckedTextView
                val it = items[p]
                tv.text = it.name
                tv.isChecked = it.done
                tv.paintFlags = if (it.done) tv.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                                else tv.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                return tv
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ -> items[pos].done = !items[pos].done; save(); adapter.notifyDataSetChanged() }
        list.setOnItemLongClickListener { _, _, pos, _ -> items.removeAt(pos); save(); adapter.notifyDataSetChanged(); true }

        fun addItem() {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) { items.add(Item(t, false)); notifyAdded(t); input.text.clear(); save(); adapter.notifyDataSetChanged() }
        }
        add.setOnClickListener { addItem() }
        input.setOnEditorActionListener { _, _, _ -> addItem(); true }
        clear.setOnClickListener { items.removeAll { it.done }; save(); adapter.notifyDataSetChanged() }

        root.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(clear, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        setContentView(root)
        Updater.check(this)
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("n", it.name).put("d", it.done)) }
        getSharedPreferences("courses", Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }

    private fun load() {
        val s = getSharedPreferences("courses", Context.MODE_PRIVATE).getString("items", "[]")
        val arr = JSONArray(s)
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); items.add(Item(o.getString("n"), o.getBoolean("d"))) }
    }

    private fun notifyAdded(name: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(this, "courses")
            .setSmallIcon(android.R.drawable.ic_input_add)
            .setContentTitle("Caddie")
            .setContentText("Ajouté : $name (${items.size} article(s) dans la liste)")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), n)
    }
}
