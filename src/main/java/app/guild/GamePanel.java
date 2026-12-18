package app.guild;

import android.accessibilityservice.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

final class GamePanel {
 private final Main host;
 private final Prompt service;
 private final boolean dev;
 private final float x,y;
 private final int delay,timeout;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final WindowManager wm;
 private final WindowManager.LayoutParams layout=new WindowManager.LayoutParams(
  -2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
  WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
 private LinearLayout box,actions;
 private TextView label;
 private Button play;
 private boolean closed,typing,waiting,playing;
 private int window=-1;
 private long expires,opened;
 private String line="Ожидание";
 private final Set<String> old=new HashSet<>();
 private static final Pattern URL=Pattern.compile("https://[^\\s]+");

 GamePanel(Main h,Prompt p,boolean api,float x,float y,int delay,int timeout){
  host=h;service=p;dev=api;this.x=x;this.y=y;this.delay=delay;this.timeout=timeout;
  wm=p.getSystemService(WindowManager.class);
 }
 static boolean official(String url){
  try{
   java.net.URI u=new java.net.URI(url);
   return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&
    Arrays.asList("vimeworld.com","www.vimeworld.com","api.vimeworld.com","cp.vimeworld.com").contains(u.getHost());
  }catch(Exception e){return false;}
 }
 void waitForGame(){
  service.panel=this;
  expires=SystemClock.elapsedRealtime()+120000;
  timer.post(this::poll);
 }
 private static boolean isGame(AccessibilityNodeInfo root){
  if(root==null||!Main.GAME.contentEquals(String.valueOf(root.getPackageName())))return false;
  for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByViewId(Main.GAME+":id/main_game_render_view"))
   if(n.isVisibleToUser())return true;
  return false;
 }
 static boolean visible(Prompt service){
  // Android may omit a running game covered by another app.
  for(AccessibilityWindowInfo w:service.getWindows()){
   if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&isGame(w.getRoot()))return true;
  }
  return false;
 }
 private AccessibilityNodeInfo game(){
  AccessibilityNodeInfo root=service.getRootInActiveWindow();
  if(!isGame(root)||(window!=-1&&root.getWindowId()!=window))return null;
  return root;
 }
 private boolean online(){
  ConnectivityManager cm=service.getSystemService(ConnectivityManager.class);
  NetworkCapabilities c=cm.getNetworkCapabilities(cm.getActiveNetwork());
  return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
 }
 private void poll(){
  if(closed)return;
  try{
   AccessibilityNodeInfo root=game();
   if(box==null){
    if(root!=null){
     window=root.getWindowId();show();
    }else if(SystemClock.elapsedRealtime()>expires){
     host.toast("Откройте VimeWorld и зайдите на сервер MiniGames");stop();return;
    }
   }else if(root==null||!online()){stop();return;}
   if(waiting&&SystemClock.elapsedRealtime()>expires){
    finishDev("Нет доступной ссылки. Проверь чат и введи DEV вручную.");return;
   }
   timer.postDelayed(this::poll,350);
  }catch(Exception e){stop();}
 }
 void event(AccessibilityEvent event){
  if(closed||box==null)return;
  if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&game()==null){stop();return;}
  if(!waiting||!Main.GAME.equals(String.valueOf(event.getPackageName())))return;
  AccessibilityNodeInfo root=game();
  if(root==null||SystemClock.elapsedRealtime()>expires)return;
  Set<String> fresh=links(root);
  fresh.removeAll(old);
  if(fresh.size()>1){finishDev("Несколько ссылок. Проверь чат вручную.");return;}
  if(fresh.size()==1){
   host.link=fresh.iterator().next();
   finishDev("Проверь ссылку в VimeUtilities");
  }
 }
 private Set<String> links(AccessibilityNodeInfo root){
  Set<String> out=new HashSet<>();
  for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText("https://")){
   if(n.isEditable()||n.isPassword()||!n.isVisibleToUser())continue;
   Matcher m=URL.matcher(String.valueOf(n.getText()));
   while(m.find())if(official(m.group()))out.add(m.group());
  }
  return out;
 }
 private void finishDev(String message){
  host.notice=message;host.toast(message);close();
  // Bring only the existing utility task back. Never launch the game.
  try{
   for(android.app.ActivityManager.AppTask t:host.getSystemService(android.app.ActivityManager.class).getAppTasks())
    if(t.getTaskInfo().id==host.getTaskId()){t.moveToFront();break;}
  }catch(Exception ignored){}
 }
 private boolean hasEditor(AccessibilityNodeInfo root){
  AccessibilityNodeInfo n=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  return n!=null&&n.isEditable();
 }
 private void openChat(){
  if(typing||closed)return;
  AccessibilityNodeInfo root=game();
  if(root==null||!online()||hasEditor(root)){stop();return;}
  Rect r=new Rect();root.getBoundsInScreen(r);
  if(r.width()<=r.height()||x<=0||x>30||y<1||y>99){stop();return;}
  opened=SystemClock.elapsedRealtime();old.addAll(links(root));typing=true;play.setEnabled(false);
  Path path=new Path();path.moveTo(r.left+r.width()*x/100,r.top+r.height()*y/100);
  GestureDescription tap=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,70)).build();
  if(!service.dispatchGesture(tap,new AccessibilityService.GestureResultCallback(){
   public void onCancelled(GestureDescription g){stop();}
   public void onCompleted(GestureDescription g){if(!closed)timer.postDelayed(GamePanel.this::enterDev,delay);}
  },timer))stop();
 }
 private AccessibilityNodeInfo editor(String expected){
  AccessibilityNodeInfo root=game();
  if(root==null||!online())return null;
  AccessibilityNodeInfo n=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  if(n==null||!n.isEditable()||n.isPassword()||!n.isVisibleToUser()||
    !Main.GAME.equals(String.valueOf(n.getPackageName()))||
    !expected.equals(n.getText()==null?"":n.getText().toString()))return null;
  return n;
 }
 private void enterDev(){
  if(closed)return;
  AccessibilityNodeInfo n=editor("");
  if(n==null||Build.VERSION.SDK_INT<30){
   AccessibilityNodeInfo current=game();
   if(current==null||!online()){stop();return;}
   old.addAll(links(current));
   if(!GuildKeys.sendDev(opened)){finishDev("Нет доступа к чату. Проверь поле и введи /api dev вручную.");return;}
   waiting=true;expires=SystemClock.elapsedRealtime()+timeout;
   update("Ожидание ссылки DEV");return;
  }
  Bundle args=new Bundle();
  args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"/api dev");
  if(!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)){
   finishDev("Нет доступного поля чата. Отправь /api dev вручную.");return;
  }
  timer.postDelayed(()->{
   if(closed)return;
   AccessibilityNodeInfo field=editor("/api dev");
   if(field==null||!field.equals(n)){stop();return;}
   AccessibilityNodeInfo current=game();
   if(current==null){stop();return;}
   old.addAll(links(current));
   waiting=true;expires=SystemClock.elapsedRealtime()+timeout;
   update("Ожидание ссылки DEV");
   if(!field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()))
    finishDev("Отправка недоступна. Проверь чат вручную.");
  },200);
 }
 void update(String text){
  line=text;
  if(label!=null&&actions.getVisibility()==View.VISIBLE)label.setText(line);
 }
 private Button button(String text,View.OnClickListener listener){
  Button b=new Button(service);b.setText(text);b.setAllCaps(false);b.setTextSize(13);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setTextColor(Color.WHITE);
  b.setBackgroundColor(0xff19569b);b.setOnClickListener(listener);actions.addView(b);return b;
 }
 private void show(){
  box=new LinearLayout(service);box.setOrientation(LinearLayout.VERTICAL);
  box.setBackgroundColor(0xf0102040);box.setPadding(8,8,8,8);
  label=new TextView(service);label.setTextColor(0xff91dcff);label.setTextSize(13);
  label.setPadding(12,10,12,10);label.setMaxWidth((int)(220*service.getResources().getDisplayMetrics().density));
  box.addView(label);actions=new LinearLayout(service);box.addView(actions);
  play=button(dev?"/api dev":"Старт",v->{
   if(game()==null||!online()){stop();return;}
   if(dev){openChat();return;}
   host.js(playing?"queue?.pause()":"queue?.start()");
   playing=!playing;play.setText(playing?"Пауза":"Продолжить");
  });
  button("Стоп",v->stop());
  update(dev?"MiniGames · запрос DEV":line);
  layout.gravity=Gravity.TOP|Gravity.END;layout.x=24;layout.y=24;
  label.setOnClickListener(v->{
   boolean hide=actions.getVisibility()==View.VISIBLE;
   actions.setVisibility(hide?View.GONE:View.VISIBLE);label.setText(hide?"VU":line);
  });
  label.setOnTouchListener(new View.OnTouchListener(){
   float a,b;int ox,oy;
   public boolean onTouch(View v,MotionEvent e){
    int dx=(int)(e.getRawX()-a),dy=(int)(e.getRawY()-b);
    if(e.getAction()==MotionEvent.ACTION_DOWN){a=e.getRawX();b=e.getRawY();ox=layout.x;oy=layout.y;}
    else if(e.getAction()==MotionEvent.ACTION_MOVE){
     layout.x=Math.max(0,ox-dx);layout.y=Math.max(0,oy+dy);wm.updateViewLayout(box,layout);
    }else if(e.getAction()==MotionEvent.ACTION_UP&&Math.abs(dx)+Math.abs(dy)<12){
     v.performClick();
    }
    return true;
   }
  });
  wm.addView(box,layout);
 }
 void stop(){
  if(closed)return;
  close();
  if(!dev)host.js("queue?.stop()");
 }
 void close(){
  closed=true;timer.removeCallbacksAndMessages(null);
  if(service.panel==this)service.panel=null;
  if(box!=null&&box.isAttachedToWindow())wm.removeViewImmediate(box);
  box=null;
 }
}
