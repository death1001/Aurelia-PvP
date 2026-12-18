package arcane;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.network.PacketDistributor;
import static arcane.S2CCablePacket.State.*;
import static arcane.Mechanics.*;

public final class Grapples {
    private static final Map<UUID,GrappleHookEntity> hooks=new HashMap<>();
    private static final String SAFE="arcanegrapple.safe";
    static void sync(ServerPlayer p,GrappleHookEntity h,S2CCablePacket.State state){
        Arcane.NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),
            new S2CCablePacket(p.getId(),h.getId(),state,h.position(),h.direction,h.off));
    }
    static void toggle(ServerPlayer p,boolean off){
        if(p==null||!p.isAlive()||p.isSpectator()||!p.getItemInHand(off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND)
            .is(Arcane.GUN.get()))return;
        if(hooks.containsKey(p.getUUID())){release(p);return;}
        if(p.getCooldowns().isOnCooldown(Arcane.GUN.get()))return;
        var h=new GrappleHookEntity(Arcane.HOOK.get(),p.level());
        h.setPos(p.getEyePosition());
        h.direction=p.getLookAngle().normalize();
        h.off=off;
        h.getEntityData().set(GrappleHookEntity.OWNER,p.getId());
        if(!p.level().addFreshEntity(h))return;
        hooks.put(p.getUUID(),h);
        sync(p,h,EXTENDING);
        sound(p,SoundEvents.CROSSBOW_SHOOT,1.54f);
        sound(p,SoundEvents.TRIDENT_THROW,1.86f);
    }
    private static void sound(ServerPlayer p,SoundEvent sound,float pitch){
        p.level().playSound(null,p.blockPosition(),sound,SoundSource.PLAYERS,.72f,pitch);
    }
    static void pull(ServerPlayer p,int id){
        if(p==null||!p.isAlive()||p.isSpectator()||!p.getMainHandItem().is(Arcane.GUN.get()))return;
        var h=hooks.get(p.getUUID());
        if(h==null||h.getId()!=id||h.state!=LATCHED||h.isRemoved()||h.level()!=p.level())return;
        h.state=PULLING;
        p.fallDistance=0;
        sync(p,h,PULLING);
        sound(p,SoundEvents.FISHING_BOBBER_RETRIEVE,1.7f);
    }
    private static void release(ServerPlayer p){
        var h=hooks.remove(p.getUUID());
        if(h==null)return;
        sync(p,h,IDLE);
        h.discard();
        p.getCooldowns().addCooldown(Arcane.GUN.get(),h.state==PULLING?LONG_CD:SHORT_CD);
        p.getPersistentData().putLong(SAFE,p.level().getGameTime()+GRACE);
        p.fallDistance=0;
        sound(p,SoundEvents.CHAIN_BREAK,1.68f);
    }
    static void reset(ServerPlayer p){
        release(p);
        p.getCooldowns().removeCooldown(Arcane.GUN.get());
    }
    private static boolean safe(ServerPlayer p){
        var h=hooks.get(p.getUUID());
        return h!=null&&h.state==PULLING||p.getPersistentData().getLong(SAFE)>p.level().getGameTime();
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var h=hooks.get(p.getUUID());
        if(h!=null&&(!p.isAlive()||p.isSpectator()||h.isRemoved()||h.level()!=p.level()||!h.advance(p)))release(p);
        if(safe(p))p.fallDistance=0;
    }
    @SubscribeEvent public void fall(LivingFallEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&safe(p)){p.fallDistance=0;e.setCanceled(true);}
    }
    private boolean intercept(net.minecraft.world.entity.player.Player p){
        var h=hooks.get(p.getUUID());
        return h!=null&&h.state!=EXTENDING&&p.getMainHandItem().is(Arcane.GUN.get());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void block(PlayerInteractEvent.LeftClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&intercept(p))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void attack(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&intercept(p)){
            e.setCanceled(true);
            pull(p,hooks.get(p.getUUID()).getId());
        }
    }
    @SubscribeEvent public void track(PlayerEvent.StartTracking e){
        if(e.getTarget() instanceof ServerPlayer p&&e.getEntity() instanceof ServerPlayer viewer){
            var h=hooks.get(p.getUUID());
            if(h!=null)Arcane.NET.send(PacketDistributor.PLAYER.with(()->viewer),
                new S2CCablePacket(p.getId(),h.getId(),h.state,h.position(),h.direction,h.off));
        }
    }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p);
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e){hooks.clear();}
}