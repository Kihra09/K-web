# Wrestling Remaster

Kotlin + libGDX. PS1-style low-poly 3D, 2.5D camera. Original code and art only (no assets from any commercial game).
Data-oriented sim (struct-of-arrays, uniform grid, zero allocation per step), CPU-batched flat-shaded meshes on plain GLES2.

## Modes
- **Exhibition**: Singles, Tag Team, Triple Threat, Fatal 4-Way, Handicap 2v1, 6-Man Tag, Last Man Standing, Battle Royal (4-5000 wrestlers).
- **Career**: ladder to the title, then defend it. Saved to files/WrestlingRemaster/career.txt.
- **Mayhem**: free-for-all stress test (+/-100, drag to pan, pinch to zoom).
- **Editor**: wrestlers (stats, body, colors, move set, reversal, stamina, 3D preview) and moves (type, frames, damage, range, knockback, stamina cost, finisher).

## Match rules
Strikes, running attacks, grapples with reversals (tap GRAB right as you are grabbed), submissions (mash to escape), pinfalls with a referee 3-count
and kick-outs (mash to kick out), stamina, momentum and finishers, 10-count KO, over-the-top-rope eliminations in royals.

## Controls
Left side = floating stick. HIT strike (far away = running attack). GRAB grapple; on a downed foe = pin (hold RUN + GRAB = submission). TAUNT/FINISH (momentum bar full). RUN sprints.

## Signing
    keytool -genkeypair -v -keystore release.jks -alias wr -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks     # -> secret KEYSTORE_B64
Secrets: KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD (otherwise debug-signed).

## Roadmap
Tag legal-man rules, ropes/corner/turnbuckle moves, weapons, cages and ladders, entrances, injuries, crowd heat, titles/booking, move pose-timeline editor, multiplayer.
