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
    for i in sorted(set(re.findall(r"(?<!android\.)R\.id\.(\w+)", s))):
        checks += 1
        if i not in ids:
            problems.append(f"{f.name}: R.id.{i} missing from layouts")
    for l in sorted(set(re.findall(r"(?<!android\.)R\.layout\.(\w+)", s))):
        checks += 1
        if l not in layouts:
            problems.append(f"{f.name}: R.layout.{l} missing")
    checks += 2
    if s.count("{") != s.count("}"):
        problems.append(f"{f.name}: unbalanced braces")
    if s.count("(") != s.count(")"):
        problems.append(f"{f.name}: unbalanced parentheses")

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
