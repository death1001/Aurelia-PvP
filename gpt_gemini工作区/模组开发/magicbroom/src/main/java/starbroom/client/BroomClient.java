package starbroom.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import starbroom.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=MagicBroom.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class BroomClient {
    private static final KeyMapping DOWN=new KeyMapping("key.magicbroom.descend",KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_LEFT_CONTROL,"key.categories.movement");
    private static final DustParticleOptions[] COLORS={
        new DustParticleOptions(new Vector3f(.18f,.93f,1),.72f),
        new DustParticleOptions(new Vector3f(.65f,.19f,1),.85f),
        new DustParticleOptions(new Vector3f(1,.72f,.21f),.6f)};
    static final Map<MagicBroomEntity,Deque<Vec3>> TRAILS=new WeakHashMap<>();
    private static final Set<MagicBroomEntity> tracked=Collections.newSetFromMap(new WeakHashMap<>());
    private static C2SBroomInputPacket sent;
    private static void join(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide&&e.getEntity() instanceof MagicBroomEntity b)tracked.add(b);
    }
    private static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide&&e.getEntity() instanceof MagicBroomEntity b){
            tracked.remove(b);
            TRAILS.remove(b);
        }
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(DOWN);}
    @SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(MagicBroom.TYPE.get(),BroomRenderer::new);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            MinecraftForge.EVENT_BUS.addListener(BroomClient::tick);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::join);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::leave);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::hud);
        });
    }
    private static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||mc.options.hideGui||!p.isUsingItem()||!p.getUseItem().is(MagicBroom.ITEM.get()))return;
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2+23;
        g.drawCenteredString(mc.font,Component.translatable("magicbroom.summon"),x,y,0xffc9ffff);
        g.fill(x-31,y+11,x+31,y+15,0xdf24133c);
        g.fill(x-30,y+12,x-30+6*p.getTicksUsingItem(),y+14,0xff68faff);
    }
    private static int axis(KeyMapping pos,KeyMapping neg){return (pos.isDown()?1:0)-(neg.isDown()?1:0);}
    private static void tick(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){TRAILS.clear();sent=null;return;}
        if(mc.isPaused())return;
        if(e.phase==TickEvent.Phase.START){
            if(!(mc.player.getVehicle() instanceof MagicBroomEntity b)){sent=null;return;}
            var o=mc.options;
            boolean active=mc.screen==null&&mc.isWindowActive();
            b.forward=active?axis(o.keyUp,o.keyDown):0;
            b.side=active?axis(o.keyLeft,o.keyRight):0;
            b.lift=active?axis(o.keyJump,DOWN):0;
            var msg=new C2SBroomInputPacket(b.getId(),(byte)b.forward,(byte)b.side,(byte)b.lift);
            if(!msg.equals(sent)||b.tickCount%5==0){MagicBroom.NET.sendToServer(msg);sent=msg;}
            return;
        }
        for(var b:tracked){
            if(b.level()!=mc.level||b.isRemoved()||b.distanceToSqr(mc.player)>96*96)continue;
            var points=TRAILS.computeIfAbsent(b,k->{
                mc.getSoundManager().play(new Wind(k));
                return new ArrayDeque<>();
            });
            Vec3 tip=b.position().add(tail(b.getYRot(),b.getXRot()));
            double speed=points.isEmpty()?0:tip.distanceTo(points.getFirst());
            if(speed>4)points.clear();
            points.addFirst(tip);
            while(points.size()>12)points.removeLast();
            var rng=mc.level.random;
            if(speed<.045&&b.tickCount%6!=0)continue;
            for(int i=0;i<(speed>.65?3:1);i++){
                Vec3 pos=tip.add(rng.nextGaussian()*.08,rng.nextGaussian()*.09,rng.nextGaussian()*.08);
                if(pos.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<.8)continue;
                ParticleOptions type=i==0&&b.tickCount%3==0?ParticleTypes.END_ROD:
                    i==1&&b.tickCount%4==0?ParticleTypes.GLOW:COLORS[rng.nextInt(3)];
                mc.level.addParticle(type,pos.x,pos.y,pos.z,0,.012,0);
            }
        }
    }
    static Vec3 tail(float yaw,float pitch){
        return Vec3.directionFromRotation(pitch,yaw).scale(-1.36).add(0,.59,0);
    }
    private static final class Wind extends AbstractTickableSoundInstance {
        private final MagicBroomEntity broom;
        Wind(MagicBroomEntity b){
            super(SoundEvents.ELYTRA_FLYING,SoundSource.PLAYERS,RandomSource.create());
            broom=b;looping=true;volume=.001f;pitch=.77f;
            x=b.getX();y=b.getY();z=b.getZ();
        }
        @Override public void tick(){
            if(broom.isRemoved()||broom.level()!=Minecraft.getInstance().level){stop();return;}
            x=broom.getX();y=broom.getY();z=broom.getZ();
            double speed=Math.min(1,broom.position().distanceTo(new Vec3(broom.xo,broom.yo,broom.zo)));
            volume+=((float)speed*.19f-volume)*.24f;
            pitch=.73f+.39f*(float)speed;
        }
    }
}
