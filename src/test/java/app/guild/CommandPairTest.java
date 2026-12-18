package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;
import static app.guild.ChatReply.Result.*;

public class CommandPairTest {
 private static final String LOG="[18:22:30] [Client thread/INFO]: ";
 private static final String CHAT=LOG+"[CHAT] ";
 private static final String OK=CHAT+"Вы исключили TestUser из гильдии!";
 @Test public void twoEntersWithOrWithoutPrompt(){
  for(String message:new String[]{"",CHAT+ChatReply.REQUEST,CHAT+"[!] /guild confirm",CHAT+ChatReply.WARNING,CHAT+"Other: /g confirm"}){
   ChatReply pair=ChatReply.pair("Owner","TestUser");
   assertEquals("/g kick TestUser",pair.command());
   assertTrue(pair.sent());
   assertEquals(WAIT,pair.read(message));
   assertEquals(WAIT,pair.read(message));
   assertEquals("/guild confirm",pair.command());
   assertFalse(pair.sent());
   assertEquals(WAIT,pair.read(message));
   assertFalse(pair.succeeded());
   assertThrows(IllegalStateException.class,pair::command);
   assertThrows(IllegalStateException.class,pair::sent);
   assertEquals(SUCCESS,pair.read(OK));
  }
 }
 @Test public void earlySuccessStillHasOneConfirm(){
  ChatReply pair=ChatReply.pair("Owner","TestUser");
  assertTrue(pair.sent());
  assertEquals(SUCCESS,pair.read(OK));
  assertTrue(pair.confirming());
  assertEquals("/guild confirm",pair.command());
  assertFalse(pair.sent());
  assertTrue(pair.succeeded());
 }
 @Test public void sessionOrWrongTargetStops(){
  for(String line:new String[]{LOG+"Setting user: Another",OK.replace("TestUser","Other"),CHAT+"Other: Вы исключили TestUser из гильдии!"}){
   ChatReply pair=ChatReply.pair("Owner","TestUser");
   pair.sent();
   assertEquals(BLOCK,pair.read(line));
   assertFalse(pair.succeeded());
  }
 }
}
