package app.guild;

import java.util.regex.*;

// Only complete, newly appended client log records are consumed. Never search
// for a substring inside player chat or persist any message.
final class ChatReply {
 enum Result { WAIT, CONFIRM, SUCCESS, BLOCK }
 static final String REQUEST="Для подтверждения действия напишите /guild confirm";
 static final String WARNING="Осторожно! Это действие нельзя отменить!";
 private static final Pattern RECORD=Pattern.compile("^(?:\\d{4}-\\d{2}-\\d{2} )?\\[?\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d+)?\\]? (?:\\[(?:Client thread|Render thread|main)/INFO\\]: |\\[CLIENT\\] \\[INFO\\] )(.*)$",Pattern.CASE_INSENSITIVE);
 private static final Pattern USER=Pattern.compile("Setting user: ([a-zA-Zа-яА-ЯёЁ0-9_]{1,32})");
 static String record(String line){
  Matcher m=RECORD.matcher(line);
  return m.matches()?clean(m.group(1)):"";
 }
 private static String clean(String value){
  return value.replaceAll("§[0-9A-FK-ORa-fk-or]","").replaceAll("[\\p{Zs}\\t]+"," ").trim();
 }
 private static final Pattern PROMPT=Pattern.compile(
  "Для подтверждения действия напишите /g(?:uild)? confirm[.!]?");
 private static final Pattern JOINED=Pattern.compile(
  "("+PROMPT.pattern()+")(?: | ?\\\\(?:r\\\\)?n ?)"+Pattern.quote(WARNING));
 static boolean prompt(String message){
  return message.contains("/guild confirm")||message.contains("/g confirm")||
    message.contains(WARNING);
 }
 static boolean sensitive(String message){
  return prompt(message)||message.contains("из гильдии");
 }
 static boolean refusal(String text){
  String msg=text.toLowerCase(java.util.Locale.ROOT);
  return msg.contains("нет прав")||msg.contains("недостаточно прав")||
   msg.contains("не состоит в гильдии")||msg.contains("не найден")||msg.contains("не можете исключить");
 }
 static String account(String record){
  Matcher m=USER.matcher(record);
  return m.matches()?m.group(1):null;
 }
 static boolean sessionChange(String s){
  return s.startsWith("Setting user:")||s.startsWith("Connecting to ")||s.startsWith("Disconnected")||
   s.startsWith("Stopping!")||s.startsWith("Stopping client")||s.startsWith("Lost connection")||
   s.startsWith("Connecting with ")||s.startsWith("Changing server")||s.startsWith("Kicked ");
 }
 private final Pattern success;
 private final String target;
 private boolean paired;
 private int sentCount;
 static ChatReply pair(String actor,String target){
  ChatReply reply=new ChatReply(actor,target);
  reply.paired=true;
  return reply;
 }
 String command(){
  if(!paired||sentCount>=2)throw new IllegalStateException();
  return sentCount==0?"/g kick "+target:"/guild confirm";
 }
 // Only a completed Enter advances the pair. Log messages cannot schedule input.
 boolean sent(){
  if(!paired||sentCount>=2)throw new IllegalStateException();
  return ++sentCount==1;
 }
 boolean confirming(){return paired&&sentCount==1;}
 boolean succeeded(){return succeeded;}
 private boolean succeeded;
 private boolean requested,confirmed,finished;
 ChatReply(String actor,String target){
  this.target=target;
  String name=Pattern.quote(target);
  success=Pattern.compile("(?:(?:Вы исключили|"+Pattern.quote(actor)+" исключил(?:а)?) (?:игрока )?"+name+
   " из гильдии|(?:Игрок )?"+name+" (?:был )?исключ[её]н из гильдии)[.!]?",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 }
 private String reason="Несколько ответов сервера";
 String reason(){return reason;}
 private Result block(String why){finished=true;reason=why;return Result.BLOCK;}
 Result read(String line){
  String s=record(line);
  if(sessionChange(s))return block("Сессия изменилась");
  if(!s.startsWith("[CHAT] ")){
   if(requested&&clean(line).equals(WARNING))s="[CHAT] "+WARNING;
   else return Result.WAIT;
  }
  String msg=s.substring(7).replaceFirst("^(?:Гильдия > |\\[Гильдия\\] |VimeWorld > )","").trim();
  if(paired&&prompt(msg))return Result.WAIT;
  if(paired&&sentCount==2){
   if(refusal(msg))return block("Возможен отказ сервера");
   // The pair is complete. A matching receipt is useful only for the report.
   if(!succeeded&&success.matcher(msg).matches()){
    succeeded=true;return Result.SUCCESS;
   }
   return Result.WAIT;
  }
  if(finished)return sensitive(msg)||success.matcher(msg).matches()?Result.BLOCK:Result.WAIT;
  boolean joined=JOINED.matcher(msg).matches();
  if(joined||PROMPT.matcher(msg).matches()){
   if(requested||confirmed)return block("Повторный запрос подтверждения");
   requested=true;
   if(!joined)return Result.WAIT;
   msg=WARNING;
  }
  if(msg.equals(WARNING)){
   if(!requested||confirmed)return block("Предупреждение без нового запроса");
   requested=false;confirmed=true;return Result.CONFIRM;
  }
  if(requested)return block("После запроса нет ожидаемого предупреждения");
  if(success.matcher(msg).matches()){
   succeeded=true;finished=true;return Result.SUCCESS;
  }
  if(msg.contains("/guild confirm")||msg.contains("/g confirm")||msg.contains(WARNING))
   return block("Не распознан формат запроса подтверждения");
  if(msg.contains("из гильдии"))return block("Не удалось сверить исключение с ником");
  if(refusal(msg))
   return block("Возможен отказ сервера");
  return Result.WAIT;
 }
}
