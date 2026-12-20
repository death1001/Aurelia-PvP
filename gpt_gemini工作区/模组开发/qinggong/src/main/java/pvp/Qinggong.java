package pvp;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import java.util.*;

@Mod("qinggong")
public final class Qinggong {
    // 调参区。单位为格/tick。Y 只写一次，后续完全由游戏处理。
    record Profile(double speed, double lift, int ticks, double retain) {}
    static final Profile BASE = new Profile(.865, 1.01, 24, .993);
    static final Profile PLUS = new Profile(1.10, 1.265, 30, .993);
    static final double AIR_DRAG = .91;
    static final int GAP = 3, RING = 24, TRAIL_INTERVAL = 2;
    static final String BASIC="pvp_parabolic_jump", BOOST=BASIC+"_plus",
        THIRD="pvp_triple_jump", SAFE="pvp_no_fall_damage";
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        new ResourceLocation("qinggong","jump"),()->"1","1"::equals,"1"::equals);
    record Request(float yaw) {}
    record Launch(float yaw,boolean plus) {}
    static Profile profile(boolean plus){ return plus ? PLUS : BASE; }
    static Vec3 velocity(float yaw,Profile f){
        double a=Math.toRadians(yaw);
        return new Vec3(-Math.sin(a)*f.speed,f.lift,Math.cos(a)*f.speed);
    }
    static class Flight {
        int used, next, trail;
        boolean softLanding;
        int groundGrace;
    }
    private final Map<ServerPlayer,Flight> flights=new WeakHashMap<>();

    public Qinggong(){
        QinggongItems.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
        NET.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeFloat(m.yaw)).decoder(b->new Request(b.readFloat()))
            .consumerMainThread((m,c)->request(c.get().getSender(),m.yaw)).add();
        NET.messageBuilder(Launch.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeFloat(m.yaw).writeBoolean(m.plus))
            .decoder(b->new Launch(b.readFloat(),b.readBoolean()))
            .consumerMainThread((m,c)->ClientJump.launch(m)).add();
    }

    static boolean hasChestJumpItem(Player p){
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.is(QinggongItems.GRANTS_BASIC_JUMP);
    }

    static boolean hasChestSoftLanding(Player p){
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.is(QinggongItems.GRANTS_SOFT_LANDING);
    }

    static boolean hasBasicJump(Player p){
        return p.getTags().contains(BASIC) || hasChestJumpItem(p);
    }

    static boolean blocked(Player p){
        if(!p.isAlive() || p.isSpectator() || p.isPassenger() || p.getAbilities().flying ||
           p.isFallFlying() || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable() ||
           p.isSleeping() || p.isAutoSpinAttack()) return true;
        var patch=EpicFightCapabilities.getEntityPatch(p,LivingEntityPatch.class);
        if(patch==null) return false;
        var s=patch.getEntityState();
        return s.movementLocked() || s.inaction() || s.attacking() || s.hurt() || s.knockDown();
    }

    private void request(ServerPlayer p,float yaw){
        if(p==null || !Float.isFinite(yaw) || p.onGround() || !hasBasicJump(p) || blocked(p)) return;
        Flight f=flights.computeIfAbsent(p,k->new Flight());
        boolean hasTagBasic = p.getTags().contains(BASIC);
        int maxJumps = (hasTagBasic && p.getTags().contains(THIRD)) ? 2 : 1;
        if(p.tickCount<f.next || f.used >= maxJumps) return;
        boolean plus = hasTagBasic && p.getTags().contains(BOOST);
        Profile a=profile(plus);
        f.used++;
        f.next=p.tickCount+GAP;
        f.trail=a.ticks;
        f.softLanding = hasChestSoftLanding(p);
        f.groundGrace = 0;
        p.fallDistance=0;
        p.setDeltaMovement(velocity(yaw,a));
        // 由一次应答同步起速，避免每 tick 发送速度包或传送。
        NET.send(PacketDistributor.PLAYER.with(()->p),new Launch(yaw,plus));
        var level=p.serverLevel();
        boolean wearingEagle = hasChestJumpItem(p);
        for(int i=0;i<RING;i++){
            double angle=i*2*Math.PI/RING,x=Math.cos(angle),z=Math.sin(angle);
            level.sendParticles(ParticleTypes.CLOUD,p.getX()+.72*x,p.getY()+.08,p.getZ()+.72*z,
                0,x,.09,z,.16);
            if(wearingEagle && i % 3 == 0){
                level.sendParticles(ParticleTypes.END_ROD,p.getX()+.85*x,p.getY()+.35,p.getZ()+.85*z,
                    0,x*.6,.12,z*.6,.12);
            }
        }
        level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1f,plus?.85f:1.15f);
        level.playSound(null,p.blockPosition(),SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,wearingEagle?.9f:.65f,wearingEagle?1.45f:1.65f);
    }

    private boolean isSoftLandingProtected(Player p){
        if(!(p instanceof ServerPlayer sp)) return false;
        Flight f = flights.get(sp);
        return f != null && f.softLanding && hasChestSoftLanding(sp);
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Flight f=flights.get(p);
        if(f==null) return;
        if(!p.isAlive()){ flights.remove(p); return; }
        if(p.onGround()){
            f.used = 0;
            f.trail = 0;
            // 保留 2 tick 落地宽限窗以确保同 tick 摔落事件完全被拦截，随后立即清除，不影响后续普通坠落
            if(f.softLanding){
                if(++f.groundGrace >= 3){ flights.remove(p); }
            } else {
                flights.remove(p);
            }
            return;
        }
        if(!hasChestSoftLanding(p) || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable() || p.isFallFlying()){
            f.softLanding = false;
        }
        if(f.trail<=0) return;
        if(blocked(p) || !hasBasicJump(p)){ f.trail=0; return; }
        if(f.trail-- % TRAIL_INTERVAL==0){
            p.serverLevel().sendParticles(ParticleTypes.POOF,p.getX(),p.getY()+.2,p.getZ(),3,.14,.08,.14,.015);
            if(hasChestJumpItem(p) && f.trail % 4 == 0){
                p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+.4,p.getZ(),1,.18,.10,.18,.01);
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void fall(LivingFallEvent e){
        if(!(e.getEntity() instanceof Player p)) return;
        if(p.getTags().contains(SAFE)){
            e.setCanceled(true);
            return;
        }
        if(isSoftLandingProtected(p)){
            e.setCanceled(true);
            p.fallDistance = 0f;
            if(p instanceof ServerPlayer sp){
                Flight f = flights.get(sp);
                if(f != null) f.groundGrace = Math.max(f.groundGrace, 1);
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void damage(LivingAttackEvent e){
        if(!(e.getEntity() instanceof Player p) || !e.getSource().is(DamageTypeTags.IS_FALL)) return;
        if(p.getTags().contains(SAFE)){
            e.setCanceled(true);
            return;
        }
        if(isSoftLandingProtected(p)){
            e.setCanceled(true);
            p.fallDistance = 0f;
        }
    }
}
