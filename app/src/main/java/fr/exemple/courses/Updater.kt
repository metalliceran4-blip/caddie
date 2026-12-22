package fr.exemple.courses

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Updater {
    fun check(act: Activity, manual: Boolean = false) {
        Thread {
            try {
                val c = URL("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest").openConnection() as HttpURLConnection
                c.setRequestProperty("Accept", "application/vnd.github+json")
                c.connectTimeout = 8000; c.readTimeout = 8000
                if (c.responseCode != 200) return@Thread
                val j = JSONObject(c.inputStream.bufferedReader().readText())
                val tag = j.getString("tag_name")
                val remote = tag.substringAfterLast('.').toIntOrNull() ?: return@Thread
                if (remote <= BuildConfig.VERSION_CODE) { if (manual) act.runOnUiThread { Toast.makeText(act, "Caddie est à jour", Toast.LENGTH_SHORT).show() }; return@Thread }
                val assets = j.getJSONArray("assets")
                var url: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.getString("name").endsWith(".apk")) url = a.getString("browser_download_url")
                }
                if (url == null) return@Thread
                val notes = j.optString("body", "").ifBlank { "Aucune note de version." }
                act.runOnUiThread { show(act, tag, notes, url) }
            } catch (_: Exception) { }
        }.start()
    }

    private fun show(act: Activity, tag: String, notes: String, url: String) {
        AlertDialog.Builder(act)
            .setTitle("Mise à jour disponible ($tag)")
            .setMessage("Nouveautés :\n\n$notes")
            .setPositiveButton("Mettre à jour") { _, _ -> download(act, url) }
            .setNegativeButton("Plus tard", null)
            .show()
    }

    private fun download(act: Activity, url: String) {
        if (Build.VERSION.SDK_INT >= 26 && !act.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(act, "Autorise l'installation depuis Caddie, puis relance la mise à jour", Toast.LENGTH_LONG).show()
            act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.packageName)))
            return
        }
        val file = File(act.getExternalFilesDir(null), "update.apk")
        if (file.exists()) file.delete()
        val dm = act.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = dm.enqueue(
            DownloadManager.Request(Uri.parse(url))
                .setTitle("Caddie - mise à jour")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(act, null, "update.apk")
        )
        Toast.makeText(act, "Téléchargement en cours…", Toast.LENGTH_SHORT).show()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return
                act.unregisterReceiver(this)
                val uri = FileProvider.getUriForFile(act, act.packageName + ".fileprovider", file)
                act.startActivity(Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        ContextCompat.registerReceiver(act, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED)
    }
}
