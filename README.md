# K-web (GeckoView + Kotlin, arm64-v8a)

1. Create a GitHub repo, push this folder to `main` (keep the hidden `.github` folder).
2. Actions tab -> "Build APK" runs automatically (or Run workflow).
3. Download the `K-web-arm64` artifact -> `K-web-release.apk`.

Latest GeckoView release is resolved by the workflow; uBlock Origin is bundled for ad blocking.
Signing key `app/kihra.jks` is fixed so updates install over old builds. Swap it for your own if you publish.
If the build fails, send the red error lines from the log to Glitch.
