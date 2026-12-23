package pvp.captainamerica.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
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

    private CaptainAmericaArmor() {}

    public static boolean locked(ItemStack s) {
        return s.getItem() instanceof CaptainAmericaArmorItem
                || (s.getItem() instanceof CaptainShieldItem && s.hasTag() && s.getTag().getBoolean(BOUND))
                || (s.getItem() instanceof MorpherItem && s.hasTag() && s.getTag().getBoolean(LOCK));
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
        if (!p.isAlive() || p.isSpectator() || device.getCount() != 1 || locked(device)) return;

        var inv = p.getInventory();
        long freeSlots = inv.items.stream().filter(ItemStack::isEmpty).count();
        long wornArmor = inv.armor.stream().filter(s -> !s.isEmpty()).count();
        boolean mainEmpty = inv.getItem(inv.selected).isEmpty();
        // 收纳原护甲 + 获得专属振金盾牌需要额外空位（主手空则直接持盾）
        if (freeSlots < wornArmor + (mainEmpty ? 0 : 1)) {
            p.displayClientMessage(Component.literal("§c背包空位不足，无法收纳原护甲与振金盾牌，请先清理背包！"), true);
            return;
        }

        UUID token = UUID.randomUUID();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack old = p.getItemBySlot(slot);
            if (!old.isEmpty()) inv.setItem(inv.getFreeSlot(), old);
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
        if (inv.getItem(inv.selected).isEmpty()) inv.setItem(inv.selected, shield);
        else inv.setItem(inv.getFreeSlot(), shield);

        CaptainAmericaAbilities.activateTransformed(p, token);
        CaptainAmericaFx.playTransform(p, true);
        p.inventoryMenu.broadcastChanges();
        p.sendSystemMessage(Component.literal(
                "§a变身成功！V 奔袭擒抱 / B 格斗卸力 / R 集结号令；手持振金盾牌按 Z 回旋飞盾 / X 壁垒护盾 / C 振金弹跳。再次右键变身器解除。"));
    }

    /** 每 tick 合法性核验：检查 ClassSkillsAPI 覆盖权、4 件绑定战甲与唯一锁定变身器的 TOKEN。 */
    public static boolean valid(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()
                || !ClassSkillsAPI.hasOverride(p, CaptainAmericaMod.MODID)) {
            return false;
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
                && (it.getItem().getItem() instanceof CaptainAmericaArmorItem || locked(it.getItem()))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer)) return;
        e.getDrops().removeIf(it -> it.getItem().getItem() instanceof CaptainAmericaArmorItem
                || locked(it.getItem()));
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
