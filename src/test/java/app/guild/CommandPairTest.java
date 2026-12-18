package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;

public class CommandPairTest {
 @Test public void twoEntersPerCandidate(){
  for(String nick:new String[]{"First","Second_2"}){
   CommandPair pair=new CommandPair(nick);
   assertFalse(pair.confirming());
   assertEquals("/g kick "+nick,pair.command());
   assertEquals(5000,pair.beforeEnterMs());
   assertTrue(pair.sent());
   assertEquals(3000,pair.beforeEnterMs());
   assertTrue(pair.confirming());
   assertEquals("/guild confirm",pair.command());
   assertFalse(pair.sent());
   assertFalse(pair.confirming());
   assertThrows(IllegalStateException.class,pair::command);
   assertThrows(IllegalStateException.class,pair::sent);
  }
 }
 @Test public void waitingForEditorCannotAdvance(){
  CommandPair pair=new CommandPair("Tester");
  assertEquals(pair.command(),pair.command());
  assertFalse(pair.confirming());
  pair.sent();
  assertEquals(pair.command(),pair.command());
  assertTrue(pair.confirming());
 }
 @Test public void invalidTargetCannotChangeCommand(){
  for(String nick:new String[]{null,"","A B","A\n/guild confirm","/g"})
   assertThrows(IllegalArgumentException.class,()->new CommandPair(nick));
 }
}
