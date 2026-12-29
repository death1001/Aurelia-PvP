package pvp.eclipseking;
import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import java.util.UUID;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class TotalityChecks {
 static void ok(boolean b,String message){MeleeChecks.ok(b,message);}
 static void key(FakePlayer p,int op){MeleeChecks.input(p,op);}
 static FakePlayer king(GameTestHelper h){var p=MeleeChecks.king(h);p.setPos(p.getX(),290,p.getZ());p.serverLevel().getChunkAt(p.blockPosition());var r=Regalia.of(p);FormChecks.settled(r,2);return p;}
 static void t(FakePlayer p,int n){RoyalChecks.tick(p,n);}
 static void done(GameTestHelper h,FakePlayer p){Transformation.end(p);h.succeed();}
 @GameTest(template="eclipsekit") public static void castEligibilityAndReplay(GameTestHelper h){
  var p=MeleeChecks.king(h);key(p,8);ok(RoyalSkills.view(p)==null&&Regalia.of(p).sun()==8,"phase1");
  var r=Regalia.of(p);FormChecks.settled(r,2);r.d.putInt("sun",7);key(p,8);ok(RoyalSkills.view(p)==null,"not eight");
  r.d.putInt("sun",8);Halberd.input(p,UUID.randomUUID(),500,8);ok(RoyalSkills.view(p)==null,"stale session");
  key(p,8);var cast=RoyalSkills.view(p);ok(cast!=null&&cast.type==11&&r.sun()==0&&r.d.getInt("cdG")-r.time()==1500,"phase2 cost and cd");
  key(p,8);key(p,7);ok(cast==RoyalSkills.view(p)&&RoyalSkills.domains.isEmpty(),"duplicate rejected");done(h,p);
 }
 @GameTest(template="eclipsekit") public static void fourAngularRefuges(GameTestHelper h){
  for(float yaw:new float[]{0,11.5f,90,-135,359.9f})for(int i=0;i<4;i++)for(double offset:new double[]{-15.01,-15,-14.99,0,14.99,15,15.01,45}){
   double a=Math.toRadians((double)yaw+i*90+offset),x=-Math.sin(a)*12,z=Math.cos(a)*12;boolean inside=Math.abs(offset)<=15;
   ok(!Totality.safe(x,z,yaw) && Totality.damage(x,0,z,yaw)==60,"wedge "+yaw+"/"+i+"/"+offset);
  }
  ok(!Totality.safe(0,.499,0)&&!Totality.safe(0,.5,0),"core threshold");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void damageShellsAndHeight(GameTestHelper h){
  for(double r:new double[]{0,7.999,8,8.001,19.999,20,20.001,29.999,30,30.001})
   ok(Totality.damage(r,0,0,45)==(r<=8?80:r<=20?60:r<=30?40:0),"shell "+r);
  ok(Totality.damage(0,31,0,0)==0&&Totality.damage(0,8,0,0)==80,"vertical cap");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void serverImpactOnceFixedOrigin(GameTestHelper h){
  var p=king(h);p.setYRot(45);var center=p.position();var hit=MeleeChecks.cow(h,p,3,0);var safe=MeleeChecks.cow(h,p,5,5);
  var far=MeleeChecks.cow(h,p,22,0);var mid=MeleeChecks.cow(h,p,12,0);
  key(p,8);t(p,29);ok(Math.abs(p.getY()-center.y-4)<.02,"lift "+p.getY()+" vs "+center.y);
  p.setYRot(90);t(p,70);ok(hit.getHealth()==100&&RoyalSkills.view(p).origin.equals(center),"no early beam damage");
  t(p,1);ok(hit.getHealth()==20&&safe.getHealth()==20&&mid.getHealth()==40&&far.getHealth()==60,"impact "+hit.getHealth()+"/"+safe.getHealth()+"/"+mid.getHealth()+"/"+far.getHealth());
  Totality.impact(p,RoyalSkills.view(p));ok(hit.getHealth()==20,"dedup");
  t(p,39);ok(Math.abs(p.getY()-center.y)<.4,"lands without block replacement");done(h,p);
 }
 @GameTest(template="eclipsekit") public static void exhaustedAndCooldown(GameTestHelper h){
  var p=king(h);var r=Regalia.of(p);key(p,8);t(p,100);ok(r.open()&&r.active("weak")&&r.sun()==0,"weak begins");
  t(p,40);ok(RoyalSkills.view(p)==null&&r.open(),"visual ends, vulnerability stays");
  r.gain(8);key(p,3);key(p,7);ok(r.sun()==0&&RoyalSkills.view(p)==null,"no regen or skills while open");
  t(p,59);ok(r.open()&&r.active("weak"),"tick199");t(p,1);ok(!r.open()&&!r.active("weak")&&r.sun()==1,"tick200");r.d.putInt("sun",8);key(p,8);ok(RoyalSkills.view(p)==null,"cooldown persists");done(h,p);
 }
 @GameTest(template="eclipsekit") public static void domainAndThirdForm(GameTestHelper h){
  var p=king(h);FormChecks.settled(Regalia.of(p),3);var r=Regalia.of(p);RoyalSkills.openDomain(p,new RoyalSkills.Cast(p,RoyalSkills.G,r));r.d.putInt("sun",8);key(p,8);
  ok(RoyalSkills.view(p)==null&&r.sun()==8,"domain blocks ultimate");RoyalSkills.clear(p);key(p,8);ok(r.d.getInt("cdG")-r.time()==1200,"third form reduction");done(h,p);
 }
 @GameTest(template="eclipsekit") public static void brokenBeforeBlast(GameTestHelper h){
  var p=king(h);key(p,8);var r=Regalia.of(p);t(p,80);r.d.putInt("guard",2);r.hit(UUID.randomUUID(),true,false,false);t(p,1);
  ok(RoyalSkills.view(p)!=null&&!r.active("weak")&&!r.down()&&r.sun()==0,"no posture break before blast");done(h,p);
 }
 @GameTest(template="eclipsekit") public static void leaveDimensionDeathAndEnd(GameTestHelper h){
  for(int mode=0;mode<4;mode++){var p=king(h);key(p,8);t(p,35);
   if(mode==0)RoyalSkills.logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
   if(mode==1)RoyalSkills.dimension(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(p,net.minecraft.world.level.Level.OVERWORLD,net.minecraft.world.level.Level.NETHER));
   if(mode==2)new Guards().death(new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic()));
   if(mode==3)Transformation.end(p);
   ok(RoyalSkills.view(p)==null&&!RoyalSkills.domains.containsKey(p),"cast cleared "+mode);Transformation.end(p);
  }h.succeed();
 }
 @GameTest(template="eclipsekit") public static void ceilingAndBlocks(GameTestHelper h){
  var p=king(h);var pos=p.blockPosition().above(4);var world=p.serverLevel();var old=world.getBlockState(pos);world.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());double base=p.getY();
  try{key(p,8);t(p,40);ok(p.getY()+p.getBbHeight()<=pos.getY()+.02&&world.getBlockState(pos).is(Blocks.STONE),"ceiling safe "+p.getY());t(p,85);ok(world.getBlockState(pos).is(Blocks.STONE),"no grief");}finally{world.setBlockAndUpdate(pos,old);}done(h,p);
 }
}