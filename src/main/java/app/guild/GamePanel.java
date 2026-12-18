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
  -2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
  WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
 private LinearLayout box,actions;
 private OverlayCard card;
 private int done,ok,missed;
 private boolean terminal;
 private volatile boolean closed,playing;
 private boolean typing,waiting,calibrating;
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
 void cancelCalibration(){if(calibrating)close();}
 void calibrate(){
  calibrating=true;
  waitForGame();
 }
 void waitForGame(){
  service.attachPanel(this);
  expires=SystemClock.elapsedRealtime()+120000;
  timer.post(this::poll);
 }
 static boolean isGame(AccessibilityNodeInfo root){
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
 // The system can temporarily mark our bubble or the keyboard as active.
 // Accept only the focused, verified game behind those two kinds of windows.
 static AccessibilityNodeInfo gameRoot(Prompt service,boolean allowKeyboard){
  AccessibilityNodeInfo root=service.getRootInActiveWindow();
  if(isGame(root))return root;
  boolean transientWindow=false;
  AccessibilityNodeInfo focused=null;
  for(AccessibilityWindowInfo w:service.getWindows()){
   if(w.isActive()){
    if(allowKeyboard&&w.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD)transientWindow=true;
    if(!w.isFocused()&&root!=null&&w.getId()==root.getWindowId()&&
      service.getPackageName().contentEquals(String.valueOf(root.getPackageName())))transientWindow=true;
   }
   if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&w.isFocused())focused=w.getRoot();
  }
  return transientWindow&&isGame(focused)?focused:null;
 }
 private AccessibilityNodeInfo game(){
  AccessibilityNodeInfo root=gameRoot(service,!calibrating&&(typing||awaiting||waiting||terminal));
  return root!=null&&(window==-1||root.getWindowId()==window)?root:null;
 }
 private boolean online(){
  ConnectivityManager cm=service.getSystemService(ConnectivityManager.class);
  NetworkCapabilities c=cm.getNetworkCapabilities(cm.getActiveNetwork());
  return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
 }
 private boolean pendingStart(){
  return PanelVisibility.mayReattach(playing,typing,waiting,calibrating);
 }
 private void hideCard(){
  if(box!=null&&box.isAttachedToWindow())wm.removeViewImmediate(box);
  box=null;card=null;
 }
 private void poll(){
  if(closed)return;
  try{
   AccessibilityNodeInfo root=game();
   // During rotation the rendering window can disappear or acquire a new id.
   // Only an untouched queue may be attached again.
   if(pendingStart()&&box!=null&&(root==null||!box.isAttachedToWindow())){
    hideCard();window=-1;
    expires=SystemClock.elapsedRealtime()+120000;
   }
   if(!android.provider.Settings.canDrawOverlays(host)){abort("Нет разрешения на панель");return;}
   if(!dev&&typing&&SystemClock.elapsedRealtime()>deadline){abort("Таймаут открытия чата");return;}
   if(calibrating&&SystemClock.elapsedRealtime()>expires){stop();return;}
   if(box==null){
    if(root!=null&&calibrating){
     Rect bounds=new Rect();root.getBoundsInScreen(bounds);
     if(bounds.width()>bounds.height()&&!hasEditor(root)){
      window=root.getWindowId();
      showCalibration(bounds);
     }
    }else if(root!=null){
     Rect bounds=new Rect();root.getBoundsInScreen(bounds);
     if(bounds.width()>bounds.height()){
      window=root.getWindowId();show();
     }
    }
    if(box==null&&SystemClock.elapsedRealtime()>expires){
     host.toast("Откройте VimeWorld и зайдите на сервер MiniGames");stop();return;
    }
   }else if(root==null||!box.isAttachedToWindow()){abort("Окно игры недоступно");return;}
   else if(!calibrating&&!online()){abort("Потеряно соединение");return;}
   if(playing){
    watchProgress();
    if(closed)return;
   }
   if(waiting&&SystemClock.elapsedRealtime()>expires){
    finishAndReturn("Нет доступной ссылки. Проверь чат и введи DEV вручную.");return;
   }
   timer.postDelayed(this::poll,350);
  }catch(Exception e){abort("Не удалось проверить окно игры");}
 }
 void event(AccessibilityEvent event){
  if(closed||box==null||pendingStart())return;
  if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&game()==null){abort("Потерян фокус игры");return;}
  if(!waiting||!Main.GAME.equals(String.valueOf(event.getPackageName())))return;
  AccessibilityNodeInfo root=game();
  if(root==null||SystemClock.elapsedRealtime()>expires)return;
  Set<String> fresh=links(root);
  fresh.removeAll(old);
  if(fresh.size()>1){finishAndReturn("Несколько ссылок. Проверь чат вручную.");return;}
  if(fresh.size()==1){
   host.link=fresh.iterator().next();
   finishAndReturn("Проверь ссылку в VimeUtilities");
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
 private void finishAndReturn(String message){
  host.notice=message;host.toast(message);close();
  returnToUtility();
 }
 private void returnToUtility(){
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
 private final Map<Integer,String> approved=new LinkedHashMap<>();
 private final Set<Integer> attempted=java.util.concurrent.ConcurrentHashMap.newKeySet();
 private volatile int guild;
 private int run,serial;
 private String target,stagedCommand;
 private AccessibilityNodeInfo stagedEditor;
 private CommandPair pair;
 boolean holdText;
 private boolean awaiting;
 private long deadline,inputDeadline;
 private long progressBy,wakeAt;
 private Runnable wake;
 private String phase="";
 private String waitLabel="";
 private void cancelWake(){
  if(wake!=null)timer.removeCallbacks(wake);
  wake=null;wakeAt=0;
 }
 void schedule(int generation,int ticket,int ms){
  if(closed||!playing||ms<1||ms>300000)return;
  if(!"Лимит API".equals(phase))return;
  cancelWake();
  wakeAt=SystemClock.elapsedRealtime()+ms;
  progressBy=wakeAt+5000;
  waitLabel=phase;
  wake=()->{
   wake=null;wakeAt=0;
   if(closed||!playing)return;
   if(!ready()){abort("Окно игры или сеть недоступны");return;}
   host.js("wakeQueue("+generation+","+ticket+")");
  };
  timer.postDelayed(wake,ms);
 }
 private void watchProgress(){
  long now=SystemClock.elapsedRealtime();
  if(progressBy>0&&now>=progressBy){
   abort("Очередь не отвечает · "+phase+". Проверь чат");return;
  }
  if(wakeAt>now)update(waitLabel+" · "+((wakeAt-now+999)/1000)+" с");
 }
 private android.view.inputmethod.EditorInfo previousEditor;
 private GameEditor input;


 void approve(int guild,org.json.JSONArray rows)throws Exception{
  if(rows.length()==0)throw new IllegalArgumentException();
  this.guild=guild;
  for(int i=0;i<rows.length();i++){
   org.json.JSONObject row=rows.getJSONObject(i);
   String name=row.getString("name");
   int id=row.getInt("id");
   if(id<=0||!name.matches("[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}")||approved.put(id,name)!=null)
    throw new IllegalArgumentException();
  }
 }
 boolean checking(int id,int user){
  return !closed&&playing&&!dev&&guild==id&&approved.containsKey(user)&&!attempted.contains(user);
 }
 private void startQueue(){
  if(playing||closed||approved.isEmpty())return;
  playing=true;card.running();update("Проверяем состав…");
  if(!ready()){abort("Окно игры недоступно");return;}
  phase="Старт";progressBy=SystemClock.elapsedRealtime()+5000;
  host.js("queue?.start()");
 }
 private boolean ready(){
  return !closed&&playing&&!dev&&game()!=null&&online()&&android.provider.Settings.canDrawOverlays(host);
 }
 void kick(int run,int serial,int user,String name){
  if(closed)return;
  if(!checking(guild,user)||!ready()||!name.equals(approved.get(user))||
    pair!=null||typing||awaiting||!attempted.add(user)){
   abort("Окно игры или очередь изменились");return;
  }
  this.run=run;this.serial=serial;target=name;
  pair=new CommandPair(name);
  deadline=SystemClock.elapsedRealtime()+timeout;
  openChat();
 }
 private void enterCommand(){
  if(closed)return;
  if(!ready()||SystemClock.elapsedRealtime()>=deadline){
   abort("Проверь окно игры и подключение");return;
  }
  String command=pair.command();
  AccessibilityNodeInfo n=editor("");
  if(n==null||Build.VERSION.SDK_INT<30||!supportsEnter(n)){
   if(!viaKeyboard(command))return;
   if(holdText)waitForEnter(input::submit);
   else if(input.submit())sent();
   else abort("Ввод прерван перед Enter");

   return;
  }
  Bundle args=new Bundle();
  args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,command);
  if(!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)){abort("Не удалось ввести команду");return;}
  stagedEditor=n;stagedCommand=command;
  waitForEnter(()->{
   AccessibilityNodeInfo field=editor(command);
   if(field==null){input.failure="Поле чата недоступно или текст изменился";return false;}
   if(!field.equals(n)&&!(ChatInput.FIELD.equals(n.getViewIdResourceName())&&ChatInput.FIELD.equals(field.getViewIdResourceName()))){
    input.failure="Фокус перешёл в другое поле";return false;
   }
   input.failure="Android отклонил Enter";
   return field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
  });
 }
 private void waitForEnter(java.util.function.BooleanSupplier submit){
  int hold=holdText?pair.beforeEnterMs():160;
  deadline=inputDeadline=SystemClock.elapsedRealtime()+hold+timeout;
  update(target+" · "+(pair.confirming()?"подтверждение":"кик")+" · Enter через "+hold/1000+" с");
  timer.postDelayed(()->{
   if(closed)return;
   try{
    String step=pair.confirming()?"Подтверждение":"Кик";
    if(!typing||!ready()){abort(step+" · Окно игры или сеть недоступны");return;}
    if(SystemClock.elapsedRealtime()>=deadline){abort(step+" · Истекло время ввода");return;}
    if(!submit.getAsBoolean()){abort(step+" · "+input.failure);return;}
    sent();
   }catch(RuntimeException e){abort("Android прервал ввод. Проверь чат");}
  },hold);
 }
 private void sent(){
  stagedEditor=null;stagedCommand=null;

  typing=false;awaiting=true;
  deadline=SystemClock.elapsedRealtime()+timeout;
  if(pair.sent()){
   update(target+" · подтверждение");
   timer.post(this::reopenChat);
   return;
  }
  update(target+" · команды отправлены");
  awaiting=false;target=null;pair=null;
  progressBy=SystemClock.elapsedRealtime()+5000;
  host.js("completed("+run+","+serial+")");
 }
 private void reopenChat(){
  if(closed)return;
  try{
   if(!ready()||SystemClock.elapsedRealtime()>=deadline){
    abort("Не удалось продолжить подтверждение. Проверь чат");return;
   }
   for(AccessibilityWindowInfo window:service.getWindows()){
    if(window.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD){
     timer.postDelayed(this::reopenChat,50);return;
    }
   }
   AccessibilityNodeInfo root=game();
   if(root!=null&&hasEditor(root)){timer.postDelayed(this::reopenChat,50);return;}
   awaiting=false;
   openChat();
  }catch(RuntimeException e){abort("Проверь окно игры");}
 }
 void abort(String reason){
  if(closed)return;
  boolean unknown=target!=null&&(awaiting||pair!=null&&pair.confirming()||stagedEditor!=null);
  String msg=reason+(unknown?" · не повторяй команду до проверки чата":"");
  finish(msg);
  if(!terminal)host.toast(msg);
  if(!dev&&!calibrating)host.js("queue?.stop("+org.json.JSONObject.quote(msg)+")");
 }
 private void openChat(){
  if(typing||closed)return;
  AccessibilityNodeInfo root=game();
  if(root==null||!online()){abort("Окно игры или сеть недоступны");return;}
  if(hasEditor(root)){abort("Поле ввода уже открыто. Закрой чат");return;}
  Rect r=new Rect();root.getBoundsInScreen(r);
  if(r.width()<=r.height()||x<=0||x>30||y<1||y>99){abort("Проверь ориентацию и кнопку чата");return;}
  int[] pos=new int[2];box.getLocationOnScreen(pos);
  if(new Rect(pos[0],pos[1],pos[0]+box.getWidth(),pos[1]+box.getHeight()).contains(
      (int)(r.left+r.width()*x/100),(int)(r.top+r.height()*y/100))){
   abort("Панель закрывает чат. Перемести её и проверь очередь");return;
  }
  previousEditor=Build.VERSION.SDK_INT>=33?AndroidEditor.current(service):null;
  int pause=dev||holdText?0:pair.beforeEnterMs();
  int wait=delay+pause;
  input=new GameEditor(!dev&&!holdText);
  opened=SystemClock.elapsedRealtime();typing=true;
  inputDeadline=opened+wait+Math.min(timeout,4500);
  if(!dev)deadline+=wait;
  if(!dev)inputDeadline=Math.min(inputDeadline,deadline);
  if(dev){old.addAll(links(root));card.action.setEnabled(false);}
  else if(pause>0)update(target+(pair.confirming()?" · подтверждение":" · кик")+" через "+wait/1000f+" с");
  else update(target+(pair.confirming()?" · подтверждение":" · открываем чат"));
  Path path=new Path();path.moveTo(r.left+r.width()*x/100,r.top+r.height()*y/100);
  GestureDescription tap=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,70)).build();
  if(!service.dispatchGesture(tap,new AccessibilityService.GestureResultCallback(){
   public void onCancelled(GestureDescription g){abort("Android отменил касание чата");}
   public void onCompleted(GestureDescription g){if(!closed)timer.postDelayed(GamePanel.this::tryInput,wait);}
  },timer))abort("Не удалось нажать кнопку чата");
 }
 private boolean supportsEnter(AccessibilityNodeInfo field){
  return Build.VERSION.SDK_INT>=30&&field.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER);
 }
 private void tryInput(){
  if(closed)return;
  try{
   if(SystemClock.elapsedRealtime()>=inputDeadline){
    abort(host.keyboardState()==2?"Игра не передала поле ввода. Проверь чат":"Нет доступа к полю. Настройки → Запасная клавиатура");return;
   }
   if(dev)enterDev();else enterCommand();
  }catch(RuntimeException e){abort("Android прервал ввод. Проверь чат");}
 }
 private boolean viaKeyboard(String command){
  java.util.function.BooleanSupplier valid=()->!closed&&typing&&SystemClock.elapsedRealtime()<inputDeadline
    &&game()!=null&&online()&&android.provider.Settings.canDrawOverlays(host)&&(dev||playing);
  ChatInput.Result result=Build.VERSION.SDK_INT>=33
    ?AndroidEditor.send(service,previousEditor,input,command,valid):ChatInput.Result.WAIT;
  if(result==ChatInput.Result.WAIT)result=GuildKeys.sendCommand(input,opened,command,valid);
  if(result==ChatInput.Result.WAIT){
   update("Подключаем ввод…");
   timer.postDelayed(this::tryInput,50);
  }else if(result==ChatInput.Result.BLOCKED)abort("Ввод не подтверждён. Проверь поле чата");
  if(result!=ChatInput.Result.STAGED)return false;
  if(dev&&!input.submit()){abort("Проверь поле чата");return false;}
  return true;
 }
 private AccessibilityNodeInfo editor(String expected){
  AccessibilityNodeInfo root=game();
  if(root==null||!online())return null;
  AccessibilityNodeInfo n=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
  if(n==null||!n.isEnabled()||!n.isFocused()||!n.isEditable()||n.isPassword()||!n.isVisibleToUser()||
    !Main.GAME.equals(String.valueOf(n.getPackageName())))return null;
  if(expected.isEmpty()){
   if(!ChatInput.empty(n.getText(),ChatInput.FIELD.equals(n.getViewIdResourceName()),
     n.getTextSelectionStart(),n.getTextSelectionEnd()))return null;
  }else if(!ChatInput.matches(n.getText(),expected,ChatInput.FIELD.equals(n.getViewIdResourceName())))return null;
  return n;
 }
 private void enterDev(){
  if(closed)return;
  AccessibilityNodeInfo n=editor("");
  if(n==null||Build.VERSION.SDK_INT<30||!supportsEnter(n)){
   AccessibilityNodeInfo current=game();
   if(current==null||!online()){stop();return;}
   old.addAll(links(current));
   if(!viaKeyboard("/api dev"))return;
   waiting=true;expires=SystemClock.elapsedRealtime()+timeout;
   update("Ожидание ссылки DEV");return;
  }
  Bundle args=new Bundle();
  args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"/api dev");
  if(!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)){
   finishAndReturn("Нет доступного поля чата. Отправь /api dev вручную.");return;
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
    finishAndReturn("Отправка недоступна. Проверь чат вручную.");
  },200);
 }
 void update(String text){
  line=text;
  if(card!=null&&!closed)card.status.setText(line);
 }
 private Button button(String text,View.OnClickListener listener){
  Button b=new Button(service);b.setText(text);b.setAllCaps(false);b.setTextSize(13);
  float dp=service.getResources().getDisplayMetrics().density;
  b.setMinWidth((int)(48*dp));b.setMinimumWidth((int)(48*dp));b.setTextColor(Color.WHITE);
  b.setMinimumHeight((int)(44*dp));b.setMinHeight((int)(44*dp));b.setPadding(24,12,24,12);b.setBackgroundColor(0xff19569b);b.setOnClickListener(listener);actions.addView(b);return b;
 }
 private void showCalibration(Rect bounds){
  box=new LinearLayout(service);
  box.setGravity(Gravity.TOP|Gravity.END);
  box.setPadding(16,24,24,0);
  box.setBackgroundColor(0x26071730);
  TextView hint=new TextView(service);
  hint.setText("VimeUtilities · Коснись центра кнопки чата слева");
  hint.setTextColor(Color.WHITE);hint.setTextSize(15);
  hint.setPadding(24,22,24,22);hint.setBackgroundColor(0xf0102040);
  hint.setMaxWidth(bounds.width()/2);
  box.addView(hint);
  actions=new LinearLayout(service);box.addView(actions);
  button("Отмена",v->close());
  layout.width=layout.height=WindowManager.LayoutParams.MATCH_PARENT;
  layout.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
  if(Build.VERSION.SDK_INT>=28)layout.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
  final int slop=ViewConfiguration.get(service).getScaledTouchSlop();
  box.setOnTouchListener(new View.OnTouchListener(){
   float downX,downY;
   boolean tap;
   public boolean onTouch(View view,MotionEvent e){
    if(closed)return true;
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
     downX=e.getRawX();downY=e.getRawY();tap=true;
    }
    if(e.getPointerCount()!=1||Math.hypot(e.getRawX()-downX,e.getRawY()-downY)>slop)tap=false;
    if(e.getActionMasked()!=MotionEvent.ACTION_UP||!tap)return true;
    try{
     AccessibilityNodeInfo root=game();
     if(root==null||hasEditor(root)){close();return true;}
     Rect current=new Rect();root.getBoundsInScreen(current);
     if(!bounds.equals(current)){close();return true;}
     ChatPoint point=ChatPoint.fromTap(downX,downY,bounds.left,bounds.top,bounds.width(),bounds.height());
     if(point==null){hint.setText("Коснись кнопки чата у левого края");return true;}
     host.js("chatCalibrated("+point.x+","+point.y+")");
     finishAndReturn("Кнопка чата сохранена");
    }catch(RuntimeException ex){close();}
    return true;
   }
  });
  wm.addView(box,layout);
 }
 void progress(String phase,String name,int index,int total,int sentCount,int errors){
  if(dev||calibrating)return;
  if(playing&&!closed){
   cancelWake();
   this.phase=phase;
   long now=SystemClock.elapsedRealtime();
   if("Пауза".equals(phase))progressBy=0;
   else if("Проверка".equals(phase))progressBy=now+timeout+1500;
   else if("Выполнение".equals(phase))progressBy=now+2L*timeout+2L*delay+13000;
   else progressBy=now+5000;
  }
  done=index;ok=sentCount;missed=errors;
  if(card!=null)card.progress(index,total,sentCount,errors);
  if(!closed)update("Готово".equals(phase)?"Готово к запуску":name.isEmpty()?phase:name+" · "+phase);
 }
 private void show(){
  card=new OverlayCard(service,dev,v->{
   if(closed)return;
   if(playing){stop();return;}
   if(game()==null){abort("Окно игры недоступно");return;}
   if(!online()){abort("Нет соединения");return;}
   if(dev)openChat();else startQueue();
  },v->{service.hideForVisit(window);dismiss();});
  box=card;
  card.progress(done,approved.size(),ok,missed);
  update(dev?"MiniGames · запрос DEV":line);
  card.attach(wm,layout);
 }
 void stop(){
  if(!closed)abort("Остановлено");
 }
 void dismiss(){
  if(!closed)abortAndHide();
  else close();
 }
 private void abortAndHide(){
  boolean cancel=!calibrating&&!dev;
  boolean unknown=target!=null&&(awaiting||pair!=null&&pair.confirming()||stagedEditor!=null);
  close();
  if(cancel)host.js(unknown?"queue?.stop('Остановлено · проверь чат перед повтором')":"queue?.stop()");
 }
 boolean isClosed(){return closed;}
 void finish(String reason){
  if(closed)return;
  boolean show=false;
  try{show=card!=null&&!dev&&!calibrating&&game()!=null;}
  catch(RuntimeException ignored){}
  release(show);
  if(show){
   card.result(reason,v->returnToUtility());
   timer.postDelayed(this::watchResult,350);
  }
 }
 private void watchResult(){
  if(!terminal)return;
  try{
   if(Prompt.active!=service||game()==null||!android.provider.Settings.canDrawOverlays(host)){close();return;}
   timer.postDelayed(this::watchResult,350);
  }catch(RuntimeException e){close();}
 }
 void close(){release(false);}
 private void release(boolean keep){
  if(closed&&!terminal)return;
  terminal=keep;
  closed=true;timer.removeCallbacksAndMessages(null);
  if(!dev&&!calibrating&&host.panel==this&&host.pending!=null)host.pending.cancel(true);
  if(calibrating)host.js("calibrationEnded()");
  if(stagedEditor!=null){
   try{
    AccessibilityNodeInfo field=editor(stagedCommand);
    if(stagedEditor.equals(field)){
     Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"");
     field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args);
    }
   }catch(RuntimeException ignored){}
   stagedEditor=null;
  }
  if(keep)return;
  service.detachPanel(this);
  hideCard();
 }
}
