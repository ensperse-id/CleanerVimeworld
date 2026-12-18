package app.guild;

/** Advance only after Enter has been dispatched for the current command. */
final class CommandPair {
 private final String target;
 private int sentCount;
 CommandPair(String target){
  if(target==null||!target.matches("[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}"))throw new IllegalArgumentException();
  this.target=target;
 }
 String command(){
  if(sentCount==2)throw new IllegalStateException();
  return confirming()?"/guild confirm":"/g kick "+target;
 }
 int beforeEnterMs(){return confirming()?3000:5000;}
 boolean confirming(){return sentCount==1;}
 boolean sent(){
  if(sentCount==2)throw new IllegalStateException();
  return ++sentCount==1;
 }
}
