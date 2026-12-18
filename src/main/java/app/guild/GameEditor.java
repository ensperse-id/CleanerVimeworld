package app.guild;

/** One insertion per tap, even if Android cannot report the result. */
final class GameEditor {
 interface Port {
  String read();
  void insert(String command);
  boolean canSend();
  default boolean paddedField(){return false;}
  default boolean stable(){return true;}
  void enter();
 }
 private boolean attempted;
 private final boolean immediate;
 GameEditor(){this(false);}
 GameEditor(boolean immediate){this.immediate=immediate;}
 boolean immediate(){return immediate;}
 String failure="Нет доступа к клавиатуре";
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
  if(!port.canSend()||!port.stable())return ChatInput.Result.BLOCKED;
  attempted=true;
  port.insert(command);
  if(!ChatInput.written(before,port.read(),command)||!port.canSend())return ChatInput.Result.BLOCKED;
  if(immediate)return stage(()->{
   if(!port.canSend()||!port.stable())return false;
   port.enter();
   return true;
  });
  return stage(()->{
   if(!port.canSend())return false;
   String text=port.read();
   if(text==null){failure="Клавиатура не вернула текст";return false;}
   if(!ChatInput.matches(text,command,port.paddedField()||ChatInput.PADDING.equals(before))){
    failure=ChatInput.PADDING.equals(text)||text.isEmpty()?"Поле чата опустело":"Текст команды изменился";
    return false;
   }
   if(!port.canSend()||!port.stable())return false;
   port.enter();
   return true;
  });
 }
}
