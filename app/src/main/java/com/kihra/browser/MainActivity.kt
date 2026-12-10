package com.kihra.browser

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.content.ContentValues
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.app.role.RoleManager
import android.graphics.Bitmap
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.WebRequestError
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.core.content.ContextCompat
import java.util.Calendar
import org.mozilla.geckoview.ContentBlocking
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.webkit.URLUtil
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.GeckoSession.ContentDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSessionSettings
import com.kihra.browser.WebTools.hostOf
import com.kihra.browser.WebTools.isLocalHost
import com.kihra.browser.WebTools.stripTracking
import kotlin.random.Random
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebResponse
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var p: SharedPreferences
    private lateinit var db: Db
    private lateinit var rt: GeckoRuntime
    private lateinit var gecko: GeckoView
    private lateinit var startPage: FrameLayout
    private lateinit var startBg: ImageView
    private lateinit var startLabel: TextView
    private lateinit var startSearch: EditText
    private lateinit var progress: ProgressBar
    private lateinit var topSlot: FrameLayout
    private lateinit var bottomSlot: FrameLayout
    private lateinit var bar: LinearLayout
    private lateinit var urlField: EditText
    private lateinit var tabsBtn: Button
    private lateinit var newTabBtn: Button
    private lateinit var backBtn: Button
    private lateinit var fwdBtn: Button
    private lateinit var reloadBtn: Button
    private lateinit var starBtn: Button
    private lateinit var barTexts: List<TextView>
    private lateinit var findBar: LinearLayout
    private lateinit var startDial: LinearLayout
    private lateinit var startCard: LinearLayout
    private lateinit var startTitleBar: LinearLayout
    private lateinit var startTitle: TextView
    private lateinit var startCtl: TextView
    private lateinit var startTag: TextView
    private lateinit var pullFrame: PullFrame
    private lateinit var pullHint: TextView
    private lateinit var tint: View
    private lateinit var screenFx: ScreenFx
    private lateinit var sfx: Sfx
    private lateinit var kuu: Kuu
    private lateinit var desktopBg: ImageView
    private lateinit var windowFrame: LinearLayout
    private lateinit var winTitleBar: LinearLayout
    private lateinit var winTitle: TextView
    private lateinit var winMin: TextView
    private lateinit var winMax: TextView
    private lateinit var winClose: TextView
    private lateinit var fsRestore: TextView
    private lateinit var taskbar: LinearLayout
    private lateinit var tbStart: TextView
    private lateinit var tbTabs: LinearLayout
    private lateinit var tbClock: TextView
    private lateinit var tbUndo: TextView
    private class ClosedTab(val url: String, val idx: Int, val pinned: Boolean, val priv: Boolean)
    private class QAct(val label: String, val run: () -> Unit)
    private var undoTab: ClosedTab? = null
    private val undoHide = Runnable { hideUndo() }
    private lateinit var urlBox: LinearLayout
    private lateinit var urlLock: TextView
    private lateinit var urlClear: TextView
    private lateinit var sugBox: LinearLayout
    private lateinit var warnPage: FrameLayout
    private lateinit var warnCard: LinearLayout
    private lateinit var warnTitleBar: LinearLayout
    private lateinit var warnTitle: TextView
    private lateinit var warnCtl: TextView
    private lateinit var warnHead: TextView
    private lateinit var warnMsg: TextView
    private lateinit var warnHost: TextView
    private lateinit var warnBack: TextView
    private lateinit var warnGo: TextView
    private lateinit var tabsPanel: TabsPanel
    private var winFull = false
    private var inPip = false
    private var suppressSug = false
    private val httpOk = mutableSetOf<String>()
    private var lastRemarkAt = 0L
    private var batteryWarned = false
    private lateinit var winTray: TextView
    private lateinit var winDl: TextView
    private lateinit var deskIcons: View
    private val dlTick = object : Runnable { override fun run() { updateDl(); handler.postDelayed(this, 3000) } }
    private var lastRemarkHost = ""
    private var lastMediaKey = ""
    private var lastMediaAt = 0L
    private var sessionStart = SystemClock.uptimeMillis()
    private var nextBreakMin = 60L
    private var lastPauseAt = 0L
    private val upgradeAt = HashMap<String, Long>()
    private var warnTab: Tab? = null
    private var warnUrl = ""
    private var tbSig = ""
    private val clockTick = object : Runnable {
        override fun run() { updateClock(); kuuBreakCheck(); kuuBatteryCheck(); handler.postDelayed(this, 20000) }
    }
    private var blocked = 0
    private val roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    private lateinit var findField: EditText
    private var androidPermCb: PermissionDelegate.Callback? = null
    private val androidPerm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        val cb = androidPermCb
        androidPermCb = null
        if (cb != null) { if (r.values.all { it }) cb.grant() else cb.reject() }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val tabs = mutableListOf<Tab>()
    private val closed = ArrayDeque<String>()
    private var cur: Tab? = null
    private var fullscreen = false
    private var pendingPrompt: PromptDelegate.FilePrompt? = null
    private var pendingResult: GeckoResult<PromptDelegate.PromptResponse>? = null

    private val listLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringExtra("url")?.let { openUrl(it) }
    }
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val prompt = pendingPrompt
        val res = pendingResult
        pendingPrompt = null; pendingResult = null
        if (prompt == null || res == null) return@registerForActivityResult
        val d = r.data
        val uris = mutableListOf<Uri>()
        if (r.resultCode == RESULT_OK && d != null) {
            val clip = d.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            } else d.data?.let { uris.add(it) }
        }
        when {
            uris.isEmpty() -> res.complete(prompt.dismiss())
            uris.size == 1 -> res.complete(prompt.confirm(this, uris[0]))
            else -> res.complete(prompt.confirm(this, uris.toTypedArray()))
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)
        p = Cfg.prefs(this)
        db = Db(this)
        gecko = findViewById(R.id.gecko)
        startPage = findViewById(R.id.startPage)
        startBg = findViewById(R.id.startBg)
        startLabel = findViewById(R.id.startLabel)
        startSearch = findViewById(R.id.startSearch)
        progress = findViewById(R.id.progress)
        topSlot = findViewById(R.id.topSlot)
        bottomSlot = findViewById(R.id.bottomSlot)
        findBar = findViewById(R.id.findBar)
        startDial = findViewById(R.id.startDial)
        startCard = findViewById(R.id.startCard)
        startTitleBar = findViewById(R.id.startTitleBar)
        startTitle = findViewById(R.id.startTitle)
        startCtl = findViewById(R.id.startCtl)
        startTag = findViewById(R.id.startTag)
        pullFrame = findViewById(R.id.content)
        pullHint = findViewById(R.id.pullHint)
        tint = findViewById(R.id.tint)
        screenFx = findViewById(R.id.screenFx)
        sfx = Sfx(this)
        desktopBg = findViewById(R.id.desktopBg)
        windowFrame = findViewById(R.id.windowFrame)
        winTitleBar = findViewById(R.id.winTitleBar)
        winTitle = findViewById(R.id.winTitle)
        winMin = findViewById(R.id.winMin)
        winMax = findViewById(R.id.winMax)
        winClose = findViewById(R.id.winClose)
        fsRestore = findViewById(R.id.fsRestore)
        taskbar = findViewById(R.id.taskbar)
        tbStart = findViewById(R.id.tbStart)
        tbTabs = findViewById(R.id.tbTabs)
        tbClock = findViewById(R.id.tbClock)
        tbUndo = findViewById(R.id.tbUndo)
        sugBox = findViewById(R.id.sugBox)
        warnPage = findViewById(R.id.warnPage)
        warnCard = findViewById(R.id.warnCard)
        warnTitleBar = findViewById(R.id.warnTitleBar)
        warnTitle = findViewById(R.id.warnTitle)
        warnCtl = findViewById(R.id.warnCtl)
        warnHead = findViewById(R.id.warnHead)
        warnMsg = findViewById(R.id.warnMsg)
        warnHost = findViewById(R.id.warnHost)
        warnBack = findViewById(R.id.warnBack)
        warnGo = findViewById(R.id.warnGo)
        winFull = p.getBoolean("win_full", false)
        gecko.setAutofillEnabled(true)
        blocked = p.getInt("blocked", 0)
        kuu = Kuu(this, pullFrame, p, sfx, { KuuStats(tabs.size, blocked, if (p.getBoolean("kuu_see_page", false) && cur?.private != true && !stream()) (cur?.title ?: "") else "") }, { a -> kuuAction(a) })
        kuu.activity = { pullFrame.lastTouch }
        kuu.start()
        pullFrame.exclude = findViewById(R.id.kuuWin)
        tabsPanel = TabsPanel(
            this, pullFrame, { tabs }, { cur },
            { intArrayOf(p.getInt("c_text", Cfg.D_TEXT), p.getInt("c_bar", Cfg.D_BAR), p.getInt("c_bg", Cfg.D_BG)) },
            { t, done -> captureThumb(t, done) },
            { t -> select(t) }, { t -> requestClose(t) }, { priv -> newTab(priv) },
            { if (LocalPlayer.active()) "\u266A " + LocalPlayer.name else null }, { openPlayer() }, { LocalPlayer.stop() }, { stream() }
        )
        LocalPlayer.onChange = { runOnUiThread { refreshTaskbar(true); tabsPanel.refresh(); kuuRemarkMedia(LocalPlayer.name, LocalPlayer.playing, false) } }
        tabsPanel.start()
        pullHint.background = pixelBox(0xF2FFFFFF.toInt(), 0xFF4B2BC4.toInt(), 2)
        pullHint.setTextColor(0xFF4B2BC4.toInt())
        pullFrame.canPull = { cur?.let { it.scrollY <= 0 && it.url.isNotEmpty() } == true && !fullscreen }
        pullFrame.onPull = { f ->
            pullHint.visibility = if (f > 0f) View.VISIBLE else View.GONE
            pullHint.alpha = f.coerceAtMost(1f)
            pullHint.translationY = f.coerceAtMost(1f) * px(44) - px(30)
        }
        pullFrame.mode = { if (p.getBoolean("game_mode", false)) 0 else p.getInt("pull_mode", 1) }
        pullFrame.lastScroll = { cur?.lastScrollMs ?: 0L }
        pullFrame.onRefresh = { cur?.session?.reload(); sfx.pop() }
        findField = findViewById(R.id.findField)
        findViewById<Button>(R.id.findNext).setOnClickListener { findIn(0) }
        findViewById<Button>(R.id.findPrev).setOnClickListener { findIn(1) }
        findViewById<Button>(R.id.findClose).setOnClickListener { closeFind() }
        findField.setOnEditorActionListener { _, _, _ -> findIn(0); true }
        findField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { findIn(0) }
        })

        bar = layoutInflater.inflate(R.layout.bar, null) as LinearLayout
        urlField = bar.findViewById(R.id.urlField)
        urlBox = bar.findViewById(R.id.urlBox)
        urlLock = bar.findViewById(R.id.urlLock)
        urlClear = bar.findViewById(R.id.urlClear)
        tabsBtn = bar.findViewById(R.id.tabsBtn)
        backBtn = bar.findViewById(R.id.backBtn)
        fwdBtn = bar.findViewById(R.id.fwdBtn)
        reloadBtn = bar.findViewById(R.id.reloadBtn)
        starBtn = bar.findViewById(R.id.starBtn)
        val menuBtn = bar.findViewById<Button>(R.id.menuBtn)
        newTabBtn = bar.findViewById(R.id.newTabBtn)
        barTexts = listOf(urlField, urlLock, urlClear, tabsBtn, backBtn, fwdBtn, reloadBtn, starBtn, menuBtn, newTabBtn)

        urlField.setOnEditorActionListener { _, _, _ -> go(urlField.text.toString()); true }
        urlField.setOnFocusChangeListener { _, f ->
            urlClear.visibility = if (f) View.VISIBLE else View.GONE
            if (f) {
                // normal-browser behaviour: nothing highlighted, cursor goes to the END so you can keep editing the address
                val full = if (stream()) "" else (cur?.url ?: "")
                if (urlField.text.toString() != full) {
                    suppressSug = true
                    urlField.setText(full)
                    suppressSug = false
                }
                urlField.setSelection(urlField.text.length)
            } else {
                hideSuggestions()
                refreshUrlText()
            }
        }
        urlClear.setOnClickListener { urlField.setText(""); urlField.requestFocus() }
        urlField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!suppressSug && urlField.hasFocus()) showSuggestions(s?.toString() ?: "")
            }
        })
        startSearch.setOnEditorActionListener { v, _, _ -> go(v.text.toString()); v.text = ""; true }
        backBtn.setOnClickListener { cur?.session?.goBack() }
        fwdBtn.setOnClickListener { cur?.session?.goForward() }
        reloadBtn.setOnClickListener { cur?.let { if (it.loading) it.session.stop() else it.session.reload() } }
        newTabBtn.setOnClickListener { newHomeTab() }
        starBtn.setOnClickListener { toggleBookmark() }
        tabsBtn.setOnClickListener { showTabs() }
        tabsBtn.setOnLongClickListener { newTab(true); true }
        setupSwipe()
        setupWindow()
        menuBtn.setOnClickListener { showMenu(it) }

        rt = GeckoHolder.get(this, p.getBoolean("adblock", true))
        placeBar()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val t = cur
                when {
                    fullscreen -> t?.session?.exitFullScreen()
                    tabsPanel.isOpen() -> tabsPanel.close()
                    warnPage.visibility == View.VISIBLE -> hideWarning()
                    findBar.visibility == View.VISIBLE -> closeFind()
                    urlField.hasFocus() || startSearch.hasFocus() -> hideKeyboard()
                    t != null && t.canBack -> t.session.goBack()
                    t != null && tabs.size > 1 -> closeTab(t)
                    else -> if (MediaHub.remote != null) moveTaskToBack(true) else finish()
                }
            }
        })

        if (Build.VERSION.SDK_INT >= 33 && !p.getBoolean("asked_notif", false)) {
            p.edit().putBoolean("asked_notif", true).apply()
            notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        val start = intentTarget(intent)
        if (start != null) {
            newTab(false, start)
        } else {
            val urls = try {
                val a = JSONArray(p.getString("tabs", "[]"))
                (0 until a.length()).map { a.getString(it) }
            } catch (e: Exception) { emptyList() }
            if (urls.isEmpty()) newTab(false)
            else {
                urls.take(6).forEach { newTab(false, if (it.isEmpty()) null else it) }
                try {
                    val pa = JSONArray(p.getString("tab_pins", "[]"))
                    tabs.forEachIndexed { i, tb -> tb.pinned = pa.optBoolean(i, false) }
                } catch (e: Exception) { }
                tabs.getOrNull(p.getInt("tab_idx", 0))?.let { select(it) }
            }
        }
        startupExtras()
        resumeDownloads()
        handleShortcut(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intentTarget(intent)?.let { newTab(false, it) }
        handleShortcut(intent)
    }

    override fun onResume() {
        super.onResume()
        applyGame()
        handler.post(dlTick)
        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastPauseAt > 10 * 60_000L) { sessionStart = nowMs; nextBreakMin = 60L }
        refreshUi()
        refreshTaskbar(true)
        DownloadHub.listener = { ev, name ->
            runOnUiThread {
                val nm = if (stream()) "" else name
                Pop.show(this, if (ev == "done") "Download finished \u2661 " + nm else "Download failed: " + nm)
                if (ev == "done") kuu.say(Mood.PARTY, "got it~ your download is done!")
            }
        }
        placeBar()
        applyTheme(true)
        refreshDial()
        refreshUrlText()
        if (p.getBoolean("keep_on", false)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sfx.enabled = p.getBoolean("sfx", false)
        kuu.setVisible(p.getBoolean("mascot", true))
        kuu.applyTheme(p.getInt("c_text", Cfg.D_TEXT), p.getInt("c_bar", Cfg.D_BAR), p.getInt("c_bg", Cfg.D_BG))
        screenFx.set(p.getInt("fx", 0), p.getInt("fx_level", 60))
        applyTint()
        val sig = listOf("c_bar", "c_text", "c_accent", "c_bg").joinToString(",") { p.getInt(it, 0).toString() } +
            File(filesDir, "theme_bg").lastModified()
        val last = p.getString("theme_sig", null)
        if (last != null && last != sig) mascotSay(Mood.SPARKLE, "Ooh, new look! So cute \u2661")
        p.edit().putString("theme_sig", sig).apply()
        applyChrome()
        tabsPanel.applyTheme()
        refreshTaskbar(true)
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
    }

    override fun onDestroy() {
        if (isFinishing && p.getBoolean("clear_exit", false)) db.clear("history")
        sfx.release()
        if (isFinishing) { LocalPlayer.onChange = null; LocalPlayer.stop(); MediaHub.shutdown(this) }
        super.onDestroy()
    }

    override fun onPause() {
        super.onPause()
        val pub = tabs.filter { !it.private }
        val arr = JSONArray()
        pub.forEach { arr.put(it.url) }
        val pins = JSONArray()
        pub.forEach { pins.put(it.pinned) }
        DownloadHub.listener = null
        handler.removeCallbacks(dlTick)
        lastPauseAt = SystemClock.uptimeMillis()
        handler.removeCallbacks(clockTick)
        p.edit().putString("tabs", arr.toString()).putInt("tab_idx", pub.indexOf(cur).coerceAtLeast(0)).putInt("blocked", blocked).putString("tab_pins", pins.toString()).apply()
    }

    // ---------- tabs ----------

    private fun newTab(private: Boolean, url: String? = null, popup: Boolean = false): Tab {
        val st = GeckoSessionSettings.Builder().usePrivateMode(private).build()
        val s = GeckoSession(st)
        val t = Tab(s, private)
        attach(t)
        if (!popup) s.open(rt)
        tabs.add(t)
        kuu.onTabs(tabs.size)
        sfx.blip()
        select(t)
        if (!popup && !url.isNullOrEmpty()) load(t, url)
        return t
    }

    private fun intentTarget(i: Intent?): String? {
        if (i == null) return null
        i.dataString?.let { return it }
        if (i.action == Intent.ACTION_SEND) return i.getStringExtra(Intent.EXTRA_TEXT)?.let { Cfg.resolve(p, it) }
        return null
    }

    private fun newHomeTab(private: Boolean = false) {
        val h = p.getString("home", "") ?: ""
        newTab(private, if (h.isBlank()) null else Cfg.resolve(p, h))
    }

    private fun select(t: Tab, attempt: Int = 0) {
        if (!t.session.isOpen) {
            if (attempt < 40) handler.postDelayed({ if (tabs.contains(t)) select(t, attempt + 1) }, 50)
            return
        }
        cur?.let { old -> if (old !== t && old.url.isNotEmpty()) captureThumb(old) { } }
        hideWarning()
        cur = t
        gecko.setSession(t.session)
        t.session.setActive(true)
        tabs.filter { it !== t && it.session.isOpen && it.media == null }.forEach { it.session.setActive(false) }
        refreshUi()
    }

    private fun closeTab(t: Tab) {
        val idx = tabs.indexOf(t)
        if (idx < 0) return
        val rec = if (t.url.isNotEmpty()) ClosedTab(t.url, idx, t.pinned, t.private) else null
        tabs.removeAt(idx)
        if (!t.private && t.url.isNotEmpty()) { closed.addLast(t.url); if (closed.size > 10) closed.removeFirst() }
        rec?.let { showUndo(it) }
        if (tabs.isEmpty()) newTab(false)
        else if (cur === t) select(tabs[minOf(idx, tabs.size - 1)])
        MediaHub.release(this, t.remote)
        t.session.close()
        sfx.pop()
        kuu.onTabs(tabs.size)
        tabsPanel.refresh()
        refreshUi()
    }

    private fun load(t: Tab, url: String) {
        if (httpBlocked(url)) { showHttpWarning(t, url); return }
        t.url = url
        t.title = ""
        t.session.loadUri(url)
        refreshUi()
    }

    private fun openUrl(url: String) {
        val c = cur
        if (c != null) load(c, url) else newTab(false, url)
    }

    private fun go(text: String) {
        val u = Cfg.resolve(p, text)
        if (u.isEmpty()) return
        openUrl(u)
        hideKeyboard()
    }

    private fun hideKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlField.windowToken, 0)
        urlField.clearFocus(); startSearch.clearFocus()
        refreshUrlText()
    }


    private fun clearSite() {
        val c = cur ?: return
        val h = hostOf(c.url)
        if (h.isEmpty()) { toast("Open a website first"); return }
        rt.storageController.clearDataFromHost(h, StorageController.ClearFlags.ALL).accept({ _ ->
            runOnUiThread { toast(if (stream()) "Cleared this site's data \u2661" else "Cleared cookies and data for $h \u2661"); c.session.reload() }
            null
        }, { _ -> null })
    }

    /** Desktop mode is remembered per website. */
    private fun toggleDesktop(t: Tab) {
        setDesktop(t, !t.desktop)
        val h = hostOf(t.url)
        if (h.isNotEmpty()) {
            val set = (p.getStringSet("desktop_hosts", emptySet()) ?: emptySet()).toMutableSet()
            if (t.desktop) set.add(h) else set.remove(h)
            p.edit().putStringSet("desktop_hosts", set).apply()
        }
        t.session.reload()
    }

    private fun setDesktop(t: Tab, on: Boolean) {
        t.desktop = on
        t.session.settings.setUserAgentMode(
            if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        )
        t.session.settings.setViewportMode(
            if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        )
    }

    private fun toggleBookmark() {
        val t = cur ?: return
        if (t.url.isEmpty()) return
        if (db.isBookmarked(t.url)) { db.remove("bookmarks", t.url); toast("Bookmark removed") }
        else { db.addBookmark(t.url, t.label()); toast("Pinned to speed dial \u2661"); sfx.chime() }
        refreshUi()
        refreshDial()
    }

    // ---------- session delegates ----------

    private fun attach(t: Tab) {
        val s = t.session

        s.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession, url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean
            ) {
                val u = if (url == null || url == "about:blank") "" else url
                if (u != t.url) t.title = ""
                t.url = u
                if (!t.private && u.startsWith("http")) db.touchHistory(u)
                if (t === cur) refreshUi()
            }
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                t.canBack = canGoBack; if (t === cur) refreshUi()
            }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                t.canFwd = canGoForward; if (t === cur) refreshUi()
            }
            override fun onLoadRequest(
                session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny>? {
                val u = request.uri
                val h = hostOf(u)
                val last = upgradeAt[h]
                val now = SystemClock.uptimeMillis()
                // http -> https first; if the same site is asked for as http again within 15 s, https did not work, so fall back
                if (u.startsWith("http://") && p.getBoolean("https_upgrade", true) && h.isNotEmpty() && !isLocalHost(h) &&
                    !httpOk.contains(h) && (last == null || now - last > 15000)) {
                    upgradeAt[h] = now
                    handler.post { t.session.loadUri("https://" + u.removePrefix("http://")) }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (httpBlocked(u)) {
                    handler.post { showHttpWarning(t, u) }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (p.getBoolean("strip_params", true)) {
                    val clean = stripTracking(u)
                    if (clean != u) {
                        handler.post { t.session.loadUri(clean) }
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                }
                if (u.startsWith("http")) {
                    val want = (p.getStringSet("desktop_hosts", emptySet()) ?: emptySet()).contains(h)
                    if (want != t.desktop) setDesktop(t, want)
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
            override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? =
                GeckoResult.fromValue(errorPage(uri ?: "", error.category))
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                if (p.getBoolean("popups", true) && SystemClock.uptimeMillis() - pullFrame.lastTouch > 2500) {
                    handler.post { kuu.say(Mood.SHIELD, "blocked a pop-up! \u2661") }
                    return GeckoResult.fromValue<GeckoSession>(null)
                }
                val nt = newTab(t.private, popup = true)
                return GeckoResult.fromValue(nt.session)
            }
        }

        s.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                t.loading = true; t.progress = 0; if (t === cur) refreshUi()
            }
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                t.loading = false; if (t === cur) refreshUi()
            }
            override fun onProgressChange(session: GeckoSession, pr: Int) {
                t.progress = pr; if (t === cur) progress.progress = pr
            }
        }

        s.contentDelegate = object : ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                t.title = title ?: ""
                if (!t.private && t.url.startsWith("http")) db.setHistoryTitle(t.url, t.title)
                handler.postDelayed({ kuuRemarkSite(t) }, 1500)
            }
            override fun onCloseRequest(session: GeckoSession) { closeTab(t) }
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                if (t === cur) setFullscreen(fullScreen)
            }
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                downloadResponse(response)
            }
            override fun onContextMenu(session: GeckoSession, x: Int, y: Int, el: ContentDelegate.ContextElement) {
                val labels = mutableListOf<String>()
                val actions = mutableListOf<() -> Unit>()
                fun add(label: String, f: () -> Unit) { labels.add(label); actions.add(f) }
                el.linkUri?.let { l ->
                    add("Open in new tab") { newTab(t.private, l) }
                    add("Open in private tab") { newTab(true, l) }
                    add("Download link") { download(l, null, null) }
                    add("Copy link") { copy(l) }
                    add("Share link") { share(l) }
                }
                if (el.type == ContentDelegate.ContextElement.TYPE_IMAGE) el.srcUri?.let { src ->
                    add("Save image") { download(src, null, null) }
                    add("Open image in new tab") { newTab(t.private, src) }
                }
                if (el.type == ContentDelegate.ContextElement.TYPE_VIDEO || el.type == ContentDelegate.ContextElement.TYPE_AUDIO) {
                    el.srcUri?.let { src -> add("Save this video/audio") { download(src, null, null) } }
                }
                if (labels.isEmpty()) return
                AlertDialog.Builder(this@MainActivity)
                    .setItems(labels.toTypedArray()) { _, i -> actions[i]() }.show()
            }
            override fun onCrash(session: GeckoSession) = recover(t)
            override fun onKill(session: GeckoSession) = recover(t)
        }

        s.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) { t.scrollY = scrollY; t.lastScrollMs = SystemClock.uptimeMillis() }
        }

        s.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) {
                if (!event.isBlocking) return
                blocked++
                if (blocked == 10 || blocked == 50 || blocked % 100 == 0) {
                    mascotSay(Mood.SHIELD, "Blocked $blocked trackers! \u2661")
                }
            }
        }

        attachPermissions(s)
        attachMedia(t)

        s.promptDelegate = object : PromptDelegate {
            override fun onAlertPrompt(session: GeckoSession, prompt: PromptDelegate.AlertPrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                AlertDialog.Builder(this@MainActivity).setTitle(prompt.title).setMessage(prompt.message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> res.complete(prompt.dismiss()) }
                    .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                return res
            }
            override fun onButtonPrompt(session: GeckoSession, prompt: PromptDelegate.ButtonPrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                AlertDialog.Builder(this@MainActivity).setTitle(prompt.title).setMessage(prompt.message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> res.complete(prompt.confirm(PromptDelegate.ButtonPrompt.Type.POSITIVE)) }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> res.complete(prompt.confirm(PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
                    .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                return res
            }
            override fun onTextPrompt(session: GeckoSession, prompt: PromptDelegate.TextPrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                val input = EditText(this@MainActivity).apply { setText(prompt.defaultValue ?: "") }
                AlertDialog.Builder(this@MainActivity).setTitle(prompt.title).setMessage(prompt.message).setView(input)
                    .setPositiveButton(android.R.string.ok) { _, _ -> res.complete(prompt.confirm(input.text.toString())) }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> res.complete(prompt.dismiss()) }
                    .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                return res
            }
            override fun onChoicePrompt(session: GeckoSession, prompt: PromptDelegate.ChoicePrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                val flat = prompt.choices.filter { !it.separator && it.items == null && !it.disabled }
                if (flat.isEmpty()) { res.complete(prompt.dismiss()); return res }
                if (prompt.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE) {
                    val checked = BooleanArray(flat.size) { flat[it].selected }
                    AlertDialog.Builder(this@MainActivity).setTitle(prompt.title)
                        .setMultiChoiceItems(flat.map { it.label }.toTypedArray(), checked) { _, i, c -> checked[i] = c }
                        .setPositiveButton(android.R.string.ok) { _, _ ->
                            res.complete(prompt.confirm(flat.filterIndexed { i, _ -> checked[i] }.map { it.id }.toTypedArray()))
                        }
                        .setNegativeButton(android.R.string.cancel) { _, _ -> res.complete(prompt.dismiss()) }
                        .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                    return res
                }
                AlertDialog.Builder(this@MainActivity).setTitle(prompt.title)
                    .setItems(flat.map { it.label }.toTypedArray()) { _, i -> res.complete(prompt.confirm(flat[i].id)) }
                    .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                return res
            }
            override fun onAuthPrompt(session: GeckoSession, prompt: PromptDelegate.AuthPrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                val box = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 16, 48, 0) }
                val user = EditText(this@MainActivity).apply { hint = "Username"; inputType = android.text.InputType.TYPE_CLASS_TEXT }
                val pass = EditText(this@MainActivity).apply {
                    hint = "Password"
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                box.addView(user); box.addView(pass)
                AlertDialog.Builder(this@MainActivity).setTitle(prompt.title ?: "Sign in").setMessage(prompt.message).setView(box)
                    .setPositiveButton("Sign in") { _, _ -> res.complete(prompt.confirm(user.text.toString(), pass.text.toString())) }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> res.complete(prompt.dismiss()) }
                    .setOnCancelListener { res.complete(prompt.dismiss()) }.show()
                return res
            }
            override fun onFilePrompt(session: GeckoSession, prompt: PromptDelegate.FilePrompt): GeckoResult<PromptDelegate.PromptResponse>? {
                val res = GeckoResult<PromptDelegate.PromptResponse>()
                pendingPrompt = prompt; pendingResult = res
                val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                val mt = prompt.mimeTypes?.filter { it.contains('/') }
                if (!mt.isNullOrEmpty()) i.putExtra(Intent.EXTRA_MIME_TYPES, mt.toTypedArray())
                if (prompt.type == PromptDelegate.FilePrompt.Type.MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                filePicker.launch(i)
                return res
            }
        }
    }

    private fun attachPermissions(s: GeckoSession) {
        s.permissionDelegate = object : PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession, permissions: Array<out String>?, callback: PermissionDelegate.Callback
            ) {
                androidPermCb = callback
                androidPerm.launch((permissions ?: emptyArray()).map { it }.toTypedArray())
            }

            override fun onContentPermissionRequest(
                session: GeckoSession, perm: PermissionDelegate.ContentPermission
            ): GeckoResult<Int>? {
                val what = when (perm.permission) {
                    PermissionDelegate.PERMISSION_GEOLOCATION -> "your location"
                    PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "send you notifications"
                    else -> null
                }
                if (what == null) {
                    val ok = perm.permission == PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS ||
                        perm.permission == PermissionDelegate.PERMISSION_PERSISTENT_STORAGE
                    return GeckoResult.fromValue(
                        if (ok) PermissionDelegate.ContentPermission.VALUE_ALLOW else PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                val host = try { Uri.parse(perm.uri).host } catch (e: Exception) { null } ?: perm.uri
                val key = if (perm.permission == PermissionDelegate.PERMISSION_GEOLOCATION) "geo" else "notif"
                val saved = db.getPerm(host, key)
                if (saved != null) {
                    return GeckoResult.fromValue(
                        if (saved == 1) PermissionDelegate.ContentPermission.VALUE_ALLOW else PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                val res = GeckoResult<Int>()
                AlertDialog.Builder(this@MainActivity).setTitle(host)
                    .setMessage("Allow this site to access $what?\n\nI'll remember your answer (Settings > Sites.exe).")
                    .setPositiveButton("Allow") { _, _ ->
                        db.setPerm(host, key, 1); res.complete(PermissionDelegate.ContentPermission.VALUE_ALLOW)
                    }
                    .setNegativeButton("Block") { _, _ ->
                        db.setPerm(host, key, 0); res.complete(PermissionDelegate.ContentPermission.VALUE_DENY)
                    }
                    .setOnCancelListener { res.complete(PermissionDelegate.ContentPermission.VALUE_DENY) }.show()
                return res
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession, uri: String,
                video: Array<out PermissionDelegate.MediaSource>?, audio: Array<out PermissionDelegate.MediaSource>?,
                callback: PermissionDelegate.MediaCallback
            ) {
                val v = video?.firstOrNull()
                val a = audio?.firstOrNull()
                if (v == null && a == null) { callback.reject(); return }
                val what = listOfNotNull(if (v != null) "camera" else null, if (a != null) "microphone" else null).joinToString(" and ")
                val host = try { Uri.parse(uri).host } catch (e: Exception) { null } ?: uri
                val saved = db.getPerm(host, "media")
                if (saved == 1) { callback.grant(v, a); return }
                if (saved == 0) { callback.reject(); return }
                AlertDialog.Builder(this@MainActivity).setTitle(host)
                    .setMessage("Allow this site to use your $what?\n\nI'll remember your answer (Settings > Sites.exe).")
                    .setPositiveButton("Allow") { _, _ -> db.setPerm(host, "media", 1); callback.grant(v, a) }
                    .setNegativeButton("Block") { _, _ -> db.setPerm(host, "media", 0); callback.reject() }
                    .setOnCancelListener { callback.reject() }.show()
            }
        }
    }

    private fun downloadResponse(r: WebResponse) {
        val cd = r.headers.entries.firstOrNull { it.key.equals("content-disposition", true) }?.value
        val mime = (r.headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value ?: "").substringBefore(';')
        val len = r.headers.entries.firstOrNull { it.key.equals("content-length", true) }?.value?.toLongOrNull() ?: -1L
        val name = FileNames.name(r.uri, cd, mime)
        DownloadHub.enqueue(this, r.uri, name, mime, len, cur?.url ?: "", r.body)
        kuu.say(Mood.HAPPY, "download started! i'll keep it safe \u2661")
        toast("Downloading $name")
    }

    private fun findIn(flags: Int) {
        val q = findField.text.toString()
        val f = cur?.session?.finder ?: return
        if (q.isEmpty()) f.clear() else f.find(q, flags)
    }

    private fun openFind() {
        findBar.visibility = View.VISIBLE
        findField.requestFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(findField, 0)
    }

    private fun closeFind() {
        findBar.visibility = View.GONE
        cur?.session?.finder?.clear()
        findField.setText("")
        hideKeyboard()
    }

    private fun recover(t: Tab) {
        t.session.open(rt)
        if (t.url.isNotEmpty()) t.session.loadUri(t.url)
        if (t === cur) gecko.setSession(t.session)
    }

    // ---------- downloads / share ----------

    private fun download(url: String, cd: String?, mime: String?) {
        if (url.startsWith("blob:")) { toast("This site streams its video in small pieces, so there's no single file to save"); return }
        if (!url.startsWith("http")) { toast("Can't download this link type"); return }
        val name = FileNames.name(url, cd, mime)
        DownloadHub.enqueue(this, url, name, (mime ?: "").substringBefore(';'), -1L, cur?.url ?: "", null)
        kuu.say(Mood.HAPPY, "download started! i'll keep it safe \u2661")
        toast("Added to Downloads \u2661")
    }

    private fun copy(text: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("url", text))
        toast("Copied")
    }

    private fun share(text: String) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }

    private fun pasteAndGo() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val txt = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (txt.isNullOrBlank()) toast("Clipboard is empty") else go(txt)
    }

    private fun toast(s: String) = Pop.show(this, s)

    // ---------- dialogs ----------

    private fun showTabs() { sfx.blip(); tabsPanel.open() }

    private fun showMenu(anchor: View, more: Boolean = false, lib: Boolean = false) {
        val t = cur
        val m = PopupMenu(this, anchor)
        m.menu.add(0, 1, 1, "New tab")
        m.menu.add(0, 2, 2, "New private tab")
        val bm = t != null && t.url.isNotEmpty() && db.isBookmarked(t.url)
        m.menu.add(0, 3, 3, if (bm) "Unpin / remove bookmark" else "Pin to speed dial \u2661")
        m.menu.add(0, 33, 4, "Library \u2026")
        m.menu.add(0, 4, 4, "Bookmarks")
        m.menu.add(0, 5, 5, "History")
        m.menu.add(0, 6, 6, "Downloads")
        m.menu.add(0, 8, 8, "Share page")
        m.menu.add(0, 10, 7, "Find in page")
        m.menu.add(0, 11, 41, "Copy link")
        m.menu.add(0, 12, 42, "Paste & go")
        m.menu.add(0, 13, 32, "Recently closed \u2026")
        m.menu.add(0, 32, 33, "Close other tabs")
        m.menu.add(0, 14, 24, "Night tint: " + arrayOf("off", "warm", "dark")[p.getInt("tint", 0)])
        m.menu.add(0, 16, 22, "Save page as PDF")
        m.menu.add(0, 17, 23, "Text size: " + (Cfg.ZOOMS[p.getInt("zoom", 1).coerceIn(0, Cfg.ZOOMS.size - 1)] * 100).toInt() + "%")
        m.menu.add(0, 19, 25, "Screen shader: " + ScreenFx.NAMES[p.getInt("fx", 0).coerceIn(0, ScreenFx.NAMES.size - 1)])
        m.menu.add(0, 18, 31, if (t?.pinned == true) "Unpin this tab" else "Pin this tab")
        m.menu.add(0, 31, 43, "This site \u2026")
        if (LocalPlayer.active()) m.menu.add(0, 21, 11, "Player.exe: " + LocalPlayer.name)
        m.menu.add(0, 23, 9, "Quick settings \u2026")
        m.menu.add(0, 22, 10, "Extensions")
        m.menu.add(0, 9, 12, "Settings")
        m.menu.add(0, 20, 51, "Exit K-web")
        // everyday items on the first page, the rest under "More"
        val mainIds = setOf(1, 2, 3, 33, 8, 9, 10, 21, 22, 23)
        val libIds = setOf(4, 5, 6)
        for (id in 1..93) if (m.menu.findItem(id) != null) {
            val keep = if (lib) id in libIds else if (more) id !in mainIds && id !in libIds else id in mainIds
            if (!keep) m.menu.removeItem(id)
        }
        if (more) for ((id, ord, name) in listOf(Triple(90, 20, "Page"), Triple(91, 30, "Tabs"), Triple(92, 40, "Link & site"), Triple(93, 50, "K-web")))
            m.menu.add(0, id, ord, "\u2014 $name \u2014").isEnabled = false
        if (!more && !lib) m.menu.add(0, 30, 13, "More \u2026")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                30 -> handler.post { showMenu(anchor, true) }
                1 -> newHomeTab()
                2 -> newTab(true)
                3 -> toggleBookmark()
                4 -> listLauncher.launch(Intent(this, ListScreenActivity::class.java).putExtra("kind", "bookmarks"))
                5 -> listLauncher.launch(Intent(this, ListScreenActivity::class.java).putExtra("kind", "history"))
                6 -> listLauncher.launch(Intent(this, DownloadsActivity::class.java))
                8 -> cur?.takeIf { c -> c.url.isNotEmpty() }?.let { c -> share(c.url) }
                9 -> startActivity(Intent(this, SettingsActivity::class.java))
                10 -> openFind()
                11 -> cur?.takeIf { c -> c.url.isNotEmpty() }?.let { c -> copy(c.url) }
                12 -> pasteAndGo()
                13 -> showRecentlyClosed()
                32 -> closeOthers()
                33 -> handler.post { showMenu(anchor, false, true) }
                14 -> cycleTint()
                16 -> savePdf()
                17 -> cycleZoom()
                19 -> cycleFx()
                18 -> cur?.let { c -> c.pinned = !c.pinned; refreshTaskbar(true); tabsPanel.refresh() }
                20 -> exitApp()
                21 -> openPlayer()
                22 -> startActivity(Intent(this, ExtensionsActivity::class.java))
                23 -> showQuick()
                31 -> showSite()
            }
            true
        }
        sfx.blip()
        m.show()
    }

    // ---------- UI / theme ----------

    private fun placeBar() {
        (sugBox.layoutParams as FrameLayout.LayoutParams).gravity =
            if (p.getBoolean("bar_bottom", false)) Gravity.BOTTOM else Gravity.TOP
        val target = if (p.getBoolean("bar_bottom", false)) bottomSlot else topSlot
        if (bar.parent === target) return
        (bar.parent as? ViewGroup)?.removeView(bar)
        target.addView(bar)
    }

    private fun setFullscreen(on: Boolean) {
        fullscreen = on
        topSlot.visibility = if (on) View.GONE else View.VISIBLE
        bottomSlot.visibility = if (on) View.GONE else View.VISIBLE
        applyChrome()
    }

    private fun refreshUrlText() {
        val u = cur?.url ?: ""
        urlLock.text = when {
            cur?.private == true -> "\u263E"
            u.startsWith("https://") -> "\u2665"
            u.startsWith("http://") -> "\u26A0"
            else -> "\u2661"
        }
        if (urlField.hasFocus()) return
        val shown = if (stream() && u.isNotEmpty()) "\u2605 hidden (stream mode)" else if (p.getBoolean("host_only", false) && u.startsWith("http")) (Uri.parse(u).host ?: u).removePrefix("www.") else u
        suppressSug = true
        urlField.setText(shown)
        suppressSug = false
    }

    private fun refreshUi() {
        val t = cur ?: return
        tabsBtn.text = (if (t.private) "\u263E" else "") + "[" + tabs.size + "]"
        urlField.hint = if (t.private) "\u263E private tab - nothing is saved" else "Search or enter address"
        startPage.visibility = if (t.url.isEmpty()) View.VISIBLE else View.GONE
        startLabel.text = if (t.private) "Private tab \u263E" else "K-web \u2661"
        startDial.visibility = if (t.private || isLand() || stream()) View.GONE else View.VISIBLE
        refreshUrlText()
        backBtn.alpha = if (t.canBack) 1f else 0.35f
        fwdBtn.alpha = if (t.canFwd) 1f else 0.35f
        reloadBtn.text = if (t.loading) "✕" else "⟳"
        starBtn.text = if (t.url.isNotEmpty() && db.isBookmarked(t.url)) "♥" else "♡"
        progress.visibility = if (t.loading) View.VISIBLE else View.GONE
        progress.progress = t.progress
        refreshTaskbar(false)
        applyTheme(false)
    }

    // ---------- mascot, tint, scanlines, swipe, default browser ----------

    private fun mascotSay(mood: Mood, text: String) { kuu.say(mood, text) }

    // ---------- quick settings, site sheet, tabs helpers ----------
    private fun chatName() = listOf("quiet", "normal", "chatty")[kuuChat().coerceIn(0, 2)]
    private fun cycleChat() { p.edit().putInt("kuu_chat_level", (kuuChat() + 1) % 3).apply() }
    private fun sleepName(): String { val mm = MediaHub.sleepLeftMin(); return if (mm > 0) "in $mm min" else "off" }
    private fun cycleSleep() { val mm = MediaHub.sleepLeftMin(); MediaHub.sleepIn(this, if (mm == 0) 15 else if (mm <= 15) 30 else if (mm <= 30) 60 else 0) }

    private fun applyGame() {
        val on = p.getBoolean("game_mode", false)
        requestedOrientation = if (on) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else if (!p.getBoolean("keep_on", false)) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun toggleGame() {
        p.edit().putBoolean("game_mode", !p.getBoolean("game_mode", false)).apply()
        applyGame()
        toast(if (p.getBoolean("game_mode", false)) "Game mode ON: landscape, no pull-to-refresh, screen stays on" else "Game mode off")
    }

    private fun showQuick() {
        val on = { b: Boolean -> if (b) "\u2713 " else "\u25CB " }
        val items = listOf(
            QAct(on(stream()) + "Stream mode (hide tab names)") { toggleStream() },
            QAct(on(p.getBoolean("game_mode", false)) + "Game mode (landscape, no pull-to-refresh)") { toggleGame() },
            QAct(on(p.getBoolean("popups", true)) + "Block pop-ups") { p.edit().putBoolean("popups", !p.getBoolean("popups", true)).apply() },
            QAct("Night tint (tap to change)") { cycleTint() },
            QAct("Kuu comments: " + chatName()) { cycleChat() },
            QAct("Sleep timer for media: " + sleepName()) { cycleSleep() }
        )
        AlertDialog.Builder(this).setTitle("Quick settings \u2661")
            .setItems(items.map { it.label }.toTypedArray()) { _, i -> items[i].run(); handler.post { showQuick() } }
            .setNegativeButton("Close", null).show()
    }

    private fun showSite() {
        val t = cur ?: return
        val h = hostOf(t.url)
        if (h.isEmpty()) { toast("Open a website first"); return }
        val muted = (p.getStringSet("kuu_muted", emptySet()) ?: emptySet()).contains(h)
        val items = listOf(
            QAct(if (t.desktop) "Desktop site: ON (tap for mobile)" else "Desktop site: off (tap for desktop)") { toggleDesktop(t) },
            QAct(if (muted) "Kuu comments here: muted (tap to unmute)" else "Kuu comments here: on (tap to mute)") {
                val set = (p.getStringSet("kuu_muted", emptySet()) ?: emptySet()).toMutableSet()
                if (muted) set.remove(h) else set.add(h)
                p.edit().putStringSet("kuu_muted", set).apply()
            },
            QAct("Clear cookies and data for this site") { clearSite() },
            QAct("Site permissions (camera, location...)") { startActivity(Intent(this, SitesActivity::class.java)) }
        )
        AlertDialog.Builder(this).setTitle(if (stream()) "This site" else h)
            .setItems(items.map { it.label }.toTypedArray()) { _, i -> items[i].run() }
            .setNegativeButton("Close", null).show()
    }

    private fun showRecentlyClosed() {
        val list = closed.toList().asReversed().take(10)
        if (list.isEmpty()) { toast("No closed tabs"); return }
        val labels = list.mapIndexed { i, u -> if (stream()) "closed tab " + (i + 1) else u.removePrefix("https://").removePrefix("http://").take(45) }
        AlertDialog.Builder(this).setTitle("Recently closed")
            .setItems(labels.toTypedArray()) { _, i -> closed.remove(list[i]); newTab(false, list[i]) }
            .setNegativeButton("Close", null).show()
    }

    private fun closeOthers() {
        val others = tabs.filter { it !== cur && !it.pinned }
        if (others.isEmpty()) { toast("No other tabs to close"); return }
        AlertDialog.Builder(this).setTitle("Close " + others.size + " other tabs?").setMessage("Pinned tabs stay.")
            .setPositiveButton("Close them") { _, _ -> others.forEach { closeTab(it) } }
            .setNegativeButton("Cancel", null).show()
    }

    private fun kuuBatteryCheck() {
        val i = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val lvl = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        if (lvl < 0 || scale <= 0) return
        val pct = lvl * 100 / scale
        val st = i.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
        val charging = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL
        if (pct <= 15 && !charging && !batteryWarned && kuuChat() > 0 && p.getBoolean("mascot", true)) {
            batteryWarned = true
            kuu.say(Mood.SAD, "plug me in~ only $pct% left \u2661")
        } else if (charging || pct > 25) batteryWarned = false
    }

    // ---------- Kuu notices what you do (never in private tabs or stream mode) ----------
    private fun kuuChat() = p.getInt("kuu_chat_level", 1)

    private fun kuuAiRemarks() = p.getBoolean("kuu_see_page", false) && KuuAi.enabled(this) && KuuAi.prov(p).type != "offline"

    private fun kuuRemark(what: String, fallback: Mood, line: String) {
        if (kuuAiRemarks()) {
            KuuAi.remark(this, KuuStats(tabs.size, blocked, ""), KuuBrain.level(p.getInt("kuu_pets", 0)), what) { r ->
                runOnUiThread { if (r != null) kuu.say(r.mood, r.text) else kuu.say(fallback, line) }
            }
        } else kuu.say(fallback, line)
    }

    private fun kuuRemarkSite(t: Tab) {
        if (t !== cur || t.private || stream() || kuuChat() == 0 || !p.getBoolean("mascot", true)) return
        val h = hostOf(t.url)
        if (h.isEmpty() || h == lastRemarkHost || !t.url.startsWith("http")) return
        if ((p.getStringSet("kuu_muted", emptySet()) ?: emptySet()).contains(h)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastRemarkAt < (if (kuuChat() == 2) 60_000L else 300_000L)) return
        lastRemarkHost = h
        if (kuuChat() == 1 && Random.nextInt(100) >= 40) return
        lastRemarkAt = now
        val cat = KuuRemarks.category(h, t.title)
        kuuRemark("the user just opened a web page titled \"" + t.title.take(80) + "\" on " + h, KuuRemarks.mood(cat), KuuRemarks.line(cat))
    }

    private fun kuuRemarkMedia(title: String, playing: Boolean, priv: Boolean) {
        if (!playing || priv || stream() || kuuChat() == 0 || title.isBlank() || title == lastMediaKey) return
        val now = SystemClock.uptimeMillis()
        if (now - lastMediaAt < 20_000L) return
        lastMediaKey = title
        if (kuuChat() == 1 && Random.nextInt(100) >= 60) return
        lastMediaAt = now
        kuuRemark("the user just started playing \"" + title.take(80) + "\"", Mood.PARTY, KuuRemarks.watching(title))
    }

    private fun kuuBreakCheck() {
        if (kuuChat() == 0 || stream() || !p.getBoolean("mascot", true)) return
        val mins = (SystemClock.uptimeMillis() - sessionStart) / 60000
        if (mins >= nextBreakMin) {
            nextBreakMin += 60
            val hrs = mins / 60
            kuu.say(Mood.HAPPY, "you've been browsing for about $hrs " + (if (hrs == 1L) "hour" else "hours") + "... stretch and drink some water? \u2661")
        }
    }

    private fun kuuAction(a: String) {
        when (a) {
            "mute_site" -> {
                val h = hostOf(cur?.url ?: "")
                if (h.isNotEmpty()) {
                    val set = (p.getStringSet("kuu_muted", emptySet()) ?: emptySet()).toMutableSet()
                    set.add(h)
                    p.edit().putStringSet("kuu_muted", set).apply()
                }
            }
            "newtab" -> newHomeTab()
            "private" -> newTab(true)
            "tint" -> cycleTint()
            "downloads" -> listLauncher.launch(Intent(this, DownloadsActivity::class.java))
            "settings" -> startActivity(Intent(this, SettingsActivity::class.java))
            "bookmark" -> toggleBookmark()
            "random" -> newTab(false, "https://en.wikipedia.org/wiki/Special:Random")
        }
    }

    private fun handleShortcut(i: Intent?) {
        when (i?.action) {
            "kweb.NEW_TAB" -> newHomeTab()
            "kweb.NEW_PRIVATE" -> newTab(true)
            "kweb.DOWNLOADS" -> listLauncher.launch(Intent(this, DownloadsActivity::class.java))
            "kweb.SEARCH" -> handler.postDelayed({ focusAddress() }, 400)
        }
    }

    private fun resumeDownloads() {
        val pending = Db(this).listDownloads().any { it.status == "DOWNLOADING" || it.status == "WAITING" || it.status == "QUEUED" }
        if (pending) DownloadHub.send(this, DownloadService.ACT_RESUME_ALL)
    }

    private fun startupExtras() {
        if (!p.getBoolean("kuu_asked", false)) {
            handler.postDelayed({
                if (isFinishing) return@postDelayed
                AlertDialog.Builder(this).setTitle("Meet Kuu \u2661")
                    .setMessage("Kuu.exe is a little bunny who lives in your browser, reacts to what you do and chats with you. " +
                        "Want her around? (You can change this any time in Settings.)")
                    .setCancelable(false)
                    .setPositiveButton("Yes, keep Kuu \u2661") { _, _ -> p.edit().putBoolean("mascot", true).apply() }
                    .setNegativeButton("No thanks") { _, _ ->
                        p.edit().putBoolean("mascot", false).apply()
                        kuu.setVisible(false)
                        toast("Kuu is off. Bring her back in Settings anytime.")
                    }
                    .setOnDismissListener {
                        p.edit().putBoolean("kuu_asked", true).apply()
                        kuu.setVisible(p.getBoolean("mascot", true))
                        introKuu()
                        maybeAskDefault()
                    }
                    .show()
            }, 700)
        } else {
            introKuu()
            maybeAskDefault()
        }
    }

    private fun showWhatsNew() {
        val notes = Cfg.whatsNew(this)
        if (notes.isEmpty()) return
        AlertDialog.Builder(this).setTitle("What's new \u2661").setMessage(notes)
            .setPositiveButton("Yay", null).show()
    }

    private fun introKuu() {
        BootSplash.show(this)
        sfx.startup()
        checkCrash()
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
        val last = p.getString("last_ver", null)
        if (last != null && last != ver) {
            handler.postDelayed({ if (!isFinishing) { showWhatsNew(); kuu.say(Mood.PARTY, "new update! \u2661") } }, 1800)
        }
        p.edit().putString("last_ver", ver).apply()
        if (last == null && !p.getBoolean("setup_done", false)) handler.postDelayed({ if (!isFinishing) firstRunSetup() }, 2500)
        val day = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.YEAR) * 1000 + it.get(java.util.Calendar.DAY_OF_YEAR) }
        if (last != null && p.getInt("note_day", 0) != day) {
            p.edit().putInt("note_day", day).apply()
            if (kuuChat() > 0) handler.postDelayed({ if (!isFinishing) kuu.say(Mood.HAPPY, KuuRemarks.dailyNote()) }, 5000)
        }
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val today = cal.get(Calendar.DAY_OF_YEAR).toString()
        handler.postDelayed({
            if (hour in 0..4 && p.getString("sleepy_day", "") != today) {
                p.edit().putString("sleepy_day", today).apply()
                mascotSay(Mood.SLEEPY, "It's so late... sleepy browsing? \u2661")
            } else if (!p.getBoolean("greeted", false)) {
                p.edit().putBoolean("greeted", true).apply()
                mascotSay(Mood.HAPPY, "Hi hi! I'm Kuu, your browsing buddy \u2661 tap me!")
            }
        }, 900)
        // three short one-time tips (never repeated)
        if (!p.getBoolean("tips_v1", false)) {
            p.edit().putBoolean("tips_v1", true).apply()
            listOf(
                "tip: the menu button has everything, and \"More\" has the rarer stuff \u2661",
                "tip: menu > Extensions adds Firefox extensions, like dark mode~",
                "tip: streaming? menu > Stream mode hides your tab names and addresses \u2661"
            ).forEachIndexed { i, t -> handler.postDelayed({ if (!isFinishing) kuu.say(Mood.SPARKLE, t) }, 9000L + i * 8000L) }
        }
    }

    /** Two quick questions the very first time K-web opens. */
    private fun firstRunSetup() {
        p.edit().putBoolean("setup_done", true).apply()
        val names = Cfg.engines.keys.toList()
        AlertDialog.Builder(this).setTitle("Welcome! Pick your search engine \u2661")
            .setSingleChoiceItems(names.toTypedArray(), names.indexOf(p.getString("engine", "DuckDuckGo")).coerceAtLeast(0)) { d, i ->
                p.edit().putString("engine", names[i]).apply()
                d.dismiss()
                firstRunKuu()
            }.setCancelable(false).show()
    }

    private fun firstRunKuu() {
        val opts = arrayOf("Quiet (only when I talk to her)", "Normal", "Chatty")
        AlertDialog.Builder(this).setTitle("How chatty should Kuu be?")
            .setSingleChoiceItems(opts, 1) { d, i ->
                p.edit().putInt("kuu_chat_level", i).apply()
                d.dismiss()
                kuu.say(Mood.PARTY, "all set! enjoy K-web \u2661")
            }.setCancelable(false).show()
    }

    private fun maybeAskDefault() {
        if (p.getBoolean("asked_default", false)) return
        p.edit().putBoolean("asked_default", true).apply()
        handler.postDelayed({
            if (!isFinishing) {
                AlertDialog.Builder(this).setTitle("Make K-web your default browser? \u2661")
                    .setMessage("Links from other apps will open in K-web.")
                    .setPositiveButton("Yes please") { _, _ -> askDefaultBrowser() }
                    .setNegativeButton("Later", null).show()
            }
        }, 1500)
    }

    private fun askDefaultBrowser() {
        try {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                if (rm.isRoleHeld(RoleManager.ROLE_BROWSER)) { toast("K-web is already your default browser \u2661"); return }
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                return
            }
        } catch (e: Exception) { }
        startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    private fun cycleTint() {
        val n = (p.getInt("tint", 0) + 1) % 3
        p.edit().putInt("tint", n).apply()
        applyTint()
        toast("Night tint: " + arrayOf("off", "warm", "dark")[n])
    }

    private fun applyTint() {
        val mode = p.getInt("tint", 0)
        tint.setBackgroundColor(if (mode == 1) 0x40FF8A00 else if (mode == 2) 0x80000000.toInt() else 0)
        tint.visibility = if (mode == 0) View.GONE else View.VISIBLE
    }

    private fun cycleFx() {
        val n = (p.getInt("fx", 0) + 1) % ScreenFx.NAMES.size
        p.edit().putInt("fx", n).apply()
        screenFx.set(n, p.getInt("fx_level", 60))
        toast("Screen: " + ScreenFx.NAMES[n])
    }

    private fun setupSwipe() {
        val det = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null || tabs.size < 2) return false
                val dx = e2.x - e1.x
                if (Math.abs(dx) < px(60) || Math.abs(dx) < Math.abs(e2.y - e1.y) * 1.5f) return false
                val i = tabs.indexOf(cur)
                val n = if (dx < 0) (i + 1) % tabs.size else (i - 1 + tabs.size) % tabs.size
                select(tabs[n])
                sfx.blip()
                return true
            }
        })
        urlField.setOnTouchListener { _, ev -> det.onTouchEvent(ev) }
    }

    private fun refreshDial() {
        startDial.removeAllViews()
        val txt = p.getInt("c_text", Cfg.D_TEXT)
        val acc = p.getInt("c_accent", Cfg.D_ACC)
        for ((url, title) in db.list("bookmarks").take(5)) {
            val name = title.ifEmpty { url }.replace(Regex("^https?://(www\\.)?"), "")
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(4, 8, 4, 8)
                setOnClickListener { openUrl(url) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setTitle(name)
                        .setMessage("Remove this tile from your speed dial?")
                        .setPositiveButton("Remove") { _, _ -> db.remove("bookmarks", url); refreshDial() }
                        .setNegativeButton("Keep", null).show()
                    true
                }
            }
            tile.addView(TextView(this).apply {
                text = name.firstOrNull()?.uppercase() ?: "?"
                gravity = Gravity.CENTER; textSize = 20f; setTextColor(txt)
                background = pixelBox(alpha(acc, 235), txt, 2)
                layoutParams = LinearLayout.LayoutParams(120, 120)
            })
            tile.addView(TextView(this).apply {
                text = name; textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER; setTextColor(txt); setPadding(0, 8, 0, 0)
            })
            startDial.addView(tile)
        }
    }

    // ---------- window chrome, taskbar, safety, suggestions ----------

    private fun styleOverlays(ink: Int, barC: Int, bg: Int, barField: Int, bgField: Int) {
        warnCard.background = windowBg(bg, ink, alpha(ink, 110))
        warnCard.setPadding(0, 0, px(5), px(5))
        warnTitleBar.setBackgroundColor(barC)
        warnTitle.setTextColor(ink); warnCtl.setTextColor(ink)
        warnHead.setTextColor(ink); warnMsg.setTextColor(alpha(ink, 225)); warnHost.setTextColor(alpha(ink, 170))
        warnBack.setTextColor(ink); warnBack.background = pixelBox(0xFFFFD1F0.toInt(), ink, 3)
        warnGo.setTextColor(ink); warnGo.background = pixelBox(bgField, ink, 3)
        sugBox.background = pixelBox(bg, ink, 2)
        taskbar.background = pixelBox(barC, ink, 2)
        tbStart.setTextColor(ink); tbStart.background = pixelBox(0xFFFFD1F0.toInt(), ink, 2)
        tbClock.setTextColor(ink)
        tbUndo.setTextColor(ink); tbUndo.background = pixelBox(0xFFFFD1F0.toInt(), ink, 2)
        winTitleBar.background = Bevel.title(ink, barC)
        winTitle.setTextColor(android.graphics.Color.WHITE)
        // small to look at, big to tap: the drawn box is inset inside a 46x40dp touch area
        for (b in listOf(winMin, winMax)) {
            b.setTextColor(ink)
            b.background = InsetDrawable(pixelBox(bg, ink, 2), px(7), px(6), px(7), px(6))
        }
        winClose.setTextColor(ink)
        winClose.background = InsetDrawable(pixelBox(0xFFFF9AD8.toInt(), ink, 2), px(7), px(6), px(7), px(6))
        fsRestore.setTextColor(ink); fsRestore.background = pixelBox(0xE6FFD1F0.toInt(), ink, 2)
    }

    private fun setupWindow() {
        winMin.setOnClickListener { sfx.blip(); moveTaskToBack(true) }
        winMax.setOnClickListener { setWinFull(true) }
        winClose.setOnClickListener { exitApp() }
        fsRestore.setOnClickListener { setWinFull(false) }
        tbStart.setOnClickListener { goHome() }
        tbStart.setOnLongClickListener { showMenu(tbStart); true }
        tbUndo.setOnClickListener { undoClose() }
        // swipe the address bar sideways to switch tabs
        val barGd = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: android.view.MotionEvent?, e2: android.view.MotionEvent, vx: Float, vy: Float): Boolean {
                if (urlField.hasFocus() || Math.abs(vx) < 1500f || Math.abs(vx) < Math.abs(vy) * 2) return false
                val c = cur ?: return false
                val n = tabs.indexOf(c) + (if (vx < 0) 1 else -1)
                if (n in tabs.indices) { select(tabs[n]); return true }
                return false
            }
        })
        urlField.setOnTouchListener { _, ev -> barGd.onTouchEvent(ev); false }
        buildTray()
        buildDesktopIcons()
        warnBack.setOnClickListener { hideWarning() }
        warnGo.setOnClickListener {
            val h = hostOf(warnUrl)
            if (h.isNotEmpty()) httpOk.add(h)
            hideWarning()
            warnTab?.let { t ->
                if (tabs.contains(t)) { t.url = warnUrl; t.title = ""; t.session.loadUri(warnUrl); refreshUi() }
            }
        }
    }

    /** START = home: your homepage if you set one, otherwise the K-web start page. */
    private fun goHome() {
        val t = cur
        if (t == null) { newTab(false); return }
        sfx.blip()
        tabsPanel.close()
        hideWarning()
        val h = p.getString("home", "") ?: ""
        if (h.isNotBlank()) load(t, Cfg.resolve(p, h))
        else { t.url = ""; t.title = ""; t.session.loadUri("about:blank"); refreshUi() }
    }

    private fun setWinFull(on: Boolean) {
        winFull = on
        p.edit().putBoolean("win_full", on).apply()
        sfx.blip()
        applyChrome()
    }

    private fun exitApp() {
        val busy = db.listDownloads().any { it.status == "DOWNLOADING" }
        if (!busy) { finishAndRemoveTask(); return }
        AlertDialog.Builder(this).setTitle("Exit K-web?")
            .setMessage("A download is still running. It will keep going in the background and show in your notifications.")
            .setPositiveButton("Exit") { _, _ -> finishAndRemoveTask() }
            .setNegativeButton("Stay", null).show()
    }

    /** Windowed = desktop wallpaper, framed K-web.exe window and taskbar. Fullscreen = just the browser. */
    private fun applyChrome() {
        val land = isLand()
        val bare = winFull || fullscreen || inPip || land
        val barC = p.getInt("c_bar", Cfg.D_BAR)
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        winTitleBar.visibility = if (bare) View.GONE else View.VISIBLE
        desktopBg.visibility = if (bare) View.GONE else View.VISIBLE
        taskbar.visibility = if (bare) View.GONE else View.VISIBLE
        val side = if (bare) 0 else px(12)
        val top = if (bare) 0 else px(8)
        val bottom = if (bare) 0 else px(8) + px(46)
        val lp = windowFrame.layoutParams as FrameLayout.LayoutParams
        lp.setMargins(side, top, side, bottom)
        windowFrame.layoutParams = lp
        if (bare) {
            windowFrame.background = null
            windowFrame.setPadding(0, 0, 0, 0)
        } else {
            windowFrame.background = windowBg(barC, ink, alpha(ink, 110))
            val b = px(3)
            val d = px(5)
            windowFrame.setPadding(b, b, b + d, b + d)
        }
        fsRestore.visibility = if (winFull && !fullscreen && !inPip) View.VISIBLE else View.GONE
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (winFull || fullscreen || land) {
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else c.show(WindowInsetsCompat.Type.systemBars())
        layoutBar(land)
        startTag.visibility = if (land) View.GONE else View.VISIBLE
        startLabel.textSize = if (land) 22f else 34f
        applyTheme(false)
        updateTitle()
        findViewById<View>(R.id.taskbar).visibility = View.GONE
        if (::deskIcons.isInitialized) deskIcons.visibility = if (land) View.GONE else View.VISIBLE
    }

    private fun refreshTaskbar(force: Boolean) {
        val sig = tabs.joinToString("|") {
            (if (stream()) "S" else it.label().take(14)) + (if (it === cur) "*" else "") + (if (it.pinned) "p" else "") + (if (it.private) "x" else "") + (if (it.media != null) "m" else "")
        } + LocalPlayer.sig() + (if (stream()) "S" else "")
        if (!force && sig == tbSig) return
        tbSig = sig
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        val bg = p.getInt("c_bg", Cfg.D_BG)
        val acc = p.getInt("c_accent", Cfg.D_ACC)
        tbTabs.removeAllViews()
        for (t in tabs) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pixelBox(if (t === cur) alpha(acc, 200) else bg, ink, 2)
                layoutParams = LinearLayout.LayoutParams(px(150), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    marginStart = px(5); topMargin = px(4); bottomMargin = px(4)
                }
            }
            cell.addView(TextView(this).apply {
                text = (if (t.media != null) "\u266A " else "") + (if (t.pinned) "\u2605 " else "") + (if (t.private) "\u263E " else "") + tabName(t)
                textSize = 13f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setTextColor(ink); gravity = Gravity.CENTER_VERTICAL
                setPadding(px(10), 0, px(2), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { select(t) }
                setOnLongClickListener { requestClose(t); true }
            })
            cell.addView(TextView(this).apply {
                text = "\u2715"; textSize = 13f; setTextColor(ink); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(px(38), LinearLayout.LayoutParams.MATCH_PARENT)
                setOnClickListener { requestClose(t) }
            })
            tbTabs.addView(cell)
        }
        if (LocalPlayer.active()) {
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pixelBox(0xFFFFD1F0.toInt(), ink, 2)
                layoutParams = LinearLayout.LayoutParams(px(150), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    marginStart = px(5); topMargin = px(4); bottomMargin = px(4)
                }
            }
            chip.addView(TextView(this).apply {
                text = "\u266A " + (if (stream()) "playing" else LocalPlayer.name)
                textSize = 13f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setTextColor(ink); gravity = Gravity.CENTER_VERTICAL
                setPadding(px(10), 0, px(2), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { openPlayer() }
            })
            chip.addView(TextView(this).apply {
                text = "\u2715"; textSize = 13f; setTextColor(ink); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(px(38), LinearLayout.LayoutParams.MATCH_PARENT)
                setOnClickListener { LocalPlayer.stop() }
            })
            tbTabs.addView(chip)
        }
    }

    private fun stream() = p.getBoolean("stream_mode", false)
    private fun tabName(t: Tab): String = if (stream()) "tab " + (tabs.indexOf(t) + 1) else t.label()

    private fun toggleStream() {
        val on = !stream()
        p.edit().putBoolean("stream_mode", on).apply()
        refreshUrlText(); refreshUi(); refreshTaskbar(true); tabsPanel.refresh(); updateTitle()
        Pop.show(this, if (on) "Stream mode ON: tab names and addresses are hidden" else "Stream mode off")
        kuu.say(Mood.SHIELD, if (on) "stream mode on! i'll keep your tabs secret~" else "stream mode off~")
    }

    // ---------- old-computer touches: title bar tray, download button, desktop icons ----------
    fun playError() { sfx.error() }

    private fun updateTitle() { winTitle.text = "\u2605 K-web.exe" + (if (stream()) "   \u25CF LIVE" else "") }

    private fun updateTray() {
        if (!::winTray.isInitialized) return
        val i = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        val bat = if (lvl >= 0 && scale > 0) (lvl * 100 / scale).toString() + "%  " else ""
        winTray.text = bat + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    }

    private fun updateDl() {
        if (!::winDl.isInitialized) return
        val n = DownloadHub.speed.size
        winDl.text = if (n > 0) "\u2B07$n" else "\u2B07"
        winDl.setBackgroundColor(if (n > 0) 0xFFFF5FBF.toInt() else 0)
    }

    /** Clock and battery, and a download button that is always in the title bar (turns pink while downloading). */
    private fun buildTray() {
        val tray = TextView(this)
        tray.textSize = 12f
        tray.setTextColor(android.graphics.Color.WHITE)
        tray.gravity = Gravity.CENTER
        tray.setPadding(px(6), 0, px(6), 0)
        val dl = TextView(this)
        dl.text = "\u2B07"
        dl.textSize = 17f
        dl.setTextColor(android.graphics.Color.WHITE)
        dl.gravity = Gravity.CENTER
        dl.setOnClickListener { startActivity(Intent(this, DownloadsActivity::class.java)) }
        val at = winTitleBar.indexOfChild(winMin)
        winTitleBar.addView(tray, at, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT))
        winTitleBar.addView(dl, at + 1, LinearLayout.LayoutParams(px(40), LinearLayout.LayoutParams.MATCH_PARENT))
        winTray = tray
        winDl = dl
        updateTray()
    }

    /** Desktop icons on the home page. */
    private fun buildDesktopIcons() {
        val dial = findViewById<View>(R.id.startDial)
        val parent = dial.parent as? LinearLayout ?: return
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        val bg = p.getInt("c_bg", Cfg.D_BG)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, px(6), 0, px(6))
        val icons = listOf(
            Triple("\u2605", "Library") { v: View -> showMenu(v, false, true) },
            Triple("\u2B07", "Downloads") { _: View -> startActivity(Intent(this, DownloadsActivity::class.java)) },
            Triple("\u267B", "Recycle") { _: View -> showRecentlyClosed() },
            Triple("\u271A", "Add-ons") { _: View -> startActivity(Intent(this, ExtensionsActivity::class.java)) },
            Triple("\u2699", "Settings") { _: View -> startActivity(Intent(this, SettingsActivity::class.java)) }
        )
        for ((glyph, label, go) in icons) {
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            val g = TextView(this)
            g.text = glyph
            g.textSize = 24f
            g.gravity = Gravity.CENTER
            g.setTextColor(ink)
            g.background = BevelBox(bg, ink, px(2))
            col.addView(g, LinearLayout.LayoutParams(px(50), px(44)))
            val l = TextView(this)
            l.text = label
            l.textSize = 11f
            l.gravity = Gravity.CENTER
            l.setTextColor(ink)
            col.addView(l, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            col.setOnClickListener { go(col) }
            row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        parent.addView(row, parent.indexOfChild(dial))
        deskIcons = row
    }

    private fun isLand() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        applyChrome()
        refreshUi()
    }

    /** Landscape: the second button row folds into the address row, so the whole toolbar is one slim bar. */
    private fun layoutBar(land: Boolean) {
        val row1 = bar.findViewById<LinearLayout>(R.id.barRow1)
        val row2 = bar.findViewById<LinearLayout>(R.id.barRow2)
        val inRow1 = backBtn.parent === row1
        if (land != inRow1) {
            for (b in listOf(backBtn, fwdBtn, reloadBtn, newTabBtn, starBtn)) {
                (b.parent as? ViewGroup)?.removeView(b)
                if (land) {
                    b.minWidth = px(40)
                    row1.addView(b, row1.indexOfChild(tabsBtn), LinearLayout.LayoutParams(px(40), px(44)))
                } else {
                    b.minWidth = 0
                    row2.addView(b, LinearLayout.LayoutParams(0, px(42), 1f))
                }
            }
        }
        row2.visibility = if (land) View.GONE else View.VISIBLE
    }

    private fun openPlayer() {
        if (!LocalPlayer.active()) return
        startActivity(Intent(this, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    /** Web pages that play audio/video keep going in the background, with notification controls. */
    private fun attachMedia(t: Tab) {
        t.session.setMediaSessionDelegate(object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                t.media = mediaSession; mediaChanged(t)
            }
            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                if (t.media === mediaSession) { t.media = null; t.mediaPlaying = false }
                mediaChanged(t)
            }
            override fun onMetadata(session: GeckoSession, mediaSession: MediaSession, meta: MediaSession.Metadata) {
                t.mediaTitle = meta.title ?: ""; mediaChanged(t)
            }
            override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
                t.mediaPlaying = true; mediaChanged(t)
            }
            override fun onPause(session: GeckoSession, mediaSession: MediaSession) {
                t.mediaPlaying = false; mediaChanged(t)
            }
            override fun onStop(session: GeckoSession, mediaSession: MediaSession) {
                t.mediaPlaying = false; t.media = null; mediaChanged(t)
            }
        })
    }

    private fun mediaChanged(t: Tab) {
        if (t.media != null) MediaHub.publish(this, t.remote, t.mediaTitle.ifEmpty { t.label() }, t.mediaPlaying)
        else MediaHub.release(this, t.remote)
        if (t.media != null) kuuRemarkMedia(t.mediaTitle.ifEmpty { t.label() }, t.mediaPlaying, t.private)
        refreshTaskbar(false)
    }

    private fun showUndo(r: ClosedTab) {
        undoTab = r
        Pop.show(this, "Tab closed", { undoClose() })
    }

    private fun hideUndo() {
        undoTab = null
        tbUndo.visibility = View.GONE
        handler.removeCallbacks(undoHide)
    }

    /** Brings the last closed tab back at its old position. */
    private fun undoClose() {
        val r = undoTab ?: return
        hideUndo()
        sfx.blip()
        val t = newTab(r.priv, r.url)
        tabs.remove(t)
        tabs.add(r.idx.coerceIn(0, tabs.size), t)
        t.pinned = r.pinned
        closed.remove(r.url)
        kuu.onTabs(tabs.size)
        refreshTaskbar(true)
        tabsPanel.refresh()
    }

    private fun updateClock() {
        updateTray()
        tbClock.text = "\u2661 " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    }


    private fun httpBlocked(url: String): Boolean {
        if (!p.getBoolean("https_only", true) || !url.startsWith("http://")) return false
        val h = hostOf(url)
        return h.isNotEmpty() && !isLocalHost(h) && !httpOk.contains(h)
    }

    private fun showHttpWarning(t: Tab, url: String) {
        warnTab = t
        warnUrl = url
        warnHost.text = url
        warnMsg.visibility = if (isLand()) View.GONE else View.VISIBLE
        warnPage.visibility = View.VISIBLE
        kuu.say(Mood.SAD, "careful... that site isn't secure \u2661")
    }

    private fun hideWarning() { warnPage.visibility = View.GONE }

    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    private fun errorPage(uri: String, category: Int): String {
        val ink = hex(p.getInt("c_text", Cfg.D_TEXT))
        val bg = hex(p.getInt("c_bg", Cfg.D_BG))
        val bar = hex(p.getInt("c_bar", Cfg.D_BAR))
        val secure = category == WebRequestError.ERROR_CATEGORY_SECURITY
        val title = if (secure) "This site isn't safe to open" else "Can't reach this page"
        val msg = if (secure) "The site's security certificate can't be trusted, so K-web stopped here to protect you. Nothing was sent."
        else "Check your signal or Wi-Fi and try again. Your tabs and downloads are fine."
        val face = if (secure) "(&gt;_&lt;)" else "(._.)"
        val safeUri = uri.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val html = "<!doctype html><html><head><meta charset='utf-8'>" +
            "<meta name='viewport' content='width=device-width,initial-scale=1'><style>" +
            "body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;" +
            "background:linear-gradient(#0d0626,#3a1a7a 60%,#b03aa8);font-family:monospace;color:" + ink + "}" +
            ".w{width:88vw;max-width:420px;background:" + bg + ";border:3px solid " + ink + ";box-shadow:6px 6px 0 rgba(0,0,0,.35)}" +
            ".t{background:" + bar + ";padding:8px 10px;font-weight:bold}.b{padding:18px;text-align:center}" +
            ".f{font-size:44px}button,a{display:inline-block;margin:6px;padding:10px 14px;border:3px solid " + ink +
            ";background:#ffd1f0;color:" + ink + ";font:inherit;text-decoration:none}small{opacity:.7;word-break:break-all}" +
            "</style></head><body><div class='w'><div class='t'>&#9733; Oops.exe</div><div class='b'>" +
            "<div class='f'>" + face + "</div><h2>" + title + "</h2><p>" + msg + "</p>" +
            "<button onclick='history.back()'>Go back</button><a href=\"" + safeUri + "\">Try again</a>" +
            "<p><small>" + safeUri + "</small></p></div></div></body></html>"
        return "data:text/html;charset=utf-8," + Uri.encode(html)
    }

    private fun showSuggestions(q: String) {
        val t = q.trim()
        if (t.isEmpty() || t == (cur?.url ?: "")) { hideSuggestions(); return }
        val rows = mutableListOf<Pair<String, String>>()
        rows.add(Pair("\u2661 go / search: $t", t))
        for ((url, title) in (if (stream()) emptyList() else db.suggest(t))) {
            val host = hostOf(url).removePrefix("www.")
            rows.add(Pair((if (title.isNotEmpty()) "$title - " else "") + host.ifEmpty { url }, url))
        }
        val ink = p.getInt("c_text", Cfg.D_TEXT)
        sugBox.removeAllViews()
        for ((label, target) in rows) {
            sugBox.addView(TextView(this).apply {
                text = label; textSize = 15f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setTextColor(ink); setPadding(px(12), px(12), px(12), px(12))
                setOnClickListener { go(target) }
            })
        }
        sugBox.visibility = View.VISIBLE
    }

    private fun hideSuggestions() { sugBox.visibility = View.GONE }

    private fun captureThumb(t: Tab, done: () -> Unit) {
        if (t !== cur || t.url.isEmpty()) { done(); return }
        try {
            gecko.capturePixels().accept({ bmp ->
                if (bmp != null && bmp.width > 0) {
                    val w = 360
                    val h = (bmp.height * w.toFloat() / bmp.width).toInt().coerceAtLeast(1)
                    t.thumb = Bitmap.createScaledBitmap(bmp, w, h, true)
                }
                runOnUiThread { done() }
                null
            }, { _ -> runOnUiThread { done() }; null })
        } catch (e: Exception) { done() }
    }

    private fun requestClose(t: Tab) {
        if (t.pinned) {
            AlertDialog.Builder(this).setTitle("Close pinned tab?")
                .setMessage("This tab is pinned.")
                .setPositiveButton("Close it") { _, _ -> closeTab(t); tabsPanel.refresh() }
                .setNegativeButton("Keep", null).show()
        } else {
            closeTab(t)
            tabsPanel.refresh()
        }
    }

    private fun savePdf() {
        val t = cur ?: return
        if (t.url.isEmpty()) { toast("Open a page first"); return }
        val base = t.title.ifEmpty { "page" }.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().take(40).ifEmpty { "page" }
        toast("Saving PDF...")
        t.session.saveAsPdf().accept({ stream ->
            if (stream == null) {
                runOnUiThread { toast("Could not save the PDF") }
            } else {
                Thread {
                    val ok = DownloadHub.saveStream(this, "$base.pdf", "application/pdf", stream)
                    runOnUiThread { toast(if (ok) "Saved $base.pdf to Downloads \u2661" else "Could not save the PDF") }
                }.start()
            }
            null
        }, { _ -> runOnUiThread { toast("Could not save the PDF") }; null })
    }

    private fun cycleZoom() {
        val n = (p.getInt("zoom", 1) + 1) % Cfg.ZOOMS.size
        p.edit().putInt("zoom", n).apply()
        rt.settings.setFontSizeFactor(Cfg.ZOOMS[n])
        toast("Text size: " + (Cfg.ZOOMS[n] * 100).toInt() + "%")
    }

    private fun focusAddress() {
        val t = cur
        val target: EditText = if (t == null || t.url.isEmpty()) startSearch else urlField
        target.requestFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(target, 0)
    }

    private fun checkCrash() {
        val f = KwebApp.file(this)
        if (!f.exists()) return
        AlertDialog.Builder(this).setTitle("K-web crashed last time \u2661")
            .setMessage("Sorry about that! Want to send the crash report so it can be fixed? It only holds the error, no browsing data.")
            .setPositiveButton("Share report") { _, _ -> KwebApp.share(this) }
            .setNegativeButton("Delete it") { _, _ -> f.delete() }
            .setNeutralButton("Later", null).show()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (fullscreen) {
            try { enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().build()) } catch (e: Exception) { }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        kuu.setVisible(!inPip && p.getBoolean("mascot", true))
        applyChrome()
    }

    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    private fun px(dp: Int) = (dp * resources.displayMetrics.density).toInt()

    private fun pixelBox(fill: Int, stroke: Int, w: Int = 3): GradientDrawable =
        BevelBox(fill, stroke, px(w))

    private fun windowBg(fill: Int, border: Int, shadow: Int): LayerDrawable {
        val d = px(5)
        val l = LayerDrawable(arrayOf(GradientDrawable().apply { setColor(shadow) }, pixelBox(fill, border)))
        l.setLayerInset(0, d, d, 0, 0)
        l.setLayerInset(1, 0, 0, d, d)
        return l
    }

    private fun applyTheme(withImage: Boolean) {
        val barC = p.getInt("c_bar", Cfg.D_BAR)
        val inkPref = p.getInt("c_text", Cfg.D_TEXT)
        val acc = p.getInt("c_accent", Cfg.D_ACC)
        val bg = p.getInt("c_bg", Cfg.D_BG)
        val priv = cur?.private == true
        val barColor = if (priv) 0xFF2A0A3D.toInt() else barC
        val ink = if (priv) 0xFFFFD6F5.toInt() else inkPref
        val barLight = ColorUtils.calculateLuminance(barColor) > 0.5
        val bgLight = ColorUtils.calculateLuminance(bg) > 0.5
        val barField = if (barLight) 0xCCFFFFFF.toInt() else 0x66000000
        val bgField = if (bgLight) 0xE6FFFFFF.toInt() else 0x80000000.toInt()

        bar.background = pixelBox(barColor, ink, 2)
        barTexts.forEach { it.setTextColor(ink) }
        urlField.setHintTextColor(alpha(ink, 130))
        urlBox.background = pixelBox(barField, ink, 2)
        urlField.background = null
        styleOverlays(inkPref, barC, bg, barField, bgField)
        findBar.background = pixelBox(barColor, ink, 2)
        for (i in 0 until findBar.childCount) (findBar.getChildAt(i) as? TextView)?.setTextColor(ink)
        findField.background = pixelBox(barField, ink, 2)

        startPage.setBackgroundColor(bg)
        startCard.background = windowBg(bg, inkPref, alpha(inkPref, 110))
        startCard.setPadding(0, 0, px(5), px(5))
        startTitleBar.setBackgroundColor(barC)
        startTitle.setTextColor(inkPref)
        startCtl.setTextColor(inkPref)
        startLabel.setTextColor(inkPref)
        startTag.setTextColor(alpha(inkPref, 190))
        startSearch.setTextColor(inkPref)
        startSearch.setHintTextColor(alpha(inkPref, 150))
        startSearch.background = pixelBox(bgField, inkPref, 3)
        progress.progressTintList = ColorStateList.valueOf(acc)

        val bare = winFull || fullscreen || inPip
        val sysColor = if (bare) barColor else 0xFF0D0626.toInt()
        window.statusBarColor = sysColor
        window.navigationBarColor = sysColor
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = bare && barLight
            isAppearanceLightNavigationBars = bare && barLight
        }
        if (withImage) loadThemeImage()
    }

    private fun loadThemeImage() {
        val f = File(filesDir, "theme_bg")
        if (!f.exists()) { startBg.setImageResource(R.drawable.bg_vapor); return }
        try {
            val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f)) { dec, info, _ ->
                val m = maxOf(info.size.width, info.size.height)
                if (m > 2048) dec.setTargetSampleSize(m / 2048 + 1)
            }
            startBg.setImageDrawable(d)
            if (d is AnimatedImageDrawable) { d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; d.start() }
        } catch (e: Exception) { startBg.setImageResource(R.drawable.bg_vapor) }
    }
}

enum class Mood(val res: Int) {
    HAPPY(R.drawable.mascot_happy),
    SLEEPY(R.drawable.mascot_sleepy),
    SHIELD(R.drawable.mascot_shield),
    PARTY(R.drawable.mascot_party),
    SPARKLE(R.drawable.mascot_sparkle),
    ANGRY(R.drawable.mascot_angry),
    BLUSH(R.drawable.mascot_blush),
    SAD(R.drawable.mascot_sad)
}
