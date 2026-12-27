package pvp.eclipseking.client;
import net.minecraft.client.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import pvp.eclipseking.KingSync;
import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import java.util.*;
/** Optional original Effekseer embers. Existing deterministic warning and body meshes always render.
 * Each timed burst at most once. No network packets or new gameplay entity. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RoyalEffek {
 static final boolean PRESENT=ModList.get().isLoaded("aaa_particles");
 static Level world;
 static final Map<String,Long> emitted=new HashMap<>();
 static boolean broken=false;
 static int quota;
 static boolean ready(){return PRESENT&&!broken&&Minecraft.getInstance().options.graphicsMode().get()!=GraphicsStatus.FABULOUS;}
 static void burst(String key,String asset,Vec3 pos,float scale,long now){
  if(quota<=0||emitted.containsKey(key)||world==null||pos.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>52*52)return;
  emitted.put(key,now);quota--;
  double d=pos.distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
  if(d<2.4)return;scale*=Math.min(1f,(float)((d-2.1)/4.0));
  try{Impl.spawn(world,asset,pos,scale);if(Boolean.getBoolean("king.ultimate")||Boolean.getBoolean("king.royal")||Boolean.getBoolean("king.melee"))System.out.println("REGALIA EFFEK "+asset);}
  catch(LinkageError|RuntimeException ex){broken=true;org.slf4j.LoggerFactory.getLogger(RoyalEffek.class).warn("Optional Effekseer effects disabled; native baked art remains.",ex);}
 }
 static boolean reach(double age,double tick){return age>=tick&&age<tick+2.9;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
  if(mc.level!=world){world=mc.level;emitted.clear();}
  if(world==null||mc.isPaused()||!ready())return;long now=world.getGameTime();quota=6;
  if(emitted.size()>32)emitted.entrySet().removeIf(x->now-x.getValue()>180);
  for(var p:mc.level.players()){
   if(p.isSpectator()||p.isInvisible())continue;var k=KingSync.get(p.getUUID());if(k==null)continue;
   int m=k.melee();float age=k.meleeFrame((float)(now-k.meleeStart()));
   if(m==3&&reach(age,13)){double a=Math.toRadians(k.meleeYaw());burst(k.id()+"/m"+k.meleeStart(),"royal_slash",p.position().add(-5*Math.sin(a),.36,5*Math.cos(a)),.92f,now);}
   if(k.shiftStart()>=0&&reach(now-k.shiftStart(),12))burst(k.id()+"/s"+k.shiftStart(),"royal_slash",p.position().add(0,1.2,0),.60f,now);
  }
  for(var v:KingSync.skills()){
   if(quota<=0||!RoyalVisuals.current(v))continue;
   double age=RoyalVisuals.age(v);String k=v.id()+":"+v.start()+":";var o=v.origin();
   switch(v.kind()){
    case 6->{if(reach(age,9))burst(k+"q","royal_stomp",o.add(0,.30,0),.95f,now);}
    case 7->{if(v.end()>=0&&reach(age,v.end()))burst(k+"e","royal_stomp",v.position().add(0,.7,0),.78f,now);}
    case 8->{if(!v.points().isEmpty())for(int i=0;i<8;i++)if(reach(age,40+i*4))burst(k+"r"+i,"royal_thunder",v.points().get(i%v.points().size()).add(0,.5,0),.74f,now);}
    case 9->{if(reach(age,64))burst(k+"f","royal_stomp",o.add(0,.6,0),1.1f,now);}
    case 11->{double yaw=Math.toRadians(v.yaw());for(int i=0;i<8;i++)if(reach(age,70+3*i)){double a=yaw+Math.toRadians(22.5+i*45);burst(k+"g"+i,"royal_thunder",o.add(-13*Math.sin(a),.55,13*Math.cos(a)),.65f,now);}
     // Airborne burst leaves all four safe ground lanes clearly navigable.
     if(reach(age,100))burst(k+"final","royal_final",o.add(0,12.8,0),1.3f,now);}
   }
  }
 }
 private static final class Impl{
  static void spawn(Level world,String asset,Vec3 pos,float scale){
   var info=ParticleEmitterInfo.create(world,ResourceLocation.fromNamespaceAndPath("eclipseking",asset)).position(pos).scale(scale);
   AAALevel.addParticle(world,true,info);
  }
 }
}
