"""Regression: package and publish agree even when RELEASE_TAG is missing/stale."""
from pathlib import Path
import tempfile,shutil,json,subprocess,os,zipfile,hashlib
root=Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as temp:
 r=Path(temp);(r/'scripts').mkdir();(r/'docs').mkdir();apk=r/'app/build/outputs/apk/release/app-release.apk';apk.parent.mkdir(parents=True)
 apk.write_bytes(b'local synthetic APK fixture, not an installable app')
 metadata=apk.parent/'output-metadata.json';metadata.write_text(json.dumps({'elements':[{'versionCode':1009,'versionName':'2.4.9'}]}))
 shutil.copyfile(root/'scripts/package-release.py',r/'scripts/package-release.py');(r/'docs/INSTALLAZIONE.txt').write_text('Synthetic instructions')
 env=os.environ.copy();env.update(GITHUB_REPOSITORY='Example/SpesaFamiglia',GITHUB_RUN_NUMBER='9',GITHUB_SHA='abc123');env.pop('RELEASE_TAG',None)
 def package(e):return subprocess.run(['python3',str(r/'scripts/package-release.py')],env=e,capture_output=True,text=True)
 result=package(env);assert result.returncode==0,result.stderr
 manifest=json.loads((r/'dist/update.json').read_text());assert manifest['versionCode']==1009;assert manifest['versionName']=='2.4.9';assert manifest['releaseTag']=='v2.4-9'
 assert manifest['sha256']==hashlib.sha256(apk.read_bytes()).hexdigest();assert manifest['sizeBytes']==apk.stat().st_size
 assert manifest['apkUrl']=='https://github.com/Example/SpesaFamiglia/releases/download/v2.4-9/SpesaFamiglia_2_4.apk'
 with zipfile.ZipFile(r/'dist/SpesaFamiglia_2_4_installazione.zip') as z:assert z.read('SpesaFamiglia_2_4.apk')==apk.read_bytes()
 assert (r/'dist/SpesaFamiglia_2_4.apk').read_bytes()==apk.read_bytes()
 env['RELEASE_TAG']='v2.0-stale';assert package(env).returncode==0
 # Execute the real publishing block against a local gh stub; never contact GitHub.
 workflow=(root/'.github/workflows/android-release.yml').read_text()
 block=workflow.split('      - name: Pubblica ZIP in Releases\n',1)[1].split('      - name: Rimuovi',1)[0].split('        run: |\n',1)[1]
 shell='\n'.join(line[10:] for line in block.splitlines() if line.startswith('          '))
 binpath=r/'bin';binpath.mkdir();stub=binpath/'gh';stub.write_text('#!/usr/bin/python3\nimport sys,json,os\nwith open(os.environ["SPESA_TEST_GH_LOG"],"a") as f:f.write(json.dumps(sys.argv[1:])+"\\n")\n');stub.chmod(0o755)
 env['PATH']=str(binpath)+os.pathsep+env.get('PATH','');env['SPESA_TEST_GH_LOG']=str(r/'calls.jsonl')
 subprocess.run(['/bin/bash','-e','-o','pipefail','-c',shell],cwd=r,env=env,check=True)
 calls=[json.loads(line) for line in (r/'calls.jsonl').read_text().splitlines()]
 assert calls[0][:3]==['release','create',manifest['releaseTag']]
 for name in ['dist/SpesaFamiglia_2_4_installazione.zip','dist/SpesaFamiglia_2_4.apk','dist/update.json']:assert name in calls[0]
 assert '--draft' in calls[0];assert calls[1]==['release','edit',manifest['releaseTag'],'--draft=false','--latest']
 for key,bad in [('GITHUB_REPOSITORY','bad url'),('GITHUB_RUN_NUMBER',''),('GITHUB_RUN_NUMBER','../1')]:
  badenv=env.copy();badenv[key]=bad;assert package(badenv).returncode!=0
 metadata.write_text(json.dumps({'elements':[{'versionCode':1009,'versionName':'2.2.9'}]}));assert package(env).returncode!=0
 assert '"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"' in workflow
print('PASS release 2.4: missing/stale RELEASE_TAG tolerated, exact APK/hash/size/ZIP, real publisher uses manifest tag, coherent assets, draft/latest and mixed-version rejection')
