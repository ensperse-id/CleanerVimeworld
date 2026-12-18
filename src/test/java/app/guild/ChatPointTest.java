package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;
public class ChatPointTest {
 @Test public void scalesWithWindow(){
  ChatPoint p=ChatPoint.fromTap(130.4f,480,0,0,2608,1200);
  assertEquals(5,p.x,0.001);assertEquals(40,p.y,0.001);
  ChatPoint offset=ChatPoint.fromTap(146,450,50,18,1920,1080);
  assertEquals(p.x,offset.x,0.001);assertEquals(p.y,offset.y,0.001);
 }
 @Test public void rejectsWrongRegion(){
  assertNull(ChatPoint.fromTap(100,300,0,0,1200,2608));
  assertNull(ChatPoint.fromTap(1400,300,0,0,2608,1200));
  assertNull(ChatPoint.fromTap(100,300,150,0,2608,1200));
  assertNull(ChatPoint.fromTap(100,0,0,0,2608,1200));
 }
}
