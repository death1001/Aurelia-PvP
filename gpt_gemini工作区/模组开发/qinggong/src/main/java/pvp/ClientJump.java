package pvp;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static pvp.Qinggong.*;

@Mod.EventBusSubscriber(modid="qinggong",value=Dist.CLIENT)
public final class ClientJump {
    private static boolean down;
    private static LocalPlayer owner;
    private static int remaining;
    private static Profile arc;

    private static final class Trail {
        int remaining;
        final boolean eagle;
        Trail(int remaining, boolean eagle) { this.remaining = remaining; this.eagle = eagle; }
    }
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();

    @SubscribeEvent public static void input(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START) return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        boolean pressed=mc.options.keyJump.isDown();
        boolean edge=pressed && !down;
        down=pressed;
        if(owner!=p){ owner=p; remaining=0; return; }
        if(edge && p!=null && mc.screen==null && !mc.isPaused() && !p.onGround() && !spiderExclusive(p) && !ironSuit(p) && !blocked(p))
            NET.sendToServer(new Request(p.getYRot()));
    }

    static void launch(Launch m){
        var p=Minecraft.getInstance().player;
        if(p==null || p!=owner || !p.isAlive() || p.isCreative() || p.isSpectator() || ironSuit(p)) return; // authoritative acceptance; never skip paid launch on delayed ground/state sample
        arc=profile(m.plus());
        remaining=arc.ticks();
        p.fallDistance=0;
        p.setDeltaMovement(velocity(m.yaw(),arc));
    }

    static void enhanced(EnhancedLaunch m) {
        var p=Minecraft.getInstance().player;
        if(p==null || p!=owner || !p.isAlive()) return;
        remaining=0;
        p.setOnGround(false);
        p.fallDistance=0;
        p.setDeltaMovement(m.x(),m.y(),m.z());
    }

    static void fx(JumpFx m){
        ClientLevel level=Minecraft.getInstance().level;
        if(level==null) return;
        for(int i=0;i<RING;i++){
            double angle=i*2*Math.PI/RING,x=Math.cos(angle),z=Math.sin(angle);
            level.addParticle(ParticleTypes.CLOUD,m.x()+.72*x,m.y()+.08,m.z()+.72*z,
                x*.16,.09*.16,z*.16);
            if(m.eagle() && i % 3 == 0){
                level.addParticle(ParticleTypes.END_ROD,m.x()+.85*x,m.y()+.35,m.z()+.85*z,
                    x*.6*.12,.12*.12,z*.6*.12);
            }
        }
        if(m.trailTicks()>0){
            TRAILS.put(m.entityId(), new Trail(m.trailTicks(), m.eagle()));
        }
    }

    @SubscribeEvent public static void tickTrails(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END || TRAILS.isEmpty()) return;
        var mc=Minecraft.getInstance();
        ClientLevel level=mc.level;
        if(level==null || mc.isPaused()) return;
        RandomSource rng=level.random;
        var it=TRAILS.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Trail t=entry.getValue();
            Entity ent=level.getEntity(entry.getKey());
            if(ent==null || !ent.isAlive() || ent.onGround() || t.remaining<=0 || (ent instanceof Player pl && blocked(pl))){
                it.remove();
                continue;
            }
            if(t.remaining-- % TRAIL_INTERVAL==0){
                for(int k=0;k<3;k++){
                    level.addParticle(ParticleTypes.POOF,
                        ent.getX()+rng.nextGaussian()*.14,
                        ent.getY()+.2+rng.nextGaussian()*.08,
                        ent.getZ()+rng.nextGaussian()*.14,
                        rng.nextGaussian()*.015,rng.nextGaussian()*.015,rng.nextGaussian()*.015);
                }
                if(t.eagle && t.remaining % 4 == 0){
                    level.addParticle(ParticleTypes.END_ROD,
                        ent.getX()+rng.nextGaussian()*.18,
                        ent.getY()+.4+rng.nextGaussian()*.10,
                        ent.getZ()+rng.nextGaussian()*.18,
                        rng.nextGaussian()*.01,rng.nextGaussian()*.01,rng.nextGaussian()*.01);
                }
            }
        }
    }

    @SubscribeEvent public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e){
        TRAILS.clear(); owner=null; remaining=0; down=false;
    }

    @SubscribeEvent public static void advance(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof LocalPlayer p) || p!=owner || remaining<=0) return;
        if(p.onGround() || p.horizontalCollision || p.verticalCollision || ironSuit(p) || blocked(p)){
            remaining=0; return;
        }
        remaining--;
        var v=p.getDeltaMovement();
        double speed=v.horizontalDistance();
        // 补回本 tick 的部分水平损耗，不放大击退，不恢复已被碰撞消除的速度。
        if(speed<.001 || speed>=arc.speed()) return;
        double scale=Math.min(arc.retain()/AIR_DRAG,arc.speed()/speed);
        p.setDeltaMovement(v.x*scale,v.y,v.z*scale);
    }
}
