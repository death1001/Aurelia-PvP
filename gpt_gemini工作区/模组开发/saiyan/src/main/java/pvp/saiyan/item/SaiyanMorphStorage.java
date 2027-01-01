package pvp.saiyan.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.ability.SaiyanManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 仅保护变身器与绑定护甲，保留正常快捷栏和副手操作。
 *  - 手持变身器左键触发赛亚人三连击，右键执行进阶或解除变身；
 *  - 解除变身或死亡时精确还原原护甲、副手（及指令变身托管的原主手），遵循 keepInventory 绝不吞物品。
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID)
public final class SaiyanMorphStorage {
    public static final String BOUND = "saiyan_bound";
    public static final String LOCK  = "saiyan_locked_morpher";
    public static final String TOKEN = "saiyan_session";
    private static final String NBT_STASH = "saiyan_stashed_gear";

    public static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, StashedGear> STASHES = new HashMap<>();
    private static final Map<UUID, Long> LAST_BLOCK_FEEDBACK = new HashMap<>();

    public static final class StashedGear {
        public final int lockedSlot;
        public final boolean replacedMainHand;
        public final ItemStack stashedMainHand;
        public final ItemStack offHand;
        public final ItemStack[] armor;

        public StashedGear(int lockedSlot, boolean replacedMainHand, ItemStack stashedMainHand,
                           ItemStack offHand, ItemStack[] armor) {
            this.lockedSlot = lockedSlot;
            this.replacedMainHand = replacedMainHand;
            this.stashedMainHand = stashedMainHand;
            this.offHand = offHand;
            this.armor = armor;
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putInt("LockedSlot", lockedSlot);
            t.putBoolean("ReplacedMain", replacedMainHand);
            t.put("Main", stashedMainHand.save(new CompoundTag()));
            t.put("Off", offHand.save(new CompoundTag()));
            ListTag list = new ListTag();
            for (ItemStack a : armor) list.add(a.save(new CompoundTag()));
            t.put("Armor", list);
            return t;
        }

        public static StashedGear fromTag(CompoundTag t) {
            int slot = Math.max(0, Math.min(8, t.getInt("LockedSlot")));
            boolean rep = t.getBoolean("ReplacedMain");
            ItemStack main = ItemStack.of(t.getCompound("Main"));
            ItemStack off = ItemStack.of(t.getCompound("Off"));
            ItemStack[] arm = new ItemStack[4];
            ListTag list = t.getList("Armor", Tag.TAG_COMPOUND);
            for (int i = 0; i < 4; i++) {
                arm[i] = i < list.size() ? ItemStack.of(list.getCompound(i)) : ItemStack.EMPTY;
            }
            return new StashedGear(slot, rep, main, off, arm);
        }
    }

    private SaiyanMorphStorage() {}

    public static boolean armorLocked(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof SaiyanArmorItem;
    }

    public static boolean morpherLocked(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof SaiyanMorpherItem
                && s.hasTag() && (s.getTag().getBoolean(LOCK) || s.getTag().getBoolean(BOUND));
    }

    public static boolean locked(ItemStack s) {
        return armorLocked(s) || morpherLocked(s);
    }

    public static Item pieceFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD  -> SaiyanMod.HELMET.get();
            case CHEST -> SaiyanMod.CHESTPLATE.get();
            case LEGS  -> SaiyanMod.LEGGINGS.get();
            case FEET  -> SaiyanMod.BOOTS.get();
            default    -> null;
        };
    }

    public static void clearAll() {
        STASHES.clear();
        LAST_BLOCK_FEEDBACK.clear();
    }

    /** 锁定玩家装备并托管原护甲，返回锁定槽位与会话 Token。 */
    public static int lockAndStash(ServerPlayer p, UUID token, int preferredSlot) {
        return lockAndStash(p,token,preferredSlot,false);
    }

    public static int lockAndStash(ServerPlayer p, UUID token, int preferredSlot, boolean fromOffhand) {
        Inventory inv = p.getInventory();
        int lockedSlot = Math.max(0, Math.min(8, preferredSlot));
        inv.selected = lockedSlot;

        ItemStack curMain = inv.items.get(lockedSlot);
        boolean replacedMain = !(curMain.getItem() instanceof SaiyanMorpherItem);
        ItemStack stashedMain = replacedMain ? curMain.copy() : ItemStack.EMPTY;
        ItemStack oldOff = fromOffhand ? p.getOffhandItem().copy() : ItemStack.EMPTY;
        ItemStack[] oldArmor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack cur = p.getItemBySlot(ARMOR_SLOTS[i]);
            oldArmor[i] = (cur.getItem() instanceof SaiyanArmorItem) ? ItemStack.EMPTY : cur.copy();
        }

        StashedGear stash = new StashedGear(lockedSlot, replacedMain, stashedMain, oldOff, oldArmor);
        STASHES.put(p.getUUID(), stash);
        p.getPersistentData().put(NBT_STASH, stash.toTag());
        if (fromOffhand) inv.offhand.set(0,ItemStack.EMPTY);

        // 锁定主手槽内的赛亚人变身器（若原本未手持则放入临时绑定变身器，解除时回收）
        if (replacedMain) {
            ItemStack temp = new ItemStack(SaiyanMod.SAIYAN_MORPHER.get());
            temp.getOrCreateTag().putBoolean(BOUND, true);
            temp.getOrCreateTag().putBoolean(LOCK, true);
            temp.getOrCreateTag().putUUID(TOKEN, token);
            inv.items.set(lockedSlot, temp);
        } else {
            curMain.getOrCreateTag().putBoolean(LOCK, true);
            curMain.getOrCreateTag().putUUID(TOKEN, token);
        }

        p.stopUsingItem();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            p.setItemSlot(slot, piece);
        }

        p.inventoryMenu.broadcastChanges();
        return lockedSlot;
    }

    /** 校验绑定护甲与会话是否有效。 */
    public static boolean validArmor(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()) return false;
        StashedGear stash = STASHES.get(p.getUUID());
        if (stash == null) return false;
        ItemStack device = p.getInventory().getItem(stash.lockedSlot);
        if (!morpherLocked(device) || device.getCount()!=1 || device.getTag()==null || !device.getTag().hasUUID(TOKEN)
            || !token.equals(device.getTag().getUUID(TOKEN))) return false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() != pieceFor(slot) || !s.hasTag() || !s.getTag().getBoolean(BOUND)
                    || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
        }
        return true;
    }

    /** 安全还原所有托管装备并解除变身器锁定标记。 */
    public static void restoreAndUnlock(ServerPlayer p, boolean onDeath) {
        // 先卸载所有绑定战甲与临时绑定变身器
        Inventory inv = p.getInventory();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (p.getItemBySlot(slot).getItem() instanceof SaiyanArmorItem) {
                p.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s.getItem() instanceof SaiyanArmorItem) {
                inv.items.set(i, ItemStack.EMPTY);
            } else if (s.getItem() instanceof SaiyanMorpherItem && s.hasTag()) {
                if (s.getTag().getBoolean(BOUND)) {
                    inv.items.set(i, ItemStack.EMPTY);
                } else if (s.getTag().getBoolean(LOCK)) {
                    s.getTag().remove(LOCK);
                    s.getTag().remove(TOKEN);
                }
            }
        }
        if (inv.offhand.get(0).getItem() instanceof SaiyanArmorItem) {
            inv.offhand.set(0, ItemStack.EMPTY);
        }

        StashedGear stash = STASHES.remove(p.getUUID());
        if (stash == null && p.getPersistentData().contains(NBT_STASH, Tag.TAG_COMPOUND)) {
            stash = StashedGear.fromTag(p.getPersistentData().getCompound(NBT_STASH));
        }
        p.getPersistentData().remove(NBT_STASH);
        if (stash == null) {
            p.inventoryMenu.broadcastChanges();
            return;
        }

        boolean keepInv = p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (onDeath && !keepInv) {
            // 正常死亡掉落托管装备，绝不吞物品
            if (stash.replacedMainHand && !stash.stashedMainHand.isEmpty()) p.drop(stash.stashedMainHand, true, false);
            if (!stash.offHand.isEmpty()) p.drop(stash.offHand, true, false);
            for (ItemStack arm : stash.armor) {
                if (!arm.isEmpty()) p.drop(arm, true, false);
            }
        } else {
            // 精确归还原槽位
            if (stash.replacedMainHand && !stash.stashedMainHand.isEmpty()) {
                if (inv.items.get(stash.lockedSlot).isEmpty()) {
                    inv.items.set(stash.lockedSlot, stash.stashedMainHand);
                } else {
                    giveBackSafe(p, stash.stashedMainHand, -1);
                }
            }
            if (!stash.offHand.isEmpty()) {
                if (inv.offhand.get(0).isEmpty()) inv.offhand.set(0, stash.offHand);
                else giveBackSafe(p, stash.offHand, -1);
            }
            for (int i = 0; i < 4; i++) {
                ItemStack arm = stash.armor[i];
                if (!arm.isEmpty()) {
                    if (p.getItemBySlot(ARMOR_SLOTS[i]).isEmpty()) p.setItemSlot(ARMOR_SLOTS[i], arm);
                    else giveBackSafe(p, arm, -1);
                }
            }
        }
        p.inventoryMenu.broadcastChanges();
    }

    /** 登录后若发现异常掉线残留的托管数据或绑定战甲，自动恢复。 */
    public static void recoverOrphanedOnLogin(ServerPlayer p) {
        if (p.getPersistentData().contains(NBT_STASH, Tag.TAG_COMPOUND)
                || hasAnyBoundGear(p)) {
            restoreAndUnlock(p, false);
        }
    }

    private static boolean hasAnyBoundGear(ServerPlayer p) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (p.getItemBySlot(slot).getItem() instanceof SaiyanArmorItem) return true;
        }
        for (ItemStack s : p.getInventory().items) {
            if (locked(s)) return true;
        }
        return false;
    }

    /** 检查背包（含托管副手）是否持有「月光」；consume=true 时仅消耗 1 个。 */
    public static boolean checkAndConsumeMoonlight(ServerPlayer p, boolean consume) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && s.getItem() == SaiyanMod.MOONLIGHT.get()) {
                if (consume) {
                    s.shrink(1);
                    p.inventoryMenu.broadcastChanges();
                }
                return true;
            }
        }
        if (p.getOffhandItem().is(SaiyanMod.MOONLIGHT.get())) {
            if (consume) {
                p.getOffhandItem().shrink(1);
                p.inventoryMenu.broadcastChanges();
            }
            return true;
        }
        StashedGear stash = STASHES.get(p.getUUID());
        if (stash != null && !stash.offHand.isEmpty() && stash.offHand.getItem() == SaiyanMod.MOONLIGHT.get()) {
            if (consume) {
                stash.offHand.shrink(1);
                p.getPersistentData().put(NBT_STASH, stash.toTag());
            }
            return true;
        }
        return false;
    }

    private static void giveBackSafe(ServerPlayer p, ItemStack stack, int skipSlot) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == skipSlot) continue;
            if (inv.items.get(i).isEmpty()) {
                inv.items.set(i, stack);
                return;
            }
        }
        p.drop(stack, false);
    }

    public static void notifyBlocked(Player p) {
        if (p == null) return;
        long now = System.currentTimeMillis();
        Long last = LAST_BLOCK_FEEDBACK.get(p.getUUID());
        if (last != null && now - last < 450L) return;
        LAST_BLOCK_FEEDBACK.put(p.getUUID(), now);
        p.displayClientMessage(Component.literal("§e赛亚人形态下无法使用外置武器或更换装备"), true);
        if (!p.level().isClientSide) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(),
                    SoundSource.PLAYERS, 0.55F, 0.7F);
        }
    }

    // ── 防丢弃 / 防外置物品交互 / 防死亡掉落绑定战甲 ──

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToss(ItemTossEvent event) {
        if (locked(event.getEntity().getItem())) {
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer sp) {
                var d = SaiyanManager.getDataIfPresent(sp.getUUID());
                var s = event.getEntity().getItem();
                if (d != null && d.lockedSlot >= 0 && d.lockedSlot < 9 && morpherLocked(s) && s.hasTag()
                        && s.getTag().hasUUID(TOKEN) && s.getTag().getUUID(TOKEN).equals(d.sessionToken)
                        && sp.getInventory().getItem(d.lockedSlot).isEmpty()) {
                    sp.getInventory().setItem(d.lockedSlot,s.copy());
                }
                sp.inventoryMenu.sendAllDataToRemote();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof ItemEntity ie) {
            if (armorLocked(ie.getItem())
                    || (ie.getItem().getItem() instanceof SaiyanMorpherItem && ie.getItem().hasTag() && ie.getItem().getTag().getBoolean(BOUND))) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        List<ItemEntity> remove = new ArrayList<>();
        for (ItemEntity ie : event.getDrops()) {
            ItemStack s = ie.getItem();
            if (armorLocked(s) || (s.getItem() instanceof SaiyanMorpherItem && s.hasTag() && s.getTag().getBoolean(BOUND))) {
                remove.add(ie);
            } else if (s.getItem() instanceof SaiyanMorpherItem && s.hasTag() && s.getTag().getBoolean(LOCK)) {
                s.getTag().remove(LOCK);
                s.getTag().remove(TOKEN);
            }
        }
        event.getDrops().removeAll(remove);
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> WEAPONS =
            net.minecraft.tags.ItemTags.create(SaiyanMod.rl("external_weapons"));

    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof SaiyanMorpherItem) return false;
        var item = stack.getItem();
        return stack.is(WEAPONS) || item instanceof net.minecraft.world.item.SwordItem
                || item instanceof net.minecraft.world.item.AxeItem
                || item instanceof net.minecraft.world.item.ProjectileWeaponItem
                || item instanceof net.minecraft.world.item.TridentItem
                || stack.is(net.minecraft.tags.ItemTags.SWORDS)
                || (!(item instanceof net.minecraft.world.item.DiggerItem)
                    && stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                        .containsKey(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent event) {
        if (!event.isCancelable() || !SaiyanManager.isWeaponLocked(event.getEntity())) return;
        if (event instanceof PlayerInteractEvent.RightClickBlock block
                && event.getItemStack().getItem() instanceof SaiyanMorpherItem) {
            block.setUseBlock(Event.Result.DENY);
            return;
        }
        if (!isWeapon(event.getItemStack())) return;
        if (event instanceof PlayerInteractEvent.RightClickBlock block) {
            block.setUseItem(Event.Result.DENY);
            return;
        }
        notifyBlocked(event.getEntity());
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player p && SaiyanManager.isWeaponLocked(p) && isWeapon(event.getItem())) {
            notifyBlocked(p);
            event.setCanceled(true);
        }
    }
}
