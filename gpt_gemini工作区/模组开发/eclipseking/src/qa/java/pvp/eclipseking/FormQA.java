package pvp.eclipseking;
import java.util.*;
import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Camera probes use the real local player, server ledger, and actual outbound Forge snapshot. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class FormQA {
 static final boolean ON=Boolean.getBoolean("king.forms");
 static int t;static final Set<String> frames=new LinkedHashSet<>();
 static volatile int request;static int applied;
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||e.getServer().getPlayerCount()!=1||request==applied)return;
  var p=e.getServer().getPlayerList().getPlayers().get(0);var r=Regalia.of(p);applied=request;
  if(applied==4){Transformation.end(p);System.out.println("FORMS COMPLETE "+frames.size());ModelQA.done=true;return;}
  float hp=r.max()*(applied==2?.65f:.30f);p.setHealth(p.getHealth()-(r.hp()-hp));
  System.out.println("FORMS hp="+r.hp()+" / "+r.max()+" goal="+r.target());
 }
 static void cap(String name){if(frames.add(name))ModelQA.snap("forms-"+name);}
 static int camTick;
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||ModelQA.done)return;
  var mc=Minecraft.getInstance();var p=mc.player;if(mc.level==null||p==null)return;
  var s=KingSync.get(p.getUUID());if(s==null)return;
  if(++t>600){ModelQA.failed=true;System.out.println("FORMS FAILED "+frames);return;}
  mc.setWindowActive(true);mc.options.bobView().set(false);p.setXRot(0);p.setYRot(0);p.yBodyRot=p.yBodyRotO=0;
  boolean trans=s.shiftStart()>=0;
  if(trans){
   camTick=0;mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.options.hideGui=true;
   long a=mc.level.getGameTime()-s.shiftStart();
   if(a>=3&&a<10)cap("to"+s.formGoal()+"-bow");
   if(a>=12&&a<24)cap("to"+s.formGoal()+"-roar");
  }else {
   int n=++camTick;String k="form"+s.form();
   mc.options.setCameraType(n<21?CameraType.THIRD_PERSON_FRONT:n<42?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
   mc.options.hideGui=n<42;
   if(n==14)cap(k+"-front");if(n==35)cap(k+"-back");if(n==53)cap(k+"-hud");
   if(n==62 && (s.form()==1||s.form()==2))request=s.form()+1;
   if(n==62 && s.form()==3){if(frames.size()!=13){System.out.println("FORMS FAILED missing "+frames);ModelQA.failed=true;}else request=4;}
  }
 }
}
