package pvp.thanos.qa;
import java.io.File;import net.minecraft.client.*;import net.minecraft.core.BlockPos;import net.minecraft.world.entity.decoration.ArmorStand;import net.minecraft.world.entity.EntityType;import net.minecraft.world.entity.ai.attributes.Attributes;import net.minecraft.world.level.GameType;import net.minecraft.world.level.block.Blocks;import net.minecraft.world.phys.Vec3;import net.minecraftforge.api.distmarker.Dist;import net.minecraftforge.event.TickEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.common.Mod;import pvp.thanos.ThanosMod;import pvp.thanos.ability.ThanosAbilities;import pvp.thanos.item.ThanosMorphStorage;import pvp.thanos.network.*;
@Mod.EventBusSubscriber(modid=ThanosMod.MODID,value=Dist.CLIENT)
public final class OverviewQa{
 static int t;static Vec3 base;static ArmorStand tripod;static boolean done;static float viewYaw,viewPitch;
 static void view(Minecraft m,Vec3 loc,Vec3 tgt){
 if(tripod==null)tripod=new ArmorStand(m.level,loc.x,loc.y,loc.z);
 Vec3 a=tgt.subtract(loc.add(0,tripod.getEyeHeight(),0));
 float pitch=(float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())),yaw=(float)-Math.toDegrees(Math.atan2(a.x,a.z));
 tripod.moveTo(loc.x,loc.y,loc.z,yaw,pitch);tripod.xo=loc.x;tripod.yo=loc.y;tripod.zo=loc.z;
 tripod.yRotO=yaw;tripod.xRotO=pitch;tripod.yHeadRot=tripod.yHeadRotO=yaw;tripod.yBodyRot=tripod.yBodyRotO=yaw;viewYaw=yaw;viewPitch=pitch;m.options.setCameraType(CameraType.FIRST_PERSON);m.setCameraEntity(tripod);}
 static void shot(Minecraft m,String s){Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"art-"+s+".png",m.getMainRenderTarget(),msg->System.out.println("GEM_ART_CAPTURE "+msg.getString()));}
 @SubscribeEvent public static void orient(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){
     if(Boolean.getBoolean("thanos.overview.qa")&&Minecraft.getInstance().getCameraEntity()==tripod&&tripod!=null){
         e.setYaw(viewYaw);e.setPitch(viewPitch);e.setRoll(0);
     }
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
 if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("thanos.overview.qa")||done||Boolean.getBoolean("thanos.rework.qa")&&!ReworkQa.ended)return;
 var m=Minecraft.getInstance();if(m.player==null||m.getSingleplayerServer()==null||m.screen!=null)return;
 try{++t;
 if(t==16){m.options.pauseOnLostFocus=false;m.options.hideGui=true;var sv=m.getSingleplayerServer();var id=m.player.getUUID();base=sv.submit(()->{
 var p=sv.getPlayerList().getPlayer(id);p.setGameMode(GameType.SURVIVAL);Vec3 pos=p.position().add(40,0,0);p.teleportTo(p.serverLevel(),pos.x,pos.y,pos.z,0f,0f);
 var w=p.serverLevel();w.setDayTime(13000);
 for(int dx=-18;dx<=18;dx++)for(int dz=-18;dz<=33;dz++){var b=BlockPos.containing(pos.x+dx,pos.y-1,pos.z+dz);w.setBlockAndUpdate(b,((dx%8==0||dz%8==0)?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.DEEPSLATE_TILES).defaultBlockState());}
 ThanosMorphStorage.enterMorph(p,false);ThanosAbilities.resetCooldowns(p);var c=EntityType.COW.create(w);c.setNoAi(true);c.moveTo(pos.x,pos.y,pos.z+14,180,0);c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150);c.setHealth(150);w.addFreshEntity(c);return pos;}).join();}
 if(t==31)view(m,base.add(24,6,14),base.add(0,1.3,14));if(t==48)ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(1));
 if(t==58||t==70||t==86)shot(m,"x-side-"+t);
 if(t==110)view(m,base.add(0,30,0.5),base.add(0,.15,0));
 if(t==125)ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(2));
 if(t==131||t==138||t==142)shot(m,"c-top-"+t);
 if(t==161){m.setCameraEntity(m.player);System.out.println("THANOS_OVERVIEW_DONE");done=true;m.stop();}
 }catch(Throwable ex){ex.printStackTrace();System.out.println("THANOS_OVERVIEW_ABORT");done=true;m.stop();}
 }
}