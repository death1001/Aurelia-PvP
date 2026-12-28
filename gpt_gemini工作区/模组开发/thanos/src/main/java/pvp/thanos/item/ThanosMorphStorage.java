package pvp.thanos.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.thanos.ThanosMod;
import pvp.thanos.ability.ThanosAbilities;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 灭霸变身“宝石形态”装备托管与外置武器全路径封禁：
 *  - 变身瞬间：托管原主手（lockedSlot）、原副手与原 4 件护甲至内存 + PersistentData 备份，置空主副手并锁定槽位，装备隐形绑定战甲
 *  - 变身及 1 秒还原过渡期间：拦截一切外置武器/工具/远程/投掷物/消耗品/容器使用、挖掘、非空手攻击、拖拽入槽、快捷栏切换
 *  - 解除还原：1 秒过渡结束后移除绑定战甲，按原槽位精确还原主手、副手与护甲
 *  - 死亡处理：移除绑定战甲，托管物品严格遵循 keepInventory（保留回原槽位）或正常死亡掉落（绝不吞物品）
 */
@Mod.EventBusSubscriber(modid = ThanosMod.MODID)
public final class ThanosMorphStorage {

    public static final String BOUND = "thanos_bound";
    public static final String TOKEN = "thanos_session";
    private static final String NBT_STASH = "thanos_stashed_gear";

    public static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Map<UUID, StashedGear> STASHES = new HashMap<>();
    private static final Map<UUID, Long> LAST_BLOCK_FEEDBACK = new HashMap<>();

    public static final class StashedGear {
        public final int lockedSlot;
        public final ItemStack mainHand;
        public final ItemStack offHand;
        public final ItemStack[] armor; // HEAD, CHEST, LEGS, FEET

        public StashedGear(int lockedSlot, ItemStack mainHand, ItemStack offHand, ItemStack[] armor) {
            this.lockedSlot = lockedSlot;
            this.mainHand = mainHand;
            this.offHand = offHand;
            this.armor = armor;
        }

        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putInt("LockedSlot", lockedSlot);
            t.put("Main", mainHand.save(new CompoundTag()));
            t.put("Off", offHand.save(new CompoundTag()));
            ListTag list = new ListTag();
            for (ItemStack a : armor) {
                list.add(a.save(new CompoundTag()));
            }
            t.put("Armor", list);
            return t;
        }

        public static StashedGear fromTag(CompoundTag t) {
            int slot = Math.max(0, Math.min(8, t.getInt("LockedSlot")));
            ItemStack main = ItemStack.of(t.getCompound("Main"));
            ItemStack off = ItemStack.of(t.getCompound("Off"));
            ItemStack[] arm = new ItemStack[4];
            ListTag list = t.getList("Armor", Tag.TAG_COMPOUND);
            for (int i = 0; i < 4; i++) {
                arm[i] = i < list.size() ? ItemStack.of(list.getCompound(i)) : ItemStack.EMPTY;
            }
            return new StashedGear(slot, main, off, arm);
        }
    }

    private ThanosMorphStorage() {}

    public static boolean locked(ItemStack s) {
        return !s.isEmpty() && (s.getItem() instanceof ThanosArmorItem || isSessionMorpher(s));
    }

    public static boolean isSessionMorpher(ItemStack s) {
        return s.is(ThanosMod.MORPHER.get()) && s.hasTag() && s.getTag().getBoolean(BOUND)
                && s.getTag().hasUUID(TOKEN);
    }

    private static ItemStack control(UUID token) {
        ItemStack s = new ItemStack(ThanosMod.MORPHER.get());
        s.getOrCreateTag().putBoolean(BOUND, true);
        s.getOrCreateTag().putUUID(TOKEN, token);
        return s;
    }

    public static Item pieceFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD  -> ThanosMod.HELMET.get();
            case CHEST -> ThanosMod.CHESTPLATE.get();
            case LEGS  -> ThanosMod.LEGGINGS.get();
            case FEET  -> ThanosMod.BOOTS.get();
            default    -> null;
        };
    }

    public static void clearAll() {
        STASHES.clear();
        LAST_BLOCK_FEEDBACK.clear();
    }

    /** 玩家右键灭霸变身器触发变身。 */
    public static void activateFromMorpher(ServerPlayer p, ItemStack device) {
        if (ThanosAbilities.isWeaponLocked(p)) {
            notifyBlocked(p);
            return;
        }
        if (!p.isAlive() || p.isSpectator() || device.getCount() != 1 || !device.is(ThanosMod.MORPHER.get())
                || isSessionMorpher(device) || (p.getMainHandItem() != device && p.getOffhandItem() != device)) return;
        enterMorph(p, true);
    }

    /** 统一变身入口（道具或 OP 指令共用）。 */
    public static void enterMorph(ServerPlayer p, boolean fromMorpher) {
        if (ThanosAbilities.isWeaponLocked(p)) return;
        Inventory inv = p.getInventory();
        int lockedSlot = Math.max(0, Math.min(8, inv.selected));

        // 托管原主手、副手与 4 件护甲（变身器若在主手也会原样安全托管）
        ItemStack oldMain = inv.items.get(lockedSlot).copy();
        ItemStack oldOff = inv.offhand.get(0).copy();
        ItemStack[] oldArmor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack cur = p.getItemBySlot(ARMOR_SLOTS[i]);
            oldArmor[i] = (cur.getItem() instanceof ThanosArmorItem) ? ItemStack.EMPTY : cur.copy();
        }

        StashedGear stash = new StashedGear(lockedSlot, oldMain, oldOff, oldArmor);
        STASHES.put(p.getUUID(), stash);
        p.getPersistentData().put(NBT_STASH, stash.toTag());

        // 清空主手锁定槽与副手，并装备隐形绑定战甲
        inv.items.set(lockedSlot, ItemStack.EMPTY);
        inv.offhand.set(0, ItemStack.EMPTY);

        UUID token = UUID.randomUUID();
        inv.items.set(lockedSlot, control(token));
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            p.setItemSlot(slot, piece);
        }

        ThanosAbilities.activateTransformed(p, token, lockedSlot);
        p.inventoryMenu.broadcastChanges();
        p.sendSystemMessage(Component.literal(
                "§d已进入灭霸【宝石形态】！主手锁定为变身器，外置武器与消耗品禁用；使用 §eV/B/R/Z/X/C §d释放技能，再次使用手中变身器解除。"));
    }

    /** 校验会话与绑定战甲完整性。 */
    public static boolean valid(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()) return false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() != pieceFor(slot) || !s.hasTag() || !s.getTag().getBoolean(BOUND)
                    || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
        }
        return true;
    }

    /** 若被容器 Shift 点击等意外放入主手/副手，无损移至背包其他空位（绝不在 tick 中删除玩家物品）。 */
    public static void keepHandsClearSafe(ServerPlayer p, int lockedSlot, UUID token) {
        Inventory inv = p.getInventory();
        if (inv.selected != lockedSlot) {
            inv.selected = lockedSlot;
        }
        ItemStack strayMain = inv.items.get(lockedSlot);
        if (token != null && (!isSessionMorpher(strayMain) || !token.equals(strayMain.getTag().getUUID(TOKEN)))) {
            inv.items.set(lockedSlot, control(token));
            if (!strayMain.isEmpty() && !isSessionMorpher(strayMain)) stashStrayIntoBackpack(p, strayMain, lockedSlot);
        }
        ItemStack strayOff = inv.offhand.get(0);
        if (!strayOff.isEmpty()) {
            inv.offhand.set(0, ItemStack.EMPTY);
            stashStrayIntoBackpack(p, strayOff, lockedSlot);
        }
    }

    private static void stashStrayIntoBackpack(ServerPlayer p, ItemStack stack, int lockedSlot) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == lockedSlot) continue;
            ItemStack cur = inv.items.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameTags(cur, stack) && cur.getCount() < cur.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), cur.getMaxStackSize() - cur.getCount());
                cur.grow(move);
                stack.shrink(move);
                if (stack.isEmpty()) return;
            }
        }
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == lockedSlot) continue;
            if (inv.items.get(i).isEmpty()) {
                inv.items.set(i, stack);
                return;
            }
        }
        p.drop(stack, false);
    }

    /** 彻底结束变身并精确还原原主手、副手与原护甲（非死亡途径）。 */
    public static void completeStopAndRestore(ServerPlayer p) {
        boolean hadState = ThanosAbilities.isWeaponLocked(p);
        ThanosAbilities.deactivateTransformed(p);
        stripBoundArmor(p);

        StashedGear stash = takeStash(p);
        if (stash != null) {
            restoreGearToInventory(p, stash);
        }
        if (hadState || stash != null) {
            p.containerMenu.broadcastChanges();
        }
    }

    private static void stripBoundArmor(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (locked(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (locked(p.containerMenu.getCarried())) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    private static StashedGear takeStash(ServerPlayer p) {
        StashedGear stash = STASHES.remove(p.getUUID());
        if (stash == null && p.getPersistentData().contains(NBT_STASH, Tag.TAG_COMPOUND)) {
            stash = StashedGear.fromTag(p.getPersistentData().getCompound(NBT_STASH));
        }
        p.getPersistentData().remove(NBT_STASH);
        return stash;
    }

    private static void restoreGearToInventory(ServerPlayer p, StashedGear stash) {
        Inventory inv = p.getInventory();
        if (!stash.mainHand.isEmpty()) {
            ItemStack cur = inv.items.get(stash.lockedSlot);
            inv.items.set(stash.lockedSlot, stash.mainHand.copy());
            if (!cur.isEmpty()) {
                if (!inv.add(cur)) p.drop(cur, false);
            }
        }
        if (!stash.offHand.isEmpty()) {
            ItemStack cur = inv.offhand.get(0);
            inv.offhand.set(0, stash.offHand.copy());
            if (!cur.isEmpty()) {
                if (!inv.add(cur)) p.drop(cur, false);
            }
        }
        for (int i = 0; i < 4; i++) {
            ItemStack arm = stash.armor[i];
            if (!arm.isEmpty()) {
                ItemStack cur = p.getItemBySlot(ARMOR_SLOTS[i]);
                p.setItemSlot(ARMOR_SLOTS[i], arm.copy());
                if (!cur.isEmpty() && !(cur.getItem() instanceof ThanosArmorItem)) {
                    if (!inv.add(cur)) p.drop(cur, false);
                }
            }
        }
    }

    /** 每次尝试使用被禁外置武器/工具/道具时给予明确提示 + 短促失败音效（节流防刷屏）。 */
    public static void notifyBlocked(Player p) {
        if (p == null) return;
        long now = p.level().getGameTime();
        Long last = LAST_BLOCK_FEEDBACK.get(p.getUUID());
        if (last != null && now - last < 8L) return;
        LAST_BLOCK_FEEDBACK.put(p.getUUID(), now);
        p.displayClientMessage(Component.literal("§d宝石形态下无法使用外置武器"), true);
        if (!p.level().isClientSide && p instanceof ServerPlayer sp) {
            sp.level().playSound(null, sp.blockPosition(), ThanosMod.SOUND_BLOCKED.get(),
                    SoundSource.PLAYERS, 0.75F, 0.95F);
        }
    }

    // ---------- 外置武器/工具/消耗品全事件拦截 ----------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        if (!e.getItemStack().isEmpty()) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            notifyBlocked(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        if (!e.getItemStack().isEmpty()) {
            e.setUseItem(Event.Result.DENY);
            e.setUseBlock(Event.Result.DENY);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            notifyBlocked(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        // 宝石形态禁止使用工具/外置物品挖掘，且禁止破坏方块
        if (!e.getItemStack().isEmpty()) {
            e.setCanceled(true);
            notifyBlocked(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        if (!e.getItemStack().isEmpty()) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            notifyBlocked(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        if (!e.getItemStack().isEmpty()) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            notifyBlocked(e.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseItemStart(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!ThanosAbilities.isWeaponLocked(p)) return;
        // 拦截一切长按类道具：食物、药水、金苹果、弓、弩、盾牌、三叉戟、望远镜等
        e.setCanceled(true);
        notifyBlocked(p);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent e) {
        Player p = e.getEntity();
        if (!ThanosAbilities.isWeaponLocked(p)) return;
        // 仅放行灭霸空手本体攻击；若主手有任何外置物品则拦截取消
        if (!p.getMainHandItem().isEmpty() && !isSessionMorpher(p.getMainHandItem())) {
            e.setCanceled(true);
            notifyBlocked(p);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent e) {
        if (locked(e.getEntity().getItem())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity it && locked(it.getItem())) {
            e.setCanceled(true);
        }
    }

    // ---------- 死亡、掉线、切维度与重启恢复 ----------

    private static final Map<UUID, List<ItemStack>> PENDING_DEATH_DROPS = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean keepInv = p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (!ThanosAbilities.isWeaponLocked(p) && !p.getPersistentData().contains(NBT_STASH)) return;

        ThanosAbilities.deactivateTransformed(p);
        stripBoundArmor(p);
        StashedGear stash = takeStash(p);
        if (stash == null) return;

        if (keepInv) {
            restoreGearToInventory(p, stash);
        } else {
            // 按正常死亡掉落规则处理，将托管的原主手/副手/原护甲一并作为死亡掉落物，绝不额外扣除
            List<ItemStack> toDrop = new ArrayList<>();
            if (!stash.mainHand.isEmpty()) toDrop.add(stash.mainHand.copy());
            if (!stash.offHand.isEmpty()) toDrop.add(stash.offHand.copy());
            for (ItemStack a : stash.armor) {
                if (!a.isEmpty()) toDrop.add(a.copy());
            }
            PENDING_DEATH_DROPS.put(p.getUUID(), toDrop);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        e.getDrops().removeIf(it -> locked(it.getItem()));
        List<ItemStack> extra = PENDING_DEATH_DROPS.remove(p.getUUID());
        if (extra != null) {
            for (ItemStack s : extra) {
                e.getDrops().add(new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), s));
            }
        }
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { cleanup(e); }
    @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { cleanup(e); }
    @SubscribeEvent public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) { cleanup(e); }
    @SubscribeEvent public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) { cleanup(e); }

    private static void cleanup(PlayerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            if (ThanosAbilities.isWeaponLocked(p) || p.getPersistentData().contains(NBT_STASH)) {
                completeStopAndRestore(p);
            } else {
                stripBoundArmor(p);
            }
        }
    }
}
