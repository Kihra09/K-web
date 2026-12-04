package com.kihra.browser

import android.app.Application
import android.content.Context
import android.content.Intent
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date

/** Saves a crash report on the phone (never sent anywhere) so it can be shared on purpose. */
class KwebApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (x: Exception) { "?" }
                file(this).writeText(
                    "K-web $ver\n" + Date() + "\nthread: " + t.name +
                        "\nandroid " + android.os.Build.VERSION.SDK_INT + " " + android.os.Build.MODEL + "\n\n" + sw
                )
            } catch (x: Throwable) { }
            old?.uncaughtException(t, e)
        }
    }

    companion object {
        fun file(ctx: Context): File = File(ctx.filesDir, "crash.txt")

        /** Opens the share sheet with the last crash report. Returns false if there is none. */
        fun share(ctx: Context): Boolean {
            val f = file(ctx)
            if (!f.exists()) return false
            val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "K-web crash report")
                .putExtra(Intent.EXTRA_TEXT, f.readText().take(60000))
            ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }
    }
}
