package pvp.eastaff;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
@Mod.EventBusSubscriber(modid="eastaff",value=Dist.CLIENT)
public final class EaVisualQA{
 static boolean active(){return Boolean.getBoolean("eastaff.visual.qa");}
 static volatile int ready,request,success;static int tick,begin,swings,spawns,hits;static long last;
 static double x,y,z;static Cow foe,ally;static ArmorStand camera;static boolean[] shots=new boolean[5];static int[] at={0,99999,99999,99999};
 static void ok(boolean b,String s){if(!b)throw new IllegalStateException("EA QA FAIL "+s);System.out.println("EA QA PASS "+s);}
 static void shot(String name){var m=Minecraft.getInstance();Screenshot.grab(new java.io.File(System.getProperty("taotie.vfx.capture")),name+".png",m.getMainRenderTarget(),c->{});System.out.println("EA QA SHOT "+name);}
 @SubscribeEvent public static void joined(EntityJoinLevelEvent e){if(active()&&!e.getLevel().isClientSide()&&e.getEntity() instanceof GateSword s){spawns++;System.out.println("EA QA sword "+spawns+" slot="+s.slot());}}
 @SubscribeEvent public static void damage(LivingDamageEvent e){if(active()&&foe!=null&&(e.getEntity()==foe||e.getEntity()==ally))System.out.println("EA QA DAMAGE who="+(e.getEntity()==foe?"enemy":"ally")+" type="+e.getSource().getMsgId()+" amount="+e.getAmount()+" prior="+e.getEntity().getHealth());if(active()&&e.getSource().getDirectEntity() instanceof GateSword){ok(e.getEntity()==foe && e.getAmount()==2f,"each blade deals 2 to enemy only");hits++;}}
 static Cow cow(ServerPlayer p,double dx,double dz){
   var c=EntityType.COW.create(p.serverLevel());c.setNoAi(true);c.setPersistenceRequired();c.moveTo(x+dx,y,z+dz,180,0);c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);c.setHealth(100);p.serverLevel().addFreshEntity(c);return c;
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent ev){
  var s=ev.getServer();if(!active()||ev.phase!=TickEvent.Phase.END||!s.isSingleplayer()||s.getPlayerCount()!=1||!s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("EaPoseQa"))return;
  var p=s.getPlayerList().getPlayers().get(0);var w=p.serverLevel();tick++;
  if(tick==6){
   x=p.getBlockX()+.5;z=p.getBlockZ()+.5;y=81;w.setDayTime(6000);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);
   for(int i=-9;i<=9;i++)for(int j=-10;j<=56;j++)w.setBlockAndUpdate(BlockPos.containing(x+i,y-1,z+j),(i%4==0||j%4==0?Blocks.STONE_BRICKS:Blocks.SMOOTH_STONE).defaultBlockState());
   p.teleportTo(w,x,y,z,0,0);p.setGameMode(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ea.STAFF.get()));EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class).toEpicFightMode(true);ready=1;
  }
  if(request>=1&&request<=3&&at[request]==99999&&Magic.windingUp(p)){at[request]=tick;System.out.println("EA QA CAST "+request);}
  if(request==4&&begin==0){
   z+=92;for(int i=-8;i<=8;i++)for(int j=-6;j<=13;j++)w.setBlockAndUpdate(BlockPos.containing(x+i,y-1,z+j),(i%4==0||j%4==0?Blocks.STONE_BRICKS:Blocks.SMOOTH_STONE).defaultBlockState());p.teleportTo(w,x,y,z,0,0);foe=cow(p,0,8);ally=cow(p,3,6);var t=w.getScoreboard().addPlayerTeam("ea_qa");w.getScoreboard().addPlayerToTeam(p.getScoreboardName(),t);w.getScoreboard().addPlayerToTeam(ally.getScoreboardName(),t);
   ok(GateSword.aim(p)==foe,"valid visible opponent preferred, teammate excluded");
   for(int i=-1;i<=1;i++)for(int j=0;j<=3;j++)w.setBlockAndUpdate(BlockPos.containing(x+i,y+j,z+5),Blocks.STONE.defaultBlockState());
   ok(GateSword.aim(p)==null,"wall occludes acquisition");for(int i=-1;i<=1;i++)for(int j=0;j<=3;j++)w.removeBlock(BlockPos.containing(x+i,y+j,z+5),false);
   begin=tick;last=tick;ready=4;
  }
  if(begin>0 && tick-begin>25 && swings<3 && tick-last>10){
    var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
    var cont=patch.getSkill(SkillSlots.BASIC_ATTACK);var b=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());b.writeBoolean(false);
    try{if(cont.requestCasting(patch,b)){swings++;last=tick;System.out.println("EA QA cast native "+swings+" at "+tick);if(swings<3)ok(spawns==0,"no swords on early swing "+swings);}}finally{b.release();}
  }
  if(spawns==4&&hits==0&&foe!=null)foe.setPos(x+.9,y,z+8);
  if(spawns>=4&&hits==4&&success==0){System.out.println("EA QA RESULT enemy="+foe.getHealth()+" ally="+ally.getHealth()+" spawns="+spawns+" hits="+hits);ok(foe.getHealth()==92&&ally.getHealth()==100,"4 x 2 HP moving primary target; ally 0; no duplicated volley");ok(swings==3,"real three native attacks");success=1;}
  if(tick>840&&success==0)throw new IllegalStateException("EA QA timeout req="+request+" swings="+swings+" spawns="+spawns+" hits="+hits+" ticks="+tick);
 }
 static int clientTick,since;static int caster(){return Minecraft.getInstance().player.getId();}
 static void key(int slot){var m=Minecraft.getInstance();for(var k:m.options.keyMappings)if(k.getName().equals("key.eastaff."+new String[]{"rift","chain","crown"}[slot-1])){KeyMapping.click(k.getKey());request=slot;since=clientTick;return;}throw new IllegalStateException("key missing");}
 static java.lang.reflect.Method eye,turn;
 @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
 public static void camera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){
   var m=Minecraft.getInstance();var p=m.player;
   if(!active()||ready==0||p==null||m.screen!=null)return;
   boolean finish=request==4;
   var pos=p.position().add(finish?3.6:2.5,finish?2.18:1.25,finish?-4.2:1.85);
   var aim=p.position().add(0,finish?1.76:.99,finish?.25:0);
   var d=aim.subtract(pos);
   float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),pitch=-(float)Math.toDegrees(Math.asin(d.y/d.length()));
   try{
    if(eye==null){
      Class<?> c=net.minecraft.client.Camera.class;
      eye=c.getDeclaredMethod("m_90584_",double.class,double.class,double.class);eye.setAccessible(true);
      turn=c.getDeclaredMethod("m_90572_",float.class,float.class);turn.setAccessible(true);
    }
    eye.invoke(e.getCamera(),pos.x,pos.y,pos.z);turn.invoke(e.getCamera(),yaw,pitch);
    e.setYaw(yaw);e.setPitch(pitch);e.setRoll(0);
   }catch(ReflectiveOperationException ex){throw new IllegalStateException("QA orbit camera",ex);}
 }
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(!active()||e.phase!=TickEvent.Phase.END||ready==0)return;var m=Minecraft.getInstance();if(m.player==null||m.screen!=null||!Ea.holding(m.player))return;
  clientTick++;m.options.hideGui=true;m.setCameraEntity(m.player);m.options.setCameraType(request==4?CameraType.THIRD_PERSON_BACK:CameraType.THIRD_PERSON_FRONT);
  if(clientTick==25){key(1);}
  if(request>=1&&request<=3&&at[request]!=99999&&!shots[request]&&tick-at[request]>=(request==1?11:request==2?14:29)){shot("0"+request+"-"+new String[]{"","rift","chains","crown"}[request]+"-knees");shots[request]=true;}
  if(request==1&&clientTick-since>44){key(2);}else if(request==2&&clientTick-since>48){key(3);}else if(request==3&&clientTick-since>300){request=4;}
  if(ready==4&&!shots[4]&&m.level.getEntitiesOfClass(GateSword.class,m.player.getBoundingBox().inflate(12)).size()==4){if(++seen==4){shot("04-finisher-gates");shots[4]=true;}}
  if(ready==4&&shots[4]&&++fly==9)shot("05-finisher-flight");
  if(success==1&&shots[4]&&fly>=18){System.out.println("EA VISUAL QA COMPLETE");m.setCameraEntity(m.player);m.stop();ready=0;}
 }static int seen,fly;
}