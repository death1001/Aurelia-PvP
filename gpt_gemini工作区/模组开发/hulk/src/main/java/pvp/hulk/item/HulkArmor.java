package pvp.hulk.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import pvp.hulk.HulkMod;
import pvp.hulk.ability.HulkAbilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 浩克变身护甲收纳与防刷锁死（对齐蜘蛛侠/美队/凋零风暴标准闭环）：
 *  - 变身前校验背包空位，原护甲全部安全收入背包，4 个护甲槽装备绑定防脱浩克战甲；
 *  - TOKEN + BOUND/LOCK NBT 与三大 Mixin 联合防止脱甲、丢弃变身器、创造刷出与漏斗抽取；
 *  - 解除变身、死亡、下线、切维度或 TOKEN 失效时彻底清理并归还职业技能。
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID)
public final class HulkArmor {
    public static final String LOCK  = "hulk_locked_morpher";
    public static final String BOUND = "hulk_bound";
    public static final String TOKEN = "hulk_session";

    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, List<ItemStack>> CREATIVE_HELD = new HashMap<>();

    private HulkArmor() {}

    /** 绑定战甲：绝对不可脱下、移动、交换或覆盖。 */
    public static boolean armorLocked(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof HulkArmorItem;
    }

    /** 绑定变身器：允许在玩家自身背包/快捷栏/副手间自由调整位置，但不可丢弃或转入外部容器。 */
    public static boolean movableBound(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof HulkMorpherItem && s.hasTag() && s.getTag().getBoolean(LOCK);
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

        if (armorLocked(carried) || armorLocked(slotItem) || armorLocked(swapItem)) {
            return true;
        }

        boolean cMov = movableBound(carried);
        boolean sMov = movableBound(slotItem);
        boolean wMov = movableBound(swapItem);
        if (!cMov && !sMov && !wMov) {
            return false;
        }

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

        if (armorLocked(incoming) || armorLocked(existing)) {
            return true;
        }

        boolean incMov = movableBound(incoming);
        boolean extMov = movableBound(existing);
        if (!incMov && !extMov) {
            return false;
        }

        if (slot < 9 || slot > 45) {
            return true;
        }

        UUID token = HulkAbilities.getSessionToken(p);
        if (incMov) {
            if (incoming.getCount() != 1 || token == null || !incoming.hasTag() || !incoming.getTag().hasUUID(TOKEN)
                    || !token.equals(incoming.getTag().getUUID(TOKEN))) {
                return true;
            }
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
            if (clearedDup) {
                p.inventoryMenu.broadcastChanges();
            }
        }
        return false;
    }

    public static void restoreCreativeHeld(ServerPlayer p) {
        List<ItemStack> held = CREATIVE_HELD.remove(p.getUUID());
        if (held == null || held.isEmpty()) return;
        UUID token = HulkAbilities.getSessionToken(p);
        if (token == null) return;
        var inv = p.getInventory();
        boolean changed = false;
        for (ItemStack s : held) {
            if (!movableBound(s) || !s.hasTag() || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                continue;
            }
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
                // The player's inventory filled while the item was on the creative cursor.
                // Keep escrow until a slot opens or stop() returns the genuine device.
                CREATIVE_HELD.computeIfAbsent(p.getUUID(), ignored -> new ArrayList<>()).add(s);
                continue;
            }
            changed = true;
        }
        if (changed) {
            p.inventoryMenu.sendAllDataToRemote();
        }
    }

    public static void unlock(ItemStack s) {
        if (s.getItem() instanceof HulkMorpherItem && s.hasTag()) {
            s.removeTagKey(LOCK);
            s.removeTagKey(TOKEN);
        }
    }

    public static Item pieceFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD  -> HulkMod.HELMET.get();
            case CHEST -> HulkMod.CHESTPLATE.get();
            case LEGS  -> HulkMod.LEGGINGS.get();
            case FEET  -> HulkMod.BOOTS.get();
            default    -> null;
        };
    }

    public static void toggle(ServerPlayer p, ItemStack device) {
        if (HulkAbilities.isTransformed(p)) {
            stop(p);
            p.sendSystemMessage(Component.literal("§e已解除浩克变身，恢复原体型与职业技能。"));
            return;
        }
        if (!p.isAlive() || p.isSpectator() || device.getCount() != 1 || locked(device)
                || !ClassSkillsAPI.canActivateForm(p, "hulk")) return;

        var inv = p.getInventory();
        long freeSlots = inv.items.stream().filter(ItemStack::isEmpty).count();
        long wornArmor = inv.armor.stream().filter(s -> !s.isEmpty()).count();
        if (freeSlots < wornArmor) {
            p.displayClientMessage(Component.literal("§c背包空位不足，无法收纳原护甲，请先清理背包！"), true);
            return;
        }

        UUID token = UUID.randomUUID();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack old = p.getItemBySlot(slot);
            if (!old.isEmpty()) inv.setItem(inv.getFreeSlot(), old);
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putBoolean("Unbreakable", true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            p.setItemSlot(slot, piece);
        }
        device.getOrCreateTag().putBoolean(LOCK, true);
        device.getOrCreateTag().putUUID(TOKEN, token);

        HulkAbilities.activateTransformed(p, token, true);
        p.inventoryMenu.broadcastChanges();
        p.sendSystemMessage(Component.literal(
                "§a浩克变身成功！职业技能已替换为 V 裂地飞跃 / B 粉碎重拳 / R 伽马咆哮；再次右键变身器解除。"));
    }

    public static boolean valid(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()
                || !ClassSkillsAPI.hasOverride(p, HulkMod.MODID)) {
            return false;
        }
        if (!HulkAbilities.requiresMorpherDevice(p)) {
            return true;
        }
        if (!p.isCreative() && CREATIVE_HELD.containsKey(p.getUUID())) {
            restoreCreativeHeld(p);
        }
        int devices = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!locked(s)) continue;
            if (!s.hasTag() || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
            if (s.getItem() instanceof HulkMorpherItem) {
                devices++;
            } else if (i < 36 || i > 39) {
                return false;
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (locked(carried)) {
            if (armorLocked(carried) || !carried.hasTag() || !carried.getTag().hasUUID(TOKEN)
                    || !token.equals(carried.getTag().getUUID(TOKEN))) {
                return false;
            }
            if (carried.getItem() instanceof HulkMorpherItem) devices++;
            else return false;
        }
        List<ItemStack> held = CREATIVE_HELD.get(p.getUUID());
        if (held != null) {
            for (ItemStack h : held) {
                if (!movableBound(h) || !h.hasTag() || !h.getTag().hasUUID(TOKEN)
                        || !token.equals(h.getTag().getUUID(TOKEN))) {
                    return false;
                }
                if (h.getItem() instanceof HulkMorpherItem) devices++;
            }
        }
        for (EquipmentSlot slot : SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() != pieceFor(slot) || !s.hasTag() || !s.getTag().getBoolean(BOUND)) {
                return false;
            }
        }
        return devices == 1;
    }

    public static void stop(ServerPlayer p) {
        // The creative inventory moves a real device to an escrow between slot updates.
        // Return only that device; issued weapons and armor are intentionally ephemeral.
        var heldAtStop = CREATIVE_HELD.remove(p.getUUID());
        if (heldAtStop != null) for (ItemStack stored : heldAtStop) {
            if (!(stored.getItem() instanceof HulkMorpherItem) || !stored.hasTag() || !stored.getTag().hasUUID(TOKEN)) continue;
            UUID escrowToken = stored.getTag().getUUID(TOKEN);
            boolean present = false;
            for (int i = -1; !present && i < p.getInventory().getContainerSize(); i++) {
                ItemStack other = i < 0 ? p.containerMenu.getCarried() : p.getInventory().getItem(i);
                present = other.getItem() == stored.getItem() && other.hasTag() && other.getTag().hasUUID(TOKEN)
                        && escrowToken.equals(other.getTag().getUUID(TOKEN));
            }
            if (!present) {
                unlock(stored);
                if (!p.getInventory().add(stored)) p.drop(stored, false);
            }
        }
        boolean wasActive = HulkAbilities.isTransformed(p);
        HulkAbilities.deactivateTransformed(p);
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof HulkArmorItem) inv.setItem(i, ItemStack.EMPTY);
            else unlock(s);
        }
        ItemStack cursor = p.containerMenu.getCarried();
        if (cursor.getItem() instanceof HulkArmorItem) p.containerMenu.setCarried(ItemStack.EMPTY);
        else unlock(cursor);
        if (wasActive) {
            p.containerMenu.broadcastChanges();
        }
    }

    public static void equipCommandSet(ServerPlayer p, UUID token) {
        for (EquipmentSlot slot : SLOTS) {
            ItemStack cur = p.getItemBySlot(slot);
            if (!cur.isEmpty() && !(cur.getItem() instanceof HulkArmorItem)) {
                if (!p.getInventory().add(cur)) p.drop(cur, false);
            }
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putBoolean("Unbreakable", true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            p.setItemSlot(slot, piece);
        }
    }

    // ---------- 防脱 / 防丢 / 防刷 / 生命周期事件 ----------

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        ItemStack s = e.getItemStack();
        EquipmentSlot slot = Mob.getEquipmentSlotForItem(s);
        if (slot.isArmor() && locked(e.getEntity().getItemBySlot(slot))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (locked(e.getItemStack())) {
            e.setUseBlock(Event.Result.DENY);
            e.setUseItem(Event.Result.ALLOW);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (locked(e.getItemStack())) {
            e.setCancellationResult(InteractionResult.PASS);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (locked(e.getItemStack())) {
            e.setCancellationResult(InteractionResult.PASS);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent e) {
        ItemStack s = e.getEntity().getItem();
        if (!locked(s)) return;
        e.setCanceled(true);
        if (s.getItem() instanceof HulkMorpherItem && e.getPlayer() instanceof ServerPlayer p) {
            var inv = p.getInventory();
            if (inv.items.contains(s) || inv.offhand.contains(s)) return;
            int empty = inv.getFreeSlot();
            if (empty >= 0) inv.setItem(empty, s);
            else if (inv.offhand.get(0).isEmpty()) inv.setItem(40, s);
            else {
                stop(p);
                unlock(s);
                e.setCanceled(false);
            }
            p.inventoryMenu.broadcastChanges();
        }
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreCreativeHeld(p);
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity it && it.getItem().getItem() instanceof HulkArmorItem) {
            e.setCanceled(true);
        }
    }


    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) {
            var escrow = CREATIVE_HELD.remove(p.getUUID());
            if (escrow != null) for (ItemStack held : escrow) {
                if (!(held.getItem() instanceof HulkMorpherItem) || !held.hasTag() || !held.getTag().hasUUID(TOKEN)) continue;
                UUID token=held.getTag().getUUID(TOKEN);
                boolean present=e.getDrops().stream().map(ItemEntity::getItem).anyMatch(s -> s.getItem()==held.getItem()
                        && s.hasTag() && s.getTag().hasUUID(TOKEN) && token.equals(s.getTag().getUUID(TOKEN)));
                if (!present) {
                    unlock(held);
                    e.getDrops().add(new ItemEntity(p.level(),p.getX(),p.getY(),p.getZ(),held));
                }
            }
        }
        e.getDrops().removeIf(it -> it.getItem().getItem() instanceof HulkArmorItem);
        e.getDrops().forEach(it -> unlock(it.getItem()));
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { cleanup(e); }
    @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { cleanup(e); }
    @SubscribeEvent public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) { cleanup(e); }
    @SubscribeEvent public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) { cleanup(e); }

    private static void cleanup(PlayerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p);
    }
}
