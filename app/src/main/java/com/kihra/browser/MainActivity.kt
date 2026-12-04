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
import android.os.Build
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
import org.mozilla.geckoview.GeckoSession.ContentDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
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
    private lateinit var scan: View
    private lateinit var sfx: Sfx
    private lateinit var kuu: Kuu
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
        scan = findViewById(R.id.scan)
        sfx = Sfx(this)
        blocked = p.getInt("blocked", 0)
        kuu = Kuu(this, pullFrame, p, sfx, { KuuStats(tabs.size, blocked) }, { a -> kuuAction(a) })
        kuu.start()
        pullFrame.exclude = findViewById(R.id.kuuWin)
        scan.background = scanDrawable()
        pullHint.background = pixelBox(0xF2FFFFFF.toInt(), 0xFF4B2BC4.toInt(), 2)
        pullHint.setTextColor(0xFF4B2BC4.toInt())
        pullFrame.canPull = { cur?.let { it.scrollY <= 0 && it.url.isNotEmpty() } == true && !fullscreen }
        pullFrame.onPull = { f ->
            pullHint.visibility = if (f > 0f) View.VISIBLE else View.GONE
            pullHint.alpha = f.coerceAtMost(1f)
            pullHint.translationY = f.coerceAtMost(1f) * px(44) - px(30)
        }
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
        tabsBtn = bar.findViewById(R.id.tabsBtn)
        backBtn = bar.findViewById(R.id.backBtn)
        fwdBtn = bar.findViewById(R.id.fwdBtn)
        reloadBtn = bar.findViewById(R.id.reloadBtn)
        starBtn = bar.findViewById(R.id.starBtn)
        val menuBtn = bar.findViewById<Button>(R.id.menuBtn)
        val newTabBtn = bar.findViewById<Button>(R.id.newTabBtn)
        barTexts = listOf(urlField, tabsBtn, backBtn, fwdBtn, reloadBtn, starBtn, menuBtn, newTabBtn)

        urlField.setOnEditorActionListener { _, _, _ -> go(urlField.text.toString()); true }
        urlField.setOnFocusChangeListener { _, f -> if (f) urlField.setText(cur?.url ?: "") else refreshUrlText() }
        startSearch.setOnEditorActionListener { v, _, _ -> go(v.text.toString()); v.text = ""; true }
        backBtn.setOnClickListener { cur?.session?.goBack() }
        fwdBtn.setOnClickListener { cur?.session?.goForward() }
        reloadBtn.setOnClickListener { cur?.let { if (it.loading) it.session.stop() else it.session.reload() } }
        newTabBtn.setOnClickListener { newHomeTab() }
        starBtn.setOnClickListener { toggleBookmark() }
        tabsBtn.setOnClickListener { showTabs() }
        tabsBtn.setOnLongClickListener { newTab(true); true }
        setupSwipe()
        menuBtn.setOnClickListener { showMenu(it) }

        rt = GeckoHolder.get(this, p.getBoolean("adblock", true))
        placeBar()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val t = cur
                when {
                    fullscreen -> t?.session?.exitFullScreen()
                    findBar.visibility == View.VISIBLE -> closeFind()
                    urlField.hasFocus() || startSearch.hasFocus() -> hideKeyboard()
                    t != null && t.canBack -> t.session.goBack()
                    t != null && tabs.size > 1 -> closeTab(t)
                    else -> finish()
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
        placeBar()
        applyTheme(true)
        refreshDial()
        refreshUrlText()
        if (p.getBoolean("keep_on", false)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sfx.enabled = p.getBoolean("sfx", false)
        kuu.setVisible(p.getBoolean("mascot", true))
        kuu.applyTheme(p.getInt("c_text", Cfg.D_TEXT), p.getInt("c_bar", Cfg.D_BAR), p.getInt("c_bg", Cfg.D_BG))
        scan.visibility = if (p.getBoolean("scanlines", false)) View.VISIBLE else View.GONE
        applyTint()
        val sig = listOf("c_bar", "c_text", "c_accent", "c_bg").joinToString(",") { p.getInt(it, 0).toString() } +
            File(filesDir, "theme_bg").lastModified()
        val last = p.getString("theme_sig", null)
        if (last != null && last != sig) mascotSay(Mood.SPARKLE, "Ooh, new look! So cute \u2661")
        p.edit().putString("theme_sig", sig).apply()
    }

    override fun onDestroy() {
        if (isFinishing && p.getBoolean("clear_exit", false)) db.clear("history")
        sfx.release()
        super.onDestroy()
    }

    override fun onPause() {
        super.onPause()
        val pub = tabs.filter { !it.private }
        val arr = JSONArray()
        pub.forEach { arr.put(it.url) }
        p.edit().putString("tabs", arr.toString()).putInt("tab_idx", pub.indexOf(cur).coerceAtLeast(0)).putInt("blocked", blocked).apply()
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
        cur = t
        gecko.setSession(t.session)
        t.session.setActive(true)
        tabs.filter { it !== t && it.session.isOpen }.forEach { it.session.setActive(false) }
        refreshUi()
    }

    private fun closeTab(t: Tab) {
        val idx = tabs.indexOf(t)
        if (idx < 0) return
        tabs.removeAt(idx)
        if (!t.private && t.url.isNotEmpty()) { closed.addLast(t.url); if (closed.size > 10) closed.removeFirst() }
        if (tabs.isEmpty()) newTab(false)
        else if (cur === t) select(tabs[minOf(idx, tabs.size - 1)])
        t.session.close()
        sfx.pop()
        kuu.onTabs(tabs.size)
        refreshUi()
    }

    private fun load(t: Tab, url: String) {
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

    private fun toggleDesktop(t: Tab) {
        t.desktop = !t.desktop
        t.session.settings.setUserAgentMode(
            if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        )
        t.session.settings.setViewportMode(
            if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        )
        t.session.reload()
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
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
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
                if (labels.isEmpty()) return
                AlertDialog.Builder(this@MainActivity)
                    .setItems(labels.toTypedArray()) { _, i -> actions[i]() }.show()
            }
            override fun onCrash(session: GeckoSession) = recover(t)
            override fun onKill(session: GeckoSession) = recover(t)
        }

        s.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) { t.scrollY = scrollY }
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
                val res = GeckoResult<Int>()
                val host = try { Uri.parse(perm.uri).host } catch (e: Exception) { null } ?: perm.uri
                AlertDialog.Builder(this@MainActivity).setTitle(host).setMessage("Allow this site to access $what?")
                    .setPositiveButton("Allow") { _, _ -> res.complete(PermissionDelegate.ContentPermission.VALUE_ALLOW) }
                    .setNegativeButton("Block") { _, _ -> res.complete(PermissionDelegate.ContentPermission.VALUE_DENY) }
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
                AlertDialog.Builder(this@MainActivity).setTitle(host).setMessage("Allow this site to use your $what?")
                    .setPositiveButton("Allow") { _, _ -> callback.grant(v, a) }
                    .setNegativeButton("Block") { _, _ -> callback.reject() }
                    .setOnCancelListener { callback.reject() }.show()
            }
        }
    }

    private fun downloadResponse(r: WebResponse) {
        val cd = r.headers.entries.firstOrNull { it.key.equals("content-disposition", true) }?.value
        val mime = (r.headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value ?: "").substringBefore(';')
        val len = r.headers.entries.firstOrNull { it.key.equals("content-length", true) }?.value?.toLongOrNull() ?: -1L
        val name = URLUtil.guessFileName(r.uri, cd, mime)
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
        if (!url.startsWith("http")) { toast("Can't download this link type"); return }
        val name = URLUtil.guessFileName(url, cd, mime)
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

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---------- dialogs ----------

    private fun showTabs() {
        val list = ListView(this)
        val adapter = object : BaseAdapter() {
            override fun getCount() = tabs.size
            override fun getItem(i: Int) = tabs[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View {
                val self = this
                val t = tabs[i]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(32, 28, 8, 28)
                }
                row.addView(TextView(this@MainActivity).apply {
                    text = (if (t.private) "🕶 " else "") + t.label()
                    textSize = 16f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    if (t === cur) setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(TextView(this@MainActivity).apply {
                    text = "✕"; textSize = 20f; setPadding(32, 8, 32, 8)
                    setOnClickListener { closeTab(t); self.notifyDataSetChanged() }
                })
                return row
            }
        }
        list.adapter = adapter
        val dlg = AlertDialog.Builder(this).setTitle("Tabs").setView(list)
            .setPositiveButton("New tab") { _, _ -> newHomeTab() }
            .setNeutralButton("Private tab") { _, _ -> newTab(true) }
            .setNegativeButton("Close", null).create()
        list.setOnItemClickListener { _, _, i, _ -> select(tabs[i]); dlg.dismiss() }
        dlg.show()
    }

    private fun showMenu(anchor: View) {
        val t = cur
        val m = PopupMenu(this, anchor)
        m.menu.add(0, 1, 0, "New tab")
        m.menu.add(0, 2, 0, "New private tab")
        val bm = t != null && t.url.isNotEmpty() && db.isBookmarked(t.url)
        m.menu.add(0, 3, 0, if (bm) "Unpin / remove bookmark" else "Pin to speed dial \u2661")
        m.menu.add(0, 4, 0, "Bookmarks")
        m.menu.add(0, 5, 0, "History")
        m.menu.add(0, 6, 0, "Downloads")
        m.menu.add(0, 7, 0, "Desktop site").apply { isCheckable = true; isChecked = t?.desktop == true }
        m.menu.add(0, 8, 0, "Share page")
        m.menu.add(0, 10, 0, "Find in page")
        m.menu.add(0, 11, 0, "Copy link")
        m.menu.add(0, 12, 0, "Paste & go")
        m.menu.add(0, 13, 0, "Reopen closed tab")
        m.menu.add(0, 14, 0, "Night tint: " + arrayOf("off", "warm", "dark")[p.getInt("tint", 0)])
        m.menu.add(0, 15, 0, "Make K-web default browser")
        m.menu.add(0, 9, 0, "Settings")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> newHomeTab()
                2 -> newTab(true)
                3 -> toggleBookmark()
                4 -> listLauncher.launch(Intent(this, ListScreenActivity::class.java).putExtra("kind", "bookmarks"))
                5 -> listLauncher.launch(Intent(this, ListScreenActivity::class.java).putExtra("kind", "history"))
                6 -> listLauncher.launch(Intent(this, DownloadsActivity::class.java))
                7 -> cur?.let { c -> toggleDesktop(c) }
                8 -> cur?.takeIf { c -> c.url.isNotEmpty() }?.let { c -> share(c.url) }
                9 -> startActivity(Intent(this, SettingsActivity::class.java))
                10 -> openFind()
                11 -> cur?.takeIf { c -> c.url.isNotEmpty() }?.let { c -> copy(c.url) }
                12 -> pasteAndGo()
                13 -> closed.removeLastOrNull()?.let { u -> newTab(false, u) } ?: toast("No closed tabs")
                14 -> cycleTint()
                15 -> askDefaultBrowser()
            }
            true
        }
        sfx.blip()
        m.show()
    }

    // ---------- UI / theme ----------

    private fun placeBar() {
        val target = if (p.getBoolean("bar_bottom", false)) bottomSlot else topSlot
        if (bar.parent === target) return
        (bar.parent as? ViewGroup)?.removeView(bar)
        target.addView(bar)
    }

    private fun setFullscreen(on: Boolean) {
        fullscreen = on
        topSlot.visibility = if (on) View.GONE else View.VISIBLE
        bottomSlot.visibility = if (on) View.GONE else View.VISIBLE
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else c.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun refreshUrlText() {
        if (urlField.hasFocus()) return
        val u = cur?.url ?: ""
        val shown = if (p.getBoolean("host_only", false) && u.startsWith("http")) (Uri.parse(u).host ?: u).removePrefix("www.") else u
        urlField.setText(shown)
    }

    private fun refreshUi() {
        val t = cur ?: return
        tabsBtn.text = (if (t.private) "\u263E" else "") + "[" + tabs.size + "]"
        urlField.hint = if (t.private) "\u263E private tab - nothing is saved" else "Search or enter address"
        startPage.visibility = if (t.url.isEmpty()) View.VISIBLE else View.GONE
        startLabel.text = if (t.private) "Private tab \u263E" else "K-web \u2661"
        startDial.visibility = if (t.private) View.GONE else View.VISIBLE
        refreshUrlText()
        backBtn.alpha = if (t.canBack) 1f else 0.35f
        fwdBtn.alpha = if (t.canFwd) 1f else 0.35f
        reloadBtn.text = if (t.loading) "✕" else "⟳"
        starBtn.text = if (t.url.isNotEmpty() && db.isBookmarked(t.url)) "♥" else "♡"
        progress.visibility = if (t.loading) View.VISIBLE else View.GONE
        progress.progress = t.progress
        applyTheme(false)
    }

    // ---------- mascot, tint, scanlines, swipe, default browser ----------

    private fun mascotSay(mood: Mood, text: String) { kuu.say(mood, text) }

    private fun kuuAction(a: String) {
        when (a) {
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

    private fun introKuu() {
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

    private fun scanDrawable(): BitmapDrawable {
        val unit = px(3).coerceAtLeast(3)
        val bmp = Bitmap.createBitmap(1, unit * 2, Bitmap.Config.ARGB_8888)
        for (y in 0 until unit) bmp.setPixel(0, y, 0x22000000)
        return BitmapDrawable(resources, bmp).apply { setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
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

    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    private fun px(dp: Int) = (dp * resources.displayMetrics.density).toInt()

    private fun pixelBox(fill: Int, stroke: Int, w: Int = 3): GradientDrawable =
        GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; setColor(fill); setStroke(px(w), stroke) }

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
        urlField.background = pixelBox(barField, ink, 2)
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

        window.statusBarColor = barColor
        window.navigationBarColor = barColor
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = barLight
            isAppearanceLightNavigationBars = barLight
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
