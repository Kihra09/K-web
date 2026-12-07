package com.kihra.browser

import android.content.Context
import android.util.Log
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

object GeckoHolder {
    private var rt: GeckoRuntime? = null

    @Synchronized
    fun get(ctx: Context, adblock: Boolean): GeckoRuntime {
        rt?.let { return it }
        val r = GeckoRuntime.create(ctx.applicationContext, GeckoRuntimeSettings.Builder().aboutConfigEnabled(true).build())
        ExtHost.attach(r)
        if (adblock) {
            val cb = r.settings.contentBlocking
            cb.setAntiTracking(
                ContentBlocking.AntiTracking.AD or ContentBlocking.AntiTracking.ANALYTIC or
                    ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.CRYPTOMINING or
                    ContentBlocking.AntiTracking.FINGERPRINTING
            )
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            installUblock(ctx, r)
        }
        r.settings.setFontSizeFactor(Cfg.zoomFactor(Cfg.prefs(ctx)))
        r.settings.setAutomaticFontSizeAdjustment(false)
        rt = r
        return r
    }

    private fun installUblock(ctx: Context, r: GeckoRuntime) {
        val has = try {
            ctx.assets.list("ublock")?.contains("manifest.json") == true
        } catch (e: Exception) { false }
        if (!has) { Log.w("Kihra", "uBlock not bundled; using built-in tracking protection only"); return }
        r.webExtensionController
            .ensureBuiltIn("resource://android/assets/ublock/", "uBlock0@raymondhill.net")
            .accept(
                { ext ->
                    if (ext != null) r.webExtensionController.setAllowedInPrivateBrowsing(ext, true)
                    null
                },
                { e -> Log.w("Kihra", "uBlock failed to load", e); null }
            )
    }
}
