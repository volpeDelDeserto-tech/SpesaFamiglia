package it.famiglia.spesa;

import org.json.*;
import java.util.*;
import java.time.*;

/** Portable, versioned archive. Tombstones propagate deletions across manual exchanges. */
public final class Archive {
 public static JSONObject empty() throws JSONException {return new JSONObject().put("app","spesa-famiglia").put("version",6).put("categories",Catalog.defaults()).put("stores",new JSONArray()).put("receipts",new JSONArray());}
 public static JSONObject validate(String raw) throws Exception {
  JSONObject root=new JSONObject(raw);int version=root.optInt("version",0);
  if(version<1||version>6)throw new Exception("Versione archivio non supportata");
  JSONArray arr=root.getJSONArray("receipts");if(arr.length()>50000)throw new Exception("Troppi scontrini");
  Set<String> ids=new HashSet<>();JSONArray clean=new JSONArray();
  for(int j=0;j<arr.length();j++){
   JSONObject r=arr.getJSONObject(j);String id=r.getString("id");if(!id.matches("[A-Za-z0-9._:-]{1,200}")||!ids.add(id))throw new Exception("ID scontrino non valido o ripetuto");
   String store=r.getString("store").trim();if(store.isEmpty()||store.length()>200)throw new Exception("Negozio non valido");
   String date=r.getString("date");LocalDate.parse(date);
   JSONArray items=r.getJSONArray("items");if(items.length()>500)throw new Exception("Troppi articoli nello scontrino");JSONArray rows=new JSONArray();
   for(int k=0;k<items.length();k++){
    JSONObject i=items.getJSONObject(k);String name=i.getString("name").trim(),unit=i.optString("unit","pz");double qty=i.getDouble("qty"),price=i.getDouble("price"),size=i.optDouble("size",0);
    if(name.isEmpty()||name.length()>200||!Double.isFinite(qty)||qty<=0||!Double.isFinite(price)||price<0||!Double.isFinite(size)||size<0||!Arrays.asList("kg","l","pz").contains(unit))throw new Exception("Articolo non valido");
    Object vat=i.opt("vat");Double vatValue=null;if(vat!=null&&vat!=JSONObject.NULL){vatValue=i.getDouble("vat");if(!Double.isFinite(vatValue)||vatValue<0||vatValue>100)throw new Exception("IVA non valida");}
    String pricing=i.optString("pricingUnit","pz");if(!Arrays.asList("pz","kg").contains(pricing)||("kg".equals(pricing)&&(size<=0||!"kg".equals(unit))))throw new Exception("Unità del prezzo non valida");
    double unitPrice=i.has("unitPrice")?i.getDouble("unitPrice"):price/(qty*("kg".equals(pricing)?size:1));if(!Double.isFinite(unitPrice)||unitPrice<0)throw new Exception("Prezzo unitario non valido");
    String nickname=i.optString("nickname","").trim(),category=i.optString("category","").trim(),metaUpdated=i.optString("metaUpdated","");if(nickname.length()>120||metaUpdated.length()>40||(!category.isEmpty()&&!Catalog.validName(category,80)))throw new Exception("Nome breve o categoria non validi");
    rows.put(new JSONObject().put("name",name).put("original",i.optString("original",name)).put("qty",qty).put("price",price).put("size",size).put("unit",unit).put("vat",vatValue==null?JSONObject.NULL:vatValue).put("unitPrice",unitPrice).put("pricingUnit",pricing).put("mixedPrices",i.optBoolean("mixedPrices",false)).put("nickname",nickname).put("category",category).put("classified",i.optBoolean("classified",false)).put("metaUpdated",metaUpdated));
   }
   Object photo=r.opt("photo");if(photo!=null&&photo!=JSONObject.NULL){String p=photo.toString();if(p.length()>12000000||!p.matches("^data:image/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$"))throw new Exception("Foto non valida o non inclusa: esporta con la versione locale");}
   clean.put(new JSONObject().put("id",id).put("store",store).put("date",date).put("items",rows).put("photo",photo==null?JSONObject.NULL:photo).put("created",r.optString("created","")).put("updated",r.optString("updated","")).put("deleted",r.optBoolean("deleted",false)));
  }
  return Catalog.normalize(empty().put("receipts",clean).put("categories",root.has("categories")?root.getJSONArray("categories"):Catalog.defaults()).put("stores",root.has("stores")?root.getJSONArray("stores"):new JSONArray()));
 }
 public static JSONObject merge(JSONObject current,JSONObject incoming) throws Exception {
  LinkedHashMap<String,JSONObject> map=new LinkedHashMap<>();JSONArray old=current.getJSONArray("receipts"),next=incoming.getJSONArray("receipts");
  for(int i=0;i<old.length();i++){JSONObject r=old.getJSONObject(i);map.put(r.getString("id"),r);}
  int added=0,skipped=0,removed=0;
  for(int i=0;i<next.length();i++){JSONObject r=next.getJSONObject(i),prev=map.get(r.getString("id"));
   if(prev==null){map.put(r.getString("id"),r);added++;}
   else if(r.optBoolean("deleted")&&!prev.optBoolean("deleted")){map.put(r.getString("id"),r);removed++;}
   else if(!prev.optBoolean("deleted")&&!r.optBoolean("deleted")&&r.optString("updated",r.optString("created","")).compareTo(prev.optString("updated",prev.optString("created","")))>0){map.put(r.getString("id"),r);skipped++;}
   else if(prev.isNull("photo")&&!r.isNull("photo")&&!prev.optBoolean("deleted")){JSONObject enhanced=new JSONObject(prev.toString());enhanced.put("photo",r.get("photo"));map.put(r.getString("id"),enhanced);skipped++;}
   else skipped++;
   if(prev!=null&&!prev.optBoolean("deleted")&&!r.optBoolean("deleted")){JSONObject chosen=map.get(r.getString("id"));map.put(r.getString("id"),mergeItemMetadata(mergeItemMetadata(chosen,prev),r));}
   // A newer export from a phone without this local image must not erase it.
   if(prev!=null&&!map.get(r.getString("id")).optBoolean("deleted")&&!prev.isNull("photo")&&map.get(r.getString("id")).isNull("photo")){
    JSONObject withPhoto=new JSONObject(map.get(r.getString("id")).toString());withPhoto.put("photo",prev.get("photo"));map.put(r.getString("id"),withPhoto);
   }
  }
  JSONArray all=new JSONArray();for(JSONObject r:map.values())all.put(r);
  return new JSONObject().put("archive",Catalog.normalize(empty().put("receipts",all).put("categories",Catalog.merge(current.optJSONArray("categories"),incoming.optJSONArray("categories"))).put("stores",Catalog.merge(current.optJSONArray("stores"),incoming.optJSONArray("stores"))))).put("added",added).put("skipped",skipped).put("removed",removed);
 }
 private static JSONObject mergeItemMetadata(JSONObject chosen,JSONObject other)throws Exception {
  JSONObject result=new JSONObject(chosen.toString());JSONArray items=result.getJSONArray("items"),sources=other.getJSONArray("items");
  for(int i=0;i<Math.min(items.length(),sources.length());i++){JSONObject target=items.getJSONObject(i),source=sources.getJSONObject(i);
   if(!target.getString("name").equals(source.getString("name"))||target.getDouble("price")!=source.getDouble("price")||target.getDouble("qty")!=source.getDouble("qty"))continue;
   boolean newer=source.optString("metaUpdated","").compareTo(target.optString("metaUpdated",""))>0;
   if(newer||(!target.optBoolean("classified")&&source.optBoolean("classified"))){for(String field:Arrays.asList("nickname","category","classified","metaUpdated"))if(source.has(field))target.put(field,source.get(field));}
  }
  return result;
 }
}
