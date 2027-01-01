package it.famiglia.spesa;
import java.net.URI;
import org.json.*;
/** Validated release manifest; it cannot redirect the app to arbitrary sites. */
public final class UpdateInfo {
 public final long code,size;public final String version,url,sha256;
 public static String repository(String value)throws Exception{if(value==null||!value.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}"))throw new Exception("Repository aggiornamenti non configurato: compila l’app tramite GitHub Actions.");return value;}
 public UpdateInfo(String raw,String repo,long installed)throws Exception{
  repository(repo);JSONObject j=new JSONObject(raw);code=j.getLong("versionCode");size=j.getLong("sizeBytes");version=j.getString("versionName");url=j.getString("apkUrl");sha256=j.getString("sha256").toLowerCase(java.util.Locale.ROOT);
  URI u=new URI(url);if(!"https".equals(u.getScheme())||!"github.com".equals(u.getHost())||u.getPort()!=-1||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!u.getPath().startsWith("/"+repo+"/releases/download/")||!u.getPath().endsWith(".apk")||u.getPath().contains("/../")||!sha256.matches("[0-9a-f]{64}")||size<=0||size>200L*1024*1024||code<=0||version.length()>40)throw new Exception("Informazioni aggiornamento non valide.");
 }
 public boolean newerThan(long installed){return code>installed;}
}
