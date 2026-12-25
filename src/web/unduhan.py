"""[web-unduhan] Perbarui angka unduhan cadangan. Jalankan sebelum bangun.py saat akan menayangkan website (butuh gh)."""
import subprocess
from pathlib import Path

SARING = '[.[]|select(.tag_name|test("^v"))|.assets[]|select(.name|endswith(".jar"))|.download_count]|add // 0'
hasil = subprocess.run(["gh", "api", "--paginate", "repos/Arunika77/slimefun-recipe-viewer/releases?per_page=100", "--jq", SARING],
                       capture_output=True, text=True, check=True).stdout
total = sum(int(x) for x in hasil.split())
Path(__file__).with_name("unduhan.txt").write_text(f"{total}\n")
print("unduhan", total)
