"""One coherent release: derive tag from standard CI context, never RELEASE_TAG."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from urllib.parse import quote
import hashlib,json,os,re,shutil
APP_VERSION='2.3'
root=Path(__file__).resolve().parents[1]
apk=root/'app/build/outputs/apk/release/app-release.apk'
if not apk.is_file():raise SystemExit('APK firmato assente. Configura i due secrets e ricompila.')
repo=os.environ.get('GITHUB_REPOSITORY','').strip()
run=os.environ.get('GITHUB_RUN_NUMBER','').strip()
if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}',repo):raise SystemExit('GITHUB_REPOSITORY assente/non valido. Avvia il workflow dal repository GitHub.')
if not re.fullmatch(r'[1-9][0-9]*',run):raise SystemExit('GITHUB_RUN_NUMBER assente/non valido. Avvia una nuova esecuzione su GitHub.')
metadata=json.loads((apk.parent/'output-metadata.json').read_text())['elements'][0]
code=int(metadata['versionCode']);version=metadata['versionName']
if code!=1000+int(run) or version!=APP_VERSION+'.'+run:raise SystemExit('File di versioni diverse: carica il progetto 2.3 completo e ricompila con Run workflow.')
tag=f'v{APP_VERSION}-{run}'
out=root/'dist';out.mkdir(exist_ok=True)
name='SpesaFamiglia_2_3.apk';digest=hashlib.sha256(apk.read_bytes()).hexdigest()
shutil.copyfile(apk,out/name)
with ZipFile(out/'SpesaFamiglia_2_3_installazione.zip','w',ZIP_DEFLATED) as z:
 z.write(apk,name)
 z.write(root/'docs/INSTALLAZIONE.txt','LEGGIMI_INSTALLAZIONE.txt')
 z.writestr('SHA256.txt',digest+'  '+name+'\n')
manifest={'releaseTag':tag,'versionCode':code,'versionName':version,'apkUrl':f'https://github.com/{repo}/releases/download/{quote(tag,safe="")}/{name}','sha256':digest,'sizeBytes':apk.stat().st_size}
(out/'update.json').write_text(json.dumps(manifest,indent=2)+'\n')
print(f'Creati ZIP, APK e update.json per {version}, tag {tag}. Nessuna variabile RELEASE_TAG richiesta.')
