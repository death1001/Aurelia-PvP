package pvp.eclipseking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;

public final class Guards {
    static final net.minecraft.world.entity.EntityDimensions STANDING =
        net.minecraft.world.entity.EntityDimensions.scalable(.95f,3);
    @SubscribeEvent public void size(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player p) || p.level()==null) return;
        if (!(p.level().isClientSide ? KingSync.clientActive(p.getUUID()) : Transformation.active(p))) return;
        if (e.getPose()==net.minecraft.world.entity.Pose.STANDING || e.getPose()==net.minecraft.world.entity.Pose.CROUCHING) {
            boolean low=e.getPose()==net.minecraft.world.entity.Pose.CROUCHING;
            e.setNewSize(low ? STANDING.scale(1,.9f) : STANDING);
            e.setNewEyeHeight(low ? 2.35f : 2.65f);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void tick(TickEvent.PlayerTickEvent e) {
        if (!(e.player instanceof ServerPlayer p) || !Transformation.active(p)) return;
        if(RaidLink.marked(p)) {
            if(!RaidLink.current(p)) { RaidLink.discard(p); return; }
            p.getTags().removeIf(Transformation::classTag);
            return;
        }
        if (!Transformation.intact(p) || p.isSpectator() || Bridges.match()) {
            Transformation.end(p);
            return;
        }
        p.getTags().removeIf(Transformation::classTag);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void pickup(EntityItemPickupEvent e) {
        if (Transformation.pending(e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent public void toss(net.minecraftforge.event.entity.item.ItemTossEvent e) {
        if (Transformation.bound(e.getEntity().getItem())) e.setCanceled(true);
    }
    @SubscribeEvent public void join(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity item && Transformation.bound(item.getItem())) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent e) {
        if (e.isCancelable() && Transformation.pending(e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent public void container(PlayerContainerEvent.Open e) {
        if (e.getEntity() instanceof ServerPlayer p && Transformation.pending(p)) p.closeContainer();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void death(LivingDeathEvent e) {
        if(e.getEntity() instanceof ServerPlayer dead) {
            Crowning.cancel(dead);
            if(Transformation.active(dead)) Crowning.emit(dead,3);
        }
        if(e.getEntity() instanceof ServerPlayer king && RaidLink.marked(king)) {
            RaidLink.discard(king);
            return;
        }
        // Trial only: restore before the vanilla drop policy.
        if (e.getEntity() instanceof ServerPlayer p && Transformation.pending(p)) Transformation.end(p);
    }
    @SubscribeEvent public void drops(LivingDropsEvent e) {
        e.getDrops().removeIf(d -> Transformation.bound(d.getItem()));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer user) Crowning.cancel(user);
        if(e.getEntity() instanceof ServerPlayer p && RaidLink.marked(p)) {
            Regalia.of(p).interrupt();Regalia.of(p).d.remove("shiftStart");
            return;
        }
        restore(e);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void interrupt(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getAmount()>0) Crowning.cancel(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void login(PlayerEvent.PlayerLoggedInEvent e) { restore(e); }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { restore(e); }
    private void restore(PlayerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Transformation.pending(p)) {
            if(RaidLink.marked(p)) {
                if(RaidLink.current(p)) {
                    KingCombat.resume(p);
                    p.refreshDimensions();
                    Transformation.sync(p,true);
                } else RaidLink.discard(p);
            } else Transformation.end(p);
        }
    }
    @SubscribeEvent public void watch(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer subject)
            KingSync.send(viewer,subject,Transformation.active(subject));
    }
    @SubscribeEvent public void unwatch(PlayerEvent.StopTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer subject)
            KingSync.send(viewer,subject,false);
    }
}

