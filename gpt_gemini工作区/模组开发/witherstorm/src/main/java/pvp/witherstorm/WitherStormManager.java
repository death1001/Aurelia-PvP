package pvp.witherstorm;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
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
    private static final Map<UUID,List<ItemStack>> CREATIVE_HELD=new HashMap<>();

    public static boolean armorLocked(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof Plate;
    }
    public static boolean movableBound(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof Morpher && s.hasTag() && s.getTag().getBoolean(LOCK);
    }
    public static boolean locked(ItemStack s) {
        return armorLocked(s) || movableBound(s);
    }
    public static boolean isPlayerMovableSlot(Slot slot, Player player) {
        if (slot == null || slot.container != player.getInventory()) return false;
        int idx = slot.getContainerSlot();
        return (idx >= 0 && idx <= 35) || idx == 40;
    }
    public static boolean shouldCancelClick(AbstractContainerMenu menu, int index, int button, ClickType type, Player player) {
        ItemStack carried = menu.getCarried();
        Slot slot = (index >= 0 && index < menu.slots.size()) ? menu.getSlot(index) : null;
        ItemStack slotItem = slot != null ? slot.getItem() : ItemStack.EMPTY;
        ItemStack swapItem = (type == ClickType.SWAP && button >= 0 && button <= 40)
            ? player.getInventory().getItem(button) : ItemStack.EMPTY;
        if (armorLocked(carried) || armorLocked(slotItem) || armorLocked(swapItem)) return true;
        boolean cMov = movableBound(carried), sMov = movableBound(slotItem), wMov = movableBound(swapItem);
        if (!cMov && !sMov && !wMov) return false;
        return switch (type) {
            case PICKUP -> !isPlayerMovableSlot(slot, player);
            case SWAP -> cMov || !isPlayerMovableSlot(slot, player) || !((button >= 0 && button <= 8) || button == 40);
            case QUICK_MOVE -> sMov && (!(menu instanceof InventoryMenu) || !isPlayerMovableSlot(slot, player));
            case QUICK_CRAFT -> {
                if (AbstractContainerMenu.getQuickcraftType(button) == 2) yield true;
                int header = AbstractContainerMenu.getQuickcraftHeader(button);
                if (header == 1) yield !isPlayerMovableSlot(slot, player);
                yield false;
            }
            case THROW, CLONE, PICKUP_ALL -> true;
        };
    }
    public static boolean shouldCancelCreativeSlot(ServerPlayer p, int slot, ItemStack incoming) {
        boolean validSlot = slot >= 0 && slot < p.inventoryMenu.slots.size();
        ItemStack existing = validSlot ? p.inventoryMenu.getSlot(slot).getItem() : ItemStack.EMPTY;
        if (armorLocked(incoming) || armorLocked(existing)) return true;
        boolean incMov = movableBound(incoming), extMov = movableBound(existing);
        if (!incMov && !extMov) return false;
        if (slot < 9 || slot > 45) return true;
        StormSkills st = active.get(p.getUUID());
        UUID token = st != null ? st.token : null;
        if (incMov) {
            if (incoming.getCount() != 1 || token == null || !incoming.hasTag() || !incoming.getTag().hasUUID(TOKEN)
                || !token.equals(incoming.getTag().getUUID(TOKEN))) return true;
        }
        if (extMov && !(incMov && existing.getItem() == incoming.getItem())) {
            List<ItemStack> held = CREATIVE_HELD.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
            held.removeIf(h -> h.getItem() == existing.getItem());
            held.add(existing.copy());
        }
        if (incMov) {
            List<ItemStack> held = CREATIVE_HELD.get(p.getUUID());
            if (held != null) {
                held.removeIf(h -> h.getItem() == incoming.getItem());
                if (held.isEmpty()) CREATIVE_HELD.remove(p.getUUID());
            }
            boolean clearedDup = false;
            for (int i = 9; i <= 45; i++) {
                if (i == slot) continue;
                ItemStack other = p.inventoryMenu.getSlot(i).getItem();
                if (movableBound(other) && other.getItem() == incoming.getItem()) {
                    p.inventoryMenu.getSlot(i).set(ItemStack.EMPTY);
                    clearedDup = true;
                }
            }
            if (clearedDup) p.inventoryMenu.broadcastChanges();
        }
        return false;
    }
    public static void restoreCreativeHeld(ServerPlayer p) {
        List<ItemStack> held = CREATIVE_HELD.remove(p.getUUID());
        if (held == null || held.isEmpty()) return;
        StormSkills st = active.get(p.getUUID());
        UUID token = st != null ? st.token : null;
        if (token == null) return;
        var inv = p.getInventory();
        boolean changed = false;
        for (ItemStack s : held) {
            if (!movableBound(s) || !s.hasTag() || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) continue;
            boolean exists = movableBound(p.containerMenu.getCarried()) && p.containerMenu.getCarried().getItem() == s.getItem();
            for (int i = 0; !exists && i < inv.getContainerSize(); i++) {
                ItemStack cur = inv.getItem(i);
                if (movableBound(cur) && cur.getItem() == s.getItem()) exists = true;
            }
            if (exists) continue;
            int empty = inv.getFreeSlot();
            if (empty >= 0) inv.setItem(empty, s);
            else if (inv.offhand.get(0).isEmpty()) inv.setItem(40, s);
            else {
                for (int i = 0; i < inv.items.size(); i++) {
                    if (!locked(inv.items.get(i))) {
                        if (!p.isCreative()) p.drop(inv.items.get(i), false);
                        inv.setItem(i, s);
                        break;
                    }
                }
            }
            changed = true;
        }
        if (changed) p.inventoryMenu.sendAllDataToRemote();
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
        if (!ClassSkillsAPI.canActivateForm(p,"witherstorm") || !p.isAlive() || p.isSpectator() || device.getCount()!=1 || locked(device)) return;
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
        if (!p.isCreative() && CREATIVE_HELD.containsKey(p.getUUID())) restoreCreativeHeld(p);
        int devices=0;
        var inv=p.getInventory();
        for (int i=0;i<inv.getContainerSize();i++) {
            var s=inv.getItem(i);
            if (!locked(s)) continue;
            if (!s.hasTag() || !s.getTag().hasUUID(TOKEN) || !state.token.equals(s.getTag().getUUID(TOKEN))) return false;
            if (s.getItem() instanceof Morpher) devices++;
            else if (i<36 || i>39) return false;
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (locked(carried)) {
            if (armorLocked(carried) || !carried.hasTag() || !carried.getTag().hasUUID(TOKEN)
                || !state.token.equals(carried.getTag().getUUID(TOKEN))) return false;
            if (carried.getItem() instanceof Morpher) devices++;
            else return false;
        }
        List<ItemStack> held = CREATIVE_HELD.get(p.getUUID());
        if (held != null) {
            for (ItemStack h : held) {
                if (!movableBound(h) || !h.hasTag() || !h.getTag().hasUUID(TOKEN)
                    || !state.token.equals(h.getTag().getUUID(TOKEN))) return false;
                if (h.getItem() instanceof Morpher) devices++;
            }
        }
        for (var slot:SUIT.keySet()) {
            var s=p.getItemBySlot(slot);
            if (!s.is(SUIT.get(slot).get()) || !s.hasTag() || !s.getTag().getBoolean(BOUND)) return false;
        }
        return devices==1;
    }

    public static boolean isTransformed(net.minecraft.world.entity.player.Player p) { return p != null && active.containsKey(p.getUUID()); }

    public static void resetCooldowns(ServerPlayer p) { StormSkills.resetCooldowns(p); }

    public static void stop(ServerPlayer p) {
        restoreCreativeHeld(p);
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
            p.inventoryMenu.broadcastChanges();
        }
    }
    @SubscribeEvent public static void onContainerClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreCreativeHeld(p);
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
