package app.guild;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.view.Display;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import org.json.JSONArray;
import java.io.*;
import java.util.function.IntConsumer;

public class Prompt extends AccessibilityService {
 static volatile Prompt active;
 static boolean enabled(android.content.Context context){
  if(active!=null)return true;
  android.content.ComponentName expected=new android.content.ComponentName(context,Prompt.class);
  try{
   String list=android.provider.Settings.Secure.getString(context.getContentResolver(),
     android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
   if(list!=null)for(String id:list.split(":"))
    if(expected.equals(android.content.ComponentName.unflattenFromString(id)))return true;
  }catch(SecurityException ignored){}
  try{
   android.view.accessibility.AccessibilityManager manager=context.getSystemService(android.view.accessibility.AccessibilityManager.class);
   for(android.accessibilityservice.AccessibilityServiceInfo info:manager.getEnabledAccessibilityServiceList(
     android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
    String id=info.getId();
    if(id!=null&&expected.equals(android.content.ComponentName.unflattenFromString(id)))return true;
   }
  }catch(SecurityException ignored){}
  return false;
 }
 GamePanel panel;
 private long lastGame;
 boolean recentlyInGame(){
  return lastGame>0&&android.os.SystemClock.elapsedRealtime()-lastGame<120000;
 }
 private final PanelVisibility visibility=new PanelVisibility();
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable refresh=this::refreshIdle;
 private OverlayCard idle;
 private int idleWindow=-1,retries;
 void attachPanel(GamePanel task){
  timer.removeCallbacks(refresh);
  hideIdle();
  visibility.taskStarted();
  panel=task;
 }
 void detachPanel(GamePanel task){
  if(panel!=task)return;
  panel=null;
  schedule(120);
 }
 void hideForVisit(int window){
  visibility.dismiss(window);
  hideIdle();
 }
 private void hideIdle(){
  if(idle==null)return;
  OverlayCard previous=idle;idle=null;idleWindow=-1;
  if(previous.isAttachedToWindow())getSystemService(WindowManager.class).removeViewImmediate(previous);
 }
 private void schedule(long delay){
  timer.removeCallbacks(refresh);
  if(active==this&&panel==null)timer.postDelayed(refresh,delay);
 }
 private void refreshIdle(){
  if(active!=this||panel!=null)return;
  try{
   AccessibilityNodeInfo root=GamePanel.gameRoot(this,true);
   int window=root==null?-1:root.getWindowId();
   if(root!=null)lastGame=android.os.SystemClock.elapsedRealtime();
   if(idleWindow!=window||idle!=null&&!idle.isAttachedToWindow())hideIdle();
   if(visibility.showIdle(window,android.provider.Settings.canDrawOverlays(this),panel!=null)){
    if(idle==null){
     OverlayCard bubble=new OverlayCard(this,false,v->openUtility(),v->hideForVisit(window));
     bubble.idle();
     WindowManager.LayoutParams layout=new WindowManager.LayoutParams(-2,-2,
       WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
       WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
     bubble.attach(getSystemService(WindowManager.class),layout);
     idle=bubble;idleWindow=window;
    }
   }else hideIdle();
   if(window>=0)schedule(500);
   else if(retries>0){retries--;schedule(300);}
   else if(recentlyInGame())schedule(1500);
  }catch(RuntimeException e){hideIdle();schedule(1500);}
 }
 private void openUtility(){
  try{
   startActivity(new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|
     Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP));
  }catch(RuntimeException e){
   android.widget.Toast.makeText(this,"Открой VimeUtilities через недавние приложения",android.widget.Toast.LENGTH_LONG).show();
  }
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  boolean windowChanged=e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
  boolean gameEvent=Main.GAME.contentEquals(String.valueOf(e.getPackageName()));
  if(windowChanged&&e.getPackageName()!=null&&!getPackageName().contentEquals(e.getPackageName())){
   AccessibilityNodeInfo root=getRootInActiveWindow();
   if(gameEvent&&GamePanel.isGame(root))lastGame=android.os.SystemClock.elapsedRealtime();
   else if(!gameEvent&&root!=null&&e.getPackageName().equals(root.getPackageName())
     &&!"com.android.systemui".contentEquals(e.getPackageName())
     &&!String.valueOf(e.getClassName()).toLowerCase(java.util.Locale.ROOT).contains("recents")){
    for(android.view.accessibility.AccessibilityWindowInfo w:getWindows()){
     if(w.isFocused()&&w.getId()==root.getWindowId()&&w.getType()==android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)
      lastGame=0;
    }
   }
  }
  if(gameEvent)retries=8;
  if(panel!=null){panel.event(e);return;}
  if(windowChanged||e.getEventType()==AccessibilityEvent.TYPE_WINDOWS_CHANGED)schedule(0);
  else if(gameEvent&&idle==null&&!timer.hasMessages(0))schedule(100);
 }
 public void onInterrupt(){
  if(panel!=null)panel.dismiss();
  timer.removeCallbacks(refresh);hideIdle();
 }
 @Override protected void onServiceConnected(){
  super.onServiceConnected();
  active=this;retries=4;schedule(0);
 }
 private void disconnect(){
  // Android may already have connected the replacement instance.
  if(active==this)active=null;
  onInterrupt();
 }
 @Override public boolean onUnbind(Intent intent){
  disconnect();
  return super.onUnbind(intent);
 }
 @Override public void onDestroy(){disconnect();super.onDestroy();}
 static void check(IntConsumer result){
  Prompt p=active;
  if(p==null||Build.VERSION.SDK_INT<30){result.accept(-1);return;}
  try{p.capture(result);}catch(Exception e){result.accept(-1);}
 }
 @android.annotation.TargetApi(30)
 private void capture(IntConsumer callback){
  takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
   public void onFailure(int error){callback.accept(-1);}
   public void onSuccess(ScreenshotResult s){
    int value=-1;
    try(HardwareBuffer h=s.getHardwareBuffer()){
     Bitmap hw=Bitmap.wrapHardwareBuffer(h,s.getColorSpace());
     if(hw!=null){
      Bitmap b=hw.copy(Bitmap.Config.ARGB_8888,false);hw.recycle();
      if(b!=null){
       try{value=match(b);}finally{b.recycle();}
      }
     }
    }catch(Exception ignored){}
    callback.accept(value);
   }
  });
 }
 private int match(Bitmap b)throws Exception{
  // Chat is left anchored. Preserve aspect and scale with the landscape height.
  int width=Math.round(707f*b.getWidth()/b.getHeight());
  if(width<900||width>2500)return -1;
  Bitmap scaled=Bitmap.createScaledBitmap(b,width,707,true);
  int[] pix=new int[1536*707];
  scaled.getPixels(pix,0,1536,0,0,Math.min(width,1536),707);
  if(scaled!=b)scaled.recycle();
  for(int i=0;i<pix.length;i++){
   int c=pix[i];pix[i]=(2*((c>>16)&255)+((c>>8)&255))/3;
  }
  JSONArray mask;
  try(BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("mask.js"),"UTF-8"))){
   mask=new JSONArray(in.readLine().substring("const mask=".length()));
  }
  int[][] offsets=new int[mask.length()][];
  for(int j=0;j<mask.length();j++){
   JSONArray block=mask.getJSONArray(j),pts=block.getJSONArray(1);
   offsets[j]=new int[pts.length()];
   for(int i=0;i<pts.length();i++){
    JSONArray point=pts.getJSONArray(i);
    offsets[j][i]=block.getInt(0)+point.getInt(0)+1536*point.getInt(1);
   }
  }
  int found=0;
  for(int y=10;y<676;y++)for(int x=-5;x<=5;x++){
   boolean pass=true;
   for(int[] points:offsets){
    int hits=0;
    for(int delta:points){
     int i=1536*y+x+delta;
     if(pix[i]>110&&pix[i]-pix[i+3072]>38)hits++;
    }
    if(hits<.56*points.length){pass=false;break;}
   }
   if(pass){
    if(found>0&&Math.abs(found-y)>4)return -1;
    found=y;
   }
  }
  return found;
 }
}
