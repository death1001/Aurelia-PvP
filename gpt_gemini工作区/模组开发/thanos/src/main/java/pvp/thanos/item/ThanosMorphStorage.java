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

/** Server-owned armor escrow. Hands and selected slot always belong to the player. */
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
        enterMorphWithDevice(p, device);
    }

    /** 统一变身入口（道具或 OP 指令共用）。 */
    public static void enterMorph(ServerPlayer p, boolean fromMorpher) {
        if (fromMorpher) {
            ItemStack held = p.getMainHandItem().is(ThanosMod.MORPHER.get()) ? p.getMainHandItem() : p.getOffhandItem();
            activateFromMorpher(p, held);
            return;
        }
        enterMorphWithDevice(p, ItemStack.EMPTY);
    }

    private static void enterMorphWithDevice(ServerPlayer p, ItemStack device) {
        if (ThanosAbilities.isWeaponLocked(p) || !pvp.classskills.ClassSkillsAPI.canActivateForm(p,"thanos")) return;
        Inventory inv = p.getInventory();
        int lockedSlot = Math.max(0, Math.min(8, inv.selected));

        // Recover stranded v1 escrow before beginning any new session.
        if (p.getPersistentData().contains(NBT_STASH)) completeStopAndRestore(p);
        ItemStack[] oldArmor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack cur = p.getItemBySlot(ARMOR_SLOTS[i]);
            oldArmor[i] = (cur.getItem() instanceof ThanosArmorItem) ? ItemStack.EMPTY : cur.copy();
        }

        boolean main = !device.isEmpty() && device == p.getMainHandItem();
        boolean off = !device.isEmpty() && device == p.getOffhandItem();
        if (!device.isEmpty() && !main && !off) return;
        StashedGear stash = new StashedGear(lockedSlot, main ? device.copy() : ItemStack.EMPTY, off ? device.copy() : ItemStack.EMPTY, oldArmor);
        STASHES.put(p.getUUID(), stash);
        p.getPersistentData().put(NBT_STASH, stash.toTag());

        UUID token = UUID.randomUUID();
        if (!device.isEmpty()) {
            device.getOrCreateTag().putBoolean(BOUND, true);
            device.getOrCreateTag().putUUID(TOKEN, token);
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = new ItemStack(pieceFor(slot));
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putUUID(TOKEN, token);
            p.setItemSlot(slot, piece);
        }

        ThanosAbilities.activateTransformed(p, token, lockedSlot);
        p.inventoryMenu.broadcastChanges();
        p.sendSystemMessage(Component.literal(
                "§d已进入灭霸【宝石形态】！可自由切换武器；§eV/B/R §d使用宝石，专属武器保留自己的技能，再次手持变身器右键解除。"));
    }

    /** 校验会话与绑定战甲完整性。 */
    public static boolean canRelease(ServerPlayer p, ItemStack device, UUID token) {
        StashedGear stash = STASHES.get(p.getUUID());
        if (stash == null || token == null) return false;
        if (stash.mainHand.isEmpty() && stash.offHand.isEmpty()) return !isSessionMorpher(device); // command session
        return isSessionMorpher(device) && token.equals(device.getTag().getUUID(TOKEN));
    }

    public static boolean valid(ServerPlayer p, UUID token) {
        if (token == null || !p.isAlive() || p.isSpectator()) return false;
        StashedGear stash = STASHES.get(p.getUUID());
        if (stash == null) return false;
        if (!stash.mainHand.isEmpty() || !stash.offHand.isEmpty()) {
            ItemStack device = !stash.mainHand.isEmpty() ? p.getInventory().getItem(stash.lockedSlot) : p.getOffhandItem();
            if (!canRelease(p, device, token)) return false;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() != pieceFor(slot) || !s.hasTag() || !s.getTag().getBoolean(BOUND)
                    || !s.getTag().hasUUID(TOKEN) || !token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
        }
        return true;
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
                stashStrayIntoBackpack(p, cur, -1);
            }
        }
        if (!stash.offHand.isEmpty()) {
            ItemStack cur = inv.offhand.get(0);
            inv.offhand.set(0, stash.offHand.copy());
            if (!cur.isEmpty()) {
                stashStrayIntoBackpack(p, cur, -1);
            }
        }
        for (int i = 0; i < 4; i++) {
            ItemStack arm = stash.armor[i];
            if (!arm.isEmpty()) {
                ItemStack cur = p.getItemBySlot(ARMOR_SLOTS[i]);
                p.setItemSlot(ARMOR_SLOTS[i], arm.copy());
                if (!cur.isEmpty() && !(cur.getItem() instanceof ThanosArmorItem)) {
                    stashStrayIntoBackpack(p, cur, -1);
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
        p.displayClientMessage(Component.literal("§d宝石战甲已绑定"), true);
        if (!p.level().isClientSide && p instanceof ServerPlayer sp) {
            sp.level().playSound(null, sp.blockPosition(), ThanosMod.SOUND_BLOCKED.get(),
                    SoundSource.PLAYERS, 0.75F, 0.95F);
        }
    }

    // Armor right-use (including elytra) can swap equipment without clicking a container.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protectBoundEquipment(PlayerInteractEvent.RightClickItem e) {
        if (!ThanosAbilities.isWeaponLocked(e.getEntity())) return;
        EquipmentSlot slot = net.minecraft.world.entity.Mob.getEquipmentSlotForItem(e.getItemStack());
        if (slot.getType() == EquipmentSlot.Type.ARMOR && locked(e.getEntity().getItemBySlot(slot))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent e) {
        if (locked(e.getEntity().getItem())) {
            e.setCanceled(true);
            ItemStack s=e.getEntity().getItem();
            if (e.getPlayer() instanceof ServerPlayer p && isSessionMorpher(s)) {
                StashedGear stash=STASHES.get(p.getUUID());
                if (stash!=null) {
                    int slot=!stash.mainHand.isEmpty() ? stash.lockedSlot : 40;
                    if (p.getInventory().getItem(slot).isEmpty()) p.getInventory().setItem(slot,s.copy());
                    p.inventoryMenu.sendAllDataToRemote();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity it && locked(it.getItem())) {
            e.setCanceled(true);
        }
    }

    // ---------- 死亡、掉线、切维度与重启恢复 ----------

    // Restore before vanilla decides drops, Curse of Vanishing and keepInventory.
    // No second death-drop queue: a cancelled death never queues gear for a later kill.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (ThanosAbilities.isWeaponLocked(p) || p.getPersistentData().contains(NBT_STASH))
            completeStopAndRestore(p);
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
