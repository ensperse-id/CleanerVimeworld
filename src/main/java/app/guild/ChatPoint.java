package app.guild;

final class ChatPoint {
 final float x,y;
 private ChatPoint(float x,float y){this.x=x;this.y=y;}
 static ChatPoint fromTap(float px,float py,int left,int top,int width,int height){
  if(height<=0||width<=height)return null;
  float x=(px-left)*100f/width,y=(py-top)*100f/height;
  return x>0&&x<=30&&y>=1&&y<=99?new ChatPoint(x,y):null;
 }
}
