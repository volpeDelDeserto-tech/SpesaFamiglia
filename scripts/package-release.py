"""Package the signed APK and publish a minimal, credential-free update manifest."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from urllib.parse import quote
import hashlib,json,os,re,shutil
root=Path(__file__).resolve().parents[1]
apk=root/'app/build/outputs/apk/release/app-release.apk'
if not apk.is_file():raise SystemExit('APK firmato assente. Configura i due secrets e ricompila.')
metadata=json.loads((apk.parent/'output-metadata.json').read_text())['elements'][0]
repo=os.environ.get('GITHUB_REPOSITORY','');tag=os.environ.get('RELEASE_TAG','')
if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}',repo) or not re.fullmatch(r'[A-Za-z0-9_.-]+',tag):raise SystemExit('GITHUB_REPOSITORY o RELEASE_TAG assente/non valido: usa il workflow GitHub.')
out=root/'dist';out.mkdir(exist_ok=True)
name='SpesaFamiglia_2_1.apk';digest=hashlib.sha256(apk.read_bytes()).hexdigest()
shutil.copyfile(apk,out/name)
with ZipFile(out/'SpesaFamiglia_2_1_installazione.zip','w',ZIP_DEFLATED) as z:
 z.write(apk,name);z.write(root/'docs/INSTALLAZIONE.txt','LEGGIMI_INSTALLAZIONE.txt');z.writestr('SHA256.txt',digest+'  '+name+'\n')
manifest={'versionCode':int(metadata['versionCode']),'versionName':metadata['versionName'],'apkUrl':f'https://github.com/{repo}/releases/download/{quote(tag,safe="")}/{name}','sha256':digest,'sizeBytes':apk.stat().st_size}
(out/'update.json').write_text(json.dumps(manifest,indent=2)+'\n')
print('Creati ZIP, APK e update.json. Nessuna credenziale inclusa.')
