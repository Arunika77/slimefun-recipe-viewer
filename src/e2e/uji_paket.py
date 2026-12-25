"""[e2e-paket] Uji tekstur resource pack di klien sungguhan, tanpa server.

    py -3.14 -I src/e2e/uji_paket.py <Slimefun-ResourcePack.zip dari xMikux> <zip To Infinity> [versi mc]

Pack disalin ke run/e2e/resourcepacks dengan nama tetap, klien memuatnya bergantian, lalu salinannya dihapus.
SFR_SODIUM=<jar Sodium> ikut memasang Sodium, seperti klien pemain, dan menyalakan batas beban animasi per halaman.
"""
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
run = ROOT / "run" / "e2e"
packs = run / "resourcepacks"
packs.mkdir(parents=True, exist_ok=True)
copies = [packs / "uji-xmikux.zip", packs / "uji-toinfinity.zip"]
if "SFR_PACK26" in os.environ:  # [e2e-paket26] argumen: <pack> - [versi], SFR_PACK26 = <pack>.check.json
    copies = [packs / "uji-nama.zip"]
if "SFR_IKAN" in os.environ:  # [pack-ikan] argumen: - <To Infinity asli> [versi], SFR_IKAN = <zip pack ikan>
    copies = [copies[1], packs / "uji-ikan.zip"]
    shutil.copyfile(sys.argv[2], copies[0])
    shutil.copyfile(os.environ["SFR_IKAN"], copies[1])
else:
    for a, b in zip(sys.argv[1:3], copies):
        shutil.copyfile(a, b)
if "SFR_SODIUM" in os.environ:  # [beban-animasi]
    (run / "mods").mkdir(exist_ok=True)
    copies.append(run / "mods" / "uji-sodium.jar")
    shutil.copyfile(os.environ["SFR_SODIUM"], copies[-1])
mc = [f"-Pmc={sys.argv[3]}"] if len(sys.argv) > 3 else []
env = dict(os.environ, SFR_E2E="paket", JAVA_HOME=r"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot")
log = run / "uji-paket.log"
shutil.rmtree(run / "saves" / "uji-paket", ignore_errors=True)
try:
    with open(log, "w", encoding="utf8") as f:
        p = subprocess.Popen([str(ROOT / "gradlew.bat"), "runE2e", *mc, "--console=plain"], cwd=ROOT, env=env,
                             stdout=f, stderr=subprocess.STDOUT)
        t0 = time.time()
        while p.poll() is None and time.time() - t0 < 300:
            time.sleep(1)
        if p.poll() is None:
            subprocess.run(["taskkill", "/PID", str(p.pid), "/T", "/F"], capture_output=True)
finally:
    shutil.rmtree(run / "saves" / "uji-paket", ignore_errors=True)
    for c in copies:
        c.unlink(missing_ok=True)
text = log.read_text(encoding="utf8", errors="replace")
for line in text.splitlines():
    if re.search(r"\[e2e\]|BUILD FAILED|error:|uji-xmikux|uji-toinf|uji-nama|uji-ikan", line):
        print(line[:400])
sys.exit(0 if re.search(r"HASIL pass=\d+ fail=0", text) else 1)
