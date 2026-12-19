#!/usr/bin/env python3
"""Regenerates app/src/main/baseline-prof.txt: one rule per launcher class (all methods hot + startup).

Run after adding/removing classes:
    ./gradlew :app:assembleRelease --no-daemon && python3 tools/gen_baseline_profile.py && ./gradlew :app:assembleRelease --no-daemon
R8 renames the classes and rewrites these rules (class wildcards would not survive R8);
ProfileInstaller then AOT-compiles the launcher code after install, so the first start doesn't wait for the JIT.
"""
import os

ROOT = 'app/build/tmp/kotlin-classes/release'
OUT = 'app/src/main/baseline-prof.txt'
HEADER = """# Baseline profile (Maverick): ceo kod launchera se AOT kompajlira posle instalacije (ProfileInstaller),
# pa prvo otvaranje i prvi prelazi izmedju ekrana ne cekaju JIT. Biblioteke (Compose, Coil...) donose svoje profile.
# Generise tools/gen_baseline_profile.py (spisak klasa iz kotlin-classes/release; R8 ih preimenuje i prepise pravila).
"""

classes = sorted(
    os.path.relpath(os.path.join(dp, f), ROOT)[:-6]
    for dp, _, fs in os.walk(ROOT) for f in fs if f.endswith('.class')
)
if not classes:
    raise SystemExit(f'No classes in {ROOT}: build the release first')
with open(OUT, 'w') as o:
    o.write(HEADER)
    for c in classes:
        o.write(f'HSPL{c};->**(**)**\nL{c};\n')
print(f'{len(classes)} classes -> {OUT}')
