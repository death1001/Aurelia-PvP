package test;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import java.util.*;
import java.lang.reflect.*;
import java.io.File;
import pvp.eclipseking.KingSync;
@Mod("crownwitness")
@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public class UmbraWitness {
 static volatile int tick;
 static volatile boolean done;
 static ServerPlayer king;
 static final int FIRST=270,SPAN=382;
 static final int LAST=Boolean.getBoolean("umbra.short")?1:11;
 static final Queue<Integer> keys=new java.util.concurrent.ConcurrentLinkedQueue<>();
 static List<Cow> targets=new ArrayList<>();
 static void cmd(String s){king.server.getCommands().performPrefixedCommand(king.server.createCommandSourceStack(),s);}
 static PlayerPatch<?> patch(net.minecraft.world.entity.player.Player p){return EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);}
 static void fail(Throwable t){System.out.println("UMBRA FAILED "+t);t.printStackTrace();done=true;}
 static Object get(Object instance,String name)throws Exception{
  var field=instance.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(instance);
 }
 static Object entry(String key)throws Exception{
  var field=Class.forName("pvp.eclipseking.RoyalSkills").getDeclaredField(key);field.setAccessible(true);return ((Map<?,?>)field.get(null)).get(king);
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(done||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
  try{
   king=e.getServer().getPlayerList().getPlayers().get(0);
   int t=++tick;
   if(t==40){
    cmd("fill -39 120 -39 39 120 39 minecraft:quartz_block");cmd("time set noon");cmd("gamerule doDaylightCycle false");
    cmd("fill 6 121 -4 9 121 4 minecraft:stone");cmd("fill 7 122 -4 9 122 4 minecraft:stone");
    king.teleportTo(king.serverLevel(),.5,121,.5,0,0);king.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
    king.getInventory().clearContent();cmd("eclipseking give "+king.getScoreboardName());
    king.getInventory().clearContent();king.setItemSlot(EquipmentSlot.HEAD,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","authority"))));
   }
   if(t==140)patch(king).toEpicFightMode(true);
   if(t==155)for(int[] q:new int[][]{{0,0,5},{0,0,15},{0,0,25},{0,0,31},{-7,5,0}}){
    Cow cow=EntityType.COW.create(king.serverLevel());cow.setNoAi(true);cow.setNoGravity(true);
    cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);cow.setHealth(1000);cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    cow.moveTo(.5+q[0],121+q[1],.5+q[2],0,0);king.serverLevel().addFreshEntity(cow);targets.add(cow);
   }
   if(t<FIRST)return;
   int i=(t-FIRST)/SPAN,k=(t-FIRST)%SPAN;
   var d=king.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");
   if(k==0){
    if(i==1)for(var c:targets)c.discard();
    king.teleportTo(king.serverLevel(),.5,121,.5,0,0);d.putInt("sun",8);d.putInt("form",2);d.remove("cdG");king.setHealth(king.getMaxHealth()*.55f);
   }
   if(k==10||k==11)keys.add(k==10?82:-82);
   if(i==LAST&&k==79)cmd("eclipseking off "+king.getScoreboardName());
   if(i==LAST&&k==131){System.out.println("UMBRA END "+entry("casts")+" "+entry("domains"));done=true;}
   Object cast=entry("casts"),dom=entry("domains");
   if(cast!=null){
    int age=d.getInt("tick")-(int)get(cast,"start");
    if(age==1||age==29||age==99||age==100||age==122)
     System.out.println("RCAST "+i+" "+age+" "+get(cast,"id")+" "+king.getY()+" "+targets.stream().map(Cow::getHealth).toList()+" domain="+(dom!=null));
   }
   if(dom!=null){
    int age=d.getInt("tick")-(int)get(dom,"start");
    if(age%20==0)System.out.println("DOM "+i+" "+age+" "+get(dom,"id"));
   }
  }catch(Throwable x){fail(x);}
 }
 static long previous;
 static boolean stopped;
 static StringBuilder frames=new StringBuilder("tick,age,domain,blend,frame_ms\n");
 static Set<String> shots=new HashSet<>();
 static Set<UUID> casts=new HashSet<>();
 static Field blend;static Method cameraPos;
 static int age(int kind){
  var mc=Minecraft.getInstance();
  for(var s:KingSync.skills())if(s.kind()==kind)return (int)(mc.level.getGameTime()-s.start());
  return -1;
 }
 static final int[] photos={12,29,45,55,67,74,84,93,96,99,100,103,106,110,122,134,151,176,205,224,270,348,368};
 static int mode(int t){
  if(tick<FIRST)return 0;
  if(tick>=FIRST+SPAN){
   if(tick<FIRST+SPAN*2&&t>=95&&t<=104)return 2;
   return 0;
  }
  if(t>=219&&t<=230)return 6;
  if(t>=40&&t<=49||t>=108&&t<=115||t>=146&&t<=161||t>=342)return 1;
  if(t>=60&&t<=69||t>=130&&t<=139)return 2;
  if(t>=89&&t<=104)return 3;
  if(t>=115&&t<=127)return 4;
  if(t>=169&&t<=185)return 4;
  if(t>=199&&t<=213)return 5;
  return 0;
 }
 static int time(){
  int a=age(11),b=age(12);
  return a>=0?a:b>=0?b+60:tick-FIRST-11;
 }
 @SubscribeEvent public static void camera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){
  var mc=Minecraft.getInstance();if(tick<155||mc.player==null||mc.level==null||done||mc.options.getCameraType().isFirstPerson())return;
  try{
   if(cameraPos==null)for(var m:Camera.class.getDeclaredMethods())if(m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class[]{Vec3.class})){cameraPos=m;m.setAccessible(true);break;}
   int mode=mode(time());
   float yaw=mode==1?195:mode==5?90:168,pitch=mode==1?-26:mode==3?82:mode==4?26:mode==5?7:mode==6?13:5;
   double distance=mode==1?2:mode==3?46:mode==4?21:mode==5?8:mode==6?4.6:34;
   var aim=mode==1?new Vec3(7,125,2):mode==6?new Vec3(.5,122,5.5):mode==5?new Vec3(21,122,.5):new Vec3(.5,mode==1?123:mode==3?121:mode==4?122:128,.5);
   cameraPos.invoke(e.getCamera(),aim.subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance)));e.setYaw(yaw);e.setPitch(pitch);
  }catch(Throwable x){fail(x);}
 }
 static File out(){return new File(System.getProperty("taotie.vfx.capture"));}
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
  var mc=Minecraft.getInstance();if(done||tick<160||mc.player==null||mc.level==null||e.phase!=TickEvent.Phase.END)return;
  try{
   if(blend==null){blend=Class.forName("pvp.eclipseking.client.RoyalVisuals").getDeclaredField("skyBlend");blend.setAccessible(true);}
   long now=System.nanoTime();int a=age(11),b=age(12),t=time();
   if(previous!=0)frames.append(tick).append(',').append(a).append(',').append(b).append(',').append(blend.getFloat(null)).append(',').append((now-previous)*1e-6).append('\n');
   previous=now;
   for(var s:KingSync.skills()){
    if(s.kind()==11&&casts.add(s.id()))System.out.println("CLIENT R "+s.id());
    if(s.kind()==12){
     var pulse=KingSync.pulseOf(s.id());
     if(pulse!=null&&shots.add("pulse"+s.id()+pulse.start()))System.out.println("PULSE "+s.id()+" "+(pulse.start()-s.start())+" "+pulse.points().size());
    }
   }
   if(tick>=FIRST+SPAN&&tick<FIRST+SPAN*2&&a==100&&b==40&&shots.add("fp"))
    Screenshot.grab(out(),"fp100.png",mc.getMainRenderTarget(),message->{});
   if(tick>=FIRST+10&&tick<FIRST+SPAN)for(int slot:photos)if(t==slot&&(slot!=100||b==40)&&shots.add("frame"+slot)){
    System.out.println("PHOTO "+t+" "+a+" "+b+" "+blend.getFloat(null));
    Screenshot.grab(out(),"r"+slot+".png",mc.getMainRenderTarget(),message->{});
   }
  }catch(Throwable x){fail(x);}
 }
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END||stopped)return;
  var mc=Minecraft.getInstance();
  if(done){
   stopped=true;
   try{java.nio.file.Files.writeString(out().toPath().resolve("frames.csv"),frames);}
   catch(Exception x){x.printStackTrace();}
   mc.stop();return;
  }
  if(mc.level==null||mc.player==null||tick<145)return;
  try{
   mc.setWindowActive(true);
   if(tick>=175&&shots.add("closeCard")){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),297,0,1,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),297,0,0,0);}
   if(tick<155)patch(mc.player).toEpicFightMode(true);
   // QA-only replacement of ONE empty local pulse after receipt. Never touch network or targets.
   if(tick<FIRST+SPAN&&age(12)==161){
    for(var v:KingSync.skills())if(v.kind()==12&&shots.add("fixture")){
     var hit=KingSync.pulseOf(v.id());
     if(hit==null||hit.start()-v.start()!=160||!hit.points().isEmpty())throw new IllegalStateException("pulse not empty");
     var field=KingSync.class.getDeclaredField("PULSES");field.setAccessible(true);
     ((Map<UUID,KingSync.SkillView>)field.get(null)).put(v.id(),new KingSync.SkillView(hit.id(),hit.actor(),14,hit.start(),hit.origin(),hit.position(),hit.yaw(),-1,hit.form(),List.of(new Vec3(.5,121,5.5)),false,hit.dimension()));
     System.out.println("FIXTURE local ember");
    }
   }
   int m=mode(time());mc.options.hideGui=m!=2;
   mc.options.setCameraType(m==2?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_FRONT);
   mc.player.setYRot(0);mc.player.setXRot(0);
   for(Integer k;(k=keys.poll())!=null;){
    System.out.println("KEY "+tick+" "+k);
    mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),82,0,k>0?1:0,0);
   }
  }catch(Throwable x){fail(x);}
 }
}
