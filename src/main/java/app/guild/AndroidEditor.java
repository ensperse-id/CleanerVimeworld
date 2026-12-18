package app.guild;

import android.accessibilityservice.InputMethod;
import android.view.KeyEvent;
import android.view.inputmethod.*;
import java.util.function.BooleanSupplier;

/** Android 13+ accessibility input works alongside the user's keyboard. */
@android.annotation.TargetApi(33)
final class AndroidEditor {
 static EditorInfo current(Prompt service){
  InputMethod method=service.getInputMethod();
  return method==null?null:method.getCurrentInputEditorInfo();
 }
 static ChatInput.Result send(Prompt service,EditorInfo previous,GameEditor editor,String command,BooleanSupplier valid){
  InputMethod method=service.getInputMethod();
  EditorInfo info=current(service);
  if(method==null||info==null||previous==info||!method.getCurrentInputStarted()||
     !Main.GAME.equals(info.packageName))return ChatInput.Result.WAIT;
  if(!GuildKeys.plainText(info))return ChatInput.Result.BLOCKED;
  String field=GuildKeys.gameField(service,info);
  boolean padded=ChatInput.FIELD.equals(field);
  if(!padded&&!(Main.GAME+":id/touch_controller_input").equals(field))return ChatInput.Result.WAIT;
  InputMethod.AccessibilityInputConnection connection=method.getCurrentInputConnection();
  if(connection==null)return ChatInput.Result.WAIT;
  return editor.send(new GameEditor.Port(){
   private InputMethod.AccessibilityInputConnection active=connection;
   private EditorInfo snapshot;
   public String read(){
    snapshot=current(service);
    active=method.getCurrentInputConnection();
    if(active==null)return null;
    SurroundingText text=active.getSurroundingText(128,128,0);
    if(text==null||text.getOffset()!=0)return null;
    String value=text.getText().toString();
    if(text.getSelectionStart()!=value.length()||text.getSelectionEnd()!=value.length()
      ||(!padded&&ChatInput.PADDING.equals(value)))return null;
    return value;
   }
   public void insert(String value){active.commitText(value,1,null);}
   public boolean paddedField(){return padded;}
   public boolean canSend(){
    EditorInfo now=current(service);
    return now!=null&&Main.GAME.equals(now.packageName)&&now.fieldId==info.fieldId
      &&GuildKeys.plainText(now)&&method.getCurrentInputStarted()&&valid.getAsBoolean();
   }
   public boolean stable(){return current(service)==snapshot;}
   public void enter(){
    if(padded)active.performEditorAction(EditorInfo.IME_ACTION_DONE);
    else{
     active.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER));
     active.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER));
    }
   }
  },command);
 }
}
