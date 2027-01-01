package it.famiglia.spesa;

import org.json.*;
import java.util.*;

/** Explicit data boundary. Images cannot enter requests to Supabase. */
public final class CloudData {
 private static final String[] ROOT={"id","store","date","created","updated","deleted"};
 private static final String[] ITEM={"name","original","nickname","category","classified","metaUpdated","qty","price","unitPrice","size","unit","vat","pricingUnit","mixedPrices"};
 public static JSONObject receipt(JSONObject source)throws JSONException{
  JSONObject result=new JSONObject();for(String key:ROOT)if(source.has(key))result.put(key,source.get(key));
  JSONArray items=new JSONArray(),input=source.getJSONArray("items");
  for(int j=0;j<input.length();j++){JSONObject out=new JSONObject(),item=input.getJSONObject(j);for(String key:ITEM)if(item.has(key))out.put(key,item.get(key));items.put(out);}
  result.put("items",items);return result;
 }
 public static JSONArray receipts(JSONObject archive)throws JSONException{
  JSONArray result=new JSONArray(),input=archive.getJSONArray("receipts");for(int j=0;j<input.length();j++)result.put(receipt(input.getJSONObject(j)));return result;
 }
 public static JSONObject merge(JSONObject local,JSONArray remote)throws Exception{return merge(local,remote,local.optJSONArray("categories"),local.optJSONArray("stores"));}
 public static JSONObject merge(JSONObject local,JSONArray remote,JSONArray categories,JSONArray stores)throws Exception{
  // Whitelist on download as well. A server row cannot inject an image into the local archive.
  JSONArray incoming=new JSONArray();for(int j=0;j<remote.length();j++)incoming.put(receipt(remote.getJSONObject(j)));
  JSONObject validated=Archive.validate(Archive.empty().put("receipts",incoming).put("categories",Catalog.merge(local.optJSONArray("categories"),categories)).put("stores",Catalog.merge(local.optJSONArray("stores"),stores)).toString());
  JSONObject result=Archive.merge(local,validated).getJSONObject("archive");
  Map<String,Object> photos=new HashMap<>();JSONArray original=local.getJSONArray("receipts");for(int j=0;j<original.length();j++)photos.put(original.getJSONObject(j).getString("id"),original.getJSONObject(j).opt("photo"));
  JSONArray merged=result.getJSONArray("receipts");for(int j=0;j<merged.length();j++){JSONObject r=merged.getJSONObject(j);Object photo=photos.get(r.getString("id"));r.put("photo",r.optBoolean("deleted")||photo==null?JSONObject.NULL:photo);}
  return Archive.validate(result.toString());
 }
}
