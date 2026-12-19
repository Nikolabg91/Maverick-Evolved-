#!/usr/bin/env python3
"""Stitches the Paparazzi tiles (r0c0, r0c1, r1c0, r1c1) into screenshots/<screen>.png (1920x1080).

Usage (from the project root):
    ./gradlew recordPaparazziDebug --no-daemon && python3 tools/stitch_screenshots.py
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/test/snapshots/images"
OUT = ROOT / "screenshots"
NAMES = {
    "evoLive": "01_tv_uzivo",
    "evoChannels": "02_tv_kanali",
    "evoMovies": "03_filmovi",
    "evoNetflix": "04_filmovi_netflix",
    "evoSeries": "05_serije",
    "evoTube": "06_tube",
    "evoLinksMovie": "07_linkovi_film",
    "evoLinksSeries": "08_linkovi_serija",
    "evoTvProfile": "09_profil_tv",
    "evoDock": "10_dock_levo",
    "evoSearch": "12_pretraga",
    "evoSettingsLauncher": "09b_podesavanja_launcher",
    "evoDockNeon": "11_dock_neon",
    "evoNeon": "11b_tema_neon",
    "evoSettings": "09c_podesavanja",
    "evoSettingsTheme": "09d_podesavanja_tema",
    "evoSettingsClock": "09e_podesavanja_sat",
    "evoSettingsDock": "09f_podesavanja_dock",
    "evoSettingsCinema": "09g_podesavanja_filmovi",
    "search": "13_search",
    "music": "14_music",
    "musicSources": "15_music_app_picker",
    "settings": "16_settings",
    "settingsGeneral": "18_settings_general_launcher",
    "settingsSound": "19_settings_sound",
    "settingsUpdate": "20_settings_update",
    "updateDialog": "21_update_dialog",
    "settingsAppearance": "22_settings_appearance",
    "settingsClock": "33_settings_clock",
    "homeSetupDialog": "34_home_setup_prompt",
    "settingsDebug": "35_settings_diagnostics",
    "settingsNeon": "38_settings_neon",
    "settingsApps": "23_settings_apps",
    "settingsAppsLock": "24_settings_app_lock",
    "settingsProfile": "25_settings_profiles",
    "pinDialog": "26_pin",
    "appPicker": "27_tv_app_picker",
    "remoteQr": "28_remote_qr",
}

tiles = defaultdict(dict)
for f in SRC.glob("*_ScreenshotTest_*_r?c?.png"):
    m = re.search(r"_ScreenshotTest_(\w+?)_r(\d)c(\d)\.png$", f.name)
    if m:
        tiles[m.group(1)][(int(m.group(2)), int(m.group(3)))] = f

if not tiles:
    sys.exit(f"No tiles in {SRC}")

def save(img, out):
    """Writes only when the picture changed (no git churn from re-encoding the same pixels)."""
    if out.exists():
        old = Image.open(out).convert("RGB")
        if old.size == img.size and old.tobytes() == img.tobytes():
            return False
    img.save(out)
    return True


OUT.mkdir(exist_ok=True)
for test, parts in sorted(tiles.items()):
    w, h = Image.open(parts[(0, 0)]).size
    canvas = Image.new("RGB", (w * 2, h * 2))
    for (r, c), path in parts.items():
        canvas.paste(Image.open(path).convert("RGB"), (c * w, r * h))
    out = OUT / f"{NAMES.get(test, test)}.png"
    if save(canvas, out):
        print(out.relative_to(ROOT), canvas.size)
