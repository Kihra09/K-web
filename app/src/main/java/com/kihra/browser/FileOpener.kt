package com.kihra.browser

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Opens a downloaded file the smart way, right inside K-web where it can. */
object FileOpener {
    fun open(act: AppCompatActivity, d: Dl) = open(act, Uri.parse(d.finalUri), d.name, d.mime)

    fun open(act: AppCompatActivity, uri: Uri, name: String, mime: String) {
        val ext = name.substringAfterLast('.', "").lowercase()
        val type = FileNames.mimeFor(name, mime)
        when {
            ext == "apk" -> install(act, uri)
            ext == "xpi" -> act.startActivity(Intent(act, ExtensionsActivity::class.java).putExtra("xpi", uri.toString()))
            ext == "zip" || ext == "xapk" -> act.startActivity(
                Intent(act, ZipActivity::class.java).setData(uri).putExtra("name", name)
            )
            type.startsWith("audio/") || type.startsWith("video/") -> act.startActivity(
                Intent(act, PlayerActivity::class.java).setData(uri).putExtra("name", name).putExtra("type", type)
            )
            else -> external(act, uri, type)
        }
    }

    fun external(act: AppCompatActivity, uri: Uri, type: String) {
        try {
            act.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) {
            Pop.show(act, "No app can open this file")
        }
    }

    private fun install(act: AppCompatActivity, uri: Uri) {
        if (!act.packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(act).setTitle("Allow installing apps? \u2661")
                .setMessage("To install this APK, switch on \"Allow from this source\" for K-web, then come back and tap Open again.")
                .setPositiveButton("Open settings") { _, _ ->
                    act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.packageName)))
                }
                .setNegativeButton("Cancel", null).show()
            return
        }
        AlertDialog.Builder(act).setTitle("Install this app? \u2661")
            .setMessage("Only install apps from places you trust.")
            .setPositiveButton("Install") { _, _ ->
                try {
                    act.startActivity(
                        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    )
                } catch (e: Exception) {
                    Pop.show(act, "Could not start the installer")
                }
            }
            .setNegativeButton("Cancel", null).show()
    }
}
