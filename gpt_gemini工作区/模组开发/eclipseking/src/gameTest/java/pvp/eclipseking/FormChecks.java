package pvp.eclipseking;
import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import java.util.*;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class FormChecks {
 static void ok(boolean v,String msg){MeleeChecks.ok(v,msg);}
 static Regalia init(){var r=new Regalia(new CompoundTag());r.init(4);return r;}
 static void damage(Regalia r,float hp){if(r.owner==null)r.d.putFloat("hp",hp);else r.owner.setHealth(hp);r.observe();}
 static int clock(Regalia r,int n,boolean busy){int count=0;while(n-->0){r.tick();if(r.shift(busy)!=0)count++;}return count;}
 static void settled(Regalia r,int phase){damage(r,phase==3?210:455);clock(r,31,false);ok(r.phase()==phase&&!r.shifting(),"settled "+phase);}
 @GameTest(template="eclipsekit") public static void thresholdAndRoar(GameTestHelper h){
  var r=init();damage(r,455.01f);clock(r,4,false);ok(r.phase()==1&&!r.shifting()&&!r.apex(),"above");
  damage(r,455);clock(r,1,false);ok(r.shifting()&&r.shiftAge()==0&&!r.begin(Regalia.Skill.Q),"input locked");
  ok(clock(r,9,false)==0&&r.phase()==1,"no early benefit");ok(clock(r,1,false)==1&&r.phase()==2&&r.apex(),"exact tick10");
  ok(clock(r,20,false)==0&&!r.shifting(),"end");damage(r,210.01f);clock(r,2,false);ok(!r.shifting(),"above 30");
  damage(r,Math.nextUp(210f));ok(clock(r,31,false)==1&&r.phase()==3,"exact 30");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void burstHealingCooldown(GameTestHelper h){
  var r=init();r.until("cdQ",180);damage(r,180);clock(r,20,true);ok(!r.shifting()&&r.target()==3,"defer");
  damage(r,690);ok(clock(r,31,false)==1&&r.phase()==3,"skip both and keep lowest");ok(clock(r,60,false)==0,"no repeat");
  ok(r.d.getInt("cdQ")==180,"no refresh");r.d.remove("cdQ");ok(r.begin(Regalia.Skill.Q)&&r.d.getInt("cdQ")-r.time()==144,"new cd");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void deathAbortAndResume(GameTestHelper h){
  var r=init();damage(r,200);clock(r,5,false);damage(r,0);ok(clock(r,20,false)==0&&!r.shifting()&&r.phase()==1,"dead priority");
  var p=MeleeChecks.king(h);r=Regalia.of(p);settled(r,3);KingCombat.resume(p);var s=KingSync.snapshot(p,true);
  ok(s.form()==3&&s.shiftStart()<0&&s.formGoal()==3,"resume");
  ok(Math.abs(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)/p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getBaseValue()-1.68)<.002,"movement");
  var death=new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic());new Guards().death(death);
  ok(!Transformation.active(p)&&!Regalia.of(p).apex(),"death restore");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void openAndTempo(GameTestHelper h){
  var r=init();settled(r,3);r.until("pressure",20);ok(r.factor(false)==.85f&&r.factor(true)==.85f*1.25f,"passive weakness");r.expose(80);ok(r.factor(true)==.85f*1.75f&&r.factor(false)==.85f*1.30f,"override not multiply");
  var m=new Halberd.Move();m.form=3;m.type=3;ok(Halberd.at(m,13)==11&&Halberd.at(m,16)==14&&Halberd.at(m,24)==20,"ceil frames");
  m.type=4;ok(Halberd.at(m,60)==60,"unchanged guard timeline");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void secondRingMissOnly(GameTestHelper h){
  var p=MeleeChecks.king(h);var r=Regalia.of(p);settled(r,2);var early=MeleeChecks.cow(h,p,0,2);var late=MeleeChecks.cow(h,p,0,11);
  RoyalChecks.key(p,3);RoyalChecks.tick(p,15);ok(early.getHealth()==52&&late.getHealth()==100,"primary");
  late.setPos(p.position().add(0,0,2));RoyalChecks.tick(p,2);ok(late.getHealth()==52&&early.getHealth()==52,"only misses");
  Transformation.end(p);h.succeed();
 }
 @GameTest(template="eclipsekit") public static void trailCapAndRemoval(GameTestHelper h){
  var p=MeleeChecks.king(h);var r=Regalia.of(p);settled(r,2);var base=p.position();RoyalChecks.key(p,4);RoyalChecks.tick(p,14);RoyalChecks.key(p,4);
  var tr=RoyalSkills.trails.get(p);ok(tr!=null&&tr.path.size()>=2,"swept path");
  var a=MeleeChecks.cow(h,p,0,0);a.setPos(base.add(0,0,1));
  RoyalChecks.tick(p,20);ok(a.getHealth()==92,"eight points only "+a.getHealth());RoyalChecks.tick(p,35);
  ok(!RoyalSkills.trails.containsKey(p),"expired");Transformation.end(p);h.succeed();
 }
 @GameTest(template="eclipsekit") public static void lastSpearAndPull(GameTestHelper h){
  var p=MeleeChecks.king(h);var r=Regalia.of(p);settled(r,2);var a=MeleeChecks.cow(h,p,3.2,0);var near=MeleeChecks.cow(h,p,1,0);
  var c=new RoyalSkills.Cast(p,RoyalSkills.R,r);c.points=List.of(p.position());
  for(int i=0;i<7;i++)RoyalSkills.spear(p,c,i);
  ok(a.getHealth()==100&&near.getHealth()==52,"unchanged early and cap");RoyalSkills.spear(p,c,7);
  ok(a.getHealth()==76&&near.getHealth()==52,"final 3.5 no overcap");a.setPos(p.position().add(0,0,18));a.setDeltaMovement(Vec3.ZERO);
  RoyalSkills.pull(p,new RoyalSkills.Cast(p,RoyalSkills.F,r));ok(a.getDeltaMovement().z<0,"19 reach");Transformation.end(p);h.succeed();
 }
 @GameTest(template="eclipsekit") public static void midwayEscalationAndRevert(GameTestHelper h){
  var p=MeleeChecks.king(h);var r=Regalia.of(p);damage(r,455);clock(r,4,false);damage(r,200);ok(clock(r,27,false)==1&&r.phase()==3,"coalesce before roar");
  r.d.putInt("sun",8);ok(r.apex(),"ultimate access");var sess=Halberd.session(p);Transformation.end(p);
  ok(Transformation.begin(p,null,false)==null&&!sess.equals(Halberd.session(p))&&Regalia.of(p).phase()==1,"new session begins clean");
  new Guards().logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));ok(!Transformation.active(p),"trial logout");h.succeed();
 }
}
