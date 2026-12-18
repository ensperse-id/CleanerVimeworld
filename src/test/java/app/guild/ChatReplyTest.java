package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;
import static app.guild.ChatReply.Result.*;

public class ChatReplyTest {
 private static final String LOG="[18:22:30] [Client thread/INFO]: ";
 private static final String CHAT=LOG+"[CHAT] ";
 private static final String A=CHAT+"Гильдия > "+ChatReply.REQUEST;
 private static final String B=CHAT+ChatReply.WARNING;
 private static final String OK=CHAT+"Гильдия > Вы исключили TestUser из гильдии!";
 private ChatReply parser(){return new ChatReply("Owner","TestUser");}
 @Test public void singleConfirmation(){
  ChatReply c=parser();
  assertEquals(WAIT,c.read(A));assertEquals(CONFIRM,c.read(B));
  assertEquals(SUCCESS,c.read(OK));assertEquals(BLOCK,c.read(OK));
  c=parser();c.read(A);c.read(B);
  assertEquals(BLOCK,c.read(A));assertEquals(BLOCK,c.read(B));
 }
 @Test public void rejectAmbiguity(){
  assertEquals(BLOCK,parser().read(CHAT+"Other: "+ChatReply.REQUEST));
  assertEquals(BLOCK,parser().read(B));
  assertEquals(BLOCK,parser().read(OK.replace("TestUser","Other")));
  assertEquals(BLOCK,parser().read(LOG+"Connecting to server"));
  assertEquals(BLOCK,parser().read(LOG+"Setting user: Other"));
  assertEquals(BLOCK,parser().read(CHAT+"Игрок: Вы исключили TestUser из гильдии!"));
  assertNull(ChatReply.account(ChatReply.record(CHAT+"Setting user: Fake")));
 }
 @Test public void exactPairOnly(){
  String pair=ChatReply.REQUEST.replace("/guild","/g")+"\\n"+ChatReply.WARNING;
  assertEquals(CONFIRM,parser().read(CHAT+pair));
  assertEquals(BLOCK,parser().read(CHAT+"Other: "+pair));
  assertEquals(BLOCK,parser().read(CHAT+pair+" extra"));
  assertEquals(BLOCK,parser().read(CHAT+pair.replace("действия","передачи")));
  ChatReply reply=parser();
  assertEquals(SUCCESS,reply.read(OK));
  assertEquals(WAIT,reply.read(CHAT+"Other: hello"));
  assertEquals(BLOCK,reply.read(A));
 }
 @Test public void directSuccess(){
  assertEquals("Owner",ChatReply.account(ChatReply.record(LOG+"Setting user: Owner")));
  assertEquals(SUCCESS,parser().read(OK));
  assertEquals(WAIT,parser().read("untrusted "+OK));
 }
}
