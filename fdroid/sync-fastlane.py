#!/usr/bin/env python3
"""Generate fastlane/metadata/android/ (read by F-Droid) from the Play listing.

Source of truth stays in app/src/main/play/ (Gradle Play Publisher layout) and
store/screenshots/out/. Run this after editing the Play listing or release
notes, and commit the result:

    python3 fdroid/sync-fastlane.py          # rewrite fastlane/
    python3 fdroid/sync-fastlane.py --check  # exit 1 if fastlane/ is stale (CI)

Mapping (GPP -> fastlane):
  listings/<loc>/title.txt                 -> <loc>/title.txt
  listings/<loc>/short-description.txt     -> <loc>/short_description.txt
  listings/<loc>/full-description.txt      -> <loc>/full_description.txt
  release-notes/<loc>/production.txt       -> <loc>/changelogs/<versionCode>.txt
  listings/en-US/graphics/icon/1.png       -> en-US/images/icon.png
  listings/en-US/graphics/feature-graphic/1.png -> en-US/images/featureGraphic.png
  store/screenshots/out/N.png              -> en-US/images/phoneScreenshots/N.png

Only the release notes of the current versionCode are written; changelogs of
earlier versions already in fastlane/ are kept, so F-Droid shows history.
"""
import filecmp
import re
import shutil
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAY = ROOT / "app" / "src" / "main" / "play"
SCREENSHOTS = ROOT / "store" / "screenshots" / "out"
OUT = ROOT / "fastlane" / "metadata" / "android"
GRADLE = ROOT / "app" / "build.gradle.kts"

TEXT_FILES = {
    "title.txt": "title.txt",
    "short-description.txt": "short_description.txt",
    "full-description.txt": "full_description.txt",
}


def version_code() -> int:
    m = re.search(r"versionCode\s*=\s*(\d+)", GRADLE.read_text(encoding="utf-8"))
    if not m:
        sys.exit("versionCode not found in app/build.gradle.kts")
    return int(m.group(1))


def build(dest: Path) -> None:
    code = version_code()
    # Keep previously generated changelogs (history for older versions).
    if OUT.exists():
        shutil.copytree(OUT, dest, dirs_exist_ok=True)
    for loc_dir in sorted((PLAY / "listings").iterdir()):
        if not loc_dir.is_dir():
            continue
        target = dest / loc_dir.name
        target.mkdir(parents=True, exist_ok=True)
        for src_name, dst_name in TEXT_FILES.items():
            src = loc_dir / src_name
            if src.exists():
                text = src.read_text(encoding="utf-8").strip() + "\n"
                (target / dst_name).write_text(text, encoding="utf-8")
    for notes in sorted((PLAY / "release-notes").glob("*/production.txt")):
        target = dest / notes.parent.name / "changelogs"
        target.mkdir(parents=True, exist_ok=True)
        text = notes.read_text(encoding="utf-8").strip() + "\n"
        (target / f"{code}.txt").write_text(text, encoding="utf-8")

    images = dest / "en-US" / "images"
    images.mkdir(parents=True, exist_ok=True)
    graphics = PLAY / "listings" / "en-US" / "graphics"
    for src, name in ((graphics / "icon" / "1.png", "icon.png"),
                      (graphics / "feature-graphic" / "1.png", "featureGraphic.png")):
        if src.exists():
            shutil.copyfile(src, images / name)
    phone = images / "phoneScreenshots"
    if phone.exists():
        shutil.rmtree(phone)
    phone.mkdir()
    for shot in sorted(SCREENSHOTS.glob("*.png")):
        shutil.copyfile(shot, phone / shot.name)


def same_tree(a: Path, b: Path) -> bool:
    if not a.exists() or not b.exists():
        return a.exists() == b.exists()
    cmp = filecmp.dircmp(a, b)
    if cmp.left_only or cmp.right_only or cmp.funny_files:
        return False
    _, mismatch, errors = filecmp.cmpfiles(a, b, cmp.common_files, shallow=False)
    if mismatch or errors:
        return False
    return all(same_tree(a / d, b / d) for d in cmp.common_dirs)


def main() -> None:
    check = "--check" in sys.argv[1:]
    with tempfile.TemporaryDirectory() as tmp:
        fresh = Path(tmp) / "android"
        build(fresh)
        if check:
            if not same_tree(fresh, OUT):
                sys.exit("fastlane/metadata/android is out of date; "
                         "run python3 fdroid/sync-fastlane.py and commit.")
            print("fastlane metadata is up to date.")
            return
        if OUT.exists():
            shutil.rmtree(OUT)
        shutil.copytree(fresh, OUT)
        print(f"Wrote {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
