package app.guild;
import android.app.*;
import android.content.*;
import android.webkit.*;
import android.os.Bundle;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;

public class Main extends Activity {
 WebView view;
 ExecutorService work=Executors.newSingleThreadExecutor();
 public void onCreate(Bundle b){
  super.onCreate(b);
  view=new WebView(this);
  view.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
  });
  setContentView(view);
  view.getSettings().setJavaScriptEnabled(true);
  view.getSettings().setBlockNetworkLoads(true);
  view.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
  });
  view.addJavascriptInterface(new Bridge(),"Native");
  view.loadUrl("file:///android_asset/index.html");
 }
 public void onDestroy(){work.shutdownNow();view.destroy();super.onDestroy();}
 String get(String path)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL("https://api.vimeworld.com/"+path).openConnection();
  c.setConnectTimeout(9000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);
  try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
   StringBuilder s=new StringBuilder(); String l;
   while((l=in.readLine())!=null)s.append(l);
   return s.toString();
  }finally{c.disconnect();}
 }
 void reply(String data){
  runOnUiThread(()->{if(!isDestroyed())view.evaluateJavascript("done("+JSONObject.quote(data)+")",null);});
 }
 public class Bridge {
  @JavascriptInterface public String settings(){return getPreferences(0).getString("rules","{}");}
  @JavascriptInterface public void save(String s){getPreferences(0).edit().putString("rules",s).apply();}
  @JavascriptInterface public void access(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));}
  @JavascriptInterface public void keyboard(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)));}
  @JavascriptInterface public void reset(){runOnUiThread(GuildKeys::clear);}
  @JavascriptInterface public void copy(String name,String client){
   if(name.matches("[\\p{L}0-9_]{1,32}"))runOnUiThread(()->{
    GuildKeys.clear();
    if(client.matches("[a-zA-Z0-9_.]+")&&client.contains(".")){
     getSharedPreferences("client",0).edit().putString("package",client).apply();
     GuildKeys.prepare(name);
    }
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Guild","/g kick "+name));});
  }
  @JavascriptInterface public void load(String nick){
   work.execute(()->{
    try{
     JSONArray me=new JSONArray(get("user/name/"+URLEncoder.encode(nick,"UTF-8")));
     JSONObject user=me.getJSONObject(0);
     if(!user.getString("username").equalsIgnoreCase(nick))throw new IOException();
     int guild=user.getJSONObject("guild").getInt("id");
     JSONObject g=new JSONObject(get("guild/get?id="+guild));
     if(g.getInt("id")!=guild)throw new IOException();
     JSONArray members=g.getJSONArray("members");
     JSONObject live=new JSONObject();
     for(int i=0;i<members.length();i+=50){
      StringBuilder ids=new StringBuilder();
      for(int j=i;j<Math.min(i+50,members.length());j++){
       if(j>i)ids.append(',');
       ids.append(members.getJSONObject(j).getJSONObject("user").getInt("id"));
      }
      JSONArray a=new JSONArray(get("user/session/"+ids));
      for(int j=0;j<a.length();j++){
       JSONObject p=a.getJSONObject(j);live.put(p.getString("id"),p);
      }
     }
     reply(g.put("self",user.getInt("id")).put("live",live).toString());
    }catch(Exception e){reply("");}
   });
  }
 }
}
