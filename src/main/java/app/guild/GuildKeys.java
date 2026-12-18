package app.guild;
import android.inputmethodservice.InputMethodService;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import android.os.SystemClock;
import android.text.InputType;

public class GuildKeys extends InputMethodService {
 static String pending;
 static long until;
 static boolean confirming,baseline;
 int epoch;
 static long token;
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
  button(row,"Стоп",v->{clear();update();requestHideSelf(0);});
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
  int type=e.inputType&InputType.TYPE_MASK_VARIATION;
  return e.packageName.equals(getSharedPreferences("client",0).getString("package",""))
    &&(e.inputType&InputType.TYPE_MASK_CLASS)==InputType.TYPE_CLASS_TEXT
    &&type!=InputType.TYPE_TEXT_VARIATION_PASSWORD&&type!=InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD&&type!=InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
 }
 void update(){
  if(panel==null)return;
  EditorInfo e=getCurrentInputEditorInfo();
  note.setText("Приложение • "+(e==null?"—":e.packageName));
  insert.setEnabled(allowed());if(allowed()&&confirming)note.setText("Только если сервер запросил подтверждение после кика "+pending);
  insert.setText(allowed()?(confirming?"/g confirm":"/g kick "+pending):"Нет команды");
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
  String cmd=second?"/g confirm":"/g kick "+who;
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
