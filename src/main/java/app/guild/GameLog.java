package app.guild;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;


final class GameLog implements Closeable {
 static final String AUTHORITY="com.vimeworld.launcher.scoped.gamefolder";
 private final FileInputStream stream;
 private final ByteArrayOutputStream partial=new ByteArrayOutputStream();
 String account;
 private boolean live,chatSeen;
 private ChatReply pendingReply;
 private ChatReply.Result pendingResult=ChatReply.Result.WAIT;
 boolean hasChat(){return chatSeen;}

 GameLog(ContentResolver resolver,Uri uri)throws IOException{
  this(open(resolver,uri));
 }
 private static FileInputStream open(ContentResolver resolver,Uri uri)throws IOException{
  if(uri==null||!"content".equals(uri.getScheme())||!AUTHORITY.equals(uri.getAuthority()))throw new IOException();
  ParcelFileDescriptor fd=resolver.openFileDescriptor(uri,"r");
  if(fd==null)throw new IOException();
  return new ParcelFileDescriptor.AutoCloseInputStream(fd);
 }
 GameLog(FileInputStream input)throws IOException{
  stream=input;
  try{
   long size=stream.getChannel().size();
   if(size<=0||size>64L*1024*1024)throw new IOException();
   read(null);
   if(account==null)throw new IOException("account");
   if(!complete())throw new IOException("partial");
   live=true;
  }catch(IOException|RuntimeException e){close();throw e;}
 }
 ChatReply.Result read(ChatReply reply)throws IOException{
  long left=stream.getChannel().size()-stream.getChannel().position();
  if(left<0||live&&left>262144)throw new IOException();
  if(pendingReply!=null&&pendingReply!=reply)return ChatReply.Result.BLOCK;
  ChatReply.Result result=pendingResult;
  byte[] bytes=new byte[8192];
  while(left>0){
   int n=stream.read(bytes,0,(int)Math.min(left,bytes.length));
   if(n<=0)throw new EOFException();
   left-=n;
   for(int i=0;i<n;i++){
    if(bytes[i]!='\n'){
     if(partial.size()>65536)throw new IOException();
     partial.write(bytes[i]);continue;
    }
    String line=partial.toString("UTF-8").replace("\r","");partial.reset();
    String s=ChatReply.record(line);
    if(!live){
     String name=ChatReply.account(s);
     if(name!=null){account=name;chatSeen=false;}
     else if(ChatReply.sessionChange(s))chatSeen=false;
     else if(account!=null&&s.startsWith("[CHAT] "))chatSeen=true;
     continue;
    }
    if(ChatReply.sessionChange(s))throw new IOException("session");
    // A prompt outside our own pending command always cancels the run.
    if(reply==null&&(ChatReply.prompt(s)||s.startsWith("[CHAT] ")&&ChatReply.refusal(s)))return ChatReply.Result.BLOCK;
    if(reply!=null){
     ChatReply.Result next=reply.read(line);
     if(next!=ChatReply.Result.WAIT){
      if(result!=ChatReply.Result.WAIT||next==ChatReply.Result.BLOCK)return ChatReply.Result.BLOCK;
      result=next;
     }
    }
   }
  }
  // The client may still be writing the next record. Inspect it before acting.
  if(result!=ChatReply.Result.WAIT&&!complete()){
   pendingReply=reply;pendingResult=result;
   return ChatReply.Result.WAIT;
  }
  pendingReply=null;pendingResult=ChatReply.Result.WAIT;
  return result;
 }
 boolean complete(){return partial.size()==0;}
 public void close()throws IOException{stream.close();}
}
