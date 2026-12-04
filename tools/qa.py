#!/usr/bin/env python3
"""Pixel's static QA: catches broken references before Gradle does."""
import re, sys, pathlib

root = pathlib.Path(__file__).resolve().parent.parent
app = root / "app/src/main"
kt = list((app / "java").rglob("*.kt"))
ids, layouts = set(), set()
for f in (app / "res/layout").glob("*.xml"):
    layouts.add(f.stem)
    ids |= set(re.findall(r"@\+id/(\w+)", f.read_text(encoding="utf-8")))

problems, checks = [], 0
for f in kt:
    s = f.read_text(encoding="utf-8")
    code = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', s)
    for i in sorted(set(re.findall(r"(?<!android\.)R\.id\.(\w+)", s))):
        checks += 1
        if i not in ids:
            problems.append(f"{f.name}: R.id.{i} missing from layouts")
    for l in sorted(set(re.findall(r"(?<!android\.)R\.layout\.(\w+)", s))):
        checks += 1
        if l not in layouts:
            problems.append(f"{f.name}: R.layout.{l} missing")
    checks += 2
    if code.count("{") != code.count("}"):
        problems.append(f"{f.name}: unbalanced braces")
    if code.count("(") != code.count(")"):
        problems.append(f"{f.name}: unbalanced parentheses")

# resource references (drawables, fonts, colors, styles, mipmaps)
res = app / "res"
drawables, mipmaps = set(), set()
for dd in res.glob("drawable*"):
    drawables |= {f.stem for f in dd.glob("*")}
for dd in res.glob("mipmap*"):
    mipmaps |= {f.stem for f in dd.glob("*")}
fonts = {f.stem for f in (res / "font").glob("*")} if (res / "font").exists() else set()
xmls = {f.stem for f in (res / "xml").glob("*")} if (res / "xml").exists() else set()
strings = set(re.findall(r'<string name="(\w+)"', (res / "values/strings.xml").read_text(encoding="utf-8"))) if (res / "values/strings.xml").exists() else set()
colors = set(re.findall(r'<color name="(\w+)"', (res / "values/colors.xml").read_text(encoding="utf-8")))
styles = set(re.findall(r'<style name="([\w.]+)"', (res / "values/styles.xml").read_text(encoding="utf-8")))
for f in list(res.rglob("*.xml")) + [app / "AndroidManifest.xml"]:
    t = f.read_text(encoding="utf-8")
    for kind, known in (("drawable", drawables), ("font", fonts), ("color", colors), ("style", styles), ("mipmap", mipmaps), ("xml", xmls), ("string", strings)):
        for n in set(re.findall(r"@" + kind + r"/([\w.]+)", t)):
            checks += 1
            if n not in known:
                problems.append(f"{f.name}: @{kind}/{n} missing")
raws = {f.stem for f in (res / "raw").glob("*")} if (res / "raw").exists() else set()
for f in kt:
    for n in set(re.findall(r"(?<!android\.)R\.raw\.(\w+)", f.read_text(encoding="utf-8"))):
        checks += 1
        if n not in raws:
            problems.append(f"{f.name}: R.raw.{n} missing")
for f in kt:
    for n in set(re.findall(r"(?<!android\.)R\.drawable\.(\w+)", f.read_text(encoding="utf-8"))):
        checks += 1
        if n not in drawables:
            problems.append(f"{f.name}: R.drawable.{n} missing")

manifest = (app / "AndroidManifest.xml").read_text(encoding="utf-8")
for a in re.findall(r'android:name="\.(\w+)"', manifest):
    checks += 1
    if not any(f.stem == a for f in kt):
        problems.append(f"manifest activity .{a} has no .kt file")

checks += 1
for f in (root / "app/src").rglob("*"):
    if f.suffix in (".kt", ".java") and "com/kihra/browser" not in f.as_posix():
        problems.append(f"foreign source file: {f.relative_to(root)}")

checks += 1
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
if "kotlinOptions" in gradle:
    problems.append("app/build.gradle.kts uses removed kotlinOptions DSL")

checks += 1
if not (root / "app/kihra.jks").exists():
    problems.append("app/kihra.jks missing (CI will generate a new key)")

print(f"Pixel QA: {checks} checks, {len(problems)} problems")
for p in problems:
    print("  FAIL", p)
if not problems:
    print("  all clear")
sys.exit(1 if problems else 0)
