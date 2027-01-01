package pvp.classskills;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.api.SkillsAPI;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.vfx.ClassVfxRenderer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.*;

@Mod(ClassSkillsMod.MOD_ID)
public final class ClassSkillsMod {
    public static final String MOD_ID = "classskills";
    record TimedOverride(ClassSkillsAPI.OverrideLoadout loadout, long syncedAt) {}
    static final Map<UUID, TimedOverride> OVERRIDES = new HashMap<>();
    public static final int MAX_SLOTS = 3;
    private static final String NBT_SLOTS_KEY = "pvp_class_active_slots";
    private static final Set<String> VALID_CLASSES = Set.of("warrior", "mage", "archer", "support");
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    private static final String PROTOCOL = "2";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    // 冷却记录：UUID -> (skillNodeId -> [expireGameTime, totalTicks])
    private static final Map<UUID, Map<String, long[]>> COOLDOWNS = new HashMap<>();
    private static final Set<UUID> REVERTING = new HashSet<>();

    public record TargetEntry(UUID uuid, String name, float hpRatio, int distanceBlocks, boolean isSelf) {}

    public record C2SCastSlotPacket(int slot, UUID targetUuid) {
        public static void encode(C2SCastSlotPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.slot);
            UUID id = m.targetUuid == null ? ZERO_UUID : m.targetUuid;
            buf.writeUUID(id);
        }
        public static C2SCastSlotPacket decode(FriendlyByteBuf buf) {
            return new C2SCastSlotPacket(buf.readVarInt(), buf.readUUID());
        }
    }

    public record S2CSyncSlotsPacket(
        String classId,
        String[] skillIds,
        String[] displayNames,
        String[] iconItems,
        int[] targetModes,
        int[] cooldownRemain,
        int[] cooldownTotal
    ) {
        public static void encode(S2CSyncSlotsPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.classId == null ? "" : m.classId, 32);
            for (int i = 0; i < MAX_SLOTS; i++) {
                buf.writeUtf(m.skillIds[i] == null ? "" : m.skillIds[i], 96);
                buf.writeUtf(m.displayNames[i] == null ? "" : m.displayNames[i], 96);
                buf.writeUtf(m.iconItems[i] == null ? "" : m.iconItems[i], 96);
                buf.writeVarInt(m.targetModes[i]);
                buf.writeVarInt(m.cooldownRemain[i]);
                buf.writeVarInt(m.cooldownTotal[i]);
            }
        }
        public static S2CSyncSlotsPacket decode(FriendlyByteBuf buf) {
            String cls = buf.readUtf(32);
            String[] ids = new String[MAX_SLOTS];
            String[] names = new String[MAX_SLOTS];
            String[] icons = new String[MAX_SLOTS];
            int[] modes = new int[MAX_SLOTS];
            int[] rem = new int[MAX_SLOTS];
            int[] tot = new int[MAX_SLOTS];
            for (int i = 0; i < MAX_SLOTS; i++) {
                ids[i] = buf.readUtf(96);
                names[i] = buf.readUtf(96);
                icons[i] = buf.readUtf(96);
                modes[i] = buf.readVarInt();
                rem[i] = buf.readVarInt();
                tot[i] = buf.readVarInt();
            }
            return new S2CSyncSlotsPacket(cls, ids, names, icons, modes, rem, tot);
        }
    }

    public record C2SRequestTargetsPacket(int slot) {
        public static void encode(C2SRequestTargetsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.slot);
        }
        public static C2SRequestTargetsPacket decode(FriendlyByteBuf buf) {
            return new C2SRequestTargetsPacket(buf.readVarInt());
        }
    }

    public record S2CTargetListPacket(int slot, List<TargetEntry> entries) {
        public static void encode(S2CTargetListPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.slot);
            buf.writeVarInt(m.entries.size());
            for (TargetEntry e : m.entries) {
                buf.writeUUID(e.uuid());
                buf.writeUtf(e.name(), 64);
                buf.writeFloat(e.hpRatio());
                buf.writeVarInt(e.distanceBlocks());
                buf.writeBoolean(e.isSelf());
            }
        }
        public static S2CTargetListPacket decode(FriendlyByteBuf buf) {
            int slot = buf.readVarInt();
            int n = Math.min(64, Math.max(0, buf.readVarInt()));
            List<TargetEntry> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                list.add(new TargetEntry(
                    buf.readUUID(),
                    buf.readUtf(64),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean()
                ));
            }
            return new S2CTargetListPacket(slot, list);
        }
    }

    public record S2CSkillVfxPacket(
        String vfxId,
        double x, double y, double z,
        double tx, double ty, double tz,
        float radius,
        int durationTicks,
        int casterEntityId,
        int primaryTargetId,
        int[] extraEntityIds
    ) {
        public static void encode(S2CSkillVfxPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.vfxId == null ? "" : m.vfxId, 64);
            buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z);
            buf.writeDouble(m.tx); buf.writeDouble(m.ty); buf.writeDouble(m.tz);
            buf.writeFloat(m.radius);
            buf.writeVarInt(m.durationTicks);
            buf.writeVarInt(m.casterEntityId);
            buf.writeVarInt(m.primaryTargetId);
            int[] arr = m.extraEntityIds == null ? new int[0] : m.extraEntityIds;
            buf.writeVarInt(arr.length);
            for (int v : arr) buf.writeVarInt(v);
        }
        public static S2CSkillVfxPacket decode(FriendlyByteBuf buf) {
            String id = buf.readUtf(64);
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            double tx = buf.readDouble(), ty = buf.readDouble(), tz = buf.readDouble();
            float r = buf.readFloat();
            int dur = buf.readVarInt();
            int caster = buf.readVarInt();
            int primary = buf.readVarInt();
            int len = Math.min(128, Math.max(0, buf.readVarInt()));
            int[] extra = new int[len];
            for (int i = 0; i < len; i++) extra[i] = buf.readVarInt();
            return new S2CSkillVfxPacket(id, x, y, z, tx, ty, tz, r, dur, caster, primary, extra);
        }
    }

    public ClassSkillsMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClassSkillsConfig.CLIENT_SPEC);
        MinecraftForge.EVENT_BUS.register(this);

        NET.messageBuilder(C2SCastSlotPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SCastSlotPacket::encode)
            .decoder(C2SCastSlotPacket::decode)
            .consumerMainThread((m, ctx) -> handleCast(ctx.get().getSender(), m.slot(), m.targetUuid()))
            .add();

        NET.messageBuilder(S2CSyncSlotsPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSyncSlotsPacket::encode)
            .decoder(S2CSyncSlotsPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClassSkillsClient.handleSync(m)))
            .add();

        NET.messageBuilder(C2SRequestTargetsPacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SRequestTargetsPacket::encode)
            .decoder(C2SRequestTargetsPacket::decode)
            .consumerMainThread((m, ctx) -> handleRequestTargets(ctx.get().getSender(), m.slot()))
            .add();

        NET.messageBuilder(S2CTargetListPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CTargetListPacket::encode)
            .decoder(S2CTargetListPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClassSkillsClient.handleTargetList(m)))
            .add();

        NET.messageBuilder(S2CSkillVfxPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSkillVfxPacket::encode)
            .decoder(S2CSkillVfxPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                if (m.vfxId() != null && m.vfxId().startsWith("support_")) {
                    SupportVfxRenderer.onVfxPacket(m);
                } else {
                    ClassVfxRenderer.onVfxPacket(m);
                }
            }))
            .add();

        ClassSkillRegistry.get().ensureInitialized();
        SkillsAPI.registerSkillUnlockEvent(ClassSkillsMod::onSkillUnlock);
        SkillsAPI.registerSkillLockEvent(ClassSkillsMod::onSkillLock);
    }

    static String extractClassId(ResourceLocation categoryId) {
        if (categoryId == null || !"pvp_skills".equals(categoryId.getNamespace())) return null;
        String path = categoryId.getPath();
        return VALID_CLASSES.contains(path) ? path : null;
    }

    static String detectPlayerClass(ServerPlayer player) {
        if (player == null) return "";
        String active = TrainingSkillTrial.resolveActiveClass(player);
        return active == null ? "" : active;
    }

    static String[] readSlots(ServerPlayer player) {
        String[] slots = new String[] { "", "", "" };
        if (player == null) return slots;
        CompoundTag data = player.getPersistentData();
        if (data.contains(NBT_SLOTS_KEY, Tag.TAG_LIST)) {
            ListTag list = data.getList(NBT_SLOTS_KEY, Tag.TAG_STRING);
            for (int i = 0; i < MAX_SLOTS && i < list.size(); i++) {
                slots[i] = list.getString(i);
            }
        }
        return slots;
    }

    static void writeSlots(ServerPlayer player, String[] slots) {
        if (player == null) return;
        ListTag list = new ListTag();
        for (int i = 0; i < MAX_SLOTS; i++) {
            list.add(StringTag.valueOf(slots[i] == null ? "" : slots[i]));
        }
        player.getPersistentData().put(NBT_SLOTS_KEY, list);
    }

    static int countFilled(String[] slots) {
        int c = 0;
        for (String s : slots) {
            if (s != null && !s.isEmpty()) c++;
        }
        return c;
    }

    static void reconcileSlots(ServerPlayer player, String classId) {
        String[] slots = readSlots(player);
        if (classId == null || classId.isEmpty()) {
            writeSlots(player, new String[] { "", "", "" });
            return;
        }
        Category cat = SkillsAPI.getCategory(new ResourceLocation("pvp_skills", classId)).orElse(null);
        if (cat == null) return;

        boolean changed = false;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < MAX_SLOTS; i++) {
            String sid = slots[i];
            if (sid == null || sid.isEmpty()) continue;
            if (!ActiveSkillSpec.isActiveSkillNode(classId, sid) || seen.contains(sid)) {
                slots[i] = "";
                changed = true;
                continue;
            }
            Optional<Skill> sk = cat.getSkill(sid);
            if (sk.isEmpty() || sk.get().getState(player) != Skill.State.UNLOCKED) {
                slots[i] = "";
                changed = true;
                continue;
            }
            seen.add(sid);
        }

        List<Skill> unlockedActive = cat.streamUnlockedSkills(player)
            .filter(s -> ActiveSkillSpec.isActiveSkillNode(classId, s.getId()))
            .toList();
        for (Skill s : unlockedActive) {
            String sid = s.getId();
            if (seen.contains(sid)) continue;
            int emptyIdx = -1;
            for (int i = 0; i < MAX_SLOTS; i++) {
                if (slots[i] == null || slots[i].isEmpty()) {
                    emptyIdx = i;
                    break;
                }
            }
            if (emptyIdx >= 0) {
                slots[emptyIdx] = sid;
                seen.add(sid);
                changed = true;
            } else {
                forceRejectSkill(player, cat, classId, sid, false);
            }
        }

        if (changed) {
            writeSlots(player, slots);
        }
    }

    private static void forceRejectSkill(ServerPlayer player, Category cat, String classId, String skillId, boolean notify) {
        UUID uuid = player.getUUID();
        ActiveSkillSpec.Entry spec = ActiveSkillSpec.resolve(classId, skillId);
        REVERTING.add(uuid);
        try {
            cat.getSkill(skillId).ifPresent(sk -> sk.lock(player));
            player.removeTag(spec.tagName());
        } finally {
            REVERTING.remove(uuid);
        }

        if (player.server != null) {
            player.server.execute(() -> {
                if (player.hasDisconnected()) return;
                REVERTING.add(uuid);
                try {
                    cat.getSkill(skillId).ifPresent(sk -> {
                        if (sk.getState(player) == Skill.State.UNLOCKED) {
                            sk.lock(player);
                        }
                    });
                    player.removeTag(spec.tagName());
                } finally {
                    REVERTING.remove(uuid);
                }
                syncPlayer(player);
            });
        }

        if (notify) {
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.9f, 1.0f);
            player.sendSystemMessage(Component.literal("§c职业技能栏已满（3/3），无法继续加点新的主动技能！已退还技能点。"));
        }
    }

    private static void onSkillUnlock(ServerPlayer player, ResourceLocation categoryId, String skillId) {
        if (player == null || REVERTING.contains(player.getUUID()) || TrainingSkillTrial.isReentrant(player)) return;
        String classId = extractClassId(categoryId);
        if (classId == null) return;

        if (skillId.equals("root_" + classId)) {
            TrainingSkillTrial.beforeRootUnlock(player, classId);
            writeSlots(player, new String[] { "", "", "" });
            COOLDOWNS.remove(player.getUUID());
            if (player.server != null) {
                player.server.execute(() -> {
                    if (!player.hasDisconnected()) syncPlayer(player);
                });
            }
            return;
        }

        if (!ActiveSkillSpec.isActiveSkillNode(classId, skillId)) return;

        String currentClass = detectPlayerClass(player);
        if (!currentClass.isEmpty() && !currentClass.equals(classId)) return;

        Category cat = SkillsAPI.getCategory(categoryId).orElse(null);
        if (cat == null) return;

        reconcileSlots(player, classId);
        String[] slots = readSlots(player);

        for (int i = 0; i < MAX_SLOTS; i++) {
            if (skillId.equals(slots[i])) {
                syncPlayer(player);
                return;
            }
        }

        int emptyIdx = -1;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slots[i] == null || slots[i].isEmpty()) {
                emptyIdx = i;
                break;
            }
        }

        if (emptyIdx < 0) {
            forceRejectSkill(player, cat, classId, skillId, true);
            syncPlayer(player);
            return;
        }

        slots[emptyIdx] = skillId;
        writeSlots(player, slots);
        ActiveSkillSpec.Entry spec = ActiveSkillSpec.resolve(classId, skillId);
        int filled = countFilled(slots);
        player.sendSystemMessage(Component.literal(
            "§a已习得职业技能【" + spec.displayName() + "】，装配至技能栏 " + (emptyIdx + 1) + "（当前 " + filled + "/3）"
        ));
        syncPlayer(player);
    }

    private static void onSkillLock(ServerPlayer player, ResourceLocation categoryId, String skillId) {
        if (player == null || REVERTING.contains(player.getUUID()) || TrainingSkillTrial.isReentrant(player)) return;
        String classId = extractClassId(categoryId);
        if (classId == null) return;

        if (skillId.equals("root_" + classId)) {
            clearPlayerSlots(player);
            return;
        }

        if (!ActiveSkillSpec.isActiveSkillNode(classId, skillId)) return;

        String[] slots = readSlots(player);
        boolean removed = false;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (skillId.equals(slots[i])) {
                slots[i] = "";
                removed = true;
            }
        }
        if (removed) {
            writeSlots(player, slots);
            Map<String, long[]> cdMap = COOLDOWNS.get(player.getUUID());
            if (cdMap != null) cdMap.remove(skillId);
            syncPlayer(player);
        }
    }

    static void clearCooldowns(ServerPlayer player) {
        if (player != null) COOLDOWNS.remove(player.getUUID());
    }

    public static void clearPlayerSlots(ServerPlayer player) {
        if (player != null) OVERRIDES.remove(player.getUUID());
        if (player == null) return;
        writeSlots(player, new String[] { "", "", "" });
        COOLDOWNS.remove(player.getUUID());
        ClassSkillRegistry.get().clearPlayerStates(player);
        List<String> toRemove = new ArrayList<>();
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_active_skill_")) {
                toRemove.add(t);
            }
        }
        for (String t : toRemove) {
            player.removeTag(t);
        }
        syncPlayer(player);
    }

    /**
     * 按比例缩减指定玩家其他已冷却职业技能的剩余冷却时间（例如战士血怒处决击杀刷新 50% 冷却）。
     */
    public static void reduceOtherCooldowns(ServerPlayer player, String excludeSkillId, float ratio) {
        if (player == null || ratio <= 0f) return;
        Map<String, long[]> cdMap = COOLDOWNS.get(player.getUUID());
        if (cdMap == null || cdMap.isEmpty()) return;
        long now = player.serverLevel().getGameTime();
        for (Map.Entry<String, long[]> en : cdMap.entrySet()) {
            if (en.getKey().equals(excludeSkillId)) continue;
            long[] cd = en.getValue();
            long left = cd[0] - now;
            if (left > 0) {
                long nextLeft = Math.max(0L, Math.round(left * (1.0 - Math.min(1.0, ratio))));
                cd[0] = now + nextLeft;
            }
        }
        syncPlayer(player);
    }

    public static void syncPlayer(ServerPlayer player) {
        if (player == null || player.connection == null) return;
        var timed = OVERRIDES.get(player.getUUID());
        if (timed != null) {
            var override = timed.loadout();
            String[] ids = new String[MAX_SLOTS], names = new String[MAX_SLOTS], icons = new String[MAX_SLOTS];
            int[] remain = new int[MAX_SLOTS], total = new int[MAX_SLOTS];
            for (int i = 0; i < MAX_SLOTS; i++) {
                var slot = override.slots().get(i);
                ids[i] = slot.skillId();
                names[i] = slot.displayName();
                icons[i] = slot.iconItemId();
                remain[i] = (int) Math.max(0, slot.cooldownRemain() - (player.level().getGameTime() - timed.syncedAt()));
                total[i] = slot.cooldownTotal();
            }
            NET.send(PacketDistributor.PLAYER.with(() -> player), new S2CSyncSlotsPacket(
                override.overrideClassId(), ids, names, icons, new int[MAX_SLOTS], remain, total));
            return;
        }
        String classId = detectPlayerClass(player);
        String[] slots = classId.isEmpty() ? new String[] { "", "", "" } : readSlots(player);
        String[] names = new String[] { "", "", "" };
        String[] icons = new String[] { "", "", "" };
        int[] modes = new int[] { 0, 0, 0 };
        int[] rem = new int[] { 0, 0, 0 };
        int[] tot = new int[] { 0, 0, 0 };

        long now = player.serverLevel().getGameTime();
        Map<String, long[]> cdMap = COOLDOWNS.get(player.getUUID());

        for (int i = 0; i < MAX_SLOTS; i++) {
            String sid = slots[i] == null ? "" : slots[i];
            if (!sid.isEmpty() && !classId.isEmpty()) {
                ActiveSkillSpec.Entry spec = ActiveSkillSpec.resolve(classId, sid);
                names[i] = spec.displayName();
                icons[i] = spec.iconItemId();
                modes[i] = spec.targetMode().id;
                if (cdMap != null && cdMap.containsKey(sid)) {
                    long[] cd = cdMap.get(sid);
                    long left = cd[0] - now;
                    if (left > 0) {
                        rem[i] = (int) Math.min(Integer.MAX_VALUE, left);
                        tot[i] = (int) Math.max(1L, cd[1]);
                    } else {
                        cdMap.remove(sid);
                    }
                }
            }
        }

        NET.send(
            PacketDistributor.PLAYER.with(() -> player),
            new S2CSyncSlotsPacket(classId, slots, names, icons, modes, rem, tot)
        );
    }

    private static void handleRequestTargets(ServerPlayer player, int slot) {
        if (player == null || slot < 0 || slot >= MAX_SLOTS) return;
        if (isCastBlocked(player) || OVERRIDES.containsKey(player.getUUID())) return;
        String classId = detectPlayerClass(player);
        if (classId.isEmpty()) return;
        reconcileSlots(player, classId);
        String[] slots = readSlots(player);
        String sid = slots[slot];
        if (sid == null || sid.isEmpty()) return;

        ActiveSkillSpec.Entry spec = ActiveSkillSpec.resolve(classId, sid);
        if (spec.targetMode() == ActiveSkillSpec.TargetMode.INSTANT) return;

        boolean includeSelf = spec.targetMode() == ActiveSkillSpec.TargetMode.ALLY_OR_SELF;
        List<TargetEntry> list = PvpCombatUtil.collectEligibleTargets(player, includeSelf);
        NET.send(PacketDistributor.PLAYER.with(() -> player), new S2CTargetListPacket(slot, list));
    }

    private static boolean isCastBlocked(Player p) {
        if (!p.isAlive() || p.isSpectator() || p.isSleeping()) return true;
        var patch = EpicFightCapabilities.getEntityPatch(p, LivingEntityPatch.class);
        if (patch == null) return false;
        var s = patch.getEntityState();
        return s.hurt() || s.knockDown() || s.inaction();
    }

    /**
     * 读取玩家技能树授予的冷却缩减标签（pvp_cdr_<pct>），最高钳制为 35%。
     */
    private static float getCooldownReductionFraction(ServerPlayer player) {
        if (player == null) return 0f;
        int totalPct = 0;
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_cdr_")) {
                String rest = t.substring("pvp_cdr_".length());
                int underscore = rest.indexOf('_');
                String numStr = underscore >= 0 ? rest.substring(0, underscore) : rest;
                try {
                    int val = Integer.parseInt(numStr);
                    if (val > 0) totalPct += val;
                } catch (NumberFormatException ignored) {}
            }
        }
        return Math.min(0.35f, totalPct / 100.0f);
    }

    private static void handleCast(ServerPlayer player, int slot, UUID targetUuid) {
        if (player == null || slot < 0 || slot >= MAX_SLOTS) return;
        var timed = OVERRIDES.get(player.getUUID());
        if (timed != null) {
            if (isCastBlocked(player)) return;
            var override = timed.loadout();
            override.handler().cast(player, slot);
            return;
        }
        String classId = detectPlayerClass(player);
        if (classId.isEmpty()) return;

        reconcileSlots(player, classId);
        String[] slots = readSlots(player);
        String sid = slots[slot];
        if (sid == null || sid.isEmpty()) {
            player.displayClientMessage(Component.literal("§7职业技能栏 " + (slot + 1) + " 为空（请在 K 技能树下方加点学习主动技能）"), true);
            return;
        }

        if (isCastBlocked(player)) {
            player.displayClientMessage(Component.literal("§c当前处于受击或硬直状态，无法释放职业技能！"), true);
            return;
        }

        ActiveSkillSpec.Entry spec = ActiveSkillSpec.resolve(classId, sid);
        long now = player.serverLevel().getGameTime();
        Map<String, long[]> cdMap = COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
        long[] existing = cdMap.get(sid);
        if (existing != null && existing[0] > now) {
            double sec = (existing[0] - now) / 20.0;
            player.displayClientMessage(Component.literal(String.format("§e【%s】冷却中（剩余 %.1fs）", spec.displayName(), sec)), true);
            syncPlayer(player);
            return;
        }

        ClassSkillCastEvent castEvent = new ClassSkillCastEvent(player, slot, classId, sid, spec.defaultCooldownTicks());
        if (MinecraftForge.EVENT_BUS.post(castEvent)) {
            return;
        }

        if (!castEvent.isHandled()) {
            if (ClassSkillRegistry.get().find(sid) != null) {
                boolean ok = ClassSkillRegistry.get().tryExecute(player, sid, targetUuid);
                if (!ok) {
                    syncPlayer(player);
                    return;
                }
            } else {
                // 未注册自定义实现的兜底测试效果
                ServerLevel level = player.serverLevel();
                for (int i = 0; i < 16; i++) {
                    double ang = i * Math.PI * 2.0 / 16.0;
                    double rx = Math.cos(ang) * 0.9;
                    double rz = Math.sin(ang) * 0.9;
                    level.sendParticles(spec.particle(), player.getX() + rx, player.getY() + 0.9, player.getZ() + rz, 1, 0.05, 0.05, 0.05, 0.04);
                }
                level.playSound(null, player.blockPosition(), spec.sound(), SoundSource.PLAYERS, 0.95f, 1.05f);
                double cdSec = castEvent.getCooldownTicks() / 20.0;
                player.displayClientMessage(Component.literal(
                    String.format("§b[释放] 技能栏 %d · %s（冷却 %.1fs）", slot + 1, spec.displayName(), cdSec)
                ), true);
            }
        }

        int cdTicks = castEvent.getCooldownTicks();
        if (cdTicks > 0) {
            float cdr = getCooldownReductionFraction(player);
            int finalCd = Math.max(20, Math.round(cdTicks * (1.0f - cdr)));
            cdMap.put(sid, new long[] { now + finalCd, finalCd });
        }
        syncPlayer(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCommandHighest(CommandEvent e) {
        TrainingSkillTrial.onCommandHighest(e);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCommandLowest(CommandEvent e) {
        TrainingSkillTrial.onCommandLowest(e);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRegisterCommands(RegisterCommandsEvent e) {
        TrainingSkillTrial.registerFallbackCommand(e);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TrainingSkillTrial.onLogin(p);
            String cls = detectPlayerClass(p);
            reconcileSlots(p, cls);
            syncPlayer(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TrainingSkillTrial.onChangeDim(p);
            syncPlayer(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingHurt(LivingHurtEvent e) {
        ClassSkillRegistry.get().onLivingHurt(e);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingDamage(LivingDamageEvent e) {
        ClassSkillRegistry.get().onLivingDamage(e);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerDeath(LivingDeathEvent e) {
        ClassSkillRegistry.get().onLivingDeath(e);
        if (e.getEntity() instanceof ServerPlayer p) {
            if (!e.isCanceled()) {
                TrainingSkillTrial.onDeath(p);
            }
            // 死亡不清零职业与技能栏，仅清理临时战斗 Buff/定身/护盾状态
            ClassSkillRegistry.get().clearPlayerStates(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerClone(PlayerEvent.Clone e) {
        if (e.getOriginal() instanceof ServerPlayer oldPlayer && e.getEntity() instanceof ServerPlayer newPlayer) {
            TrainingSkillTrial.onClone(oldPlayer, newPlayer);
            CompoundTag oldData = oldPlayer.getPersistentData();
            if (oldData.contains(NBT_SLOTS_KEY, Tag.TAG_LIST)) {
                newPlayer.getPersistentData().put(NBT_SLOTS_KEY, oldData.getList(NBT_SLOTS_KEY, Tag.TAG_STRING).copy());
            }
            if (oldData.contains("pvp_skill_reset_epoch")) {
                newPlayer.getPersistentData().putInt("pvp_skill_reset_epoch", oldData.getInt("pvp_skill_reset_epoch"));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TrainingSkillTrial.onRespawn(p);
            ClassSkillRegistry.get().clearPlayerStates(p);
            String cls = detectPlayerClass(p);
            reconcileSlots(p, cls);
            syncPlayer(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        OVERRIDES.remove(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer p) {
            TrainingSkillTrial.onLogout(p);
            ClassSkillRegistry.get().clearPlayerStates(p);
        }
        COOLDOWNS.remove(e.getEntity().getUUID());
        REVERTING.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ClassSkillRegistry.get().tickAll(e.getServer());
        if (e.getServer().getTickCount() % 20 != 0) return;
        TrainingSkillTrial.onServerTick(e.getServer());
        long now = e.getServer().overworld().getGameTime();
        COOLDOWNS.values().forEach(m -> m.entrySet().removeIf(en -> en.getValue()[0] <= now));
    }
}
