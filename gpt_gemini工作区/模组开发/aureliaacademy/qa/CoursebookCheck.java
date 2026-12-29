package pvp.academy;
import java.util.*;
/** Deterministic catalogue invariants; not a Minecraft or multiplayer playtest. */
public final class CoursebookCheck{
 static int count=0;
 static void check(boolean value){if(!value)throw new AssertionError(count);count++;}
 public static void main(String[] a){
  var halls=Coursebook.HALLS;check(halls.size()==6);
  var all=new HashSet<String>();int u=0;
  for(int i=0;i<6;i++){
   var h=halls.get(i);check(Coursebook.index(h.id())==i);check(Coursebook.inHall(i,h.x(),231,h.z()));
   for(int j=0;j<6;j++)if(i!=j)check(!Coursebook.inHall(i,halls.get(j).x(),231,halls.get(j).z()));
   for(var t:h.tasks()){check(all.add(t.id()));check(!t.hint().isBlank());if(t.ui())u++;}
  }
  check(all.size()==28);check(!all.contains("guard"));check(u==8);
  for(int done=0;done<64;done++)for(int skipped=0;skipped<64;skipped++)for(int prev=-1;prev<6;prev++){
    int expected=-1;for(int j=prev+1;j<6;j++)if(((done|skipped)&(1<<j))==0){expected=j;break;}
    check(Coursebook.after(prev,done,skipped)==expected);
  }
  System.out.println("PASS "+count+" catalogue/route conditions: 6 halls, 28 objectives, 8 observation-only, 20 server.");
 }
}