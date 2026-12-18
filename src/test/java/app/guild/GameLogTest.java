package app.guild;

import java.io.*;
import java.nio.file.*;
import org.junit.*;
import static org.junit.Assert.*;
import static app.guild.ChatReply.Result.*;

public class GameLogTest {
 private Path file;
 private GameLog log;
 private static final String PREFIX="[18:22:30] [Client thread/INFO]: ";
 private void append(String s)throws IOException{
  Files.write(file,s.getBytes("UTF-8"),StandardOpenOption.APPEND);
 }
 private void message(String s)throws IOException{append(PREFIX+"[CHAT] "+s+"\n");}
 @Before public void setup()throws IOException{
  file=Files.createTempFile("example",".log");
  append(PREFIX+"Setting user: Owner\n");
  message(ChatReply.REQUEST);message(ChatReply.WARNING);
  log=new GameLog(new FileInputStream(file.toFile()));
 }
 @After public void cleanup()throws IOException{log.close();Files.delete(file);}
 @Test public void chatBelongsToCurrentAccount()throws Exception{
  assertTrue(log.hasChat());
  append(PREFIX+"Setting user: Second\n");
  try(GameLog next=new GameLog(new FileInputStream(file.toFile()))){assertFalse(next.hasChat());}
  message("Новый чат");
  try(GameLog next=new GameLog(new FileInputStream(file.toFile()))){assertTrue(next.hasChat());}
 }
 @Test public void twoSeparateCommands()throws Exception{
  assertEquals("Owner",log.account);
  for(String nick:new String[]{"First","Second"}){
   assertEquals(WAIT,log.read(null));
   ChatReply reply=new ChatReply(log.account,nick);
   assertEquals(WAIT,log.read(reply));
   message(ChatReply.REQUEST);
   assertEquals(WAIT,log.read(reply));
   message(ChatReply.WARNING);
   assertEquals(CONFIRM,log.read(reply));
   assertEquals(WAIT,log.read(null));
   message("Вы исключили "+nick+" из гильдии!");
   assertEquals(SUCCESS,log.read(reply));
  }
 }
 @Test public void escapedOrRealLineBreak()throws Exception{
  for(String separator:new String[]{"\\n","\\r\\n","\n","  "}){
   message("§e"+ChatReply.REQUEST+"§r"+separator+"§c"+ChatReply.WARNING+"§r");
   ChatReply reply=new ChatReply("Owner","TestUser");
   assertEquals(CONFIRM,log.read(reply));
   assertEquals(WAIT,log.read(reply));
   message(ChatReply.REQUEST);
   assertEquals(BLOCK,log.read(reply));
  }
 }
 @Test public void splitWriteMustFinishBeforeConfirmation()throws Exception{
  message(ChatReply.REQUEST);message(ChatReply.WARNING);
  append(PREFIX+"[CHAT] Other: ");
  ChatReply reply=new ChatReply("Owner","TestUser");
  assertEquals(WAIT,log.read(reply));
  append("hello\n");
  assertEquals(CONFIRM,log.read(reply));
  assertEquals(WAIT,log.read(reply));
 }
 @Test public void incompleteConflictingRecord()throws Exception{
  message(ChatReply.REQUEST);message(ChatReply.WARNING);
  append(PREFIX+"[CHAT] Other: ");
  ChatReply reply=new ChatReply("Owner","TestUser");
  assertEquals(WAIT,log.read(reply));
  append(ChatReply.REQUEST+"\n");
  assertEquals(BLOCK,log.read(reply));
 }
 @Test public void unknownAndLateReceiptsDoNotBlockNextPlayer()throws Exception{
  ChatReply pair=ChatReply.pair("Owner","TestUser");
  pair.sent();pair.sent();
  message("Гильдия > TestUser исключён из гильдии игроком Owner.");
  assertEquals(WAIT,log.read(pair));
  assertFalse(pair.succeeded());
  message("Вы исключили TestUser из гильдии!");
  assertEquals(WAIT,log.read(null));
  ChatReply next=ChatReply.pair("Owner","Second");
  next.sent();next.sent();
  message("Вы исключили Second из гильдии!");
  assertEquals(SUCCESS,log.read(next));
  assertTrue(next.succeeded());
 }
 @Test public void refusalStillStopsPair()throws Exception{
  ChatReply pair=ChatReply.pair("Owner","TestUser");
  pair.sent();pair.sent();
  message("У вас недостаточно прав");
  assertEquals(BLOCK,log.read(pair));
 }
 @Test public void unrelatedPrompt()throws Exception{
  message(ChatReply.REQUEST);assertEquals(BLOCK,log.read(null));
 }
 @Test public void partialRecord()throws Exception{
  append(PREFIX+"[CHAT] "+ChatReply.REQUEST);
  assertEquals(WAIT,log.read(null));assertFalse(log.complete());
  append("\n");assertEquals(BLOCK,log.read(null));
 }
 @Test(expected=IOException.class) public void switchAccount()throws Exception{
  append(PREFIX+"Setting user: Another\n");log.read(null);
 }
 @Test(expected=IOException.class) public void rotated()throws Exception{
  Files.write(file,new byte[0]);log.read(null);
 }
}
