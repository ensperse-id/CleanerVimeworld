package app.guild;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.security.*;

final class Skins {
 // SHA-256 of the visible front (8 x 32 RGB samples, excluding the arms).
 // The service renders each texel as 10 x 10 pixels. No skin images are stored.
 private static final String STEVE="d38ece92350078b73d6ff89d7cccb86829179b6415a2ec2958e51d739506cc9c";
 private static final String ALEX="e4d26d9acbe5a23bafb876d9e569712d115790130b4a9a06544af98b93fca543";
 private static final int LIMIT=256*1024;
 private volatile long retryAt;

 static String identify(int[] pixels,int width,int height)throws GeneralSecurityException{
  if(width!=160||height!=320||pixels.length!=width*height)return "unknown";
  MessageDigest hash=MessageDigest.getInstance("SHA-256");
  for(int y=5;y<height;y+=10)for(int x=45;x<120;x+=10){
   int rgb=pixels[y*width+x];
   if((rgb>>>24)!=255)return "unknown";
   hash.update((byte)(rgb>>>16));hash.update((byte)(rgb>>>8));hash.update((byte)rgb);
  }
  StringBuilder key=new StringBuilder();
  for(byte b:hash.digest())key.append(Integer.toHexString(256+(b&255)).substring(1));
  if(STEVE.contentEquals(key))return "steve";
  if(ALEX.contentEquals(key))return "alex";
  return "custom";
 }

 String check(String name){
  if(!name.matches("[a-zA-Zа-яА-ЯёЁ0-9_]{1,32}")||SystemClock.elapsedRealtime()<retryAt)return "unknown";
  HttpURLConnection c=null;
  try{
   String path="https://skin.vimeworld.com/body/"+URLEncoder.encode(name,"UTF-8")+".png";
   c=(HttpURLConnection)new URL(path).openConnection();
   c.setConnectTimeout(3500);c.setReadTimeout(4500);c.setUseCaches(false);
   c.setInstanceFollowRedirects(false);
   int code=c.getResponseCode();
   if(code==429||code>=500){
    retryAt=SystemClock.elapsedRealtime()+1000L*Math.max(5,c.getHeaderFieldInt("Retry-After",60));
    return "unknown";
   }
   if(code!=200||c.getContentLength()>LIMIT||!"image/png".equalsIgnoreCase(
      String.valueOf(c.getContentType()).split(";")[0].trim()))return "unknown";
   ByteArrayOutputStream data=new ByteArrayOutputStream();
   try(InputStream in=c.getInputStream()){
    byte[] buf=new byte[4096];int n;
    while((n=in.read(buf))!=-1){
     if(data.size()+n>LIMIT||Thread.currentThread().isInterrupted())return "unknown";
     data.write(buf,0,n);
    }
   }
   byte[] png=data.toByteArray();
   BitmapFactory.Options opts=new BitmapFactory.Options();
   opts.inJustDecodeBounds=true;
   BitmapFactory.decodeByteArray(png,0,png.length,opts);
   if(opts.outWidth!=160||opts.outHeight!=320||!"image/png".equals(opts.outMimeType))return "unknown";
   Bitmap image=BitmapFactory.decodeByteArray(png,0,png.length);
   if(image==null)return "unknown";
   try{
    int[] pixels=new int[160*320];
    image.getPixels(pixels,0,160,0,0,160,320);
    return identify(pixels,160,320);
   }finally{image.recycle();}
  }catch(Exception e){
   retryAt=SystemClock.elapsedRealtime()+10000;
   return "unknown";
  }finally{if(c!=null)c.disconnect();}
 }
}
