package pvp.eclipseking;

import java.io.File;
import net.minecraft.network.protocol.game.*;
import net.minecraftforge.common.util.FakePlayer;
import java.util.UUID;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class ModelQA {
    static volatile boolean ready,failed;
    static int st,t;
    static final boolean OBSERVER=Boolean.getBoolean("king.observer");
    static FakePlayer other;
    static int remoteTick;
    static final UUID ID=UUID.fromString("3f326f0a-2a33-43f3-9151-45f3d95ac514");
    static final File OUT=new File(System.getProperty("taotie.vfx.capture","."));
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) {
        if(!Boolean.getBoolean("king.model") || e.phase!=TickEvent.Phase.END || failed ||
            !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1) return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        try {
            if(++st==38) {
                var level=p.serverLevel();
                int x=p.getBlockX(),z=p.getBlockZ(),y=p.getBlockY()+15;
                for(int i=-10;i<=10;i++) for(int k=-12;k<=40;k++)
                    level.setBlockAndUpdate(new BlockPos(x+i,y-1,z+k),
                        (i%5==0 || k%5==0 ? Blocks.POLISHED_ANDESITE:Blocks.SMOOTH_STONE).defaultBlockState());
                p.teleportTo(level,x+.5,y,z+.5,0,0);
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                level.setDayTime(3000);
                level.setWeatherParameters(12000,0,false,false);
            }
            if(OBSERVER && st>=60) {
                if(st==60) {
                    other=new FakePlayer(p.serverLevel(),new com.mojang.authlib.GameProfile(ID,"RegentQA"));
                    other.moveTo(p.getX(),p.getY(),p.getZ()+5,180,0);
                    other.setOnGround(true);
                    p.connection.send(new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,other));
                    p.connection.send(new ClientboundAddPlayerPacket(other));
                    p.connection.send(new ClientboundSetEquipmentPacket(other.getId(),java.util.List.of(
                        com.mojang.datafixers.util.Pair.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(EclipseKing.WEAPON.get())))));
                    p.connection.send(new ClientboundRotateHeadPacket(other,(byte)128));
                    p.connection.send(new ClientboundMoveEntityPacket.Pos(other.getId(),(short)0,(short)0,(short)0,true));
                    KingSync.send(p,other,true);
                    ready=true;
                }
                if(++remoteTick==42) p.connection.send(new ClientboundDamageEventPacket(other,other.damageSources().generic()));
                if(remoteTick>=58 && remoteTick<=84)
                    p.connection.send(new ClientboundMoveEntityPacket.Pos(other.getId(),(short)0,(short)0,(short)-215,true));
                if(remoteTick==99) {
                    KingSync.send(p,other,false);
                    p.connection.send(new ClientboundSetEquipmentPacket(other.getId(),java.util.List.of(
                        com.mojang.datafixers.util.Pair.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        net.minecraft.world.item.ItemStack.EMPTY))));
                }
                if(remoteTick==110) done=true;
                return;
            }
            if(st==60) {
                String error=Transformation.begin(p,null,false);
                if(error!=null || p.getBbHeight()!=3) throw new IllegalStateException("size "+error);
                System.out.println("KING SERVER SIZE "+p.getBbWidth()+" "+p.getBbHeight()+" "+p.getEyeHeight());
                ready=true;
            }
        } catch(Throwable ex) {ex.printStackTrace();failed=true;}
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) {
        if(!Boolean.getBoolean("king.model") || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if(failed){mc.stop();return;}
        var p=mc.player;
        if(OBSERVER && ready && p!=null) {
            mc.options.hideGui=true;
            var actor=p.level().getPlayerByUUID(ID);
            if(actor!=null && (++t==35 || t==48 || t==74 || t==104)) {
                System.out.println("REMOTE "+t+" tracked="+KingSync.clientActive(ID)+" height="+actor.getBbHeight()
                    +" hurt="+actor.hurtTime+" speed="+actor.walkAnimation.speed());
                snap("observer-"+t);
            }
            return;
        }
        if(!ready || p==null || !KingSync.clientActive(p.getUUID())) return;
        t++;
        if(t==1) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.hideGui=true;
            mc.options.bobView().set(false);
        }
        if(t<74) {
            p.yBodyRot=p.yBodyRotO=p.getYRot();
            p.setXRot(t<54?-8:8);
        } else p.setXRot(0);
        if(t==35) System.out.println("KING CLIENT SIZE "+p.getBbWidth()+" "+p.getBbHeight()+" "+p.getEyeHeight());
        if(t==48) snap("01-front");
        if(t==54) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if(t==68) snap("02-back");
        if(t==73) {
            mc.options.hideGui=false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if(t==88) snap("03-first");
        if(t==93) {
            mc.options.hideGui=true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.keyUp.setDown(true);
        }
        if(t==107) snap("04-walk");
        if(t==111) mc.options.keySprint.setDown(true);
        if(t==124) snap("05-run");
        if(t==127) mc.options.keyJump.setDown(true);
        if(t==130) mc.options.keyJump.setDown(false);
        if(t==133) snap("06-jump");
        if(t==138){mc.options.keyUp.setDown(false);mc.options.keySprint.setDown(false);}
        if(t==142) snap("07-land");
        if(t==154) {
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var actor=server.getPlayerList().getPlayers().get(0);
                actor.hurt(actor.damageSources().generic(),2);
            });
        }
        if(t==160) snap("08-hit");
        if(t==168) mc.options.keyShift.setDown(true);
        if(t==180) snap("09-crouch");
        if(t==186) mc.options.keyShift.setDown(false);
        if(t==195) {
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var actor=server.getPlayerList().getPlayers().get(0);
                Transformation.end(actor);
                System.out.println("KING RESTORE "+actor.getBbHeight());
            });
            done=true;
        }
    }
    static volatile boolean done;
    @SubscribeEvent public static void exit(TickEvent.ClientTickEvent e) {
        if(done && !KingSync.clientActive(Minecraft.getInstance().player.getUUID())) {
            done=false;
            Minecraft.getInstance().stop();
        }
    }
    static void snap(String name) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        System.out.println("KING SHOT "+name+" sprint="+p.isSprinting()+" grounded="+p.onGround()+" hurt="+p.hurtTime);
        Screenshot.grab(OUT,name+".png",mc.getMainRenderTarget(),c->{});
    }
}
