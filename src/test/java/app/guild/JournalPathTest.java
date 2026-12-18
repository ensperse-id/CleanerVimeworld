package app.guild;

import org.junit.Test;
import static org.junit.Assert.*;

public class JournalPathTest {
 private static final String ROOT="/storage/emulated/0/Android/data/com.vimeworld.launcher/files";
 @Test public void resolvesOnlyTheGameLog(){
  for(String root:new String[]{ROOT,"/storage/emulated/0/games/Amethyst"}){
   String log=root+"/.minecraft/logs/latest.log";
   for(String folder:new String[]{root,root+"/.minecraft",root+"/.minecraft/logs"})
    assertEquals(log,JournalPath.resolve(root,folder,true));
   assertEquals(log,JournalPath.resolve(root,log,false));
  }
 }
 @Test public void refusesOtherFoldersAndFiles(){
  for(String path:new String[]{null,"","/storage/emulated/0/Download",ROOT+"2",ROOT+"/..",
    ROOT+"/.minecraft/logs/../logs",ROOT+"/.minecraft/logs/old.log",ROOT+"/latest.log"}){
   assertNull(JournalPath.resolve(ROOT,path,true));
   assertNull(JournalPath.resolve(ROOT,path,false));
  }
  assertNull(JournalPath.resolve(ROOT,ROOT,false));
  assertNull(JournalPath.resolve(ROOT,ROOT+JournalPath.LATEST,true));
 }
}
