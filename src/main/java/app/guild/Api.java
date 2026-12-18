package app.guild;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.security.keystore.*;
import android.util.Base64;
import org.json.*;
import java.net.*;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Api {
 private static final String ALIAS="VimeUtilities.dev";
 private final SharedPreferences store;
 private static volatile long reset;
 private static volatile int left=-1,limit=-1;
 private volatile String state;
 Api(Context c){
  store=c.getSharedPreferences("api",0);
  state=has()?"DEV · сохранён":"Без токена";
 }
 boolean has(){return store.contains("cipher");}
 String status(){
  long seconds=(reset-SystemClock.elapsedRealtime()+999)/1000;
  return state+(seconds>0&&left>=0?" · "+left+"/"+limit+" · "+seconds+" с":"");
 }
 private SecretKey key(boolean create)throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
  ks.load(null);
  if(!ks.containsAlias(ALIAS)&&create){
   KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
   generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
   return generator.generateKey();
  }
  return (SecretKey)ks.getKey(ALIAS,null);
 }
 private String token()throws Exception{
  if(!has())return null;
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(store.getString("iv",""),0)));
  return new String(c.doFinal(Base64.decode(store.getString("cipher",""),0)),"UTF-8");
 }
 void remove(){
  store.edit().clear().apply();
  state="Без токена";left=-1;reset=0;
 }
 static boolean isDeveloper(Object valid,String type){return Boolean.TRUE.equals(valid)&&"DEV".equals(type);}
 void verify(String input)throws Exception{
  String t=input.isEmpty()?token():input;
  if(t==null||!t.matches("[A-Za-z0-9._~-]{6,256}"))throw new IOException();
  JSONObject info=new JSONObject(request("misc/token/"+t,t));
  if(!isDeveloper(info.opt("valid"),info.optString("type")))throw new IOException();
  if(!input.isEmpty()){
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
   c.init(Cipher.ENCRYPT_MODE,key(true));
   if(!store.edit().putString("iv",Base64.encodeToString(c.getIV(),2))
    .putString("cipher",Base64.encodeToString(c.doFinal(t.getBytes("UTF-8")),2)).commit())throw new IOException();
  }
  state="DEV · подключён";
 }
 void failed(){state=left==0?"Лимит API":"Ошибка проверки API";}
 private String request(String path,String t)throws Exception{
  if(left==0&&SystemClock.elapsedRealtime()<reset)throw new IOException();
  HttpURLConnection c=(HttpURLConnection)new URL("https://api.vimeworld.com/"+path).openConnection();
  c.setConnectTimeout(9000);c.setReadTimeout(12000);
  c.setInstanceFollowRedirects(false);c.setUseCaches(false);
  if(t!=null)c.setRequestProperty("Access-Token",t);
  try{
   int code=c.getResponseCode();
   left=code==429?0:c.getHeaderFieldInt("X-RateLimit-Remaining",-1);
   limit=c.getHeaderFieldInt("X-RateLimit-Limit",-1);
   reset=SystemClock.elapsedRealtime()+1000L*Math.max(1,c.getHeaderFieldInt("X-RateLimit-Reset-After",c.getHeaderFieldInt("Retry-After",60)));
   if(code!=200)throw new IOException();
   try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    StringBuilder s=new StringBuilder();String l;
    while((l=in.readLine())!=null)s.append(l);
    String body=s.toString();
    if(body.startsWith("{")){
     JSONObject error=new JSONObject(body).optJSONObject("error");
     if(error!=null){
      if(error.optInt("error_code")==2)left=0;
      throw new IOException();
     }
    }
    return body;
   }
  }finally{c.disconnect();}
 }
 JSONObject roster(String kind,String query,int only)throws Exception{
  return roster(kind,query,only,null);
 }
 JSONObject roster(String kind,String query,int only,String actor)throws Exception{
  if(!kind.matches("name|tag|id")||query.isEmpty())throw new IOException();
  String t=token();
  JSONObject g=new JSONObject(request("guild/get?"+kind+"="+URLEncoder.encode(query,"UTF-8"),t));
  if(!query.equalsIgnoreCase(g.optString(kind,""))||g.getInt("id")<=0)throw new IOException();
  JSONArray members=g.getJSONArray("members");
  JSONObject live=new JSONObject();
  int actorId=-1;
  if(actor!=null){
   for(int i=0;i<members.length();i++){
    JSONObject m=members.getJSONObject(i),u=m.getJSONObject("user");
    if(!actor.equalsIgnoreCase(u.getString("username")))continue;
    if(!m.getString("status").matches("LEADER|DEPUTY|OFFICER"))throw new IOException("role");
    actorId=u.getInt("id");
   }
   if(actorId<=0||actorId==only)throw new IOException("account");
  }
  for(int i=0;i<members.length();i+=50){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   StringBuilder ids=new StringBuilder();
   for(int j=i;j<Math.min(i+50,members.length());j++){
    int id=members.getJSONObject(j).getJSONObject("user").getInt("id");
    if(only>0&&id!=only&&id!=actorId)continue;
    if(ids.length()>0)ids.append(',');
    ids.append(id);
   }
   if(ids.length()==0)continue;
   JSONArray a=new JSONArray(request("user/session/"+ids,t));
   for(int j=0;j<a.length();j++){
    JSONObject p=a.getJSONObject(j);live.put(p.getString("id"),p);
   }
  }
  if(actor!=null){
   JSONObject self=live.optJSONObject(String.valueOf(actorId));
   if(self==null||!actor.equalsIgnoreCase(self.optString("username"))||
     self.optJSONObject("guild")==null||self.getJSONObject("guild").optInt("id")!=g.getInt("id")||
     self.optJSONObject("online")==null||!self.getJSONObject("online").optBoolean("value")||
     self.getJSONObject("online").optString("game","").isEmpty())throw new IOException("session");
   live.remove(String.valueOf(actorId));
   g.put("actorGame",self.getJSONObject("online").getString("game"));
  }
  state=t==null?"Онлайн · без токена":"API · с токеном";
  return new JSONObject().put("actorGame",g.optString("actorGame")).put("id",g.getInt("id")).put("name",g.getString("name")).put("members",members).put("live",live);
 }
}
