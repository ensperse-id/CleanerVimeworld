package app.guild;

/** A dismissed bubble stays hidden until the player leaves this game window. */
final class PanelVisibility {
 static boolean mayReattach(boolean playing,boolean typing,boolean waiting,boolean calibrating){
  return !playing&&!typing&&!waiting&&!calibrating;
 }
 private int dismissed=-1;
 void dismiss(int window){dismissed=window;}
 void taskStarted(){dismissed=-1;}
 boolean showIdle(int window,boolean overlayAllowed,boolean taskPresent){
  if(window<0){dismissed=-1;return false;}
  return overlayAllowed&&!taskPresent&&window!=dismissed;
 }
}
