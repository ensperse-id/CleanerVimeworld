package app.guild;
import android.inputmethodservice.InputMethodService;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import android.os.SystemClock;
import android.text.InputType;

public class GuildKeys extends InputMethodService {
 static java.lang.ref.WeakReference<GuildKeys> connected=new java.lang.ref.WeakReference<>(null);
 static String pending;
 public void onDestroy(){if(connected.get()==this)connected.clear();super.onDestroy();}
 // Only permit a newly opened, empty game editor. Never retry a partial write.
 static ChatInput.Result sendCommand(GameEditor editor,long after,String command,java.util.function.BooleanSupplier valid){
  GuildKeys ime=connected.get();
  if(ime==null||ime.opened<after)return ChatInput.Result.WAIT;
  EditorInfo info=ime.getCurrentInputEditorInfo();
  if(info==null||!Main.GAME.equals(info.packageName)||!plainText(info))return ChatInput.Result.BLOCKED;
  InputConnection connection=ime.getCurrentInputConnection();
  if(connection==null)return ChatInput.Result.WAIT;
  ExtractedText t=connection.getExtractedText(new ExtractedTextRequest(),0);
  if(t==null||t.text==null)return ChatInput.Result.WAIT;
  boolean gameField=ChatInput.FIELD.equals(gameField(ime,info));
  if(t.startOffset!=0||!ChatInput.empty(t.text,gameField,t.selectionStart,t.selectionEnd))return ChatInput.Result.BLOCKED;
  String before=t.text.toString();
  if(!valid.getAsBoolean()||!connection.commitText(command,1))return ChatInput.Result.BLOCKED;
  t=connection.getExtractedText(new ExtractedTextRequest(),0);
  if(t==null||t.startOffset!=0||!ChatInput.written(before,t.text,command)||
    ime.getCurrentInputConnection()!=connection||!valid.getAsBoolean())return ChatInput.Result.BLOCKED;
  long session=ime.opened;
  return editor.stage(()->{
   if(connected.get()!=ime||session!=ime.opened||ime.getCurrentInputConnection()!=connection||!valid.getAsBoolean())return false;
   if(!editor.immediate()){
    ExtractedText current=connection.getExtractedText(new ExtractedTextRequest(),0);
   if(current==null||current.startOffset!=0||!ChatInput.matches(current.text,command,gameField)
     ||ime.getCurrentInputConnection()!=connection||!valid.getAsBoolean())return false;
   }
   if(gameField)return connection.performEditorAction(EditorInfo.IME_ACTION_DONE);
   ime.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_ENTER);
   return true;
  });
 }
 static String gameField(android.content.Context context,EditorInfo info){
  try{return context.getPackageManager().getResourcesForApplication(Main.GAME).getResourceName(info.fieldId);}
  catch(Exception unavailable){return "";}
 }
 long opened;
 static long until;
 static boolean confirming,baseline;
 int epoch;
 static long token;
 public void onStartInput(EditorInfo info,boolean restarting){
  super.onStartInput(info,restarting);
  opened=SystemClock.elapsedRealtime();
  connected=new java.lang.ref.WeakReference<>(this);
 }
 public void onFinishInput(){
  if(connected.get()==this)connected.clear();
  epoch++;super.onFinishInput();
 }
 public void onFinishInputView(boolean finishing){epoch++;super.onFinishInputView(finishing);}
 static void prepare(String n){
  token++;baseline=false;confirming=false;pending=n; until=SystemClock.elapsedRealtime()+60000;
 }
 static void clear(){token++;baseline=false;confirming=false;pending=null;until=0;}
 LinearLayout panel;
 TextView note;
 Button insert;
 public boolean onEvaluateFullscreenMode(){return false;}
 public View onCreateInputView(){
  panel=new LinearLayout(this);
  panel.setOrientation(LinearLayout.VERTICAL);
  panel.setBackgroundColor(0xff162338);
  note=new TextView(this);note.setTextColor(0xffffffff);note.setPadding(24,12,24,8);
  panel.addView(note);
  LinearLayout row=new LinearLayout(this);panel.addView(row);
  insert=button(row,"Вставить",v->put());
  button(row,"Стоп",v->{clear();update();if(Prompt.active!=null&&Prompt.active.panel!=null)Prompt.active.panel.stop();requestHideSelf(0);});
  button(row,"Клавиатуры",v->getSystemService(InputMethodManager.class).showInputMethodPicker());
  update();return panel;
 }
 Button button(LinearLayout row,String text,View.OnClickListener listener){
  Button b=new Button(this);b.setText(text);b.setOnClickListener(listener);
  row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
 }
 public void onStartInputView(EditorInfo info,boolean restarting){
  super.onStartInputView(info,restarting);update();
  if(!allowed()||Prompt.active==null)return;
  final int session=++epoch;
  final long key=token;
  final boolean second=confirming;
  if(second&&!baseline)return;
  panel.postDelayed(()->{
   if(session!=epoch||key!=token||!allowed()||!isInputViewShown())return;
   Prompt.check(y->{
    if(session!=epoch||key!=token||!allowed()||!isInputViewShown())return;
    if(!second){
     baseline=y==0;
     note.setText(baseline?"Готово · проверь ник":"Автовставка отключена для этого кика");
    }else if(y>0){
     baseline=false;
     put();
    }else note.setText("Нет однозначного запроса · проверь чат");
   });
  },700);
 }
 boolean allowed(){
  EditorInfo e=getCurrentInputEditorInfo();
  if(e==null||e.packageName==null||pending==null||until<=SystemClock.elapsedRealtime())return false;
  return e.packageName.equals(getSharedPreferences("client",0).getString("package",""))&&plainText(e);
 }
 static boolean plainText(EditorInfo e){
  int type=e.inputType&InputType.TYPE_MASK_VARIATION;
  return (e.inputType&InputType.TYPE_MASK_CLASS)==InputType.TYPE_CLASS_TEXT
    &&type!=InputType.TYPE_TEXT_VARIATION_PASSWORD&&type!=InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD&&type!=InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
 }
 void update(){
  if(panel==null)return;
  EditorInfo e=getCurrentInputEditorInfo();
  note.setText("Приложение • "+(e==null?"—":e.packageName));
  insert.setVisibility(allowed()?View.VISIBLE:View.GONE);if(allowed()&&confirming)note.setText("Только если сервер запросил подтверждение после кика "+pending);
  insert.setText(allowed()?(confirming?"/guild confirm":"/g kick "+pending):"Нет команды");
 }
 void put(){
  if(!allowed()){update();return;}
  InputConnection c=getCurrentInputConnection();
  if(c==null)return;
  ExtractedText t=c.getExtractedText(new ExtractedTextRequest(),0);
  if(t==null||t.text==null||t.startOffset!=0||t.text.length()!=0){
   note.setText("Нужно пустое поле с доступным текстом. Используй буфер обмена.");return;
  }
  boolean ready=baseline;String who=pending;
  boolean second=confirming;
  String cmd=second?"/guild confirm":"/g kick "+who;
  clear();
  boolean ok=c.commitText(cmd,1);
  if(ok&&!second){
   baseline=ready;pending=who;confirming=true;until=SystemClock.elapsedRealtime()+30000;
   panel.postDelayed(this::update,30100);
  }
  update();
  note.setText(ok?"Вставлено "+cmd+" · Проверь и отправь вручную":"Вставка недоступна");
  getSystemService(InputMethodManager.class).showInputMethodPicker();
 }
}
