package pvp.taotie;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 魔武饕餮全生命周期管理器：
 * 1. 不可逆变身：右键变身器穿戴 4 件绑定战甲 + 发放绑定「炼狱爪」+ 接管 V/B/R 技能栏；再次右键无法变回。
 * 2. 彻底隔离职业加成：变身时清空并锁定四职业技能树与职业标签，防止吃到任何职业属性/被动。
 * 3. 被动·武器封禁：禁用除「炼狱爪」外的一切武器攻击与右键交互。
 * 4. 被动·自制武器吞噬：手持白名单自制模组武器按住右键 1.2s（24 ticks）吞噬，永久成长（直至死亡重置）。
 * 5. 防脱/防丢/防复制/死亡重置闭环。
 */
@Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID)
public final class TaotieManager {
    private TaotieManager() {}

    public static final String LOCK = "taotie_locked_morpher";
    public static final String BOUND = "taotie_bound";
    public static final String TOKEN = "taotie_session";
    public static final String NBT_DEVOUR_STACKS = "taotie_devour_stacks";

    private static final TagKey<Item> PVP_WEAPONS_TAG = ItemTags.create(new ResourceLocation("pvp_skills", "weapons"));
    private static final TagKey<Item> PVP_STAVES_TAG = ItemTags.create(new ResourceLocation("pvp_skills", "staves"));
    private static final TagKey<Item> PVP_BOWS_TAG = ItemTags.create(new ResourceLocation("pvp_skills", "bows"));

    // 9 把自制模组武器默认兜底白名单（同时兼容 data/taotie/tags/items/devourable_weapons.json 扩展）
    private static final Set<String> BUILTIN_CUSTOM_WEAPONS = Set.of(
        "swordmagic:lan_dao",
        "alexweapon:alex_axe",
        "excalibur:excalibur",
        "guandao:guandao",
        "thegaze:gaze_staff",
        "lumenstaff:piercer",
        "eastaff:ea",
        "starbolt:starbolt_crossbow",
        "crescentbow:crescent_bow"
    );

    private static final String[] CLASS_CATEGORIES = {
        "pvp_skills:warrior",
        "pvp_skills:mage",
        "pvp_skills:archer",
        "pvp_skills:support"
    };

    private static final Map<UUID, TaotieSkills> ACTIVE = new HashMap<>();

    public static boolean locked(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof TaotieMod.TaotieArmorItem || item instanceof InfernoClawItem) return true;
        return item instanceof TaotieMod.MorpherItem && stack.hasTag() && stack.getTag().getBoolean(LOCK);
    }

    private static void unlockMorpher(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof TaotieMod.MorpherItem && stack.hasTag()) {
            stack.removeTagKey(LOCK);
            stack.removeTagKey(TOKEN);
        }
    }

    public static boolean isTransformed(Player player) {
        if (player == null) return false;
        if (!player.level().isClientSide) {
            return ACTIVE.containsKey(player.getUUID());
        }
        // 客户端通过是否穿戴完整魔武饕餮战甲快速判断
        for (var entry : TaotieMod.SUIT.entrySet()) {
            if (!player.getItemBySlot(entry.getKey()).is(entry.getValue().get())) return false;
        }
        return true;
    }

    public static TaotieSkills getState(ServerPlayer player) {
        return player == null ? null : ACTIVE.get(player.getUUID());
    }

    public static int getDevourStacks(ServerPlayer player) {
        TaotieSkills st = getState(player);
        return st != null ? st.devourStacks : 0;
    }

    /** 判断某件物品是否为可吞噬的自制模组武器 */
    public static boolean isDevourableCustomWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof InfernoClawItem) return false;
        if (stack.is(TaotieMod.DEVOURABLE_WEAPONS)) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && BUILTIN_CUSTOM_WEAPONS.contains(id.toString());
    }

    /** 判断某件物品是否属于被饕餮禁用的武器（含原版武器、三分类标签武器、自制模组武器，排除炼狱爪） */
    public static boolean isForbiddenWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof InfernoClawItem) return false;
        if (isDevourableCustomWeapon(stack)) return true;
        if (stack.is(PVP_WEAPONS_TAG) || stack.is(PVP_STAVES_TAG) || stack.is(PVP_BOWS_TAG)) return true;
        return item instanceof SwordItem
            || item instanceof AxeItem
            || item instanceof BowItem
            || item instanceof CrossbowItem
            || item instanceof TridentItem;
    }

    /** 不可逆觉醒：右键变身器触发，已变身则拒绝变回 */
    static void activate(ServerPlayer player, ItemStack device) {
        if (ACTIVE.containsKey(player.getUUID())) {
            player.displayClientMessage(
                Component.literal("魔武饕餮一旦觉醒便无法逆转，唯有死亡方可重归凡躯！").withStyle(ChatFormatting.DARK_RED),
                true
            );
            return;
        }
        if (!player.isAlive() || player.isSpectator() || device.getCount() != 1 || locked(device)) return;

        var inv = player.getInventory();
        long wornCount = inv.armor.stream().filter(s -> !s.isEmpty()).count();
        // 需要留出空间：原穿戴护甲数 + 1 格给自带武器炼狱爪
        long emptySlots = inv.items.stream().filter(ItemStack::isEmpty).count();
        if (emptySlots < wornCount + 1) {
            player.displayClientMessage(
                Component.literal("背包空位不足（至少需要预留 " + (wornCount + 1) + " 格空位存放原护甲与炼狱爪）").withStyle(ChatFormatting.RED),
                true
            );
            return;
        }

        TaotieSkills state = new TaotieSkills(player);

        // 1. 剥离并锁定四职业技能树与全部职业标签，确保吃不到任何职业加成
        purgeAndLockAllClasses(player);

        // 2. 替换 4 件绑定战甲
        for (var entry : TaotieMod.SUIT.entrySet()) {
            EquipmentSlot slot = entry.getKey();
            ItemStack old = player.getItemBySlot(slot);
            if (!old.isEmpty()) {
                int free = inv.getFreeSlot();
                if (free >= 0) inv.setItem(free, old);
            }
            ItemStack piece = new ItemStack(entry.getValue().get());
            piece.getOrCreateTag().putBoolean(BOUND, true);
            piece.getOrCreateTag().putUUID(TOKEN, state.token);
            player.setItemSlot(slot, piece);
        }

        // 3. 发放绑定自带武器「炼狱爪」
        ItemStack claw = new ItemStack(TaotieMod.INFERNO_CLAW.get());
        claw.getOrCreateTag().putBoolean(BOUND, true);
        claw.getOrCreateTag().putUUID(TOKEN, state.token);
        int freeForClaw = inv.getFreeSlot();
        if (freeForClaw >= 0) {
            inv.setItem(freeForClaw, claw);
        } else {
            player.getInventory().add(claw);
        }

        // 4. 锁定变身器
        device.getOrCreateTag().putBoolean(LOCK, true);
        device.getOrCreateTag().putUUID(TOKEN, state.token);

        player.getPersistentData().putInt(NBT_DEVOUR_STACKS, 0);
        ACTIVE.put(player.getUUID(), state);
        state.sync();
        syncHud(player, state);
        player.inventoryMenu.broadcastChanges();

        TaotieVfx.emit(player, TaotieVfx.AWAKEN, player.position().add(0, 1.0, 0), player.getLookAngle(), 0);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.85F, 0.75F);
        player.displayClientMessage(
            Component.literal("【魔武饕餮】已觉醒！原职业加成已剥离，手持自制武器按住右键即可吞噬成长！").withStyle(ChatFormatting.DARK_RED),
            false
        );
    }

    /** 彻底清空并锁定四职业技能树与职业标签 */
    private static void purgeAndLockAllClasses(ServerPlayer player) {
        stripClassTags(player);
        ClassSkillsAPI.clearSlots(player);
        MinecraftServer server = player.server;
        if (server != null) {
            CommandSourceStack silentSource = server.createCommandSourceStack().withSuppressedOutput().withPermission(4);
            String name = player.getScoreboardName();
            for (String cat : CLASS_CATEGORIES) {
                try {
                    server.getCommands().performPrefixedCommand(silentSource, "puffish_skills skills reset " + name + " " + cat);
                    server.getCommands().performPrefixedCommand(silentSource, "puffish_skills category lock " + name + " " + cat);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void stripClassTags(ServerPlayer player) {
        if (player == null) return;
        List<String> toRemove = new ArrayList<>();
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_class_")
                || t.startsWith("pvp_dmg_")
                || t.startsWith("pvp_skill_")
                || t.startsWith("pvp_active_skill_")
                || t.startsWith("pvp_cdr_")
                || t.startsWith("pvp_mech_")
                || t.startsWith("pvp_keystone_")) {
                toRemove.add(t);
            }
        }
        for (String t : toRemove) {
            player.removeTag(t);
        }
    }

    static boolean valid(ServerPlayer p, TaotieSkills state) {
        if (ACTIVE.get(p.getUUID()) != state || !p.isAlive() || p.isSpectator()
            || state.player != p || p.level() != state.level
            || !ClassSkillsAPI.hasOverride(p, TaotieMod.MOD_ID)) {
            return false;
        }
        int devices = 0;
        int claws = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!locked(s)) continue;
            if (!s.hasTag() || !s.getTag().hasUUID(TOKEN) || !state.token.equals(s.getTag().getUUID(TOKEN))) {
                return false;
            }
            if (s.getItem() instanceof TaotieMod.MorpherItem) {
                devices++;
            } else if (s.getItem() instanceof InfernoClawItem) {
                claws++;
            } else if (i < 36 || i > 39) {
                return false;
            }
        }
        for (var entry : TaotieMod.SUIT.entrySet()) {
            ItemStack s = p.getItemBySlot(entry.getKey());
            if (!s.is(entry.getValue().get()) || !s.hasTag() || !s.getTag().getBoolean(BOUND)) {
                return false;
            }
        }
        return devices == 1 && claws == 1;
    }

    /** 仅在死亡、登出、异常校验失败或管理员强制清理时调用 */
    public static void forceReset(ServerPlayer p) {
        TaotieSkills state = ACTIVE.remove(p.getUUID());
        if (state != null) {
            state.close();
        }
        TaotieStats.clearDevourAttributes(p);
        p.getPersistentData().remove(NBT_DEVOUR_STACKS);

        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof TaotieMod.TaotieArmorItem || s.getItem() instanceof InfernoClawItem) {
                inv.setItem(i, ItemStack.EMPTY);
            } else {
                unlockMorpher(s);
            }
        }
        ItemStack cursor = p.containerMenu.getCarried();
        if (cursor.getItem() instanceof TaotieMod.TaotieArmorItem || cursor.getItem() instanceof InfernoClawItem) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
        } else {
            unlockMorpher(cursor);
        }

        if (state != null) {
            ClassSkillsAPI.clearOverride(p, TaotieMod.MOD_ID);
            TaotieNet.sendToPlayer(p, new TaotieNet.HudSyncS2C(false, 0, 0, 0, 0, 0));
            p.containerMenu.broadcastChanges();
        }
    }

    public static void setDevourHolding(ServerPlayer player, boolean holding) {
        TaotieSkills state = ACTIVE.get(player.getUUID());
        if (state == null) return;
        if (!holding) {
            if (state.devourTicks > 0 || state.devourHolding) {
                state.devourHolding = false;
                state.devourTicks = 0;
                state.devourItemId = null;
                syncHud(player, state);
            }
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (isDevourableCustomWeapon(main)) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(main.getItem());
            if (state.devourItemId == null || !state.devourItemId.equals(id)) {
                state.devourTicks = 0;
                state.devourItemId = id;
            }
            state.devourHolding = true;
        } else {
            state.devourHolding = false;
            state.devourTicks = 0;
            state.devourItemId = null;
        }
    }

    private static void tickDevour(ServerPlayer p, TaotieSkills state) {
        if (!state.devourHolding) return;
        ItemStack main = p.getMainHandItem();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(main.getItem());
        if (!isDevourableCustomWeapon(main) || id == null || !id.equals(state.devourItemId)) {
            state.devourHolding = false;
            state.devourTicks = 0;
            state.devourItemId = null;
            syncHud(p, state);
            return;
        }

        state.devourTicks++;
        if (state.devourTicks % 4 == 0) {
            TaotieVfx.emit(p, TaotieVfx.DEVOUR_CHANNEL, p.position().add(0, 1.1, 0), p.getLookAngle(), state.devourTicks);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.55F, 0.65F + state.devourTicks * 0.02F);
        }
        syncHud(p, state);

        if (state.devourTicks >= TaotieStats.DEVOUR_CHANNEL_TICKS) {
            completeDevour(p, state, main);
        }
    }

    private static void completeDevour(ServerPlayer p, TaotieSkills state, ItemStack weapon) {
        Component weaponName = weapon.getHoverName().copy();
        weapon.shrink(1);
        state.devourHolding = false;
        state.devourTicks = 0;
        state.devourItemId = null;

        if (state.devourStacks < TaotieStats.MAX_DEVOUR_STACKS) {
            state.devourStacks++;
            p.getPersistentData().putInt(NBT_DEVOUR_STACKS, state.devourStacks);
            TaotieStats.applyDevourAttributes(p, state.devourStacks);
            // 补足新增长的最大生命，并附带少量吞噬回复
            p.heal((float) TaotieStats.HEALTH_PER_STACK + 4.0F);
            p.displayClientMessage(
                Component.literal("吞噬【").withStyle(ChatFormatting.DARK_RED)
                    .append(weaponName)
                    .append(Component.literal("】成功！当前吞噬层数：" + state.devourStacks + "/" + TaotieStats.MAX_DEVOUR_STACKS).withStyle(ChatFormatting.GOLD)),
                true
            );
        } else {
            // 满 40 层后吞噬改为回 25% 血 + 8 秒 10 点护盾
            p.heal(p.getMaxHealth() * 0.25F);
            PvpCombatUtil.grantTimedShield(p, 10.0F, 160, null);
            p.displayClientMessage(
                Component.literal("吞噬已达满层（" + TaotieStats.MAX_DEVOUR_STACKS + "），转化为生命回复与炼狱护盾！").withStyle(ChatFormatting.GOLD),
                true
            );
        }

        TaotieVfx.emit(p, TaotieVfx.DEVOUR_COMPLETE, p.position().add(0, 1.1, 0), p.getLookAngle(), state.devourStacks);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.9F, 0.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.45F, 1.35F);
        syncHud(p, state);
        p.inventoryMenu.broadcastChanges();
    }

    public static void syncHud(ServerPlayer p, TaotieSkills state) {
        if (p == null || state == null) return;
        TaotieNet.sendToPlayer(p, new TaotieNet.HudSyncS2C(
            true,
            state.devourStacks,
            state.devourTicks,
            ClawSkills.cd(p, ClawSkills.CD_Z),
            ClawSkills.cd(p, ClawSkills.CD_X),
            ClawSkills.cd(p, ClawSkills.CD_C)
        ));
    }

    // ==================== 事件监听：Tick、武器封禁、防丢、死亡重置 ====================

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        TaotieSkills state = ACTIVE.get(p.getUUID());
        if (state == null) return;

        if (!valid(p, state)) {
            forceReset(p);
            return;
        }
        // 每秒兜底剥离可能新增的职业标签
        if (p.tickCount % 20 == 0) {
            stripClassTags(p);
            syncHud(p, state);
        }
        tickDevour(p, state);
        state.tick();
        ClawSkills.tickPlayer(p);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!ACTIVE.containsKey(p.getUUID())) return;
        if (isForbiddenWeapon(p.getMainHandItem())) {
            e.setCanceled(true);
            p.displayClientMessage(Component.literal("魔武饕餮无法使用其它武器！请使用【炼狱爪】，或按住右键吞噬自制武器").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!ACTIVE.containsKey(p.getUUID())) return;
        ItemStack s = e.getItemStack();
        if (isForbiddenWeapon(s)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            if (!isDevourableCustomWeapon(s)) {
                p.displayClientMessage(Component.literal("魔武饕餮无法使用此武器（仅自制模组武器可按住右键吞噬）").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!ACTIVE.containsKey(p.getUUID())) return;
        if (isForbiddenWeapon(e.getItemStack())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!ACTIVE.containsKey(p.getUUID())) return;
        if (isForbiddenWeapon(e.getItemStack())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** 魔躯焚狱减伤（职业 B 技能生效期间额外减免 25% 伤害） */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingHurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        TaotieSkills state = ACTIVE.get(p.getUUID());
        if (state != null && state.isMagmaBodyActive()) {
            e.setAmount(e.getAmount() * 0.75F);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent e) {
        ItemStack s = e.getEntity().getItem();
        if (locked(s)) {
            e.setCanceled(true);
            if (e.getPlayer() instanceof ServerPlayer sp) {
                sp.getInventory().add(s);
                sp.inventoryMenu.broadcastChanges();
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && e.getEntity() instanceof ItemEntity ie) {
            ItemStack s = ie.getItem();
            if (s.getItem() instanceof TaotieMod.TaotieArmorItem || s.getItem() instanceof InfernoClawItem) {
                e.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID())) {
            forceReset(p);
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof ServerPlayer) {
            e.getDrops().removeIf(ie -> {
                ItemStack s = ie.getItem();
                if (s.getItem() instanceof TaotieMod.TaotieArmorItem || s.getItem() instanceof InfernoClawItem) {
                    return true;
                }
                unlockMorpher(s);
                return false;
            });
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) forceReset(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) forceReset(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) forceReset(p);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID())) {
            TaotieSkills st = ACTIVE.get(p.getUUID());
            st.level = p.serverLevel();
            st.sync();
            syncHud(p, st);
        }
    }

    /** 统一隔离职业武器分类伤害标签的辅助执行方法 */
    public static boolean dealTaotieDamage(ServerPlayer caster, LivingEntity target, boolean magic, float amount) {
        if (caster == null || target == null || !target.isAlive() || amount <= 0F) return false;
        if (PvpCombatUtil.areAllies(caster, target)) return false;

        var pd = caster.getPersistentData();
        boolean hadPrev = pd.contains(PvpCombatUtil.NBT_SKILL_DAMAGE_CAT);
        String prev = hadPrev ? pd.getString(PvpCombatUtil.NBT_SKILL_DAMAGE_CAT) : "";
        pd.putString(PvpCombatUtil.NBT_SKILL_DAMAGE_CAT, "none");
        try {
            var ds = magic
                ? caster.damageSources().indirectMagic(caster, caster)
                : caster.damageSources().playerAttack(caster);
            return target.hurt(ds, amount);
        } finally {
            if (hadPrev) pd.putString(PvpCombatUtil.NBT_SKILL_DAMAGE_CAT, prev);
            else pd.remove(PvpCombatUtil.NBT_SKILL_DAMAGE_CAT);
        }
    }
}
