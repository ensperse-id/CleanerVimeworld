package app.guild;

final class ChatInput {
 static final String FIELD="com.vimeworld.launcher:id/mainTouchCharInput";
 static final String PADDING="                              ";
 static boolean empty(CharSequence text,boolean gameField,int start,int end){
  if(text==null||text.length()==0)return true;
  return gameField&&PADDING.contentEquals(text)&&start==PADDING.length()&&end==start;
 }
 static boolean written(String before,CharSequence after,String command){
  return after!=null&&(before+command).contentEquals(after);
 }
 enum Result { WAIT, BLOCKED, STAGED }
}
