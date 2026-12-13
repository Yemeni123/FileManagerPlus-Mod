"""Optional one-time setup. Download the pinned release, verify, never overwrite."""
import hashlib
from pathlib import Path
from urllib.request import urlopen

url = 'https://github.com/iBotPeaches/Apktool/releases/download/v2.11.1/apktool_2.11.1.jar'
digest = '56d59c524fc764263ba8d345754d8daf55b1887818b15cd3b594f555d249e2db'
destination = Path(__file__).with_name('apktool.jar')
if destination.exists():
    data = destination.read_bytes()
else:
    with urlopen(url, timeout=120) as response:
        data = response.read()
if hashlib.sha256(data).hexdigest() != digest:
    raise SystemExit('Unexpected Apktool checksum. No file written.')
if not destination.exists():
    with destination.open('xb') as out:
        out.write(data)
print('Verified', destination)
