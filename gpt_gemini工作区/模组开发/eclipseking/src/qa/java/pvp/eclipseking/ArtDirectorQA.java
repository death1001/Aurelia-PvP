package pvp.eclipseking;
import java.util.*;
import java.lang.reflect.Field;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
/** A visual turntable of renderer snapshots. It never claims these synthetic samples are gameplay tests. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class ArtDirectorQA {
 static final boolean ON=Boolean.getBoolean("king.showcase");static int index,hits;static float yaw,pitch;static boolean detached;
 static volatile boolean built,done;static Vec3 origin;static ArmorStand camera;
 static UUID key=new UUID(161,301);static KingSync original;
 record Shot(String label,int kind,int age,String camera){}
 static final boolean REFERENCE=Boolean.getBoolean("king.refblade");static final Shot[] shots=Boolean.getBoolean("king.gilt")?new Shot[]{
 new Shot("01-sweep",1,8,"combat"),new Shot("02-rise",2,9,"combat"),new Shot("03-slam",3,17,"combat"),
 new Shot("04-ward",4,10,"close"),new Shot("05-counter",5,10,"combat"),
 new Shot("06-stomp",6,11,"front"),new Shot("07-rings",6,16,"wide"),
 new Shot("08-charge",7,18,"side"),new Shot("09-brake",7,24,"combat"),
 new Shot("10-lances",8,21,"front"),new Shot("11-strike",8,44,"combat"),
 new Shot("12-pull",9,39,"high"),new Shot("13-domain",10,104,"inside"),
 new Shot("14-rise",11,23,"front"),new Shot("15-refuge",11,96,"high"),
 new Shot("16-dome",11,111,"arena"),new Shot("17-first",1,7,"first"),
 new Shot("18-shield",4,8,"first"),new Shot("19-dash",7,18,"first"),
 new Shot("20-hud",0,0,"first")}:REFERENCE?new Shot[]{new Shot("ref-blade-launch",13,6,"refside"),new Shot("ref-blade-peak",13,16,"refside"),new Shot("ref-blade-head",13,19,"refhead")}:new Shot[]{
 new Shot("01-horizontal",1,8,"combat"),new Shot("02-rising",2,10,"combat"),new Shot("03-impact",3,17,"combat"),new Shot("04-ward",4,10,"close"),new Shot("05-parry",5,9,"combat"),
 new Shot("06-stomp-lion",6,7,"front"),new Shot("07-stomp-rings",6,16,"wide"),new Shot("08-charge",7,18,"side"),new Shot("09-charge-stop",7,24,"combat"),
 new Shot("10-judgment",8,21,"front"),new Shot("11-judgment-impact",8,44,"wide"),new Shot("12-gravity",9,39,"wide"),
 new Shot("13-domain",10,105,"west"),new Shot("14-domain-boundary",10,105,"high"),new Shot("15-armor",12,15,"close"),
 new Shot("16-eclipse-sky",11,57,"sun"),new Shot("17-eclipse-away",11,57,"away"),new Shot("18-roof",11,57,"roof"),new Shot("19-safe-lanes",11,83,"high"),
 new Shot("20-pillars",11,88,"arena"),new Shot("21-beam",11,99,"arena"),new Shot("22-wave",11,107,"arena"),new Shot("23-long-range",11,75,"far"),new Shot("24-first",6,12,"first"),new Shot("25-restored",0,0,"sun")};
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){if(!ON||!ModelQA.ready||e.phase!=TickEvent.Phase.END||e.getServer().getPlayerList().getPlayers().isEmpty())return;
 var p=e.getServer().getPlayerList().getPlayers().get(0);if(done&&!ModelQA.done){Transformation.end(p);System.out.println("ART TURN TABLE COMPLETE "+index);ModelQA.done=true;return;}
 if(built)return;origin=p.position();BlockPos floor=p.blockPosition().below();
 for(int x=-38;x<=38;x++)for(int z=-38;z<=38;z++)p.level().setBlock(floor.offset(x,0,z),(x%6==0||z%6==0?Blocks.POLISHED_ANDESITE:Blocks.SMOOTH_STONE).defaultBlockState(),2);
 for(int x=-18;x<=-9;x++)for(int z=6;z<=16;z++)p.level().setBlock(floor.offset(x,4,z),Blocks.STONE_BRICKS.defaultBlockState(),2);built=true;}
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void angles(ViewportEvent.ComputeCameraAngles e){if(ON&&detached){e.setYaw(yaw);e.setPitch(pitch);}}
 static void aim(Minecraft mc,String cam){
  if(cam.equals("first")){detached=false;mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(6);mc.player.setYRot(0);mc.options.hideGui=false;return;}
  var eye=origin.add(switch(cam){case "refside"->new Vec3(22,11,12);case "refhead"->new Vec3(13,7,35);case "close"->new Vec3(3.4,2.4,5.8);case "combat"->new Vec3(6.5,4.3,7.8);case "front"->new Vec3(5.3,3.1,9.5);case "side"->new Vec3(11,3.2,1.5);case "wide"->new Vec3(14,10,16);case "inside"->new Vec3(19,9,5);case "high"->new Vec3(22,37,28);case "arena"->new Vec3(4,5,33);case "far"->new Vec3(30,20,52);case "roof"->new Vec3(-13,2,11);default->new Vec3(1,2.6,6);});
  Vec3 goal=switch(cam){case "refside"->origin.add(0,2,16);case "refhead"->origin.add(0,2,22);case "west"->eye.add(-1,.21,.03);case "sun","roof"->eye.add(.22,.49,-.84);case "away"->eye.add(-.85,.49,.1);case "arena"->origin.add(0,11,0);case "front"->origin.add(0,3.5,1);case "side"->origin.add(0,2,0);case "close"->origin.add(0,1.8,.55);case "combat"->origin.add(0,1.6,1.9);default->origin.add(0,3,0);};
  if(camera==null)camera=new ArmorStand(mc.level,eye.x,eye.y,eye.z);var d=goal.subtract(eye);yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));pitch=-(float)Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));camera.moveTo(eye.x,eye.y-camera.getEyeHeight(),eye.z,yaw,pitch);camera.xo=camera.getX();camera.yo=camera.getY();camera.zo=camera.getZ();camera.xRotO=pitch;camera.yRotO=yaw;
  mc.options.hideGui=true;mc.options.setCameraType(CameraType.FIRST_PERSON);mc.setCameraEntity(camera);detached=true;
 }
 @SuppressWarnings("unchecked")static void pose(Minecraft mc,Shot v) throws ReflectiveOperationException{
  Field f=KingSync.class.getDeclaredField("CLIENT");f.setAccessible(true);Map<UUID,KingSync> m=(Map<UUID,KingSync>)f.get(null);var s=original;long now=mc.level.getGameTime();
  int kind=v.kind,age=v.age;int move=kind<=5?kind:0;
  m.put(s.id(),new KingSync(s.id(),true,s.sun(),s.guard(),s.limit(),s.hp(),s.max(),false,false,false,s.session(),move,now-age,0,-999,move==4?now-2:-999,s.qReady(),s.eReady(),s.rReady(),s.fReady(),s.vReady(),s.gReady(),2,3,kind==12?now-age:-1));
  if(kind==13){
    Class<?> fx=Class.forName("pvp.excalibur.client.ExcaliburFx"),iface=Class.forName("pvp.excalibur.Net$Fx"),wave=Class.forName("pvp.excalibur.Net$FxLightRelease");
    var clear=fx.getDeclaredMethod("clear");clear.setAccessible(true);clear.invoke(null);
    var receive=fx.getDeclaredMethod("receive",iface);receive.setAccessible(true);
    var ctor=wave.getConstructor(int.class,long.class,Vec3.class,Vec3.class,int.class,float.class,float.class,float.class,int.class,int.class,List.class);
    receive.invoke(null,ctor.newInstance(mc.player.getId(),121L,origin.add(0,1.7,0),new Vec3(0,0,1),42,42f,3f,2.7f,40,1,List.of()));
    var k=fx.getDeclaredField("clock");k.setAccessible(true);k.setLong(null,age);
  }
  KingSync.SKILLS.remove(key);if(kind>=6&&kind<=11)KingSync.SKILLS.put(key,new KingSync.SkillView(key,s.id(),kind,now-age,kind==7?origin.add(0,0,-14):origin,origin,0,kind==10?100:kind==7&&age>=23?21:-1,2,kind==10?List.of(origin.add(8,0,10),origin.add(-14,0,6),origin.add(1,0,-10)):List.of(origin.add(3,0,5),origin.add(-4,0,2)),false,mc.level.dimension().location().toString()));
 }
 static long base=-1,prior;
 static int batch=-1;
 static final List<String> frames=new ArrayList<>();
 static boolean timing(Minecraft mc,TickEvent.RenderTickEvent e)throws Exception{
  long now=mc.level.getGameTime();
  if(base<0){base=now;KingSync.SKILLS.clear();}
  int tick=(int)(now-base)-40;
  if(tick>=1200){
   if(tick<1230){KingSync.SKILLS.clear();return true;}
   java.nio.file.Files.write(ModelQA.OUT.toPath().resolve("frames.csv"),frames);
   if(!KingSync.SKILLS.isEmpty())throw new AssertionError("residue");
   return false;
  }
  if(e.phase==TickEvent.Phase.END){
   long n=System.nanoTime();
   if(tick>=0&&prior!=0)frames.add((tick/240)+","+((n-prior)/1e6));
   prior=n;
  }else{
   aim(mc,"wide");
   int group=tick/240,sub=tick%240;
   if(tick>=0&&batch!=tick/24){
    batch=tick/24;
    KingSync.SKILLS.clear();
    int count=group==0||group==1&&sub>=24?0:group<=2?1:group==3?4:8;
    for(int i=0;i<count;i++){
     var id=new UUID(tick,i);double a=i*2*Math.PI/count;
     Vec3 at=count==1?origin:origin.add(8*Math.cos(a),0,8*Math.sin(a));
     KingSync.SKILLS.put(id,new KingSync.SkillView(id,id,6,now,at,at,0,-1,2,List.of(),false,mc.level.dimension().location().toString()));
    }
   }

  }
  return true;
 }
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e)throws Exception{if(!ON||done||!built)return;var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||!KingSync.clientActive(mc.player.getUUID()))return;
  if(original==null){original=KingSync.get(mc.player.getUUID());if(Boolean.getBoolean("king.gilt"))pvp.eclipseking.client.GiltInputQA.verify();}if(index>=shots.length){if(Boolean.getBoolean("king.bench")&&timing(mc,e))return;done=true;detached=false;mc.setCameraEntity(mc.player);return;}
  Shot v=shots[index];if(e.phase==TickEvent.Phase.START){mc.setWindowActive(true);mc.options.bobView().set(false);mc.player.yBodyRot=mc.player.yBodyRotO=0;pose(mc,v);aim(mc,v.camera);return;}
  if(++hits>=(v.kind==10?76:18)){ModelQA.snap("plate-"+v.label);System.out.println("ART SAMPLE "+v.label+" fps="+mc.getFps());hits=0;index++;}
 }
}