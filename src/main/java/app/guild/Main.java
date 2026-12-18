package app.guild;
import android.app.*;
import android.content.*;
import android.webkit.*;
import android.os.Bundle;
import android.os.Build;
import android.provider.DocumentsContract;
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
 void closePanel(){
  if(panel!=null){panel.close();panel=null;}
  if(pending!=null)pending.cancel(true);
 }
 private static final int PICK_LOG=104,OVERLAY=105,ACCESS=106;
 private boolean overlayAllowed(){return android.provider.Settings.canDrawOverlays(this);}
 private void askOverlay(){
  try{
   startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
    Uri.parse("package:"+getPackageName())),OVERLAY);
  }catch(ActivityNotFoundException e){toast("Разреши показ поверх других приложений в настройках Android");}
 }
 Uri gameLog(){
  String value=getPreferences(0).getString("gameLog",null);
  return value==null?null:Uri.parse(value);
 }
 private void pickLog(){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  // Hint for the system picker only. The game provider uses absolute paths as document IDs.
  String base=Build.VERSION.SDK_INT>=29?"Android/data/"+GAME+"/files":"games/Amethyst";
  File logs=new File(android.os.Environment.getExternalStorageDirectory(),base+"/.minecraft/logs");
  i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
    DocumentsContract.buildDocumentUri(GameLog.AUTHORITY,logs.getAbsolutePath()));
  i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
  try{startActivityForResult(i,PICK_LOG);}
  catch(ActivityNotFoundException|SecurityException e){toast("Не удалось открыть выбор файла");}
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==OVERLAY||request==ACCESS){js("setupChanged()");return;}
  if(request!=PICK_LOG||result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  try{
   if(!GameLog.AUTHORITY.equals(uri.getAuthority())||!"content".equals(uri.getScheme()))
    throw new IOException();
   try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
    if(c==null||!c.moveToFirst()||!"latest.log".equalsIgnoreCase(c.getString(0)))throw new IOException();
   }
   getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
   Uri previous=gameLog();
   getPreferences(0).edit().putString("gameLog",uri.toString()).apply();
   if(previous!=null&&!uri.equals(previous))try{
    getContentResolver().releasePersistableUriPermission(previous,Intent.FLAG_GRANT_READ_URI_PERMISSION);
   }catch(SecurityException ignored){}
   js("setupChanged()");toast("Журнал VimeWorld выбран");
  }catch(Exception e){toast("Выбери latest.log в разделе VimeWorld → logs");}
 }
 boolean available(){
  try{getPackageManager().getApplicationInfo(GAME,0);}
  catch(Exception e){toast("Откройте VimeWorld и зайдите на сервер MiniGames");return false;}
  if(Prompt.active==null){toast("Включи службу «Гильдия · проверка запроса»");return false;}
  return true;
 }
 void installPanel(boolean dev,float x,float y,int delay,int timeout){
  closePanel();GuildKeys.clear();
  if(Prompt.active==null||!overlayAllowed()){js("queue?.stop()");return;}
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
  @JavascriptInterface public void keyboard(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)));}
  @JavascriptInterface public void reset(){runOnUiThread(GuildKeys::clear);}
  @JavascriptInterface public String status(){return api.status();}
  @JavascriptInterface public void token(){runOnUiThread(Main.this::tokenDialog);}
  @JavascriptInterface public void verify(){verifyToken("");}
  @JavascriptInterface public void remove(){work.execute(()->{api.remove();toast("Токен удалён");});}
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
  @JavascriptInterface public void chooseLog(){runOnUiThread(Main.this::pickLog);}
  @JavascriptInterface public boolean chatConnected(){return Prompt.active!=null;}
  @JavascriptInterface public boolean panelAllowed(){return overlayAllowed();}
  @JavascriptInterface public boolean restrictedSettings(){return Build.VERSION.SDK_INT>=33;}
  @JavascriptInterface public boolean journalChosen(){
   Uri uri=gameLog();
   return uri!=null&&checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),
     Intent.FLAG_GRANT_READ_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
  }
  @JavascriptInterface public boolean panel(int guild,String approved,float x,float y,int delay,int timeout){
   if(!available())return false;
   if(!overlayAllowed()){toast("Разреши показ панели");return false;}
   if(!journalChosen()){toast("Выбери журнал VimeWorld");return false;}
   if(x<=0||x>30||y<1||y>99||guild<1||timeout<3000||delay<250)return false;
   runOnUiThread(()->{
    installPanel(false,x,y,delay,timeout);
    if(panel==null)return;
    try{panel.approve(guild,new JSONArray(approved));}
    catch(Exception e){panel.stop();return;}
    // Only background our own task. Never start or recreate a game activity.
    if(Prompt.lastWasGame)moveTaskToBack(true);
   });return true;
  }
  @JavascriptInterface public void kick(int run,int serial,int user,String name){
   runOnUiThread(()->{
    if(panel!=null)panel.kick(run,serial,user,name);
   });
  }
  @JavascriptInterface public String history(){return getPreferences(0).getString("history","Запусков пока нет");}
  @JavascriptInterface public void report(String line,String journal){
   getPreferences(0).edit().putString("history",journal).apply();
   runOnUiThread(()->{if(panel!=null)panel.update(line);});
  }
  @JavascriptInterface public void finishRun(){
   runOnUiThread(()->{
    if(panel!=null&&!panel.isClosed())toast("Очередь завершена. Отчёт в VimeUtilities");
    closePanel();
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
     JSONObject g=api.roster("id",String.valueOf(guild),user,active.actor);
     if(!active.sameServer(g.getString("actorGame")))throw new IOException("session");
     JSONObject p=g.getJSONObject("live").optJSONObject(String.valueOf(user));
     if(checkSkin&&p!=null&&!Thread.currentThread().isInterrupted())
      p.put("skin",skins.check(p.getString("username")));
     data=g.toString();
    }
    catch(Exception e){
     String message="Ошибка API или неполные данные";
     if("session".equals(e.getMessage()))message="Сессия MiniGames не подтверждена или изменилась";
     if("account".equals(e.getMessage()))message="Аккаунт не найден в выбранной гильдии";
     if("role".equals(e.getMessage()))message="Недостаточная роль в гильдии";
     String reason=message;
     runOnUiThread(()->{if(panel==active)active.abort(reason);});return;
    }
    if(Thread.currentThread().isInterrupted()||panel!=active)return;
    js("checked("+run+","+serial+","+JSONObject.quote(data)+")");
   });
  }
 }
}
