package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;
public class GameEditorTest {
 static class Field implements GameEditor.Port {
  int inserts,enters;
  String value;
  boolean change,drop;
  public String read(){return value;}
  public boolean canSend(){return !(change&&inserts>0);}
  public void insert(String command){inserts++;if(!drop)value+=command;}
  public void enter(){enters++;}
 }
 @Test public void delayedConnectionAndDuplicate(){
  Field f=new Field();GameEditor editor=new GameEditor();
  assertEquals(ChatInput.Result.WAIT,editor.send(f,"/example"));
  f.value=ChatInput.PADDING;
  assertEquals(ChatInput.Result.STAGED,editor.send(f,"/example"));
  assertEquals(ChatInput.Result.BLOCKED,editor.send(f,"/example"));
  assertEquals(0,f.enters);
  assertTrue(editor.submit());assertFalse(editor.submit());
  assertEquals(1,f.inserts);assertEquals(1,f.enters);
 }
 @Test public void changedDuringWait(){
  for(boolean stopped:new boolean[]{true,false}){
   Field f=new Field();f.value="";
   GameEditor editor=new GameEditor();
   assertEquals(ChatInput.Result.STAGED,editor.send(f,"/example"));
   if(stopped)f.change=true;else f.value="edited";
   assertFalse(editor.submit());assertEquals(0,f.enters);
  }
 }
 @Test public void stopOrMissingReadback(){
  for(boolean change:new boolean[]{true,false}){
   Field f=new Field();f.value="";f.change=change;f.drop=!change;
   GameEditor editor=new GameEditor();
   for(int i=0;i<2;i++)assertEquals(ChatInput.Result.BLOCKED,editor.send(f,"/example"));
   assertEquals(1,f.inserts);assertEquals(0,f.enters);
  }
 }
 @Test public void paddingMayChangeDuringWait(){
  for(String suffix:new String[]{"","/g kick Tia","/g kick Other"}){
   Field f=new Field();f.value=ChatInput.PADDING;
   GameEditor editor=new GameEditor();
   assertEquals(ChatInput.Result.STAGED,editor.send(f,"/g kick Tia"));
   f.value=suffix;
   assertEquals(suffix.equals("/g kick Tia"),editor.submit());
   assertFalse(editor.submit());
  }
 }
 @Test public void immediateEnterUsesVerifiedWriteWithoutLaterRead(){
  Field f=new Field(){
   int reads;
   public String read(){assertTrue(++reads<=2);return value;}
  };
  f.value=ChatInput.PADDING;
  GameEditor editor=new GameEditor(true);
  assertEquals(ChatInput.Result.STAGED,editor.send(f,"/g kick Tia"));
  assertTrue(editor.submit());assertFalse(editor.submit());
  assertEquals(1,f.enters);assertEquals(1,f.inserts);
 }
 @Test public void immediateStop(){
  Field f=new Field();f.value="";
  GameEditor editor=new GameEditor(true);
  assertEquals(ChatInput.Result.STAGED,editor.send(f,"/guild confirm"));
  f.change=true;
  assertFalse(editor.submit());assertEquals(0,f.enters);
 }
 @Test public void preserveDraft(){
  Field f=new Field();f.value="draft";
  assertEquals(ChatInput.Result.BLOCKED,new GameEditor().send(f,"/example"));
  assertEquals(0,f.inserts);
 }
}
