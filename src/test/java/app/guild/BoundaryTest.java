package app.guild;

import org.junit.Test;
import static org.junit.Assert.*;

public class BoundaryTest {
 @Test public void onlyOfficialLinks(){
  assertTrue(GamePanel.official("https://vimeworld.com/"));
  assertTrue(GamePanel.official("https://cp.vimeworld.com/page"));
  for(String url:new String[]{"http://vimeworld.com","https://vimeworld.com.example.org/",
   "https://vimeworld.com@example.org","https://example.org@vimeworld.com",
   "https://vimeworld.com:9000","https://vimeworld.com\\@example.org",
   "javascript:void(0)","https://untrusted.vimeworld.com","invalid"})
   assertFalse(GamePanel.official(url));
 }
 @Test public void devOnly(){
  assertTrue(Api.isDeveloper(true,"DEV"));
  assertFalse(Api.isDeveloper(false,"DEV"));
  assertFalse(Api.isDeveloper(true,"AUTH"));
  assertFalse(Api.isDeveloper(true,"LEGACY"));
  assertFalse(Api.isDeveloper("true","DEV"));
  assertFalse(Api.isDeveloper(null,null));
 }
}
