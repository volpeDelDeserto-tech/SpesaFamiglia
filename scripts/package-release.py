"""Package the signed APK, never signing keys or private data."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import hashlib
root=Path(__file__).resolve().parents[1]
apk=root/'app/build/outputs/apk/release/app-release.apk'
if not apk.is_file():raise SystemExit('APK firmato assente. Configura i due secrets e ricompila.')
out=root/'dist';out.mkdir(exist_ok=True)
with ZipFile(out/'SpesaFamiglia_2_0_installazione.zip','w',ZIP_DEFLATED) as z:
 z.write(apk,'SpesaFamiglia_2_0.apk')
 z.write(root/'docs/INSTALLAZIONE.txt','LEGGIMI_INSTALLAZIONE.txt')
 z.writestr('SHA256.txt',hashlib.sha256(apk.read_bytes()).hexdigest()+'  SpesaFamiglia_2_0.apk\n')
print('Creato dist/SpesaFamiglia_2_0_installazione.zip')
