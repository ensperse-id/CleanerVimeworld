package app.guild;

import java.io.IOException;
import java.util.*;

final class JournalPath {
 static final String CLIENT_LOG="/latestlog.txt";
 interface Children { List<Entry> list(String parent)throws IOException; }
 static final class Entry {
  final String id;
  final boolean folder;
  Entry(String id,boolean folder){this.id=id;this.folder=folder;}
 }
 static boolean inside(String root,String path){
  if(root==null||root.isEmpty()||path==null)return false;
  if(path.equals(root))return true;
  if(!path.startsWith(root+"/"))return false;
  for(String piece:path.substring(root.length()+1).split("/",-1))
   if(piece.isEmpty()||piece.equals(".")||piece.equals(".."))return false;
  return true;
 }
 static boolean journal(String root,String id){
  return inside(root,id)&&(id.equals(root+CLIENT_LOG)||id.endsWith("/latest.log"));
 }
 // Only list metadata in the granted subtree. Never pick an arbitrary match.
 static String findStandard(String root,String selected,Children provider)throws IOException{
  if(!inside(root,selected))return null;
  ArrayDeque<String> folders=new ArrayDeque<>();
  folders.add(selected);
  String match=null;
  int visited=0;
  while(!folders.isEmpty()){
   if(Thread.currentThread().isInterrupted()||++visited>128)throw new IOException("limit");
   String parent=folders.removeFirst();
   for(Entry item:provider.list(parent)){
    String id=item.id;
    if(!inside(parent,id)||id.lastIndexOf('/')!=parent.length())continue;
    if(item.folder){
     String name=id.substring(parent.length()+1);
     if(Arrays.asList("assets","libraries","resourcepacks","natives","runtime","screenshots","saves","cache").contains(name))continue;
     if(folders.size()>=128)throw new IOException("limit");
     folders.addLast(id);
    }else if(id.endsWith("/latest.log")){
     if(match!=null&&!match.equals(id))throw new IOException("multiple");
     match=id;
    }
   }
  }
  return match;
 }
}
