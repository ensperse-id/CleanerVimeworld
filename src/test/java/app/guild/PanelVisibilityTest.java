package app.guild;
import org.junit.Test;
import static org.junit.Assert.*;

public class PanelVisibilityTest {
 @Test public void reattachOnlyBeforeStart(){
  assertTrue(PanelVisibility.mayReattach(false,false,false,false));
  assertFalse(PanelVisibility.mayReattach(true,false,false,false));
  assertFalse(PanelVisibility.mayReattach(false,true,false,false));
  assertFalse(PanelVisibility.mayReattach(false,false,true,false));
  assertFalse(PanelVisibility.mayReattach(false,false,false,true));
 }
 @Test public void ordinaryEntryNeedsNoQueueOrCalibration(){
  PanelVisibility p=new PanelVisibility();
  assertFalse(p.showIdle(-1,true,false));
  assertTrue(p.showIdle(17,true,false));
  assertFalse(p.showIdle(17,false,false));
  assertTrue(p.showIdle(17,true,false));
 }
 @Test public void taskReplacesIdleWithoutDuplicates(){
  PanelVisibility p=new PanelVisibility();
  assertTrue(p.showIdle(17,true,false));
  p.taskStarted();
  assertFalse(p.showIdle(17,true,true));
  assertTrue(p.showIdle(17,true,false));
  assertFalse(p.showIdle(-1,true,false));
 }
 @Test public void explicitCloseOnlyHidesCurrentVisit(){
  PanelVisibility p=new PanelVisibility();
  p.dismiss(17);
  assertFalse(p.showIdle(17,true,false));
  assertFalse(p.showIdle(17,true,false));
  assertFalse(p.showIdle(-1,true,false));
  assertTrue(p.showIdle(17,true,false));
  p.dismiss(17);
  assertTrue(p.showIdle(18,true,false));
  p.dismiss(18);
  p.taskStarted();
  assertTrue(p.showIdle(18,true,false));
 }
}
