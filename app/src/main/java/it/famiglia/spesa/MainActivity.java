package it.famiglia.spesa;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.*;
import android.util.*;
import android.view.*;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.json.*;
import androidx.core.content.FileProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

public class MainActivity extends Activity {
 private UpdateController updater; private boolean pageReady=false; private CloudClient cloud; private WebView web; private final ExecutorService io=Executors.newSingleThreadExecutor();
 private AtomicFile archiveFile; private volatile JSONObject current; private volatile boolean recoveryRequired=false; private Bitmap selectedBitmap;
 private String selectedPhoto; private TextRecognizer recognizer; private Uri cameraUri;
 private static final int PICK=20,CAMERA=21,IMPORT=22,EXPORT=23,FOLDER=24;
 private static final int MAX_BYTES=150*1024*1024;
 @Override public void onCreate(Bundle state){super.onCreate(state);
  File dir=new File(getFilesDir(),"SpesaFamiglia");dir.mkdirs();archiveFile=new AtomicFile(new File(dir,"archivio-spesa.json"));
  updater=new UpdateController(this,text->runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.updateStatus&&window.updateStatus("+JSONObject.quote(text)+")",null);}));cloud=new CloudClient(this);String initialError=null;
  try{current=Archive.empty();if(archiveFile.getBaseFile().exists()||new File(archiveFile.getBaseFile()+".bak").exists()){try(InputStream in=archiveFile.openRead()){current=Archive.validate(read(in));}}}catch(Exception e){recoveryRequired=true;initialError="Non riesco ad aprire l’archivio locale. Non salvare nuovi dati prima di aver importato il tuo backup. "+e.getMessage();try{current=Archive.empty();}catch(Exception ignored){}}
  web=new WebView(this);web.setBackgroundColor(Color.rgb(252,245,232));
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setDomStorageEnabled(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.addJavascriptInterface(new Bridge(),"Android");
  web.setWebViewClient(new WebViewClient(){
   @Override public void onPageFinished(WebView view,String url){pageReady=true;updater.check(false);}
   @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest req){Uri u=req.getUrl();try{if("https".equals(u.getScheme())&&"app.local".equals(u.getHost())&&"/osteria-banner.png".equals(u.getPath()))return new WebResourceResponse("image/png",null,getAssets().open("osteria-banner.png"));if("https".equals(u.getScheme())&&"app.local".equals(u.getHost())&&"/index.html".equals(u.getPath()))return new WebResourceResponse("text/html","UTF-8",getAssets().open("index.html"));}catch(Exception ignored){}return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onJsPrompt(WebView v,String url,String message,String defaultValue,JsPromptResult result){android.widget.EditText input=new android.widget.EditText(MainActivity.this);input.setSingleLine(true);input.setText(defaultValue);input.setPadding(35,25,35,25);new AlertDialog.Builder(MainActivity.this).setTitle(message).setView(input).setPositiveButton("Aggiungi",(d,w)->result.confirm(input.getText().toString())).setNegativeButton("Annulla",(d,w)->result.cancel()).setOnCancelListener(d->result.cancel()).show();return true;}
   @Override public boolean onJsConfirm(WebView v,String url,String message,JsResult result){new AlertDialog.Builder(MainActivity.this).setMessage(message).setPositiveButton("Conferma",(d,w)->result.confirm()).setNegativeButton("Annulla",(d,w)->result.cancel()).setOnCancelListener(d->result.cancel()).show();return true;}
   @Override public boolean onJsAlert(WebView v,String url,String message,JsResult result){new AlertDialog.Builder(MainActivity.this).setMessage(message).setPositiveButton("OK",(d,w)->result.confirm()).setOnCancelListener(d->result.confirm()).show();return true;}
  });
  android.widget.FrameLayout container=new android.widget.FrameLayout(this);container.setBackgroundColor(Color.rgb(252,245,232));container.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  getWindow().setStatusBarColor(Color.rgb(252,245,232));getWindow().setNavigationBarColor(Color.rgb(252,245,232));

  container.setOnApplyWindowInsetsListener((v,insets)->{int left,top,right,bottom;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());left=bars.left;top=bars.top;right=bars.right;bottom=Math.max(bars.bottom,insets.getInsets(WindowInsets.Type.ime()).bottom);}else{left=insets.getSystemWindowInsetLeft();top=insets.getSystemWindowInsetTop();right=insets.getSystemWindowInsetRight();bottom=insets.getSystemWindowInsetBottom();}v.setPadding(left,top,right,bottom);return Build.VERSION.SDK_INT>=30?WindowInsets.CONSUMED:insets.consumeSystemWindowInsets();});
  setContentView(container);container.post(()->{if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)getWindow().getInsetsController().setSystemBarsAppearance(android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);});container.requestApplyInsets();web.loadUrl("https://app.local/index.html");

  recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
  if(initialError!=null){final String message=initialError;web.postDelayed(()->new AlertDialog.Builder(this).setTitle("Archivio da ripristinare").setMessage(message).setPositiveButton("OK",null).show(),1200);}
 }
 public class Bridge {
  @JavascriptInterface public String catalogs(){try{return new JSONObject().put("categories",current.getJSONArray("categories")).put("stores",current.getJSONArray("stores")).toString();}catch(Exception e){return "{}";}}
  @JavascriptInterface public String appInfo(){
   try{android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);long code=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;return new JSONObject().put("versionName",info.versionName).put("versionCode",code).toString();}
   catch(Exception e){return "{}";}
  }
  @JavascriptInterface public void checkUpdates(){runOnUiThread(()->updater.check(true));}
  @JavascriptInterface public String cloudStatus(){try{return cloud.status().toString();}catch(Exception e){return "{}";}}
  @JavascriptInterface public void cloudLogin(String raw){io.execute(()->{try{if(recoveryRequired)throw new IOException("Ripristina prima il backup locale.");cloud.login(raw);syncCloud();}catch(Exception e){cloudFailure(e);}});}
  @JavascriptInterface public void cloudSync(){io.execute(()->{try{if(recoveryRequired)throw new IOException("Ripristina prima il backup locale.");syncCloud();}catch(Exception e){cloudFailure(e);}});}
  @JavascriptInterface public void cloudLogout(){io.execute(()->{cloud.logout();try{event("cloudResult",new JSONObject().put("status",cloud.status()).toString());}catch(Exception e){cloudFailure(e);}});}

  @JavascriptInterface public synchronized String load(){return current.toString();}
  @JavascriptInterface public String folder(){return getPreferences(0).getString("tree","").isEmpty()?"Copia privata sul telefono":"Copia privata + cartella scelta";}
  @JavascriptInterface public void save(String raw){io.execute(()->{try{if(recoveryRequired)throw new IOException("Importa un backup prima di salvare nuovi dati");JSONObject checked=Archive.validate(raw);writeInternal(checked);synchronized(this){current=checked;}String warn=writeFolder(checked);event("saved",warn);}catch(Exception e){event("saveError",e.getMessage());}});}
  @JavascriptInterface public void pickPhoto(){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);launch(i,PICK);});}
  @JavascriptInterface public void takePhoto(){runOnUiThread(()->{try{File d=new File(getCacheDir(),"camera");d.mkdirs();File f=new File(d,"receipt.jpg");cameraUri=FileProvider.getUriForFile(MainActivity.this,getPackageName()+".files",f);Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,cameraUri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Foto scontrino",cameraUri));launch(i,CAMERA);}catch(Exception e){event("error","Fotocamera non disponibile. Usa Scegli foto.");}});}
  @JavascriptInterface public void recognize(){runOnUiThread(()->{if(selectedBitmap==null){event("error","Scegli o scatta prima una foto.");return;}recognizer.process(InputImage.fromBitmap(selectedBitmap,0)).addOnSuccessListener(t->{try{java.util.List<OcrLayout.Fragment> fragments=new java.util.ArrayList<>();for(Text.TextBlock block:t.getTextBlocks()){for(Text.Line line:block.getLines()){android.graphics.Rect box=line.getBoundingBox();if(box!=null)fragments.add(new OcrLayout.Fragment(line.getText(),box.left,box.top,box.right,box.bottom));}}JSONArray uncertain=new JSONArray();for(Text.TextBlock block:t.getTextBlocks()){for(Text.Line line:block.getLines()){for(Text.Element element:line.getElements()){if(element.getConfidence()<0.85f)uncertain.put(element.getText());}}}event("ocr",new JSONObject().put("text",fragments.isEmpty()?t.getText():OcrLayout.reconstruct(fragments)).put("uncertain",uncertain).toString());}catch(Exception e){event("error","Lettura non riuscita");}}).addOnFailureListener(e->event("error","Foto non leggibile. Riprova con più luce o inserisci le righe a mano."));});}
  @JavascriptInterface public void exportArchive(){runOnUiThread(()->launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"SpesaFamiglia-"+java.time.LocalDate.now()+"-"+System.currentTimeMillis()+".json"),EXPORT));}
  @JavascriptInterface public void importArchive(){runOnUiThread(()->launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT));}
  @JavascriptInterface public void chooseFolder(){runOnUiThread(()->launch(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),FOLDER));}
 }
 private void syncCloud()throws Exception{
  JSONObject incoming=cloud.exchange(current);JSONObject next=CloudData.merge(current,incoming.getJSONArray("receipts"),incoming.getJSONArray("categories"),incoming.getJSONArray("stores"));writeInternal(next);current=next;cloud.completed();String warning=writeFolder(next);
  event("cloudResult",new JSONObject().put("status",cloud.status()).put("archive",next).put("message",warning.isEmpty()?"Sincronizzazione completata. Le foto restano su questo telefono.":warning).toString());
 }
 private void cloudFailure(Exception e){try{event("cloudError",new JSONObject().put("status",cloud.status()).put("message",e.getMessage()==null?"Sincronizzazione non riuscita. Riprova più tardi.":e.getMessage()).toString());}catch(Exception ignored){event("cloudError","{}");}}
 private void launch(Intent i,int code){try{startActivityForResult(i,code);}catch(Exception e){event("error","Nessuna applicazione disponibile per questa operazione.");}}
 private String read(InputStream in)throws Exception{if(in==null)throw new IOException("File non accessibile");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Archivio troppo grande (massimo 150 MB)");out.write(buf,0,n);}return out.toString("UTF-8");}
 private void writeInternal(JSONObject root)throws Exception{byte[] bytes=root.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_BYTES)throw new IOException("Archivio troppo grande: massimo 150 MB");FileOutputStream stream=null;try{stream=archiveFile.startWrite();stream.write(bytes);archiveFile.finishWrite(stream);}catch(Exception e){if(stream!=null)archiveFile.failWrite(stream);throw e;}}
 private Uri findDocument(Uri tree,String name)throws Exception{Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));try(android.database.Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(c!=null)while(c.moveToNext())if(name.equals(c.getString(1)))return DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0));}return null;}
 private String writeFolder(JSONObject root){String saved=getPreferences(0).getString("tree","");if(saved.isEmpty())return "";try{Uri tree=Uri.parse(saved),parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));String filename="archivio-spesa.json";Uri dest=findDocument(tree,filename);
  // Retain a previous complete copy in the chosen folder before replacing it.
  if(dest!=null){Uri backup=findDocument(tree,"archivio-spesa-precedente.json");if(backup==null)backup=DocumentsContract.createDocument(getContentResolver(),parent,"application/json","archivio-spesa-precedente.json");try(InputStream in=getContentResolver().openInputStream(dest);OutputStream out=getContentResolver().openOutputStream(backup,"wt")){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}
  if(dest==null)dest=DocumentsContract.createDocument(getContentResolver(),parent,"application/json",filename);try(OutputStream out=getContentResolver().openOutputStream(dest,"wt")){if(out==null)throw new IOException();out.write(root.toString().getBytes(StandardCharsets.UTF_8));}return "";
 }catch(Exception e){return "Dati salvati nella copia privata, ma non nella cartella scelta. Controlla la cartella oppure esporta un backup.";}}
 private void event(String type,String value){runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.nativeEvent&&window.nativeEvent("+JSONObject.quote(type)+","+JSONObject.quote(value==null?"":value)+")",null);});}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK){event("cancelled","");return;}
  final Uri uri=request==CAMERA?cameraUri:(data==null?null:data.getData());if(uri==null)return;
  if(request==PICK||request==CAMERA){io.execute(()->loadPhoto(uri));}
  else if(request==EXPORT){io.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(current.toString(2).getBytes(StandardCharsets.UTF_8));event("exported","Archivio esportato con acquisti e foto.");}catch(Exception e){event("error","Esportazione non riuscita. Riprova scegliendo una cartella locale.");}});}
  else if(request==IMPORT){io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){JSONObject imported=Archive.validate(read(in)),merged=Archive.merge(current,imported);runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Importa archivio").setMessage("Nuovi scontrini: "+merged.optInt("added")+"\nGià presenti: "+merged.optInt("skipped")+"\nEliminazioni condivise: "+merged.optInt("removed")+"\n\nL’archivio attuale verrà unito al file.").setPositiveButton("Importa",(d,w)->io.execute(()->{try{JSONObject updated=Archive.merge(current,imported).getJSONObject("archive");writeInternal(updated);current=updated;recoveryRequired=false;String warn=writeFolder(current);event("imported",current.toString());if(!warn.isEmpty())event("warning",warn);}catch(Exception e){event("error","Importazione non riuscita: "+e.getMessage());}})).setNegativeButton("Annulla",null).show());}catch(Exception e){event("error","Importazione annullata: "+e.getMessage());}});}
  else if(request==FOLDER){try{int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);getContentResolver().takePersistableUriPermission(uri,flags);new AlertDialog.Builder(this).setTitle("Usa questa cartella?").setMessage("L’app salverà archivio-spesa.json e una copia precedente in questa cartella. Scegli una cartella locale dedicata. Se contiene già un archivio, verrà prima importato e unito ai dati attuali.").setPositiveButton("Usa cartella",(d,w)->io.execute(()->{try{Uri old=findDocument(uri,"archivio-spesa.json");JSONObject next=current;if(recoveryRequired&&old==null)throw new IOException("Importa prima un backup valido");if(old!=null){try(InputStream in=getContentResolver().openInputStream(old)){next=Archive.merge(current,Archive.validate(read(in))).getJSONObject("archive");}}writeInternal(next);current=next;recoveryRequired=false;getPreferences(0).edit().putString("tree",uri.toString()).commit();String warn=writeFolder(current);event("imported",current.toString());event(warn.isEmpty()?"folder":"warning",warn.isEmpty()?"Cartella collegata. Salvataggio automatico attivo.":warn);}catch(Exception e){event("error","Cartella non collegata: "+e.getMessage());}})).setNegativeButton("Annulla",null).show();}catch(Exception e){event("error","Impossibile mantenere l’accesso alla cartella.");}}
 }
 private void loadPhoto(Uri uri){try{BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opts);}if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException();opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>4096)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;Bitmap bitmap;try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,opts);}if(bitmap==null)throw new IOException();
 int orientation=ExifInterface.ORIENTATION_NORMAL;try(InputStream in=getContentResolver().openInputStream(uri)){orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);}catch(Exception ignored){}Matrix m=new Matrix();switch(orientation){case 2:m.setScale(-1,1);break;case 3:m.setRotate(180);break;case 4:m.setScale(1,-1);break;case 5:m.setRotate(90);m.postScale(-1,1);break;case 6:m.setRotate(90);break;case 7:m.setRotate(270);m.postScale(-1,1);break;case 8:m.setRotate(270);break;}if(!m.isIdentity()){Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),m,true);if(rotated!=bitmap)bitmap.recycle();bitmap=rotated;}
 ByteArrayOutputStream out=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.JPEG,87,out);String encoded="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);Bitmap ready=bitmap;runOnUiThread(()->{if(selectedBitmap!=null)selectedBitmap.recycle();selectedBitmap=ready;selectedPhoto=encoded;event("photo",encoded);});
 }catch(Exception e){event("error","Foto non leggibile. Prova con un’altra foto.");}}
 @Override public void onBackPressed(){web.evaluateJavascript("window.onAndroidBack&&window.onAndroidBack()",handled->{if("false".equals(handled))moveTaskToBack(true);});}
 @Override protected void onResume(){super.onResume();if(updater!=null){updater.onResume();if(pageReady)updater.check(false);}}
 @Override protected void onDestroy(){super.onDestroy();if(updater!=null)updater.close();if(recognizer!=null)recognizer.close();io.shutdown();if(web!=null){web.removeJavascriptInterface("Android");web.destroy();web=null;}}
}
