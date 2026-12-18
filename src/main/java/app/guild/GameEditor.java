package app.guild;

/** One insertion per tap, even if Android cannot report the result. */
final class GameEditor {
 interface Port {
  String read();
  void insert(String command);
  boolean canSend();
  void enter();
 }
 private boolean attempted;
 ChatInput.Result send(Port port,String command){
  if(attempted)return ChatInput.Result.BLOCKED;
  String before=port.read();
  if(before==null)return ChatInput.Result.WAIT;
  if(!before.isEmpty()&&!ChatInput.PADDING.equals(before))return ChatInput.Result.BLOCKED;
  if(!port.canSend())return ChatInput.Result.BLOCKED;
  attempted=true;
  port.insert(command);
  if(!ChatInput.written(before,port.read(),command)||!port.canSend())return ChatInput.Result.BLOCKED;
  port.enter();
  return ChatInput.Result.SENT;
 }
}
