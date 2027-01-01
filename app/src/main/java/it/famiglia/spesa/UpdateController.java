package it.famiglia.spesa;
import android.app.*;import android.content.*;import android.content.pm.*;import android.net.Uri;import android.os.Build;import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.*;import java.net.*;import java.security.MessageDigest;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicBoolean;

/** Checks on foreground entry; download and Android installation always need user consent. */
public final class UpdateController {
 private final Activity activity;private final java.util.function.Consumer<String> status;private final ExecutorService worker=Executors.newSingleThreadExecutor();private final AtomicBoolean busy=new AtomicBoolean();private long lastCheck=0,postponed=0;private volatile File pending;private boolean awaitingInstallPermission=false;
 public UpdateController(Activity activity,java.util.function.Consumer<String> status){this.activity=activity;this.status=status;}
 private void ui(Runnable r){activity.runOnUiThread(()->{if(!activity.isFinishing()&&!activity.isDestroyed())r.run();});}
 private void message(String text){ui(()->status.accept(text));}
 private long installed(){return BuildConfig.VERSION_CODE;}
 public void check(boolean manual){
  if(manual&&pending!=null){ui(this::offerInstall);return;}
  if(!manual&&System.currentTimeMillis()-lastCheck<60000)return;if(!busy.compareAndSet(false,true))return;lastCheck=System.currentTimeMillis();message("Controllo aggiornamenti…");
  worker.execute(()->{try{String repo=UpdateInfo.repository(BuildConfig.UPDATE_REPOSITORY);String raw;try(InputStream in=open("https://github.com/"+repo+"/releases/latest/download/update.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){copy(in,out,65536);raw=out.toString("UTF-8");}
   UpdateInfo info=new UpdateInfo(raw,repo,installed());if(!info.newerThan(installed())){message("Versione "+BuildConfig.VERSION_NAME+": è l’ultima disponibile.");return;}
   message("Disponibile la versione "+info.version+".");if(manual||postponed!=info.code)ui(()->new AlertDialog.Builder(activity).setTitle("Aggiornamento disponibile").setMessage("Spesa di casa "+info.version+"\n\nScaricare l’aggiornamento ("+(info.size/1024/1024)+" MB)? Acquisti, foto e configurazione vengono conservati. Android ti chiederà conferma per installarlo.").setPositiveButton("Scarica e aggiorna",(d,w)->download(info)).setNegativeButton("Più tardi",(d,w)->postponed=info.code).setOnCancelListener(d->postponed=info.code).show());
  }catch(FileNotFoundException e){message("Nessun aggiornamento compatibile pubblicato sul repository.");}catch(Exception e){message(manual?"Controllo non riuscito. Verifica la connessione e riprova. "+(BuildConfig.UPDATE_REPOSITORY.isEmpty()?"Compila questa versione su GitHub Actions.":""):"Aggiornamenti non verificati: puoi continuare a usare l’app.");}finally{busy.set(false);}});
 }
 private void download(UpdateInfo info){postponed=info.code;if(!busy.compareAndSet(false,true))return;message("Download aggiornamento in corso…");worker.execute(()->{File part=null;try{
  File dir=new File(activity.getCacheDir(),"updates");if(!dir.exists()&&!dir.mkdirs())throw new IOException();part=new File(dir,"download.part.apk");File ready=new File(dir,"spesa-update.apk");
  try(InputStream in=open(info.url);FileOutputStream out=new FileOutputStream(part)){copy(in,out,info.size);out.getFD().sync();}if(part.length()!=info.size)throw new IOException("Download incompleto");
  MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(part)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));if(!hex.toString().equals(info.sha256))throw new IOException("File non integro");
  verifyPackage(part,info.code);if(ready.exists()&&!ready.delete())throw new IOException();if(!part.renameTo(ready))throw new IOException();part=null;pending=ready;message("Aggiornamento scaricato e verificato.");ui(this::offerInstall);
 }catch(Exception e){message("Aggiornamento non installato. I dati sono conservati: riprova il download.");}finally{if(part!=null)part.delete();busy.set(false);}});}
 private void verifyPackage(File file,long code)throws Exception{PackageManager pm=activity.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;PackageInfo next=pm.getPackageArchiveInfo(file.getPath(),flags),current=pm.getPackageInfo(activity.getPackageName(),flags);if(next==null||!activity.getPackageName().equals(next.packageName)||(Build.VERSION.SDK_INT>=28?next.getLongVersionCode():next.versionCode)!=code||code<=installed())throw new IOException("Pacchetto non valido");
  android.content.pm.Signature[] a=Build.VERSION.SDK_INT>=28?next.signingInfo.getApkContentsSigners():next.signatures,b=Build.VERSION.SDK_INT>=28?current.signingInfo.getApkContentsSigners():current.signatures;
  if(a==null||b==null||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))throw new IOException("Firma differente");
 }
 public void onResume(){if(awaitingInstallPermission){awaitingInstallPermission=false;if(pending!=null&&activity.getPackageManager().canRequestPackageInstalls())installPending();}}
 private void offerInstall(){new AlertDialog.Builder(activity).setTitle("Aggiornamento pronto").setMessage("Prima di installare salva gli articoli ancora da confermare: l’installazione riavvia l’app. Gli acquisti già salvati e le foto sono conservati.").setPositiveButton("Installa",(d,w)->installPending()).setNegativeButton("Più tardi",(d,w)->message("Aggiornamento pronto. Puoi installarlo da Archivio > Controlla aggiornamenti.")).show();}
 private void installPending(){if(pending==null)return;if(!activity.getPackageManager().canRequestPackageInstalls()){
  new AlertDialog.Builder(activity).setTitle("Consenti aggiornamenti da questa app").setMessage("Android richiede il permesso di installare aggiornamenti da Spesa di casa. Attivalo nella prossima schermata, poi torna indietro per confermare l’installazione.").setPositiveButton("Apri impostazioni",(d,w)->{try{awaitingInstallPermission=true;activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}catch(Exception e){awaitingInstallPermission=false;message("Apri Impostazioni Android e abilita Installa app sconosciute per Spesa di casa.");}}).setNegativeButton("Più tardi",(d,w)->message("Installazione rinviata. Puoi riprovare da Archivio." )).show();return;}
  try{Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".files",pending);Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.setClipData(ClipData.newRawUri("Aggiornamento Spesa di casa",uri));pending=null;activity.startActivity(intent);}catch(Exception e){message("Impossibile aprire l’installazione. Riprova da Archivio.");}
 }
 private static InputStream open(String location)throws Exception{
  for(int redirects=0;redirects<6;redirects++){URL url=new URL(location);String host=url.getHost();if(!"https".equals(url.getProtocol())||url.getPort()!=-1||url.getUserInfo()!=null||!(host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))throw new IOException("Destinazione non consentita");
   javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)url.openConnection();c.setUseCaches(false);c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","SpesaFamiglia-Android");int code=c.getResponseCode();if(code==301||code==302||code==303||code==307||code==308){String next=c.getHeaderField("Location");c.disconnect();if(next==null)throw new IOException();location=new URL(url,next).toString();continue;}if(code!=200){c.disconnect();if(code==404)throw new FileNotFoundException();throw new IOException("HTTP "+code);}return new FilterInputStream(c.getInputStream()){@Override public void close()throws IOException{try{super.close();}finally{c.disconnect();}}};
  }throw new IOException("Troppi reindirizzamenti");
 }
 private static void copy(InputStream in,OutputStream out,long limit)throws Exception{byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("File troppo grande");out.write(b,0,n);}}
 public void close(){worker.shutdownNow();}
}
