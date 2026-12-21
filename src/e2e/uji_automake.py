"""[automake-e2e] Uji AutoMake di Paper sungguhan.

Menyalin paper-slimefun-lokal (tanpa dunia) ke folder kerja sementara, menyalakannya dengan dunia datar di
port 25599, menjalankan `gradlew runE2e`, lalu mematikan server. Server dan dunia asli tidak disentuh.

    py -3.14 -I src/e2e/uji_automake.py <folder kerja sementara>

Dua mode bisa berjalan bersamaan kalau folder kerja, SFR_E2E_PORT, dan SFR_E2E_DIR-nya berbeda.
"""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT.parent / "paper-slimefun-lokal"
JDK = Path(r"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot")
work = Path(sys.argv[1]).resolve() / "paper-uji"
PORT = int(os.environ.get("SFR_E2E_PORT", "25599"))

if not work.exists():
    shutil.copytree(SRC, work, ignore=shutil.ignore_patterns("world*", "logs", "data-storage", "*.log"))
for d in ("world", "world_nether", "world_the_end", "data-storage"):
    shutil.rmtree(work / d, ignore_errors=True)

props = (work / "server.properties").read_text(encoding="utf8")
for k, v in {"server-port": str(PORT), "query.port": str(PORT), "level-type": r"minecraft\:flat",
             "generate-structures": "false", "server-ip": "127.0.0.1", "online-mode": "false"}.items():
    line = f"{k}={v}"
    props = re.sub(rf"(?m)^{re.escape(k)}=.*$", lambda m: line, props)
(work / "server.properties").write_text(props, encoding="utf8")

raw = bytearray(hashlib.md5(b"OfflinePlayer:AutoTest").digest())
raw[6] = raw[6] & 0x0F | 0x30
raw[8] = raw[8] & 0x3F | 0x80
(work / "ops.json").write_text(json.dumps(
    [{"uuid": str(uuid.UUID(bytes=bytes(raw))), "name": "AutoTest", "level": 4, "bypassesPlayerLimit": True}]))

run = ROOT / os.environ.get("SFR_E2E_DIR", "run/e2e")
run.mkdir(parents=True, exist_ok=True)
if not (run / "options.txt").exists():
    (run / "options.txt").write_text(
        "onboardAccessibility:false\nskipMultiplayerWarning:true\nsoundCategory_master:0.0\n"
        "renderDistance:4\nmaxFps:60\ntutorialStep:none\nguiScale:2\n")
opts = (run / "options.txt").read_text(encoding="utf8")
opts = re.sub(r"(?m)^pauseOnLostFocus:.*\n?", "", opts).rstrip() + "\npauseOnLostFocus:false\n"
(run / "options.txt").write_text(opts, encoding="utf8")
shutil.rmtree(run / "config", ignore_errors=True)
# [e2e-mod] jar mod lain yang ikut dimuat, dipisah titik koma; dihapus lagi sesudah uji
extra = []
for jar in filter(None, os.environ.get("SFR_E2E_MODS", "").split(";")):
    (run / "mods").mkdir(exist_ok=True)
    extra.append(Path(shutil.copy2(jar, run / "mods")))

srv = subprocess.Popen([str(JDK / "bin/java.exe"), "-Xms1G", "-Xmx3G", "-jar", "paper-26.2-135.jar", "--nogui"],
                       cwd=work, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                       text=True, encoding="utf8", errors="replace")
ready = threading.Event()
early = threading.Event()  # klien butuh sekitar 30 detik untuk dimuat, jadi dimulai selagi server menyala


def pump():
    with open(work / "uji-server.log", "w", encoding="utf8") as f:
        for line in srv.stdout:
            f.write(line)
            f.flush()
            if "Preparing level" in line:
                early.set()
            if "Done (" in line:
                ready.set()


threading.Thread(target=pump, daemon=True).start()
code = 1
try:
    if not early.wait(180):
        raise SystemExit("server tidak menyala")
    print("server mulai memuat dunia", flush=True)
    env = dict(os.environ, JAVA_HOME=str(JDK))
    with open(work / "uji-klien.log", "w", encoding="utf8") as f:
        cl = subprocess.Popen([str(ROOT / "gradlew.bat"), "runE2e", "--console=plain"], cwd=ROOT, env=env,
                              stdout=f, stderr=subprocess.STDOUT)
        t0 = time.time()
        while cl.poll() is None and time.time() - t0 < 900:
            time.sleep(1)
        if cl.poll() is None:
            subprocess.run(["taskkill", "/PID", str(cl.pid), "/T", "/F"], capture_output=True)
    text = (work / "uji-klien.log").read_text(encoding="utf8", errors="replace")
    for line in text.splitlines():
        if "[e2e] PASS blok" not in line and re.search(r"\[e2e\] (PASS|FAIL|HASIL)|BUILD FAILED|error:|e2e. langkah .*jalankan", line):
            print(line)
    code = 0 if re.search(r"HASIL pass=\d+ fail=0\b", text) else 1
finally:
    for jar in extra:
        jar.unlink(missing_ok=True)
    if srv.poll() is None:
        try:
            srv.stdin.write("stop\n")
            srv.stdin.flush()
            srv.wait(60)
        except Exception:
            srv.kill()
sys.exit(code)
