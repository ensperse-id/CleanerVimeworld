package app.guild;

/** Document IDs exposed by the VimeWorld game folder provider. */
final class JournalPath {
 static final String LOGS="/.minecraft/logs";
 static final String LATEST=LOGS+"/latest.log";

 static String resolve(String root,String selected,boolean directory){
  if(root==null||root.isEmpty()||selected==null)return null;
  String file=root+LATEST;
  if(!directory)return file.equals(selected)?file:null;
  if(selected.equals(root)||selected.equals(root+"/.minecraft")||selected.equals(root+LOGS))return file;
  return null;
 }
}
