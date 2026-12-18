package app.guild;
import android.app.*;
import android.content.*;
import android.webkit.*;
import android.os.Bundle;
import org.json.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import android.net.*;
import java.io.*;
import java.util.concurrent.*;

public class Main extends Activity {
 WebView view;
 Api api;
 volatile Future<?> pending;
 GamePanel panel;
 String notice;
 String link;
 private static final String DEVELOPER_URL="https://t.me/enspers";
 static final String GAME="com.vimeworld.launcher";
 ExecutorService work=Executors.newSingleThreadExecutor();
 public void onCreate(Bundle b){
  super.onCreate(b);
  api=new Api(this);
  view=new WebView(this);
  // Keep the entire WebView, including modal dialogs, inside the safe area.
  FrameLayout safeArea=new FrameLayout(this);
  safeArea.setBackgroundColor(0xff081934);
  safeArea.addView(view);
  safeArea.setOnApplyWindowInsetsListener((v,i)->{
   if(android.os.Build.VERSION.SDK_INT>=30){
    android.graphics.Insets edges=i.getInsets(WindowInsets.Type.systemBars()|
     WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
    v.setPadding(edges.left,edges.top,edges.right,edges.bottom);
    return WindowInsets.CONSUMED;
   }
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
    i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   return i.consumeSystemWindowInsets();
  });
  setContentView(safeArea);
  view.getSettings().setJavaScriptEnabled(true);
  view.getSettings().setAllowFileAccess(false);
  view.getSettings().setAllowContentAccess(false);
  view.getSettings().setBlockNetworkLoads(true);
  view.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    if(r.isForMainFrame()&&DEVELOPER_URL.equals(r.getUrl().toString()))openDeveloper();
    return true;
   }
  });
  view.addJavascriptInterface(new Bridge(),"Native");
  view.loadUrl("file:///android_asset/index.html");
 }
 private void openDeveloper(){
  for(String url:new String[]{"tg://resolve?domain=enspers",DEVELOPER_URL}){
   try{
    startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
    return;
   }catch(ActivityNotFoundException|SecurityException ignored){}
  }
  toast("Не удалось открыть t.me/enspers");
 }
 public void onResume(){
  super.onResume();
  if(notice!=null){toast(notice);notice=null;}
  if(link!=null){
   String page=link;link=null;
   new AlertDialog.Builder(this).setTitle("Ссылка из чата")
    .setMessage("Проверь ответ на /api dev в игре. Открыть страницу "+Uri.parse(page).getHost()+"?")
    .setPositiveButton("Открыть",(d,w)->openPage(page)).setNegativeButton("Отмена",null).show();
  }
 }
 public void onDestroy(){
  closePanel();work.shutdownNow();view.destroy();super.onDestroy();
 }
 void toast(String text){
  runOnUiThread(()->Toast.makeText(this,text,Toast.LENGTH_LONG).show());
 }
 void js(String script){
  runOnUiThread(()->{if(!isDestroyed())view.evaluateJavascript(script,null);});
 }
 void closePanel(){
  if(panel!=null){panel.close();panel=null;}
  if(pending!=null)pending.cancel(true);
 }
 boolean available(){
  try{getPackageManager().getApplicationInfo(GAME,0);}
  catch(Exception e){toast("Откройте VimeWorld и зайдите на сервер MiniGames");return false;}
  if(Prompt.active==null){toast("Включи службу «Гильдия · проверка запроса»");return false;}
  return true;
 }
 void installPanel(boolean dev,float x,float y,int delay,int timeout){
  closePanel();GuildKeys.clear();
  if(Prompt.active==null){js("queue?.stop()");return;}
  panel=new GamePanel(this,Prompt.active,dev,x,y,delay,timeout);
  panel.waitForGame();
  toast("Вернись в уже открытую игру через недавние приложения");
 }
 void openPage(String page){
  if(!GamePanel.official(page))return;
  WebView browser=new WebView(this);
  browser.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
  browser.getSettings().setAllowFileAccess(false);
  browser.getSettings().setAllowContentAccess(false);
  browser.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    if(r.isForMainFrame()&&page.equals(r.getUrl().toString()))return null;
    return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
   }
  });
  AlertDialog d=new AlertDialog.Builder(this).setView(browser)
    .setPositiveButton("Ввести токен",(a,w)->tokenDialog()).setNegativeButton("Закрыть",null).create();
  d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  d.setOnDismissListener(a->{browser.clearHistory();browser.destroy();});
  d.show();browser.loadUrl(page);
 }
 void tokenDialog(){
  EditText field=new EditText(this);
  field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  field.setSaveEnabled(false);
  field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Токен DEV").setView(field)
   .setMessage("Вставь токен с официальной страницы. После проверки он заменит сохранённый.")
   .setPositiveButton("Проверить и сохранить",(dialog,w)->{
    String input=field.getText().toString().trim();
    if(!input.isEmpty())verifyToken(input);
   }).setNegativeButton("Отмена",null).create();
  d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  d.setOnDismissListener(a->field.setText(""));
  d.show();
 }
 void verifyToken(String t){
  work.execute(()->{
   try{api.verify(t);toast("DEV · подключён");}
   catch(Exception e){api.failed();toast("Не удалось подтвердить DEV. Проверь токен, сеть и лимит.");}
  });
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
  @JavascriptInterface public String status(){return api.status();}
  @JavascriptInterface public void token(){runOnUiThread(Main.this::tokenDialog);}
  @JavascriptInterface public void verify(){verifyToken("");}
  @JavascriptInterface public void remove(){work.execute(()->{api.remove();toast("Токен удалён");});}
  @JavascriptInterface public void automatic(float x,float y,int delay,int timeout){
   if(available())runOnUiThread(()->installPanel(true,x,y,delay,timeout));
  }
  @JavascriptInterface public String gameState(){
   try{
    if(!getPackageManager().getApplicationInfo(GAME,0).enabled)return "missing";
    Prompt service=Prompt.active;
    if(service==null)return "noService";
    return GamePanel.visible(service)?"visible":"notVisible";
   }catch(android.content.pm.PackageManager.NameNotFoundException e){return "missing";}
   catch(RuntimeException e){return "unknown";}
  }
  @JavascriptInterface public boolean panel(){
   if(!available())return false;
   runOnUiThread(()->installPanel(false,0,0,0,0));return true;
  }
  @JavascriptInterface public String history(){return getPreferences(0).getString("history","Запусков пока нет");}
  @JavascriptInterface public void report(String line,String journal){
   getPreferences(0).edit().putString("history",journal).apply();
   runOnUiThread(()->{if(panel!=null)panel.update(line);});
  }
  @JavascriptInterface public void finishRun(){runOnUiThread(Main.this::closePanel);}
  @JavascriptInterface public void load(String kind,String query){
   work.execute(()->{
    try{reply(api.roster(kind,query,0).toString());}
    catch(Exception e){api.failed();reply("");}
   });
  }
  @JavascriptInterface public void recheck(int guild,int user,int run,int serial){
   if(pending!=null)pending.cancel(true);
   pending=work.submit(()->{
    String data="";
    try{data=api.roster("id",String.valueOf(guild),user).toString();}
    catch(Exception e){api.failed();}
    js("checked("+run+","+serial+","+JSONObject.quote(data)+")");
   });
  }
 }
}
