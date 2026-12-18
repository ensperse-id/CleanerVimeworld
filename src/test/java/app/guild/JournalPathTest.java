package app.guild;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static app.guild.JournalPath.*;

public class JournalPathTest {
 private static final String ROOT="/storage/emulated/0/Android/data/com.vimeworld.launcher/files";
 @Test public void clientLogOnlyAtRoot()throws Exception{
  assertTrue(journal(ROOT,ROOT+"/latestlog.txt"));
  assertFalse(journal(ROOT,ROOT+"/copy/latestlog.txt"));
  assertFalse(journal(ROOT,ROOT+"/latestlog.txt.bak"));
  assertEquals(ROOT+"/latest.log",findStandard(ROOT,ROOT,p->Arrays.asList(
    new Entry(ROOT+"/latestlog.txt",false),new Entry(ROOT+"/latest.log",false))));
 }
 @Test public void actualFolders()throws Exception{
  for(String sub:new String[]{"","/logs","/game/logs","/profiles/one/logs","/.minecraft/logs"}){
   String file=ROOT+sub+"/latest.log";
   assertEquals(file,findStandard(ROOT,ROOT,parent->{
    int next=file.indexOf('/',parent.length()+1);
    return Collections.singletonList(next<0?new Entry(file,false):new Entry(file.substring(0,next),true));
   }));
  }
 }
 @Test public void outsideAndMissing()throws Exception{
  for(String path:new String[]{null,"","/storage/emulated/0/Download",ROOT+"2",ROOT+"/..",ROOT+"/logs/../logs"})
   assertNull(findStandard(ROOT,path,p->{throw new AssertionError();}));
  assertNull(findStandard(ROOT,ROOT,p->Arrays.asList(new Entry(ROOT+"/old.log",false),new Entry(ROOT+"2/latest.log",false))));
 }
 @Test public void multiple()throws Exception{
  try{
   findStandard(ROOT,ROOT,p->p.equals(ROOT)?Arrays.asList(new Entry(p+"/one",true),new Entry(p+"/two",true)):
     Collections.singletonList(new Entry(p+"/latest.log",false)));
   fail();
  }catch(java.io.IOException e){assertEquals("multiple",e.getMessage());}
 }
}
