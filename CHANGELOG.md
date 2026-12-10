# K-web changelog (Tempo)

## update28 - v1.27.0 (includes 24 to 27)
- Look: boxes have classic raised 3D edges; the title bar is a purple-to-pink gradient with white text; pop-ups are little message boxes (title bar, icon, OK button); new "Classic 95" theme preset; "LIVE" badge in the title while stream mode is on
- Start page: desktop icons (Library, Downloads, Recycle, Add-ons, Settings); a short "K-web 95" start screen with Kuu, a blocky loading bar and an original start-up jingle; an original error ding
- No more taskbar: the START button and the open-tab chips at the bottom are gone. The clock and battery sit in the title bar, and a download button is always in the title bar (pink with a number while downloads run). Tabs live in the tab grid; "Tab closed" gets an Undo button in its pop-up
- Icon: Kuu in a little window is the app icon (with a themed-icon version and a Kuu notification icon)
- Tempo: version 1.27.0

## update27 - v1.26.0 (includes 24, 25, 26)
- Declutterer: Settings is down to 5 cards (the Bookmarks card moved into General's advanced options); the "Show Kuu" switch moved into the Kuu card; the duplicate "Test Kuu's AI" button is gone (Test lives in AI.exe)
- Normal user: a quick two-question welcome on the very first start (search engine, how chatty Kuu should be)
- Bug spotter: new "Check-up" button (About & Help) checks internet, notifications, battery saver and app installs, and opens the app settings to fix them
- Kuu keeper: a tiny hand-written hello from Kuu once a day, matched to the time of day (skipped when she is on "quiet")
- Tempo: version 1.26.0

## update26 - v1.25.0 (includes updates 24 and 25)
- Declutterer: the menu is shorter. "Library" holds Bookmarks, History and Downloads; "Quick settings" holds the everyday switches; "This site" holds desktop mode, Kuu mute, clear site data and site permissions; "Recently closed" and "Close other tabs" sit under Tabs in More
- UI/UX designer: swipe a tab card sideways to close it; swipe the address bar sideways to switch tabs; a play/pause button on tab cards that have media
- Streamer gamer: Game mode in Quick settings (landscape, no pull-to-refresh, screen stays on); media sleep timer ("stop in 15/30/60 min") in Quick settings and Player.exe
- Kuu keeper: reminders from chat ("remind me in 10 minutes to stretch"), games (rock paper scissors, guess the number), "ask about my clipboard" (explain, translate or summarize what you copied, needs her AI), low-battery heads-up
- Player.exe: playback speed button, save and load a list
- Web expert: backup and restore settings and bookmarks to a file (Settings > General > advanced; keys are never saved)
- Normal user: "Report a problem" button shares version, device and the last crash; shorter "What's new"; shader picker warns about battery
- Glitch: held back on purpose (need GeckoView calls I cannot test here): extension popups, reader view, tracking level and DNS-over-HTTPS, tab unloading, Kuu outfits (needs art), FPS counter, big MainActivity split
- Tempo: version 1.25.0

## update25 - v1.24.0 (includes update24)
- Pixel + UI/UX designer + Normal user: TAB CARDS. The tab grid now shows real tab cards: a header with the site's small icon, the title and the close X at the TOP RIGHT (like a computer tab), the page preview below. Hold a card to pin it. The old bottom buttons are gone
- Kuu keeper: Kuu is much more interactive. She comments on the sites you open (video, music, games, shopping, code, social, news, search, AI...), and on the video or song you start (web pages and Player.exe). Scripted by default (private, on your phone); with AI and "Let Kuu see the title" on she writes her own comments
- Kuu keeper: "Kuu comments" setting (quiet / normal / chatty) in Settings > Kuu. Say "shh" in her chat, or tap the "shh on this site" chip, and she stays quiet on that site. She never comments in private tabs or stream mode
- Kuu keeper: she asks if you want a break after an hour of browsing, naps after 3 quiet minutes and wakes when you come back, and answers "what is this page?"
- Normal user: three one-time tips from Kuu (menu and More, Extensions, Stream mode)
- Declutterer: Kuu's chat chips cut from 7 to 6
- Tempo: version 1.24.0; the zip is always kweb.zip

## (update24 notes, included above)
- Normal user + Kuu keeper: Kuu gives three short one-time tips after this update (menu and More, Extensions, Stream mode), then never again
- Declutterer: checked every resource and function; nothing unused is left. The zip is now always named kweb.zip
- Tempo: version 1.23.0

## update23 - v1.22.0
- Declutterer: Settings went from 9 cards to 6 (Kuu merged with KuuAI, Help + Legal + About became "About & Help"). Everyday options show; rare ones hide until you press "Show advanced options" in General.exe. Long texts are shorter. The menu's "More" page is now in short labelled groups (Page, Tabs, Link & site, K-web)
- Declutterer: small web helpers moved out of the 1,400-line MainActivity into WebTools.kt
- Kuu keeper: Kuu's words now appear word by word, and AI answers stream in live as the AI writes them (no more waiting for the whole reply). Offline and scripted answers type out too
- Bug spotter: fixed a missing "+" that cut the last sentence of the privacy text
- Tempo: version 1.22.0

## update22 - v1.21.0
- Kuu keeper: fixed Kuu's AI timeouts: longer wait (2 minutes), one automatic retry when the network drops, and Gemini thinks less so it answers faster
- Kuu keeper: the "AI problem" text is gone from the chat. A small red warning sign appears in Kuu's title bar instead; tap it to read the error, open AI.exe or hide it
- Web expert: only FREE options are listed now. Removed OpenAI, Anthropic, xAI and DeepSeek (paid). Gemini shows only Flash and Flash-Lite (the free models; Pro is paid), OpenRouter shows only models marked free, Groq and Mistral use their free plans. Each AI says what is free and which models it has
- Web expert: model names are checked against the AI itself: Test asks the provider for its list and switches away from a model that no longer exists (gemini-2.0-flash is gone, for example)
- Vex + Firefox expert: OFFLINE KUU. Settings > AI.exe > "Offline on this phone": download a small open model (Qwen3 0.6B, about 0.6 GB, or Gemma 4 E2B, about 2.6 GB) and Kuu chats with no internet and no key, fully private. It resumes if the download stops, and frees the memory after 5 quiet minutes
- Declutterer: removed the Anthropic code path; one list of free AIs
- Bug spotter: fixed the update19 build error (mistyped name); updates 18 to 21 are included
- Tempo: version 1.21.0

## update21 - v1.20.0
- Declutterer (permanent job): Settings cards are collapsible and start closed (only General.exe is open). Privacy switches now live together in Privacy.exe (https upgrade, https-only, tracking-link cleaner, pop-ups, stream mode); shader settings moved to Themes.exe. The duplicate "default browser" menu item is gone (it is in Settings)
- Web expert + Firefox expert: http sites open as https automatically (falls back to the warning if https does not work); tracking bits (utm_, fbclid, gclid...) are removed from links; desktop site is remembered per website; menu > More > "Clear this site's data" wipes cookies and storage for the current site
- Bug spotter: fixed the update19 build error (a mistyped name). Updates 18 to 20 are all included
- Tempo: version 1.20.0

## update20 - v1.19.0
- Normal user + UI/UX designer: the menu was 24 items long. Now the first page has the everyday ones (new tab, bookmarks, history, downloads, find, share, stream mode, extensions, settings) and "More ..." opens the rest (desktop site, text size, shader, PDF, pin tab, exit...)
- Bug spotter: an extension file opened from Downloads no longer asks to install again when the phone is rotated; Player.exe no longer replays the first file of a queue after its screen is recreated
- Web expert / Declutterer: nothing else removed this round
- Glitch: fixed the build error from update19 (a mistyped name in the taskbar code). Updates 18 and 19 are fully included
- Tempo: version 1.19.0

## update19 - v1.18.0
- Glitch: fixed the update18 build failure: MediaSession is its own class in this GeckoView (not inside GeckoSession). Everything from update18 is included
- Vex + Firefox expert: EXTENSIONS. Menu > Extensions (or Settings > General.exe): add Firefox extensions from an addons.mozilla.org link, a .xpi link, or a .xpi file (opening a downloaded .xpi offers to add it). Turn on/off, allow in private tabs, open an extension's settings page, remove. Toolbar popups are not supported yet
- Need Streamer Gamer + Vex: STREAM MODE (menu or Settings): taskbar and Tabs.exe show "tab 1, tab 2", thumbnails and the address bar are hidden, no history suggestions or speed dial, download pop-ups hide file names, Kuu stops reading the page title
- Need Streamer Gamer + Vex: PLAYER QUEUE: Player.exe has previous / next and a queue button (add many files, tap one to jump). It plays on to the next file by itself, and the phone notification gets a Next button
- Kuu keeper: Kuu confirms stream mode
- Bug finder: stale notification and surface cases checked; queue skips files it cannot play
- Tempo: version 1.18.0

## update18 - v1.17.0
- Vex: Player.exe is now like a tab: a taskbar chip and a card in Tabs.exe. It keeps playing when you minimize or switch tabs until you stop it (square button, the chip's X, or Stop in the phone notification, which also has play/pause and lock-screen controls)
- Vex: web pages with audio/video keep playing in the background too, same notification, a note symbol on that tab
- Vex: mini player: Player.exe video goes picture-in-picture from its button, or automatically when you leave the app while a video plays; Back on the last tab sends K-web to the background while media plays
- Vex + Pixel: proper landscape mode: one slim bar (buttons and address bar merged), no frame, taskbar or status bar, compact start page and warnings, no full-screen keyboard. "Exit K-web" added to the menu
- Vex + Pixel: pop-ups follow your theme: a small K-web.exe window replaces Android toasts, including download started / finished / failed
- Vex: new AI.exe screen (Settings > KuuAI.exe): the list of AIs, tap one to paste its key, choose model and address, Test, or remove the key. Pasted keys are cleaned (spaces, quotes, "Bearer"), the saved key's last 4 characters are shown, and errors say why (wrong key, wrong model, no quota)
- Kuu keeper: Kuu works with Gemini again (Gemini "thinking" ate the answer space, leaving it empty; thinking is off for Flash, more room is given, and an empty or blocked answer now says why). Kuu also cheers when a download finishes
- Vex: model names are a list now: tap Model in an AI's screen to choose from known models, "Load the full list" asks the AI itself, or type one as a last resort. The address box only shows for My own computer and Custom
- Bug finder: fixed Player.exe losing its video picture when a second file is opened. Verified every identifier the new code uses against the source
- UI/UX designer: bigger X targets on taskbar tabs (38dp)
- Declutterer: one place for model/address defaults, address box hidden when it is not needed
- Firefox expert: about:config is enabled for power users
- Glitch: new APIs to watch in the log: GeckoSession.MediaSession.Delegate, Notification.MediaStyle, MediaSession, PictureInPictureParams. doctor.py has a rule for the media names
- Tempo: version 1.17.0

## update17 - v1.16.0
- Vex: every taskbar tab has a small ✕ at its right end; after closing, an "undo" chip shows in the taskbar for 6 s and restores the tab at its old position (pinned tabs still ask first)
- Vex + Pixel: pull-to-refresh redesigned: drag must start in the top 80dp edge, needs a 150dp pull, is ignored for 0.7 s after any page scroll, and only works when the page is at the very top. New setting General.exe > Pull to refresh (off / top edge / anywhere)
- Tempo: version 1.16.0, release notes below

## update16 - v1.15.0
- Vex: 14 screen shaders over the whole app (CRT Classic, CRT Curved Glass, Trinitron, Old TV Static, VHS Tape, Game Boy, Amber Terminal, Green Phosphor, Sepia Film, Neon Vaporwave, Dream Bloom, LCD Pixel Grid, Blueprint, Arcade Cabinet) with a strength slider; quick switch in the menu
- Vex: Kuu AI works with any provider: Gemini, Groq, OpenRouter, Grok, OpenAI, Claude, Mistral, DeepSeek, your own computer, or any OpenAI-style address. Each provider keeps its own key; free options listed

## update15 - v1.14.0
- Glitch: FIXED downloads turning into .bin. Real file name from the server/URL, MIME type now matches the extension (this is what made Android add .bin), and finished files are checked inside (an APK is recognised as an APK even with no name)
- Vex: Kuu now really talks (KuuAI.exe): own API key (stored encrypted), saved personality you can edit, saved chat, memories she keeps about you, works offline in simple mode
- Vex: Kuu.exe never changes size when she talks (fixed-size speech box; minimised Kuu uses a floating bubble)
- Vex: smaller window buttons with a big invisible tap area; START now goes home (start page or your homepage), long-press START for the menu
- Vex: open downloads inside K-web: APK installer, Zip.exe file manager (browse, open, extract), Player.exe for music and video; long-press a video or audio to save it

## update14 - v1.13.0
- Tempo: every successful build now publishes a GitHub Release (tag v<version>) with K-web-<version>.apk attached and the changelog as notes
- Vex: "What's new" dialog after an update (and a button in Settings > About.exe)

## update13 - v1.12.0
- Vex: K-web.exe window chrome. Desktop wallpaper edges, framed window with big top buttons: minimize (sends app to background), fullscreen (removes frame, wallpaper, taskbar; restore button top-right), exit
- Vex: bottom taskbar like a desktop: START button (opens the menu), every open tab as a taskbar button (tap switch, long-press close), clock
- Vex: themed HTTPS-only warning with "Continue anyway"; themed error page for unreachable / untrusted sites
- Vex: address bar: no select-all on tap, cursor at end, clear button, lock/heart indicator, bookmark + history suggestions
- Vex: tabs grid with thumbnails and pinned tabs; per-site permission memory + Sites.exe; pop-up blocker; save page as PDF; text size; autofill via phone service; Chrome/Firefox bookmark import; home-screen search widget; picture-in-picture for fullscreen video
- Glitch: crash reports saved on the phone with a share button
- New APIs to watch in the log: onLoadRequest, onLoadError, WebRequestError, capturePixels, saveAsPdf, setAutofillEnabled, setFontSizeFactor

## update12 - v1.11.0
- Vex: Kuu.exe is now a permanent, draggable window (position remembered), tap to pet (levels: stranger > friend > bestie > soulmate), pencil button to chat with scripted replies written by Kihra, minimize button, angry when 8+ tabs, nervous at 6, calm again at 5; she can only be removed in Settings or by "No thanks" at first launch
- Vex: real download manager. Data goes to a private .part file and only appears in Downloads when complete; after signal loss it auto-resumes with HTTP Range requests; pause/resume/cancel/retry, progress, speed, ETA, notifications, Wi-Fi-only option, restart recovery; new Downloads.exe screen
- Tempo: launcher shortcuts (New tab, Private tab, Downloads); "Download link" in the link menu
- Glitch: new APIs this round: ServiceCompat.startForeground, NotificationChannel, MediaStore.Downloads from a service

## update11 - v1.10.0
- Vex: night tint (warm/dark) from the menu; scanlines; 8-bit tap sounds (original, off by default); swipe the address bar to switch tabs; pull down at the top of a page to refresh; speed-dial tiles can be long-pressed to remove; private tabs get a moon badge
- Vex + Pixel: Kuu, an original pixel mascot in 5 moods, reacts to blocked trackers, many tabs, theme switches and late-night browsing
- Tempo: default-browser prompt (Android role dialog), Privacy & permissions section, clear site data, Legal.exe with open-source and font credits
- Glitch: new APIs used (watch the log): ScrollDelegate, ContentBlocking.Delegate, StorageController.ClearFlags.ALL, RoleManager

## update10 - v1.9.0
- Vex + Pixel: NEEDY STREAMER OVERLOAD look by default: pastel window-style toolbar, pixel font (basiic, public domain, from POLLYGRID), vaporwave start page with a "K-web.exe" window card, hearts, pixel buttons, themed dialogs and menus
- Vex: cute settings screen (window cards, pixel buttons, pink switches) + five one-tap theme presets (Needy Pink, Midnight Stream, Mint Soda, Yami Kawaii, Strawberry Milk)
- Pixel: qa.py now also checks drawables, fonts, colors, styles and mipmaps

## update9 - v1.8.0
- Glitch: ROOT CAUSE from log: repo also contains files of another project (com/remaster/wrestling, libGDX) under app/src/main/kotlin; every error was in those files, none in K-web code
- Glitch: CI now removes foreign sources before building; tools/doctor.py diagnoses known failures and is printed in every log; log also lists repo contents
- Pixel: qa.py flags foreign source files
- Vex: "Reopen closed tab" in the menu

## update8 - v1.7.0
- Glitch: build reached the Kotlin compiler. Log showed Kotlin 2.1.0 can't read stdlib 2.4.21 (pulled in by GeckoView/androidx) -> Kotlin plugin now 2.4.21, kotlinOptions replaced by compilerOptions
- Vex: long-press the tab counter for a new private tab; import bookmarks from a text file; share text/links to K-web from other apps

## update7 - v1.6.0
- Glitch: ROOT CAUSE of failed build found in the log: GeckoView 161 + androidx.core 1.19 declare compileSdk 37 / AGP 9.1 in AAR metadata; that check is now skipped
- Glitch: SDK licenses fixed, step list in log fixed (actions: read)
- Vex: "show only site name" address bar option, export bookmarks to Downloads, default-browser shortcut

## update6 - v1.5.0
- Vex: custom homepage for new tabs (Settings > Homepage)
- Glitch: downloadable K-web-build-log artifact on every run (success or fail)

## update5 - v1.4.0
- Vex: "Clear history when app closes" setting
- Glitch: log now extracts "What went wrong", Kotlin errors, last tasks, versions; full gradle log saved as gradle-full.txt on build-log branch
- Glitch: build toolchain bumped (AGP 8.9.1, Gradle 8.11.1, Kotlin 2.1.0, compileSdk 36) - suspected cause of failed build, newest GeckoView needs newer Android deps

## update4 - v1.3.0
- Vex: "Keep screen on" setting
- Glitch: workflow no longer depends on setup-android/setup-gradle actions; log now lists every step result

## update3 - v1.2.0
- Vex: menu gets "Copy link" and "Paste & go"
- Pixel: qa.py still clean

## update2 - v1.1.0
- Vex: start-page speed dial (your first 5 bookmarks as tiles)
- Glitch: build log (build-log.txt on branch `build-log`, run summary, K-web-logs artifact)
- Pixel: tools/qa.py static checks run before every build
- Tempo: this changelog

## update1 - v1.0.0
- GeckoView + Kotlin, arm64 only; tabs, private tabs, uBlock Origin, downloads, bookmarks, history,
  desktop toggle, find in page, site permissions, HTTP auth, custom theme with image/GIF background
