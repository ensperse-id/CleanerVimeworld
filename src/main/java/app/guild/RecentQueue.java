package app.guild;

import java.util.Locale;

final class RecentQueue {
 static String key(int guild,String name){return guild+"/"+name.toLowerCase(Locale.ROOT);}
 static boolean active(long started,long now){return now>=started&&now-started<180_000L;}
}
