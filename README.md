# Wrestling Remaster

Kotlin + libGDX. PS1-style low-poly 3D, 2.5D camera. Data-oriented sim (struct-of-arrays, uniform grid, no allocation per step),
CPU-batched flat-shaded meshes on plain GLES2 (runs on any device). No original game code or assets included; all art is procedural.

## In the app
- Drag = pan, pinch = zoom. EDIT = editor. +/-100 = wrestler count. LOOK cycles 240p/360p/480p/HD.
- Editor: WRESTLERS (stats, height/build, 4 color slots, move set, live 3D preview) and MOVES (frame data, damage, range, knockback). NEW/DUP/DEL, SAVE writes JSON to Android/data/com.remaster.wrestling/files/WrestlingRemaster/data/.

## Signing (updates install over each other)
    keytool -genkeypair -v -keystore release.jks -alias wr -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks     # -> repo secret KEYSTORE_B64
Secrets: KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD. Without them the APK is debug-signed. Back up release.jks.

## Roadmap
Match rules (grapples, pins, ropes, stamina, referee) > move timeline editor with poses > entrances/rosters/match-type editor > career mode.
