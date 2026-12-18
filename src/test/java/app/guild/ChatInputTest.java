package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;
public class ChatInputTest {
 @Test public void initialBuffer(){
  assertEquals(30,ChatInput.PADDING.length());
  assertTrue(ChatInput.empty("",false,0,0));
  assertTrue(ChatInput.empty(ChatInput.PADDING,true,30,30));
  assertFalse(ChatInput.empty(ChatInput.PADDING,false,30,30));
  assertFalse(ChatInput.empty(ChatInput.PADDING,true,0,30));
  assertFalse(ChatInput.empty(ChatInput.PADDING+"x",true,31,31));
  assertFalse(ChatInput.empty(" ",true,1,1));
 }
 @Test public void verifyOnlyExactInsertion(){
  String pad=ChatInput.PADDING;
  assertTrue(ChatInput.written(pad,pad+"/example","/example"));
  assertFalse(ChatInput.written(pad,"/example","/example"));
  assertFalse(ChatInput.written("","/example/example","/example"));
  assertFalse(ChatInput.written("",null,"/example"));
 }
}
