"""Test packaged metadata, increasing build contract and safe publication order."""
from pathlib import Path
import tempfile,shutil,json,subprocess,os,zipfile,hashlib
root=Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as temp:
 r=Path(temp);(r/'scripts').mkdir();(r/'docs').mkdir();apk=r/'app/build/outputs/apk/release/app-release.apk';apk.parent.mkdir(parents=True)
 apk.write_bytes(b'fake APK test fixture, never distributed')
 (apk.parent/'output-metadata.json').write_text(json.dumps({'elements':[{'versionCode':1009,'versionName':'2.1.9'}]}))
 shutil.copyfile(root/'scripts/package-release.py',r/'scripts/package-release.py');(r/'docs/INSTALLAZIONE.txt').write_text('Synthetic instructions')
 env=os.environ.copy();env.update(GITHUB_REPOSITORY='Example/SpesaFamiglia',RELEASE_TAG='v2.1-9')
 subprocess.run(['python3',str(r/'scripts/package-release.py')],env=env,check=True)
 manifest=json.loads((r/'dist/update.json').read_text());assert manifest['versionCode']==1009;assert manifest['versionName']=='2.1.9'
 assert manifest['sha256']==hashlib.sha256(apk.read_bytes()).hexdigest();assert manifest['sizeBytes']==apk.stat().st_size
 assert manifest['apkUrl']=='https://github.com/Example/SpesaFamiglia/releases/download/v2.1-9/SpesaFamiglia_2_1.apk'
 with zipfile.ZipFile(r/'dist/SpesaFamiglia_2_1_installazione.zip') as z:assert z.read('SpesaFamiglia_2_1.apk')==apk.read_bytes()
 assert (r/'dist/SpesaFamiglia_2_1.apk').read_bytes()==apk.read_bytes()
 workflow=(root/'.github/workflows/android-release.yml').read_text();assert 'sdkmanager\"' in workflow
 assert '--draft --target' in workflow and 'gh release edit "$RELEASE_TAG" --draft=false' in workflow
 assert 'dist/update.json' in workflow and 'RELEASE_TAG: v2.1-${{ github.run_number }}' in workflow
 assert 'versionCode 1000 + updateBuild' in (root/'app/build.gradle').read_text()
print('PASS update packaging: exact APK/hash/size/version, ZIP, workflow SDK fix, increasing build number, publish only after assets ready')
