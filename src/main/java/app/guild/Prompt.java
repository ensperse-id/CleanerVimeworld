package app.guild;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.view.Display;
import android.os.Build;
import org.json.JSONArray;
import java.io.*;
import java.util.function.IntConsumer;

public class Prompt extends AccessibilityService {
 static volatile Prompt active;
 GamePanel panel;
 static boolean lastWasGame;
 public void onAccessibilityEvent(AccessibilityEvent e){
  if(e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&e.getPackageName()!=null&&
    !getPackageName().contentEquals(e.getPackageName())){
   lastWasGame=Main.GAME.contentEquals(e.getPackageName())&&GamePanel.isGame(getRootInActiveWindow());
  }
  if(panel!=null)panel.event(e);
 }
 public void onInterrupt(){if(panel!=null)panel.stop();}
 protected void onServiceConnected(){active=this;}
 public void onDestroy(){onInterrupt();active=null;super.onDestroy();}
 static void check(IntConsumer result){
  Prompt p=active;
  if(p==null||Build.VERSION.SDK_INT<30){result.accept(-1);return;}
  try{p.capture(result);}catch(Exception e){result.accept(-1);}
 }
 @android.annotation.TargetApi(30)
 private void capture(IntConsumer callback){
  takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
   public void onFailure(int error){callback.accept(-1);}
   public void onSuccess(ScreenshotResult s){
    int value=-1;
    try(HardwareBuffer h=s.getHardwareBuffer()){
     Bitmap hw=Bitmap.wrapHardwareBuffer(h,s.getColorSpace());
     if(hw!=null){
      Bitmap b=hw.copy(Bitmap.Config.ARGB_8888,false);hw.recycle();
      if(b!=null){
       try{value=match(b);}finally{b.recycle();}
      }
     }
    }catch(Exception ignored){}
    callback.accept(value);
   }
  });
 }
 private int match(Bitmap b)throws Exception{
  // Chat is left anchored. Preserve aspect and scale with the landscape height.
  int width=Math.round(707f*b.getWidth()/b.getHeight());
  if(width<900||width>2500)return -1;
  Bitmap scaled=Bitmap.createScaledBitmap(b,width,707,true);
  int[] pix=new int[1536*707];
  scaled.getPixels(pix,0,1536,0,0,Math.min(width,1536),707);
  if(scaled!=b)scaled.recycle();
  for(int i=0;i<pix.length;i++){
   int c=pix[i];pix[i]=(2*((c>>16)&255)+((c>>8)&255))/3;
  }
  JSONArray mask;
  try(BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("mask.js"),"UTF-8"))){
   mask=new JSONArray(in.readLine().substring("const mask=".length()));
  }
  int[][] offsets=new int[mask.length()][];
  for(int j=0;j<mask.length();j++){
   JSONArray block=mask.getJSONArray(j),pts=block.getJSONArray(1);
   offsets[j]=new int[pts.length()];
   for(int i=0;i<pts.length();i++){
    JSONArray point=pts.getJSONArray(i);
    offsets[j][i]=block.getInt(0)+point.getInt(0)+1536*point.getInt(1);
   }
  }
  int found=0;
  for(int y=10;y<676;y++)for(int x=-5;x<=5;x++){
   boolean pass=true;
   for(int[] points:offsets){
    int hits=0;
    for(int delta:points){
     int i=1536*y+x+delta;
     if(pix[i]>110&&pix[i]-pix[i+3072]>38)hits++;
    }
    if(hits<.56*points.length){pass=false;break;}
   }
   if(pass){
    if(found>0&&Math.abs(found-y)>4)return -1;
    found=y;
   }
  }
  return found;
 }
}
