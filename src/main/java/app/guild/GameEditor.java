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
 private java.util.function.BooleanSupplier pending;
 ChatInput.Result stage(java.util.function.BooleanSupplier action){
  pending=action;
  return ChatInput.Result.STAGED;
 }
 boolean submit(){
  java.util.function.BooleanSupplier action=pending;
  pending=null;
  return action!=null&&action.getAsBoolean();
 }
 ChatInput.Result send(Port port,String command){
  if(attempted)return ChatInput.Result.BLOCKED;
  String before=port.read();
  if(before==null)return ChatInput.Result.WAIT;
  if(!before.isEmpty()&&!ChatInput.PADDING.equals(before))return ChatInput.Result.BLOCKED;
  if(!port.canSend())return ChatInput.Result.BLOCKED;
  attempted=true;
  port.insert(command);
  if(!ChatInput.written(before,port.read(),command)||!port.canSend())return ChatInput.Result.BLOCKED;
  return stage(()->{
   if(!port.canSend()||!ChatInput.written(before,port.read(),command)||!port.canSend())return false;
   port.enter();
   return true;
  });
 }
}
