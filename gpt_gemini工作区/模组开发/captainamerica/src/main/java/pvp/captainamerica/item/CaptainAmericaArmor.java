package pvp.captainamerica.item;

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
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.ability.CaptainAmericaAbilities;
import pvp.captainamerica.ability.CaptainAmericaFx;
import pvp.captainamerica.entity.CaptainShieldProjectile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 美国队长变身管理与防刷锁死（对齐蜘蛛侠变身器标准模板）：
 *  - 会话 TOKEN + BOUND/LOCK NBT 标记，防止脱甲刷装备、丢弃变身器共用、漏斗抽取与死亡掉落；
 *  - 变身前检查背包空位，空位不足时拒绝变身（绝不把原护甲掉地上）；
 *  - 配合 MenuMixin / CreativeMixin / InventoryHandlerMixin 形成完整防复制闭环。
 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class CaptainAmericaArmor {
    public static final String LOCK = "captainamerica_locked_morpher";
    public static final String BOUND = "captainamerica_bound";
    public static final String TOKEN = "captainamerica_session";

    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, List<ItemStack>> CREATIVE_HELD = new HashMap<>();

    private CaptainAmericaArmor() {}

    /** 绑定战甲：绝对不可脱下、移动、交换或覆盖。 */
    public static boolean armorLocked(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof CaptainAmericaArmorItem;
    }

    /** 绑定变身器与派发武器：允许在玩家自身背包/快捷栏/副手间自由调整位置，但不可丢弃或转入外部容器。 */
    public static boolean movableBound(ItemStack s) {
        if (s.isEmpty() || !s.hasTag()) return false;
        return (s.getItem() instanceof CaptainShieldItem && s.getTag().getBoolean(BOUND))
                || (s.getItem() instanceof MorpherItem && s.getTag().getBoolean(LOCK));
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

        UUID token = CaptainAmericaAbilities.getSessionToken(p);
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
        UUID token = CaptainAmericaAbilities.getSessionToken(p);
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
        if (s.hasTag()) {
            if (s.getItem() instanceof MorpherItem) s.removeTagKey(LOCK);
            if (s.getItem() instanceof MorpherItem || s.getItem() instanceof CaptainShieldItem) {
                s.removeTagKey(BOUND);
                s.removeTagKey(TOKEN);
            }
        }
    }

    public static Item pieceFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> CaptainAmericaMod.HELMET.get();
            case CHEST -> CaptainAmericaMod.CHESTPLATE.get();
            case LEGS -> CaptainAmericaMod.LEGGINGS.get();
            case FEET -> CaptainAmericaMod.BOOTS.get();
            default -> null;
        };
    }

    /** 右键变身器切换变身（含背包空位校验与 TOKEN 锁死）。 */
    public static void toggle(ServerPlayer p, ItemStack device) {
        if (CaptainAmericaAbilities.isTransformed(p)) {
            stop(p);
            CaptainAmericaFx.playTransform(p, false);
            p.sendSystemMessage(Component.literal("§e已解除美国队长变身，卸下战甲与振金盾牌并恢复职业技能。"));
            return;
        }
        if (!p.isAlive() || p.isSpectator() || device.getCount() != 1 || locked(device)
                || !ClassSkillsAPI.canActivateForm(p, "captainamerica")) return;

        var inv = p.getInventory();
        long freeSlots = inv.items.stream().filter(ItemStack::isEmpty).count();
        long wornArmor = inv.armor.stream().filter(s -> !s.isEmpty()).count();
        // 收纳原护甲 + 获得专属振金盾牌需要额外空位（主手空则直接持盾）
        if (freeSlots < wornArmor + 1) {
            p.displayClientMessage(Component.literal("§c背包空位不足，无法收纳原护甲与振金盾牌，请先清理背包！"), true);
            return;
        }

        // Reserve actual storage indexes before mutating inventory (off-hand use counts the empty hotbar slot once).
        List<Integer> free=new ArrayList<>();
        for(int i=0;i<inv.items.size();i++) if(inv.getItem(i).isEmpty()) free.add(i);
        int shieldSlot = free.contains(inv.selected) ? inv.selected : free.get(0);
        free.remove(Integer.valueOf(shieldSlot));
        int nextFree=0;
        UUID token = UUID.randomUUID();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack old = p.getItemBySlot(slot);
            if (!old.isEmpty()) inv.setItem(free.get(nextFree++), old);
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            piece.getOrCreateTag().putBoolean("Unbreakable", true); // PvP 挨打不消耗耐久，避免战甲消失强制解除变身
            p.setItemSlot(slot, piece);
        }
        device.getOrCreateTag().putBoolean(LOCK, true);
        device.getOrCreateTag().putUUID(TOKEN, token);

        // 变身后获得专属振金盾牌（EpicFight 武器；持盾按 Z/X/C 释放盾牌技）
        ItemStack shield = new ItemStack(CaptainAmericaMod.SHIELD.get());
        shield.getOrCreateTag().putBoolean(BOUND, true);
        shield.getOrCreateTag().putUUID(TOKEN, token);
        shield.getOrCreateTag().putBoolean("Unbreakable", true);
        inv.setItem(shieldSlot, shield);

        CaptainAmericaAbilities.activateTransformed(p, token);
        CaptainAmericaFx.playTransform(p, true);
        p.inventoryMenu.broadcastChanges();
        p.sendSystemMessage(Component.literal(
                "§a变身成功！V 奔袭擒抱 / B 格斗卸力 / R 集结号令；手持振金盾牌按 Z 回旋飞盾 / X 壁垒护盾 / C 振金弹跳。再次右键变身器解除。"));
    }

    /** 每 tick 合法性核验：检查 ClassSkillsAPI 覆盖权、4 件绑定战甲与唯一锁定变身器的 TOKEN（含光标与创造暂存）。 */
    public static boolean valid(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()
                || !ClassSkillsAPI.hasOverride(p, CaptainAmericaMod.MODID)) {
            return false;
        }
        if (!p.isCreative() && CREATIVE_HELD.containsKey(p.getUUID())) {
            restoreCreativeHeld(p);
        }
        int devices = 0, shields = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!locked(s)) continue;
            if (!s.hasTag() || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
            if (s.getItem() instanceof MorpherItem) devices++;
            else if (s.getItem() instanceof CaptainShieldItem) shields++;
            else if (i < 36 || i > 39) return false;
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (locked(carried)) {
            if (armorLocked(carried) || !carried.hasTag() || !carried.getTag().hasUUID(TOKEN)
                    || !token.equals(carried.getTag().getUUID(TOKEN))) {
                return false;
            }
            if (carried.getItem() instanceof MorpherItem) devices++;
            else if (carried.getItem() instanceof CaptainShieldItem) shields++;
            else return false;
        }
        List<ItemStack> held = CREATIVE_HELD.get(p.getUUID());
        if (held != null) {
            for (ItemStack h : held) {
                if (!movableBound(h) || !h.hasTag() || !h.getTag().hasUUID(TOKEN)
                        || !token.equals(h.getTag().getUUID(TOKEN))) {
                    return false;
                }
                if (h.getItem() instanceof MorpherItem) devices++;
                else if (h.getItem() instanceof CaptainShieldItem) shields++;
            }
        }
        for (EquipmentSlot slot : SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() != pieceFor(slot) || !s.hasTag() || !s.getTag().getBoolean(BOUND)) {
                return false;
            }
        }
        return devices == 1 && shields <= 1;
    }

    /** 彻底清理变身状态、所有绑定战甲、光标残留与变身器锁定，并恢复职业技能栏。 */
    public static void stop(ServerPlayer p) {
        // The creative inventory moves a real device to an escrow between slot updates.
        // Return only that device; issued weapons and armor are intentionally ephemeral.
        var heldAtStop = CREATIVE_HELD.remove(p.getUUID());
        if (heldAtStop != null) for (ItemStack stored : heldAtStop) {
            if (!(stored.getItem() instanceof MorpherItem) || !stored.hasTag() || !stored.getTag().hasUUID(TOKEN)) continue;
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
        boolean wasActive = CaptainAmericaAbilities.isTransformed(p);
        CaptainAmericaAbilities.deactivateTransformed(p);
        // 销毁该玩家仍在飞行的盾牌实体，避免解除变身/死亡后落地成为永久无绑定武器
        for (CaptainShieldProjectile proj : p.level().getEntitiesOfClass(
                CaptainShieldProjectile.class, p.getBoundingBox().inflate(64.0D))) {
            if (proj.getOwner() != null && p.getUUID().equals(proj.getOwner().getUUID())) {
                proj.discard();
            }
        }
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof CaptainAmericaArmorItem
                    || (s.getItem() instanceof CaptainShieldItem && s.hasTag() && s.getTag().getBoolean(BOUND))) {
                inv.setItem(i, ItemStack.EMPTY);
            } else unlock(s);
        }
        ItemStack cursor = p.containerMenu.getCarried();
        if (cursor.getItem() instanceof CaptainAmericaArmorItem
                || (cursor.getItem() instanceof CaptainShieldItem && cursor.hasTag() && cursor.getTag().getBoolean(BOUND))) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
        } else unlock(cursor);
        if (wasActive) {
            p.containerMenu.broadcastChanges();
        }
    }

    /** 兼容旧调用（如 GameTest）：强制换上全套美国队长战甲。 */
    public static void equipFull(ServerPlayer p) {
        UUID token = CaptainAmericaAbilities.getSessionToken(p);
        for (EquipmentSlot slot : SLOTS) {
            Item want = pieceFor(slot);
            ItemStack cur = p.getItemBySlot(slot);
            if (cur.getItem() != want) {
                if (!cur.isEmpty() && !p.getInventory().add(cur)) p.drop(cur, false);
                ItemStack piece = new ItemStack(want);
                piece.getOrCreateTag().putBoolean(BOUND, true);
                piece.getOrCreateTag().putBoolean("Unbreakable", true);
                if (token != null) piece.getOrCreateTag().putUUID(TOKEN, token);
                p.setItemSlot(slot, piece);
            }
        }
    }

    /** 兼容旧调用：卸下本套盔甲。 */
    public static void removeAll(ServerPlayer p) {
        for (EquipmentSlot slot : SLOTS) {
            if (p.getItemBySlot(slot).getItem() == pieceFor(slot)) {
                p.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    public static boolean isWearingFullSet(Player p) {
        for (EquipmentSlot slot : SLOTS) {
            if (p.getItemBySlot(slot).getItem() != pieceFor(slot)) return false;
        }
        return true;
    }

    // ---------- 全事件防脱 / 防丢 / 防刷 / 生命周期清理 ----------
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
        if ((s.getItem() instanceof MorpherItem || s.getItem() instanceof CaptainShieldItem)
                && e.getPlayer() instanceof ServerPlayer p) {
            var inv = p.getInventory();
            if (inv.items.contains(s) || inv.offhand.contains(s)) return;
            int empty = inv.getFreeSlot();
            if (empty >= 0) inv.setItem(empty, s);
            else if (inv.offhand.get(0).isEmpty()) inv.setItem(40, s);
            else if (s.getItem() instanceof MorpherItem) {
                stop(p);
                unlock(s);
                e.setCanceled(false);
            } else {
                // 绑定盾牌绝不允许掉落到地面；背包全满时尝试与主手非锁定物品交换
                ItemStack cur = inv.getItem(inv.selected);
                if (!locked(cur)) {
                    p.drop(cur, false);
                    inv.setItem(inv.selected, s);
                }
            }
            p.inventoryMenu.broadcastChanges(); // 取消丢弃并放回后同步客户端，避免幽灵格
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity it
                && (it.getItem().getItem() instanceof CaptainAmericaArmorItem || (it.getItem().getItem() instanceof CaptainShieldItem && movableBound(it.getItem())))) {
            e.setCanceled(true);
        } else if(e.getEntity() instanceof ItemEntity it) unlock(it.getItem());
    }


    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) {
            var escrow = CREATIVE_HELD.remove(p.getUUID());
            if (escrow != null) for (ItemStack held : escrow) {
                if (!(held.getItem() instanceof MorpherItem) || !held.hasTag() || !held.getTag().hasUUID(TOKEN)) continue;
                UUID token=held.getTag().getUUID(TOKEN);
                boolean present=e.getDrops().stream().map(ItemEntity::getItem).anyMatch(s -> s.getItem()==held.getItem()
                        && s.hasTag() && s.getTag().hasUUID(TOKEN) && token.equals(s.getTag().getUUID(TOKEN)));
                if (!present) {
                    unlock(held);
                    e.getDrops().add(new ItemEntity(p.level(),p.getX(),p.getY(),p.getZ(),held));
                }
            }
        }
        e.getDrops().removeIf(it -> it.getItem().getItem() instanceof CaptainAmericaArmorItem
                || (it.getItem().getItem() instanceof CaptainShieldItem && movableBound(it.getItem())));
        e.getDrops().forEach(it -> unlock(it.getItem()));
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreCreativeHeld(p);
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { cleanup(e); }
    @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { cleanup(e); }
    @SubscribeEvent public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) { cleanup(e); }
    @SubscribeEvent public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) { cleanup(e); }

    private static void cleanup(PlayerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p);
    }
}
