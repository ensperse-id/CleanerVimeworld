package app.guild;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;

public class SkinsTest {
 @Test public void invalidImageIsNotDefault()throws Exception{
  assertEquals("unknown",Skins.identify(new int[0],0,0));
  int[] pixels=new int[160*320];
  assertEquals("unknown",Skins.identify(pixels,160,320));
  Arrays.fill(pixels,0xff2299cc);
  assertEquals("custom",Skins.identify(pixels,160,320));
 }
}
