package it.famiglia.spesa;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Native HTTPS client; WebView never gains network access. No password is persisted. */
public final class CloudClient {
 private final SharedPreferences prefs;private final String alias="spesa-supabase-session-v1";
 public CloudClient(Context context){prefs=context.getSharedPreferences("spesa-cloud",Context.MODE_PRIVATE);}
 public JSONObject status()throws JSONException{return new JSONObject().put("connected",!prefs.getString("session","").isEmpty()).put("url",prefs.getString("url","")).put("key",prefs.getString("key","")).put("email",prefs.getString("email","")).put("lastSync",prefs.getString("lastSync",""));}
 private void validate(String url,String key)throws Exception{
  URI u=new URI(url);String host=u.getHost();if(!"https".equals(u.getScheme())||host==null||!host.matches("[a-z0-9-]+\\.supabase\\.co")||u.getPort()!=-1||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!(u.getPath().isEmpty()||u.getPath().equals("/")))throw new IOException("Usa il Project URL https://…supabase.co, senza percorsi aggiuntivi.");
  if(key.startsWith("sb_secret_")||key.length()<30)throw new IOException("Usa la chiave Publishable o anon, mai una chiave secret o service_role.");
  if(!key.startsWith("sb_publishable_")){try{String[] parts=key.split("\\.");JSONObject claim=new JSONObject(new String(Base64.decode(parts[1],Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING),StandardCharsets.UTF_8));if(!"anon".equals(claim.optString("role")))throw new Exception();}catch(Exception e){throw new IOException("Chiave non valida: scegli Publishable oppure anon.");}}
 }
 public void login(String raw)throws Exception{
  JSONObject config=new JSONObject(raw);String url=config.getString("url").trim().replaceAll("/+$",""),key=config.getString("key").trim(),email=config.getString("email").trim(),password=config.getString("password");validate(url,key);
  JSONObject session=new JSONObject(request(url,key,"POST","/auth/v1/token?grant_type=password",new JSONObject().put("email",email).put("password",password).toString(),null));
  if(!session.has("refresh_token")||!session.has("access_token"))throw new IOException("Accesso non riuscito.");
  String account=url+"|"+session.getJSONObject("user").getString("id"),bound=prefs.getString("boundAccount","");
  if(!bound.isEmpty()&&!bound.equals(account))throw new IOException("Questo archivio è già associato a un altro account. Rientra con lo stesso account della famiglia per evitare di mescolare gli acquisti.");
  String encrypted=encrypt(session.toString());if(!prefs.edit().putString("url",url).putString("key",key).putString("email",email).putString("session",encrypted).putString("boundAccount",account).commit())throw new IOException("Impossibile salvare la sessione sul telefono.");
 }
 public void logout(){prefs.edit().remove("session").commit();}
 private JSONObject session()throws Exception{
  if(prefs.getString("session","").isEmpty())throw new IOException("Accedi prima con l’account della famiglia.");
  JSONObject s;try{s=new JSONObject(decrypt(prefs.getString("session","")));}catch(Exception e){throw new IOException("Sessione locale non leggibile. Accedi nuovamente.");}
  if(s.optLong("expires_at",0)<System.currentTimeMillis()/1000+120){
   s=new JSONObject(request(prefs.getString("url",""),prefs.getString("key",""),"POST","/auth/v1/token?grant_type=refresh_token",new JSONObject().put("refresh_token",s.getString("refresh_token")).toString(),null));
   if(!prefs.edit().putString("session",encrypt(s.toString())).commit())throw new IOException("Impossibile aggiornare la sessione.");
  }return s;
 }
 public JSONObject exchange(JSONObject local)throws Exception{
  JSONObject s=session();String url=prefs.getString("url",""),key=prefs.getString("key",""),token=s.getString("access_token");validate(url,key);
  JSONArray catalogBatch=new JSONArray();for(String kind:new String[]{"category","store"}){JSONArray list=local.getJSONArray(kind.equals("category")?"categories":"stores");for(int j=0;j<list.length();j++){catalogBatch.put(new JSONObject().put("kind",kind).put("payload",list.getJSONObject(j)));if(catalogBatch.length()==40){uploadCatalog(url,key,token,catalogBatch);catalogBatch=new JSONArray();}}}if(catalogBatch.length()>0)uploadCatalog(url,key,token,catalogBatch);
  JSONArray categories=downloadCatalog(url,key,token,"category"),stores=downloadCatalog(url,key,token,"store");
  JSONObject prepared=Catalog.normalize(new JSONObject(local.toString()).put("categories",Catalog.merge(local.getJSONArray("categories"),categories)).put("stores",Catalog.merge(local.getJSONArray("stores"),stores)));
  JSONArray rows=CloudData.receipts(prepared);
  // Send only changed rows, with hashes local to this account. Hashes contain no images.
  JSONObject hashes=new JSONObject(prefs.getString("sentHashes","{}")),nextHashes=new JSONObject();JSONArray batch=new JSONArray();
  for(int j=0;j<rows.length();j++){JSONObject r=rows.getJSONObject(j);String id=r.getString("id"),hash=digest(r.toString());nextHashes.put(id,hash);if(!hash.equals(hashes.optString(id,"")))batch.put(r);if(batch.length()==40){upload(url,key,token,batch);batch=new JSONArray();}}
  if(batch.length()>0)upload(url,key,token,batch);
  JSONArray remote=new JSONArray();String after="";
  for(;;){String path="/rest/v1/spesa_receipts?select=payload&order=id.asc&limit=200"+(after.isEmpty()?"":"&id=gt."+URLEncoder.encode(after,"UTF-8"));JSONArray page=new JSONArray(request(url,key,"GET",path,null,token));for(int j=0;j<page.length();j++)remote.put(page.getJSONObject(j).getJSONObject("payload"));if(page.length()==0)break;after=page.getJSONObject(page.length()-1).getJSONObject("payload").getString("id");if(page.length()<200)break;if(remote.length()>50000)throw new IOException("Troppi scontrini nel database.");}
  // Persist hashes only after the entire exchange succeeds; retries are idempotent.
  if(!prefs.edit().putString("sentHashes",nextHashes.toString()).commit())throw new IOException("Impossibile memorizzare lo stato della sincronizzazione.");return new JSONObject().put("receipts",remote).put("categories",categories).put("stores",stores);
 }
 private void uploadCatalog(String url,String key,String token,JSONArray batch)throws Exception{request(url,key,"POST","/rest/v1/rpc/spesa_catalog_upsert",new JSONObject().put("p_catalog",batch).toString(),token);}
 private JSONArray downloadCatalog(String url,String key,String token,String kind)throws Exception{JSONArray result=new JSONArray();String after="";for(;;){JSONArray page=new JSONArray(request(url,key,"GET","/rest/v1/spesa_catalog?select=payload&kind=eq."+kind+"&order=id.asc&limit=200"+(after.isEmpty()?"":"&id=gt."+URLEncoder.encode(after,"UTF-8")),null,token));for(int j=0;j<page.length();j++)result.put(page.getJSONObject(j).getJSONObject("payload"));if(page.length()<200)break;after=page.getJSONObject(page.length()-1).getJSONObject("payload").getString("id");if(result.length()>500)throw new IOException("Troppi nomi nel catalogo.");}return result;}
 private void upload(String url,String key,String token,JSONArray batch)throws Exception{request(url,key,"POST","/rest/v1/rpc/spesa_upsert",new JSONObject().put("p_receipts",batch).toString(),token);}
 public void completed(){prefs.edit().putString("lastSync",java.time.Instant.now().toString()).commit();}
 private String digest(String value)throws Exception{return Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);}
 private String request(String url,String key,String method,String path,String body,String token)throws Exception{
  javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new URL(url+path).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestMethod(method);c.setRequestProperty("apikey",key);c.setRequestProperty("Accept","application/json");if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
  try{if(body!=null){c.setRequestProperty("Content-Type","application/json");c.setDoOutput(true);try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}}
   int code=c.getResponseCode();if(code<200||code>=300){if(code==400&&path.contains("/auth/"))throw new IOException("Email o password non valide, oppure sessione scaduta. Riprova l’accesso.");if(code==401||code==403)throw new IOException("Accesso negato. Verifica chiave pubblica, account e autorizzazioni Supabase.");if(code==404)throw new IOException("Database non aggiornato: esegui SUPABASE_002_CATALOGHI.sql nel progetto Supabase.");throw new IOException("Supabase non disponibile (HTTP "+code+"). I dati restano sul telefono.");}
   try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(out.size()+n>32*1024*1024)throw new IOException("Risposta troppo grande.");out.write(b,0,n);}return out.toString("UTF-8");}
  }catch(java.net.UnknownHostException|java.net.SocketTimeoutException e){throw new IOException("Connessione assente o lenta. Gli acquisti sono al sicuro sul telefono: riprova più tardi.");}finally{c.disconnect();}
 }
 private javax.crypto.SecretKey key()throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(alias)){KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");gen.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());gen.generateKey();}return (javax.crypto.SecretKey)ks.getKey(alias,null);}
 private String encrypt(String value)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);}
 private String decrypt(String value)throws Exception{String[] parts=value.split(":");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));return new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);}
}
