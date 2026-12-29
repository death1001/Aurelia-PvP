package pvp.eclipseking;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.world.level.GameType;
import static pvp.eclipseking.HudChannel.*;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class HudChecks{
 static void ok(boolean x){if(!x)throw new AssertionError("HUD contract");}
 @GameTest(template="eclipsekit") public static void noSpectatorOrInterdimensionalLeak(GameTestHelper h){
  for(boolean self:new boolean[]{true,false})for(boolean raid:new boolean[]{true,false})for(int rel:new int[]{-1,0,1})
   {ok(role(self,true,raid,true,false,rel)==NONE);ok(role(self,true,raid,false,true,rel)==NONE);}
  ok(role(false,true,true,true,true,-1)==HUNTER);ok(role(false,false,true,true,true,-1)==NONE);ok(role(false,true,false,true,true,-1)==NONE);ok(role(false,true,true,true,true,0)==NONE);h.succeed();}
 @GameTest(template="eclipsekit") public static void exactSectorAndRange(GameTestHelper h){for(int i=0;i<8;i++){double a=Math.PI*i/4;ok(bearing(-Math.sin(a)*20,Math.cos(a)*20)==i);}ok(bearing(0,0)==-1);for(int w:new int[]{320,342,427,512,640,960}){float sc=HudLayout.automatic(w,240);int x=HudLayout.center(w,sc),extent=Math.round(102*sc);ok(x-extent>=112&&x+extent<=w-95);}h.succeed();}
 @GameTest(template="eclipsekit") public static void healthAndStaggerFromLedger(GameTestHelper h){var p=MeleeChecks.king(h);var r=Regalia.of(p);p.setHealth(137.5f);r.d.putInt("guard",1);r.hit(UUID.randomUUID(),true,true,true);var v=make(p,p,KING,2,255);ok(v.hp()==137.5f&&!v.down()&&!v.exposed()&&v.guard()==0&&v.limit()==0&&v.remaining()==2&&v.allies()==0);Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void readinessHandlesAllLocks(GameTestHelper h){var p=MeleeChecks.king(h);var r=Regalia.of(p);ok(!ultimate(p,r));FormChecks.settled(r,2);ok(ultimate(p,r));for(var s:new String[]{"domain","open","action","cdG"}){r.until(s,10);ok(!ultimate(p,r));r.d.remove(s);}r.d.putInt("sun",7);ok(!ultimate(p,r));FormChecks.settled(r,3);ok(r.begin(Regalia.Skill.Q));ok((make(p,p,KING,2,0).fastCdMask()&1)==1&&make(p,p,HUNTER,2,0).fastCdMask()==0);Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void publicPacketRedaction(GameTestHelper h){var p=MeleeChecks.king(h);var r=Regalia.of(p);r.until("cdG",1400);var own=KingSync.snapshot(p,true);var pub=KingSync.visual(own);ok(own.gReady()>0&&pub.gReady()==0&&pub.session().equals(new UUID(0,0))&&pub.hp()==0&&pub.limit()==0&&pub.sun()==own.sun());Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void serializationAndRevocation(GameTestHelper h){var p=MeleeChecks.king(h);for(var v:List.of(HIDDEN,make(p,p,KING,4,255),make(p,p,HUNTER,4,129))){Frame f=new Frame(v,123456);var b=new FriendlyByteBuf(Unpooled.buffer());try{write(f,b);ok(read(b).equals(f)&&b.readableBytes()==0);}finally{b.release();}}Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void countdownUsesCastAndRealSafeGeometry(GameTestHelper h){var p=MeleeChecks.king(h);var r=Regalia.of(p);FormChecks.settled(r,2);MeleeChecks.input(p,8);var v=make(p,p,HUNTER,2,0);ok(v.impact()-p.level().getGameTime()==100&&v.danger()&&!v.ultReady());p.setPos(p.getX(),p.getY(),p.getZ()+12);ok(make(p,p,HUNTER,2,0).danger());p.setPos(p.getX(),p.getY(),p.getZ()+20);ok(!make(p,p,HUNTER,2,0).danger());Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void ownSkillLockMask_isAuthoritative(GameTestHelper h){
  var p=MeleeChecks.king(h);var r=Regalia.of(p);
  ok(make(p,p,KING,1,0).blockedMask()==0);
  r.until("action",10);
  ok(make(p,p,KING,1,0).blockedMask()==63);
  ok(make(p,p,HUNTER,1,0).blockedMask()==0 && make(p,p,HUNTER,1,0).recastMask()==0);
  r.d.remove("action");r.until("domain",10);
  ok((make(p,p,KING,1,0).blockedMask()&48)==32);
  Transformation.end(p);h.succeed();
 }
}
