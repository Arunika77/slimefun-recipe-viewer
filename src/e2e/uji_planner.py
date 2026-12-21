"""[e2e-planner] Uji layar Planner di klien sungguhan, tanpa server: py -3.14 -I src/e2e/uji_planner.py [hud] [versi mc]

"hud" menguji kartu resep di HUD. Foto tersimpan di run/e2e-planner/screenshots atau run/e2e-hud/screenshots.
Kedua mode dan uji_automake.py boleh berjalan bersamaan: foldernya terpisah dan port-nya tidak dipakai server.
"""
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
args = sys.argv[1:]
mode = "hud" if "hud" in args else "planner"
args = [a for a in args if a != "hud"]
run = ROOT / "run" / f"e2e-{mode}"
world = run / "saves" / "uji-planner"
run.mkdir(parents=True, exist_ok=True)
if not (run / "options.txt").exists():
    (run / "options.txt").write_text(
        "onboardAccessibility:false\nskipMultiplayerWarning:true\nsoundCategory_master:0.0\n"
        "renderDistance:4\nmaxFps:60\ntutorialStep:none\nguiScale:2\npauseOnLostFocus:false\n", encoding="utf8")
for f in (run / "screenshots").glob(mode + "_*.png"):
    f.unlink()
mc = [f"-Pmc={args[0]}"] if args else []
env = dict(os.environ, SFR_E2E=mode, SFR_E2E_DIR=f"run/e2e-{mode}", SFR_E2E_PORT="25597" if mode == "hud" else "25598",
           JAVA_HOME=r"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot")
log = run / "uji-planner.log"
shutil.rmtree(world, ignore_errors=True)
try:
    with open(log, "w", encoding="utf8") as f:
        p = subprocess.Popen([str(ROOT / "gradlew.bat"), "runE2e", *mc, "--console=plain"], cwd=ROOT, env=env,
                             stdout=f, stderr=subprocess.STDOUT)
        t0 = time.time()
        while p.poll() is None and time.time() - t0 < 240:
            time.sleep(1)
        if p.poll() is None:
            subprocess.run(["taskkill", "/PID", str(p.pid), "/T", "/F"], capture_output=True)
finally:
    shutil.rmtree(world, ignore_errors=True)
text = log.read_text(encoding="utf8", errors="replace")
for line in text.splitlines():
    if re.search(r"\[e2e\]|BUILD FAILED|error:", line):
        print(line[:400])
sys.exit(0 if re.search(r"HASIL pass=\d+ fail=0", text) else 1)
