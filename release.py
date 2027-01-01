#!/usr/bin/env python3
"""Builds the release APK, copies it to Huecast.apk and writes update.json, which installed apps read on main to offer it."""
import ast
import hashlib
import json
import re
import shutil
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parent
gradle = (root / "app/build.gradle.kts").read_text()
code = int(re.search(r"versionCode = (\d+)", gradle)[1])
name = re.search(r'versionName = "([^"]+)"', gradle)[1]
changelog = (root / "app/src/main/java/app/huecast/domain/Changelog.kt").read_text()
newest = re.search(r'Release\("([^"]+)", "[^"]+", listOf\((.*?)\)\),\n', changelog, re.S)
assert newest[1] == name, f"Changelog.kt starts with {newest[1]}, not {name}"
changes = [ast.literal_eval(text) for text in re.findall(r'"(?:[^"\\]|\\.)*"', newest[2])]

subprocess.run(["./gradlew", "--console=plain", "-q", "assembleRelease"], cwd=root, check=True)
apk = root / "Huecast.apk"
shutil.copy(root / "app/build/outputs/apk/release/app-release.apk", apk)
data = apk.read_bytes()
update = {"versionCode": code, "versionName": name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "changes": changes}
(root / "update.json").write_text(json.dumps(update, indent=2, ensure_ascii=False) + "\n")
print(f"Huecast {name} ({code}), {len(data)} bytes")
