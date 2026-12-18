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
   public String read(){
    SurroundingText text=connection.getSurroundingText(128,128,0);
    if(text==null||text.getOffset()!=0)return null;
    String value=text.getText().toString();
    if(text.getSelectionStart()!=value.length()||text.getSelectionEnd()!=value.length()
      ||(!padded&&ChatInput.PADDING.equals(value)))return null;
    return value;
   }
   public void insert(String value){connection.commitText(value,1,null);}
   public boolean canSend(){return current(service)==info&&method.getCurrentInputStarted()&&valid.getAsBoolean();}
   public void enter(){
    if(padded)connection.performEditorAction(EditorInfo.IME_ACTION_DONE);
    else{
     connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER));
     connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_ENTER));
    }
   }
  },command);
 }
}
