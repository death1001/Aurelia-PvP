package pvp.witherstorm;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import static pvp.witherstorm.WitherStormMod.*;

@Mod.EventBusSubscriber(modid="witherstorm")
public final class WitherStormManager {
    private static final String LOCK="witherstorm_locked_morpher", BOUND="witherstorm_bound", TOKEN="witherstorm_session";
    private static final Map<UUID,StormSkills> active=new HashMap<>();

    public static boolean locked(ItemStack s) {
        return s.getItem() instanceof Plate || s.getItem() instanceof Morpher && s.hasTag() && s.getTag().getBoolean(LOCK);
    }
    private static void unlock(ItemStack s) {
        if (s.getItem() instanceof Morpher && s.hasTag()) {
            s.removeTagKey(LOCK);
            s.removeTagKey(TOKEN);
        }
    }

    static void toggle(ServerPlayer p,ItemStack device) {
        if (active.containsKey(p.getUUID())) {
            stop(p);
            return;
        }
        if (!p.isAlive() || p.isSpectator() || device.getCount()!=1 || locked(device)) return;
        var inv=p.getInventory();
        // Reserve one empty main inventory slot per piece, even in creative mode.
        if (inv.items.stream().filter(ItemStack::isEmpty).count() <
                inv.armor.stream().filter(s -> !s.isEmpty()).count()) {
            p.displayClientMessage(Component.translatable("message.witherstorm.full"),true);
            return;
        }
        StormSkills state=new StormSkills(p);
        for (var slot : SUIT.keySet()) {
            ItemStack old=p.getItemBySlot(slot);
            if (!old.isEmpty()) inv.setItem(inv.getFreeSlot(),old);
            ItemStack piece=new ItemStack(SUIT.get(slot).get());
            piece.getOrCreateTag().putBoolean(BOUND,true);
            piece.getOrCreateTag().putUUID(TOKEN,state.token);
            p.setItemSlot(slot,piece);
        }
        device.getOrCreateTag().putBoolean(LOCK,true);
        device.getOrCreateTag().putUUID(TOKEN,state.token);
        active.put(p.getUUID(),state);
        state.sync();
        p.inventoryMenu.broadcastChanges();
        pulse(p,1.3f);
    }

    private static void pulse(ServerPlayer p,float pitch) {
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.WITHER_AMBIENT,SoundSource.PLAYERS,.8f,pitch);
        p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL,p.getX(),p.getY()+1,p.getZ(),80,.5,.8,.5,.2);
        StormFx.send(p,StormFx.BURST,p.position().add(0,1,0),p.position());
    }

    static boolean valid(ServerPlayer p,StormSkills state) {
        if (active.get(p.getUUID())!=state || !p.isAlive() || p.isSpectator() || state.player!=p ||
            p.level()!=state.level || !ClassSkillsAPI.hasOverride(p,"witherstorm")) return false;
        int devices=0;
        var inv=p.getInventory();
        for (int i=0;i<inv.getContainerSize();i++) {
            var s=inv.getItem(i);
            if (!locked(s)) continue;
            if (!s.hasTag() || !s.getTag().hasUUID(TOKEN) || !state.token.equals(s.getTag().getUUID(TOKEN))) return false;
            if (s.getItem() instanceof Morpher) devices++;
            else if (i<36 || i>39) return false;
        }
        for (var slot:SUIT.keySet()) {
            var s=p.getItemBySlot(slot);
            if (!s.is(SUIT.get(slot).get()) || !s.getTag().getBoolean(BOUND)) return false;
        }
        return devices==1;
    }

    private static void stop(ServerPlayer p) {
        var state=active.remove(p.getUUID());
        if (state!=null) state.close();
        var inv=p.getInventory();
        for (int i=0;i<inv.getContainerSize();i++) {
            ItemStack s=inv.getItem(i);
            if (s.getItem() instanceof Plate) inv.setItem(i,ItemStack.EMPTY);
            else unlock(s);
        }
        var cursor=p.containerMenu.getCarried();
        if (cursor.getItem() instanceof Plate) p.containerMenu.setCarried(ItemStack.EMPTY);
        else unlock(cursor);
        if (state!=null) {
            ClassSkillsAPI.clearOverride(p,"witherstorm");
            pulse(p,.55f);
            p.containerMenu.broadcastChanges();
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var state=active.get(p.getUUID());
        if (state!=null) {
            if (valid(p,state)) state.tick();
            else stop(p);
        }
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickItem e) {
        var s=e.getItemStack();
        var slot=Mob.getEquipmentSlotForItem(s);
        if (slot.isArmor() && locked(e.getEntity().getItemBySlot(slot))) e.setCanceled(true);
    }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e) {
        if (locked(e.getItemStack())) {
            e.setUseBlock(Event.Result.DENY);
            e.setUseItem(Event.Result.ALLOW);
        }
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e) { prevent(e); }
    @SubscribeEvent public static void precise(PlayerInteractEvent.EntityInteractSpecific e) { prevent(e); }
    private static void prevent(PlayerInteractEvent e) {
        if (locked(e.getItemStack())) {
            e.setCancellationResult(InteractionResult.PASS);
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void toss(ItemTossEvent e) {
        ItemStack s=e.getEntity().getItem();
        if (!locked(s)) return;
        e.setCanceled(true);
        if (s.getItem() instanceof Morpher && e.getPlayer() instanceof ServerPlayer p) {
            // Normal Q is rejected before removal. Only restore a detached stack here.
            var inv=p.getInventory();
            if (inv.items.contains(s) || inv.offhand.contains(s)) return;
            int empty=inv.getFreeSlot();
            if (empty>=0) inv.setItem(empty,s);
            else if (inv.offhand.get(0).isEmpty()) inv.setItem(40,s);
            else {
                stop(p);
                unlock(s);
                e.setCanceled(false);
            }
        }
    }
    @SubscribeEvent public static void spawn(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity it && it.getItem().getItem() instanceof Plate) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void drops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer)) return;
        e.getDrops().removeIf(it -> it.getItem().getItem() instanceof Plate);
        e.getDrops().forEach(it -> unlock(it.getItem()));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { cleanup(e); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { cleanup(e); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { cleanup(e); }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e) { cleanup(e); }
    private static void cleanup(PlayerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p);
    }
}
