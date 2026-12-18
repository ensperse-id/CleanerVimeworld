package app.guild;

import org.junit.Test;
import static org.junit.Assert.*;

public class RecentQueueTest {
 @Test public void threeMinutesFromStart(){
  long start=12345678;
  assertTrue(RecentQueue.active(start,start));
  assertTrue(RecentQueue.active(start,start+179999));
  assertFalse(RecentQueue.active(start,start+180000));
  assertFalse(RecentQueue.active(start,start-1));
 }
 @Test public void namesIgnoreCaseWithinGuild(){
  assertEquals(RecentQueue.key(1,"Test_Ё"),RecentQueue.key(1,"test_ё"));
  assertNotEquals(RecentQueue.key(1,"user"),RecentQueue.key(2,"user"));
 }
}
