#!/usr/bin/env python3
"""Glitch's doctor: reads a gradle log, prints known diagnoses. Add a rule every time a new failure is learned."""
import re, sys

text = open(sys.argv[1], errors="replace").read() if len(sys.argv) > 1 else ""
errs = re.findall(r"^e: (.+)$", text, re.M)
mine = [e for e in errs if "com/kihra/browser" in e]
clean = lambda e: re.sub(r"file:///.*?/browser/", "", e)[:170]

RULES = [
    (r"Unresolved reference 'badlogic'|com/remaster/",
     "FOREIGN SOURCES: files from another project (libGDX wrestling remaster) are in the repo. CI deletes them; remove for good with git rm (see update notes)."),
    (r"requires libraries and applications that\s+depend on it to compile against",
     "AAR METADATA: a dependency wants a newer compileSdk/AGP. The check is disabled in app/build.gradle.kts; if you still see this, the disable block was lost."),
    (r"incompatible version of Kotlin",
     "KOTLIN VERSION: a dependency was built with newer Kotlin than the compiler. Bump org.jetbrains.kotlin.android in build.gradle.kts."),
    (r"Could not (resolve|find|get)",
     "DEPENDENCY: a library could not be downloaded. Check repositories in settings.gradle.kts and the GeckoView version in the log."),
    (r"Duplicate class",
     "DUPLICATE CLASS: two libraries ship the same class. Exclude one in app/build.gradle.kts."),
    (r"Manifest merger failed",
     "MANIFEST: merge conflict. Read the line after 'Manifest merger failed'."),
    (r"SDK location not found|licen[cs]e.*not been accepted",
     "ANDROID SDK: licences/SDK path problem. Check the 'Accept Android SDK licenses' step."),
    (r"OutOfMemoryError|Java heap space|GC overhead",
     "MEMORY: raise org.gradle.jvmargs in gradle.properties."),
    (r"No space left on device",
     "DISK FULL on the runner."),
    (r"AAPT: error|resource linking failed|Android resource linking",
     "RESOURCES: a layout/style/drawable is broken. Read the AAPT line."),
    (r"R8:|D8:|Execution failed for task ':app:(minify|dex|mergeDex)",
     "DEXING/R8: a library uses bytecode D8 can't handle. Try newer AGP or disable minify."),
    (r"e: .*(MediaSession|mediaSession|setMediaSessionDelegate)",
     "MEDIA API: a GeckoSession.MediaSession name/signature differs. Fix the delegate in MainActivity.attachMedia from the log lines, or remove it (Player.exe does not need it)."),
    (r"e: .*(WebExtension|webExtension|PromptDelegate|EnableSource|isBuiltIn|optionsPageUrl|allowedInPrivate)",
     "EXTENSION API: a GeckoView WebExtension name/signature differs. Fix ExtensionsActivity.kt or ExtHost.kt from the log lines (install, list, enable, disable, uninstall, setAllowedInPrivateBrowsing, metaData fields)."),
    (r"keystore|Keystore was tampered|Failed to read key",
     "SIGNING: keystore problem. Check app/kihra.jks and passwords in app/build.gradle.kts."),
]

print(f"kotlin errors: {len(errs)} total, {len(mine)} in K-web files")
for e in mine[:12]:
    print("  K-web:", clean(e))
names = sorted(set(re.findall(r"Unresolved reference '(\w+)'", "\n".join(mine))))
if names:
    print("DIAGNOSIS: GECKOVIEW/ANDROID API CHANGED. Unresolved names in K-web code:", ", ".join(names[:15]))

hits = 0
for pat, msg in RULES:
    if re.search(pat, text):
        print("DIAGNOSIS:", msg)
        hits += 1
if not text:
    print("DIAGNOSIS: no gradle log - Gradle never ran (see STEPS).")
elif "BUILD SUCCESSFUL" in text:
    print("BUILD SUCCESSFUL")
elif not hits and not names:
    print("DIAGNOSIS: no known pattern yet - read WHAT WENT WRONG; Glitch will add a rule.")
