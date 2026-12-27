package pvp.eclipseking;
import java.util.*;
import java.io.*;
import net.minecraft.client.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Lives only in the instrumented build. First run is a real keypress over the network.
 * Then replay that accepted immutable snapshot in the game renderer at each tick, independent of frame drops. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public class UltimateQA {
 static final boolean ON=Boolean.getBoolean("king.ultimate");static volatile int st;static volatile boolean finished,liveEnded;
 static int serverAge,liveFrames,next;static boolean pressed;static int attempts;static long nextAttempt;static Vec3 origin;static KingSync.SkillView live;
 static float cameraYaw,cameraPitch;static boolean detached;static ArmorStand cam;
 @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void angles(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){if(ON&&detached){e.setYaw(cameraYaw);e.setPitch(cameraPitch);e.setRoll(0);}}
 static long prevNs;static final Set<Integer> liveTicks=new TreeSet<>();static final Set<String> snaps=new HashSet<>();
 static void snap(String s){if(snaps.add(s))ModelQA.snap("ultimate-"+s);}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||e.getServer().getPlayerCount()!=1)return;var p=e.getServer().getPlayerList().getPlayers().get(0);var r=Regalia.of(p);
  if(st++==0){origin=p.position();var g=p.blockPosition().below();for(int x=-34;x<=34;x++)for(int z=-34;z<=34;z++){
    var block=(x%5==0||z%5==0)?Blocks.POLISHED_ANDESITE:Blocks.SMOOTH_STONE;p.level().setBlock(g.offset(x,0,z),block.defaultBlockState(),2);}
    p.setHealth(p.getHealth()-(r.hp()-r.max()*.6f));}
  if(r.active("cdG")){serverAge++;if(serverAge==201){
     if(r.active("weak")||r.open()||r.sun()!=1||RoyalSkills.view(p)!=null)throw new IllegalStateException("recovery");
     System.out.println("ULT LIVE RECOVERY OK tick200");liveEnded=true;}}
  if(finished && !ModelQA.done){System.out.println("ULTIMATE COMPLETE live="+liveTicks.size()+" replay="+next);Transformation.end(p);ModelQA.done=true;}
 }
 static void camera(Minecraft mc,Vec3 eye,Vec3 target){
  if(cam==null||cam.level()!=mc.level)cam=new ArmorStand(mc.level,eye.x,eye.y,eye.z);
  Vec3 d=target.subtract(eye);float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
  cam.moveTo(eye.x,eye.y-cam.getEyeHeight(),eye.z,yaw,pitch);cam.xo=cam.getX();cam.yo=cam.getY();cam.zo=cam.getZ();cam.xRotO=pitch;cam.yRotO=yaw;cam.yHeadRot=cam.yHeadRotO=yaw;cam.yBodyRot=cam.yBodyRotO=yaw;cameraYaw=yaw;cameraPitch=pitch;detached=true;
  if(mc.getCameraEntity()!=cam)mc.setCameraEntity(cam);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
 }
 static void observe(Minecraft mc,int frame,boolean replay){
  var o=live.origin();if(!replay && frame>=80&&frame<92){detached=false;if(mc.getCameraEntity()!=mc.player)mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;mc.player.setXRot(7);return;}
  boolean far=!replay&&frame>=44&&frame<60;
  Vec3 eye=far?o.add(52,29,46):!replay && frame>=10 &&frame<28?o.add(8,5.2,9):o.add(22,17,27);
  if(Boolean.getBoolean("king.rigtest") && (replay || !far)){var center=mc.player.position().add(0,1.48,0); camera(mc,center.add(3.7,1.3,4.35),center);return;}
  camera(mc,eye,o.add(0,far?2:5.5,0));
 }
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||finished)return;var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
  var state=KingSync.get(mc.player.getUUID());if(state!=null&&!liveEnded&&live==null&&attempts<5&&mc.level.getGameTime()>=nextAttempt&&mc.screen==null&&mc.getOverlay()==null&&mc.player.tickCount>30&&state.form()==2&&state.shiftStart()<0&&!KingSync.skills().stream().anyMatch(v->v.kind()==11)){
    // Shader pack loading may still own the overlay after the world is present. Do
    // not mark the real click accepted until the server's SkillView arrives.
    attempts++;nextAttempt=mc.level.getGameTime()+38;System.out.println("ULT QA ACTUAL G INPUT attempt="+attempts);
    mc.setWindowActive(true);mc.player.setYRot(0);mc.player.setXRot(0);mc.options.bobView().set(false);RoyalQA.input(71);pressed=true;
  }
 }
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
  if(!ON||!pressed||finished)return;var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
  if(!liveEnded){var v=KingSync.skills().stream().filter(a->a.kind()==11).findFirst().orElse(null);if(v==null)return;live=v;int age=(int)(mc.level.getGameTime()-v.start());
    if(e.phase==TickEvent.Phase.START){observe(mc,age,false);return;}
    ++liveFrames;liveTicks.add(age);
    String[] labels={"plant","lift","shards","sun","far","warning","columns","first","collapse","impact","wave","kneel","fade"};
    int[] starts={1,15,27,35,48,64,72,82,96,100,107,123,136};
    for(int i=0;i<labels.length;i++)if(age>=starts[i] && age<starts[i]+4)snap("live-"+labels[i]);return;
  }
  if(live==null){System.out.println("ULTIMATE FAILED no live packet");ModelQA.failed=true;return;}
  if(e.phase==TickEvent.Phase.START && next<140){observe(mc,next,true);
   KingSync.SKILLS.put(live.id(),new KingSync.SkillView(live.id(),live.actor(),live.kind(),mc.level.getGameTime()-next,live.origin(),live.position(),live.yaw(),live.end(),live.form(),live.points(),false,live.dimension()));return;}
  if(e.phase==TickEvent.Phase.END && next<140){
   snap("audit-"+String.format(Locale.ROOT,"%03d",next));next++;if(next==140){detached=false;KingSync.SKILLS.remove(live.id());mc.setCameraEntity(mc.player);mc.options.hideGui=false;}return;
  }
  if(e.phase==TickEvent.Phase.END&&next==140){snap("restored");finished=true;}
 }
}