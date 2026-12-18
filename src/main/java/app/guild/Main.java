package app.guild;
import android.app.*;
import android.content.*;
import android.webkit.*;
import android.os.Bundle;
import android.os.Build;
import org.json.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.InputType;
import android.net.*;
import java.io.*;
import java.util.concurrent.*;

public class Main extends Activity {
 WebView view;
 Api api;
 volatile Future<?> pending;
 volatile GamePanel panel;
 String notice;
 String link;
 private static final String DEVELOPER_URL="https://t.me/enspers";
 static final String GAME="com.vimeworld.launcher";
 final Skins skins=new Skins();
 final ThreadPoolExecutor skinPool=(ThreadPoolExecutor)Executors.newFixedThreadPool(3);
 volatile int skinBatch;
 ExecutorService work=Executors.newSingleThreadExecutor();
 public void onCreate(Bundle b){
  super.onCreate(b);
  releaseLegacyAccess();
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
  js("if(typeof setupChanged==='function')setupChanged()");
  if(notice!=null){toast(notice);notice=null;}
  if(link!=null){
   String page=link;link=null;
   new AlertDialog.Builder(this).setTitle("Ссылка из чата")
    .setMessage("Проверь ответ на /api dev в игре. Открыть страницу "+Uri.parse(page).getHost()+"?")
    .setPositiveButton("Открыть",(d,w)->openPage(page)).setNegativeButton("Отмена",null).show();
  }
 }
 public void onDestroy(){
  closePanel();skinPool.shutdownNow();work.shutdownNow();view.destroy();super.onDestroy();
 }
 void toast(String text){
  runOnUiThread(()->Toast.makeText(this,text,Toast.LENGTH_LONG).show());
 }
 void js(String script){
  runOnUiThread(()->{if(!isDestroyed())view.evaluateJavascript(script,null);});
 }
 private SharedPreferences recent(){
  return getSharedPreferences("recentQueues",MODE_PRIVATE);
 }
 void rememberQueue(int guild,java.util.Collection<String> names){
  SharedPreferences.Editor edit=recent().edit();
  long now=System.currentTimeMillis();
  for(String name:names)edit.putLong(RecentQueue.key(guild,name),now);
  edit.apply();
 }
 void closePanel(){
  if(panel!=null){panel.close();panel=null;}
  if(pending!=null)pending.cancel(true);
 }
 private static final int OVERLAY=105,ACCESS=106;
 private boolean overlayAllowed(){return android.provider.Settings.canDrawOverlays(this);}
 private void askOverlay(){
  try{
   startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
    Uri.parse("package:"+getPackageName())),OVERLAY);
  }catch(ActivityNotFoundException e){toast("Разреши показ поверх других приложений в настройках Android");}
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==OVERLAY||request==ACCESS){js("setupChanged()");return;}
 }
 // Retire persisted access granted to older builds without opening any documents.
 private void releaseLegacyAccess(){
  String authority=GAME+".scoped.gamefolder";
  SharedPreferences prefs=getPreferences(0);
  SharedPreferences.Editor cleanup=prefs.edit();
  for(java.util.Map.Entry<String,?> entry:prefs.getAll().entrySet()){
   Object value=entry.getValue();
   if(value instanceof String&&((String)value).startsWith("content://"+authority+"/"))
    cleanup.remove(entry.getKey());
  }
  cleanup.apply();
  for(UriPermission permission:getContentResolver().getPersistedUriPermissions()){
   if(permission.isReadPermission()&&authority.equals(permission.getUri().getAuthority())){
    try{getContentResolver().releasePersistableUriPermission(permission.getUri(),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
    catch(SecurityException ignored){}
   }
  }
 }
 boolean available(){
  try{getPackageManager().getApplicationInfo(GAME,0);}
  catch(Exception e){toast("Откройте VimeWorld и зайдите на сервер MiniGames");return false;}
  if(Prompt.active==null){
   toast(Prompt.enabled(this)?"В специальных возможностях выключи и снова включи службу «Гильдия · проверка запроса»":"Включи службу «Гильдия · проверка запроса»");
   return false;
  }
  return true;
 }
 void installPanel(boolean dev,float x,float y,int delay,int timeout){
  closePanel();GuildKeys.clear();
  Prompt service=Prompt.active;
  if(service==null||!overlayAllowed()){js("queue?.stop()");return;}
  panel=new GamePanel(this,service,dev,x,y,delay,timeout);
  panel.waitForGame();
  if(dev)returnToGame();
 }
 void returnToGame(){
  Prompt service=Prompt.active;
  if(service==null||panel==null||panel.isClosed())return;
  try{
   if(service.recentlyInGame()&&moveTaskToBack(true)){
    GamePanel task=panel;
    view.postDelayed(()->{
     if(panel!=task||task.isClosed()||Prompt.active!=service)return;
     try{if(GamePanel.visible(service))return;}catch(RuntimeException ignored){}
     toast("Выбери открытую игру VimeWorld в недавних приложениях");
    },1800);
    return;
   }
   if(hasWindowFocus()&&service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS)){
    toast("Выбери окно VimeWorld");return;
   }
  }catch(RuntimeException ignored){}
  toast("Вернись в VimeWorld через недавние приложения");
 }
 int keyboardState(){
  ComponentName keys=new ComponentName(this,GuildKeys.class);
  String id=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
  if(id!=null&&keys.equals(ComponentName.unflattenFromString(id)))return 2;
  for(android.view.inputmethod.InputMethodInfo info:getSystemService(InputMethodManager.class).getEnabledInputMethodList())
   if(keys.equals(info.getComponent()))return 1;
  return 0;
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
  @JavascriptInterface public void appInfo(){
   runOnUiThread(()->{
    try{
     startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:"+getPackageName())));
    }catch(android.content.ActivityNotFoundException | SecurityException unavailable){
     toast("Открой Настройки → Приложения → VimeUtilities");
    }
   });
  }
  @JavascriptInterface public void access(){runOnUiThread(()->startActivityForResult(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),ACCESS));}
  @JavascriptInterface public int keyStatus(){return keyboardState();}
  @JavascriptInterface public void pickKeys(){runOnUiThread(()->getSystemService(InputMethodManager.class).showInputMethodPicker());}
  @JavascriptInterface public void keyboard(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)));}
  @JavascriptInterface public void reset(){runOnUiThread(GuildKeys::clear);}
  @JavascriptInterface public String status(){return api.status();}
  @JavascriptInterface public void token(){runOnUiThread(Main.this::tokenDialog);}
  @JavascriptInterface public void verify(){verifyToken("");}
  @JavascriptInterface public void remove(){work.execute(()->{api.remove();toast("Токен удалён");});}
  @JavascriptInterface public void calibrate(){
   runOnUiThread(()->{
    if(!available()||!overlayAllowed()||panel!=null&&!panel.isClosed()){
     js("calibrationEnded()");return;
    }
    Prompt service=Prompt.active;
    if(service==null){js("calibrationEnded()");return;}
    closePanel();
    panel=new GamePanel(Main.this,service,false,0,0,0,0);
    panel.calibrate();
    returnToGame();
   });
  }
  @JavascriptInterface public void cancelCalibration(){
   runOnUiThread(()->{if(panel!=null)panel.cancelCalibration();});
  }
  @JavascriptInterface public void automatic(float x,float y,int delay,int timeout){
   if(!overlayAllowed()){overlayPermission();return;}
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
  @JavascriptInterface public boolean showOverlayIntro(){
   SharedPreferences prefs=getPreferences(0);
   if(prefs.getBoolean("overlayIntroSeen",false))return false;
   prefs.edit().putBoolean("overlayIntroSeen",true).apply();
   return !overlayAllowed();
  }
  @JavascriptInterface public void overlayPermission(){runOnUiThread(Main.this::askOverlay);}
  @JavascriptInterface public boolean chatEnabled(){return Prompt.enabled(Main.this);}
  @JavascriptInterface public boolean chatConnected(){return Prompt.active!=null;}
  @JavascriptInterface public boolean panelAllowed(){return overlayAllowed();}
  @JavascriptInterface public boolean restrictedSettings(){return Build.VERSION.SDK_INT>=33;}
  @JavascriptInterface public String recentNames(int guild){
   SharedPreferences prefs=recent();
   SharedPreferences.Editor edit=prefs.edit();
   JSONArray names=new JSONArray();
   long now=System.currentTimeMillis();
   String prefix=guild+"/";
   for(java.util.Map.Entry<String,?> entry:prefs.getAll().entrySet()){
    String key=entry.getKey();
    if(!(entry.getValue() instanceof Long)||!RecentQueue.active((Long)entry.getValue(),now))
     edit.remove(key);
    else if(key.startsWith(prefix))names.put(key.substring(prefix.length()));
   }
   edit.apply();
   return names.toString();
  }
  @JavascriptInterface public void schedule(int run,int ticket,int ms){
   GamePanel active=panel;
   runOnUiThread(()->{if(active!=null&&panel==active)active.schedule(run,ticket,ms);});
  }
  @JavascriptInterface public boolean panel(int guild,String approved,float x,float y,int delay,int timeout){
   if(!available())return false;
   if(!overlayAllowed()){toast("Разреши показ панели");return false;}
   if(x<=0||x>30||y<1||y>99||guild<1||timeout<3000||delay<0)return false;
   runOnUiThread(()->{
    installPanel(false,x,y,delay,timeout);
    if(panel==null)return;
    try{panel.approve(guild,new JSONArray(approved));}
    catch(Exception e){panel.stop();return;}
    // Only background our own task. Never start or recreate a game activity.
    returnToGame();
   });return true;
  }
  @JavascriptInterface public void kick(int run,int serial,int user,String name){
   runOnUiThread(()->{
    if(panel!=null)panel.kick(run,serial,user,name);
   });
  }
  @JavascriptInterface public String history(){return getPreferences(0).getString("history","Запусков пока нет");}
  @JavascriptInterface public void report(String phase,String summary,String name,int index,int total,int sent,int errors){
   getPreferences(0).edit().putString("history",summary).apply();
   runOnUiThread(()->{if(panel!=null)panel.progress(phase,name,index,total,sent,errors);});
  }
  @JavascriptInterface public void finishRun(String reason){
   runOnUiThread(()->{
    if(pending!=null)pending.cancel(true);
    if(panel!=null)panel.finish(reason);
   });
  }
  @JavascriptInterface public void load(String kind,String query){
   work.execute(()->{
    try{reply(api.roster(kind,query,0).toString());}
    catch(Exception e){api.failed();reply("");}
   });
  }
  @JavascriptInterface public void scanSkins(int batch,String json){
   skinBatch=batch;
   skinPool.getQueue().clear();
   try{
    JSONArray names=new JSONArray(json);
    for(int i=0;i<names.length();i++){
     final int index=i;
     String name=names.getString(i);
     skinPool.execute(()->{
      if(batch!=skinBatch)return;
      String result=skins.check(name);
      if(batch==skinBatch)js("skinResult("+batch+","+index+","+JSONObject.quote(result)+")");
     });
    }
   }catch(JSONException|RejectedExecutionException ignored){}
  }
  @JavascriptInterface public void recheck(int guild,int user,int run,int serial,boolean checkSkin){
   if(pending!=null)pending.cancel(true);
   GamePanel active=panel;
   if(active==null||!active.checking(guild,user))return;
   pending=work.submit(()->{
    String data="";
    try{
     JSONObject g=api.roster("id",String.valueOf(guild),user);
     JSONObject p=g.getJSONObject("live").optJSONObject(String.valueOf(user));
     if(checkSkin&&p!=null&&!Thread.currentThread().isInterrupted())
      p.put("skin",skins.check(p.getString("username")));
     data=g.toString();
    }
    catch(Exception e){
     if(Thread.currentThread().isInterrupted()||panel!=active)return;
     long wait=api.retryAfter();
     if(wait>0)js("limited("+run+","+serial+","+wait+")");
     else js("checked("+run+","+serial+",'')");
     return;
    }
    if(Thread.currentThread().isInterrupted()||panel!=active)return;
    js("checked("+run+","+serial+","+JSONObject.quote(data)+")");
   });
  }
 }
}
