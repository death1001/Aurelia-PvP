package pvp.classskills;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.api.SkillsAPI;
import pvp.classskills.core.ClassSkillRegistry;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative training-ground class-trial skill point controller and snapshot restorer.
 * Fixes:
 * 1) Stale pvp_class_* tags / partial root unlocks hiding Mage (or other classes) when acquiring
 *    trial points before choosing a class.
 * 2) Exact trial point math (no inflation from pre-existing crystal/command points).
 * 3) Exact atomic snapshot & restoration of pre-trial class/skills/points/tags/slots on
 *    leave, death, disconnect, relog (including unclean crash relog), or match start.
 */
public final class TrainingSkillTrial {
    private TrainingSkillTrial() {}

    static final ResourceLocation TRAINING_DIM = new ResourceLocation("aurelia", "training_ground");
    static final String SNAPSHOT_KEY = "AureliaClassTrialSnapshot_v1";
    static final String TRAINING_DIRTY_KEY = "TrainingSkillsDirtyV1";
    static final ResourceLocation TRAINING_POINT_SOURCE = new ResourceLocation("aurelia_training", "practice");
    static final ResourceLocation STARTING_POINT_SOURCE = new ResourceLocation("puffish_skills", "starting");
    static final int MAX_POINTS = 60;

    static final List<String> ALL_CLASSES = List.of("warrior", "mage", "archer", "support");
    static final Map<String, String> CLASS_DISPLAY = Map.of(
        "warrior", "战士",
        "mage", "法师",
        "archer", "弓箭手",
        "support", "辅助"
    );

    private static final List<ResourceLocation> STANDARD_POINT_SOURCES = List.of(
        STARTING_POINT_SOURCE,
        new ResourceLocation("puffish_skills", "commands"),
        new ResourceLocation("puffish_skills", "experience"),
        new ResourceLocation("puffish_skills", "exchange"),
        new ResourceLocation("puffish_skills", "legacy"),
        TRAINING_POINT_SOURCE
    );

    private static final Set<String> QINGGONG_TAGS = Set.of(
        "pvp_parabolic_jump",
        "pvp_parabolic_jump_plus",
        "pvp_triple_jump",
        "pvp_no_fall_damage"
    );

    private static final Set<UUID> REENTRANT = new HashSet<>();
    private static final Set<UUID> EXITING_FOR_SKILLS = new HashSet<>();

    /** The trial's skill snapshot is outer state: unwind the hero's equipment/class
     * state first. A failed roll-back must never erase the trial snapshot or class tree. */
    private static boolean prepareHeroExit(ServerPlayer player) {
        if (player == null || player.server == null || !player.server.isSameThread()
                || isReentrant(player) || !EXITING_FOR_SKILLS.add(player.getUUID())) return false;
        try {
            if (player.getPersistentData().contains("eclipseking:trial_v1")) {
                // This explicitly refuses live raid Kings and preserves unresolved journals.
                Object result = Class.forName("pvp.eclipseking.Transformation")
                        .getMethod("finishTrainingTrial", ServerPlayer.class).invoke(null, player);
                if (!Boolean.TRUE.equals(result)) return false;
            }
            return ClassSkillsAPI.exitHeroForms(player) && ClassSkillsAPI.activeForm(player).isEmpty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            com.mojang.logging.LogUtils.getLogger().error("Training skill reset: hero rollback failed", e);
            return false;
        } finally {
            EXITING_FOR_SKILLS.remove(player.getUUID());
        }
    }

    private static boolean prepareCommand(ServerPlayer player) {
        if (prepareHeroExit(player)) return true;
        player.sendSystemMessage(Component.literal("§c变身尚未安全解除，未修改职业技能。"));
        return false;
    }

    static boolean isReentrant(ServerPlayer player) {
        return player != null && REENTRANT.contains(player.getUUID());
    }

    static boolean inTrainingDim(ServerPlayer player) {
        return player != null && TRAINING_DIM.equals(player.level().dimension().location());
    }

    static boolean isMatchActive(ServerPlayer player) {
        if (player == null) return false;
        Scoreboard board = player.getScoreboard();
        Objective obj = board.getObjective("alba");
        if (obj == null || !board.hasPlayerScore("#state", obj)) return false;
        return board.getOrCreatePlayerScore("#state", obj).getScore() != 0;
    }

    static boolean canTrial(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && inTrainingDim(player) && !isMatchActive(player);
    }

    static CompoundTag persisted(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean hasSnapshot(ServerPlayer player) {
        if (player == null) return false;
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return false;
        return root.getCompound(Player.PERSISTED_NBT_TAG).contains(SNAPSHOT_KEY, Tag.TAG_COMPOUND);
    }

    static Optional<Category> category(String classId) {
        return SkillsAPI.getCategory(new ResourceLocation("pvp_skills", classId));
    }

    static boolean isRootUnlocked(ServerPlayer player, String classId) {
        if (player == null || classId == null) return false;
        Optional<Category> opt = category(classId);
        if (opt.isEmpty()) return false;
        Optional<Skill> root = opt.get().getSkill("root_" + classId);
        return root.isPresent() && root.get().getState(player) == Skill.State.UNLOCKED;
    }

    /**
     * Authoritative class check based on unlocked root skill nodes (never trusts orphaned tags alone).
     */
    static String resolveActiveClass(ServerPlayer player) {
        if (player == null) return null;
        for (String cls : ALL_CLASSES) {
            if (player.getTags().contains("pvp_class_" + cls) && isRootUnlocked(player, cls)) {
                return cls;
            }
        }
        for (String cls : ALL_CLASSES) {
            if (isRootUnlocked(player, cls)) {
                return cls;
            }
        }
        return null;
    }

    static boolean isPvpSkillTag(String tag) {
        return tag.startsWith("pvp_class_")
            || tag.startsWith("pvp_dmg_")
            || tag.startsWith("pvp_skill_")
            || tag.startsWith("pvp_active_skill_")
            || tag.startsWith("pvp_cdr_")
            || tag.startsWith("pvp_mech_")
            || tag.startsWith("pvp_keystone_")
            || QINGGONG_TAGS.contains(tag);
    }

    private static void stripAllPvpTags(ServerPlayer player) {
        List<String> toRemove = new ArrayList<>();
        for (String t : player.getTags()) {
            if (isPvpSkillTag(t)) {
                toRemove.add(t);
            }
        }
        for (String t : toRemove) {
            player.removeTag(t);
        }
    }

    private static void stripClassTags(ServerPlayer player) {
        List<String> toRemove = new ArrayList<>();
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_class_")) {
                toRemove.add(t);
            }
        }
        for (String t : toRemove) {
            player.removeTag(t);
        }
    }

    private static void enforceSingleClassTag(ServerPlayer player, String activeClass) {
        String keep = "pvp_class_" + activeClass;
        List<String> toRemove = new ArrayList<>();
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_class_") && !t.equals(keep)) {
                toRemove.add(t);
            }
        }
        for (String t : toRemove) {
            player.removeTag(t);
        }
        if (!player.getTags().contains(keep)) {
            player.addTag(keep);
        }
    }

    private static void zeroAllPoints(ServerPlayer player, Category cat) {
        Set<ResourceLocation> sources = new LinkedHashSet<>();
        cat.streamPointsSources(player).forEach(sources::add);
        sources.addAll(STANDARD_POINT_SOURCES);
        for (ResourceLocation src : sources) {
            cat.setPointsSilently(player, src, 0);
        }
        if (cat.getExtraPoints(player) != 0) {
            cat.setExtraPoints(player, 0);
        }
    }

    private static void lockOtherCategories(ServerPlayer player, String activeClass) {
        for (String cls : ALL_CLASSES) {
            if (cls.equals(activeClass)) continue;
            category(cls).ifPresent(cat -> {
                zeroAllPoints(player, cat);
                cat.resetSkills(player);
                cat.lock(player);
            });
        }
    }

    private static void syncPlayerStatsSafe(ServerPlayer player) {
        if (player == null) return;
        try {
            Class<?> api = Class.forName("pvp.playerstats.PlayerStatsAPI");
            Method m = api.getMethod("syncToClient", ServerPlayer.class);
            m.invoke(null, player);
        } catch (Throwable ignored) {}
    }

    private static void clearKubeJsCache(ServerPlayer player) {
        if (player == null || player.server == null) return;
        if (player.server.getCommands().getDispatcher().getRoot().getChild("trainskills") == null) return;
        try {
            player.server.getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                "trainskills clearcd"
            );
        } catch (Throwable ignored) {}
    }

    private static void syncAll(ServerPlayer player) {
        ClassSkillsMod.syncPlayer(player);
        syncPlayerStatsSafe(player);
    }

    private static int readServerEpoch(MinecraftServer server) {
        if (server == null) return 0;
        try {
            return server.overworld().getServer().getWorldData().overworldData() != null
                ? readKubeJsServerEpoch(server)
                : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static int readKubeJsServerEpoch(MinecraftServer server) {
        try {
            // KubeJS stores server.persistentData on Overworld/ServerPersistentData via server.getPersistentData()
            Method m = server.getClass().getMethod("kjs$getPersistentData");
            Object res = m.invoke(server);
            if (res instanceof CompoundTag tag) {
                return tag.getInt("pvp_skill_reset_epoch");
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    static void ensureSnapshot(ServerPlayer player) {
        if (player == null) return;
        CompoundTag pData = persisted(player);
        pData.putBoolean(TRAINING_DIRTY_KEY, true);
        if (pData.contains(SNAPSHOT_KEY, Tag.TAG_COMPOUND)) {
            CompoundTag existing = pData.getCompound(SNAPSHOT_KEY);
            if (existing.hasUUID("owner") && player.getUUID().equals(existing.getUUID("owner"))) {
                return;
            }
        }

        CompoundTag snap = new CompoundTag();
        snap.putUUID("owner", player.getUUID());
        CompoundTag puffish = new CompoundTag();
        SkillsAPI.exportPlayerData(player, puffish);
        snap.put("puffish", puffish);

        String verifiedClass = resolveActiveClass(player);
        ListTag tags = new ListTag();
        for (String t : player.getTags()) {
            if (!isPvpSkillTag(t)) continue;
            if (t.startsWith("pvp_class_") && (verifiedClass == null || !t.equals("pvp_class_" + verifiedClass))) {
                continue; // Never snapshot stale/orphaned pvp_class_* tags without an unlocked root node.
            }
            tags.add(StringTag.valueOf(t));
        }
        snap.put("tags", tags);

        String[] slots = ClassSkillsMod.readSlots(player);
        ListTag slotList = new ListTag();
        for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
            slotList.add(StringTag.valueOf(slots[i] == null ? "" : slots[i]));
        }
        snap.put("slots", slotList);
        snap.putInt("playerEpoch", player.getPersistentData().getInt("pvp_skill_reset_epoch"));
        snap.putInt("serverEpoch", readServerEpoch(player.server));

        pData.put(SNAPSHOT_KEY, snap);
    }

    public static void discardSnapshot(ServerPlayer player) {
        if (player == null) return;
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return;
        CompoundTag pData = root.getCompound(Player.PERSISTED_NBT_TAG);
        pData.remove(SNAPSHOT_KEY);
        pData.remove(TRAINING_DIRTY_KEY);
    }

    public static boolean restore(ServerPlayer player, boolean silent) {
        if (player == null || player.connection == null || isReentrant(player)
                || EXITING_FOR_SKILLS.contains(player.getUUID())) return false;
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return false;
        CompoundTag pData = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!pData.contains(SNAPSHOT_KEY, Tag.TAG_COMPOUND)) return false;

        CompoundTag snap = pData.getCompound(SNAPSHOT_KEY);
        if (!snap.hasUUID("owner") || !player.getUUID().equals(snap.getUUID("owner"))) {
            pData.remove(SNAPSHOT_KEY);
            pData.remove(TRAINING_DIRTY_KEY);
            return false;
        }

        int serverEpoch = readServerEpoch(player.server);
        if (serverEpoch > 0 && snap.contains("serverEpoch") && serverEpoch > snap.getInt("serverEpoch")) {
            pData.remove(SNAPSHOT_KEY);
            pData.remove(TRAINING_DIRTY_KEY);
            return false;
        }
        int curPlayerEpoch = player.getPersistentData().getInt("pvp_skill_reset_epoch");
        if (curPlayerEpoch > snap.getInt("playerEpoch")) {
            pData.remove(SNAPSHOT_KEY);
            pData.remove(TRAINING_DIRTY_KEY);
            return false;
        }

        if (!prepareHeroExit(player)) return false;
        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return false;
        try {
            stripAllPvpTags(player);
            CompoundTag puffish = snap.getCompound("puffish").copy();
            SkillsAPI.importPlayerData(player, puffish);

            String restoredClass = resolveActiveClass(player);
            ListTag savedTags = snap.getList("tags", Tag.TAG_STRING);
            for (int i = 0; i < savedTags.size(); i++) {
                String t = savedTags.getString(i);
                if (t.isEmpty()) continue;
                if (t.startsWith("pvp_class_") && (restoredClass == null || !t.equals("pvp_class_" + restoredClass))) {
                    continue;
                }
                player.addTag(t);
            }
            if (restoredClass != null) {
                enforceSingleClassTag(player, restoredClass);
            }

            String[] savedSlots = new String[] { "", "", "" };
            ListTag slotList = snap.getList("slots", Tag.TAG_STRING);
            for (int i = 0; i < ClassSkillsMod.MAX_SLOTS && i < slotList.size(); i++) {
                savedSlots[i] = slotList.getString(i);
            }
            ClassSkillsMod.writeSlots(player, savedSlots);

            pData.remove(SNAPSHOT_KEY);
            pData.remove(TRAINING_DIRTY_KEY);

            ClassSkillsMod.clearCooldowns(player);
            ClassSkillRegistry.get().clearPlayerStates(player);
            String cls = ClassSkillsMod.detectPlayerClass(player);
            ClassSkillsMod.reconcileSlots(player, cls);
            syncAll(player);
        } finally {
            REENTRANT.remove(uuid);
        }

        clearKubeJsCache(player);
        if (!silent) {
            player.sendSystemMessage(Component.literal("§a已还原试用前的职业与技能树状态。"));
        }
        return true;
    }

    private static void stripPracticePointsOnly(ServerPlayer player) {
        if (player == null) return;
        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return;
        try {
            for (String cls : ALL_CLASSES) {
                category(cls).ifPresent(cat -> {
                    if (cat.getPoints(player, TRAINING_POINT_SOURCE) != 0) {
                        cat.setPointsSilently(player, TRAINING_POINT_SOURCE, 0);
                    }
                });
            }
            CompoundTag root = player.getPersistentData();
            if (root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
                root.getCompound(Player.PERSISTED_NBT_TAG).remove(TRAINING_DIRTY_KEY);
            }
            ClassSkillsMod.clearCooldowns(player);
            syncAll(player);
        } finally {
            REENTRANT.remove(uuid);
        }
    }

    static int executeReset(ServerPlayer player, boolean silent) {
        if (player == null) return 0;
        if (silent) {
            if (!prepareCommand(player)) return 0;
            if (!restore(player, true)) {
                // Pending/failed recovery is not permission to discard trial data.
                if (hasSnapshot(player)) return 0;
                stripPracticePointsOnly(player);
            }
            return 1;
        }
        if (!canTrial(player)) {
            player.sendSystemMessage(Component.literal("§e仅可在候场演武场内重置训练技能树。"));
            return 0;
        }
        if (!prepareCommand(player)) return 0;
        ensureSnapshot(player);
        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return 0;
        try {
            stripAllPvpTags(player);
            for (String cls : ALL_CLASSES) {
                category(cls).ifPresent(cat -> {
                    cat.resetSkills(player);
                    cat.erase(player);
                    cat.unlock(player);
                    zeroAllPoints(player, cat);
                    cat.setPointsSilently(player, STARTING_POINT_SOURCE, 1);
                });
            }
            ClassSkillsMod.clearPlayerSlots(player);
            syncAll(player);
        } finally {
            REENTRANT.remove(uuid);
        }
        clearKubeJsCache(player);
        player.sendSystemMessage(Component.literal("§a已重置职业与全部技能树（恢复无职业 1 点初始转职点），可按 §bK§a 键重新选职加点。"));
        return 1;
    }

    static int executeAdd(ServerPlayer player, int rawAmount) {
        if (player == null) return 0;
        if (!canTrial(player)) {
            player.sendSystemMessage(Component.literal("§e仅可在候场演武场内获取训练技能点。"));
            return 0;
        }
        int amount = Math.max(1, Math.min(MAX_POINTS, rawAmount));
        if (!prepareCommand(player)) return 0;
        ensureSnapshot(player);

        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return 0;
        int appliedDelta;
        int finalLeft;
        int finalTotal;
        try {
            String active = resolveActiveClass(player);
            if (active != null) {
                Category cat = category(active).orElse(null);
                if (cat == null) return 0;
                enforceSingleClassTag(player, active);
                if (!cat.isUnlocked(player)) cat.unlock(player);
                lockOtherCategories(player, active);

                int curTotal = Math.max(0, cat.getPointsTotal(player));
                appliedDelta = Math.max(0, Math.min(amount, MAX_POINTS - curTotal));
                if (appliedDelta > 0) {
                    cat.addPointsSilently(player, TRAINING_POINT_SOURCE, appliedDelta);
                }
                finalLeft = cat.getPointsLeft(player);
                finalTotal = cat.getPointsTotal(player);
            } else {
                // Cleanse stale class/skill tags so picking any of the 4 classes later cannot be falsely rejected.
                stripAllPvpTags(player);
                ClassSkillsMod.clearPlayerSlots(player);

                int baseTotal = 1;
                boolean anyCat = false;
                for (String cls : ALL_CLASSES) {
                    Optional<Category> opt = category(cls);
                    if (opt.isEmpty()) continue;
                    anyCat = true;
                    baseTotal = Math.max(baseTotal, opt.get().getPointsTotal(player));
                }
                if (!anyCat) return 0;

                int targetTotal = Math.min(MAX_POINTS, baseTotal + amount);
                appliedDelta = Math.max(0, targetTotal - baseTotal);

                for (String cls : ALL_CLASSES) {
                    category(cls).ifPresent(cat -> {
                        if (!cat.isUnlocked(player)) cat.unlock(player);
                        if (cat.streamUnlockedSkills(player).findAny().isPresent()) {
                            cat.resetSkills(player);
                        }
                        zeroAllPoints(player, cat);
                        cat.setPointsSilently(player, STARTING_POINT_SOURCE, 1);
                        if (targetTotal > 1) {
                            cat.setPointsSilently(player, TRAINING_POINT_SOURCE, targetTotal - 1);
                        }
                    });
                }
                finalLeft = targetTotal;
                finalTotal = targetTotal;
            }
            syncAll(player);
        } finally {
            REENTRANT.remove(uuid);
        }

        clearKubeJsCache(player);
        if (appliedDelta <= 0) {
            player.sendSystemMessage(Component.literal("§e训练技能点已达上限（" + MAX_POINTS + " 点）。"));
        } else {
            player.sendSystemMessage(Component.literal(
                "§a已增加 §e" + appliedDelta + "§a 点训练技能点（当前剩余 §e" + finalLeft + "§a / 总计 §e" + finalTotal + "§a 点），按 §bK§a 键自由加点！"
            ));
        }
        return 1;
    }

    static int executeSet(ServerPlayer player, int rawTotal) {
        if (player == null) return 0;
        if (!canTrial(player)) {
            player.sendSystemMessage(Component.literal("§e仅可在候场演武场内设置训练技能点。"));
            return 0;
        }
        int total = Math.max(1, Math.min(MAX_POINTS, rawTotal));
        if (!prepareCommand(player)) return 0;
        ensureSnapshot(player);

        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return 0;
        int finalLeft;
        try {
            String active = resolveActiveClass(player);
            if (active != null) {
                Category cat = category(active).orElse(null);
                if (cat == null) return 0;
                int spent = cat.getSpentPoints(player);
                if (spent > total) {
                    String display = CLASS_DISPLAY.getOrDefault(active, active);
                    player.sendSystemMessage(Component.literal(
                        "§e当前【" + display + "】已分配 §f" + spent + "§e 点，超过目标档位 §f" + total + "§e 点；请先点击「重置技能树洗点」再切换。"
                    ));
                    return 0;
                }
                enforceSingleClassTag(player, active);
                if (!cat.isUnlocked(player)) cat.unlock(player);
                lockOtherCategories(player, active);

                zeroAllPoints(player, cat);
                cat.setPointsSilently(player, STARTING_POINT_SOURCE, 1);
                if (total > 1) {
                    cat.setPointsSilently(player, TRAINING_POINT_SOURCE, total - 1);
                }
                finalLeft = cat.getPointsLeft(player);
            } else {
                // Cleanse stale class/skill tags so picking any of the 4 classes later cannot be falsely rejected.
                stripAllPvpTags(player);
                ClassSkillsMod.clearPlayerSlots(player);

                boolean anyCat = false;
                for (String cls : ALL_CLASSES) {
                    Optional<Category> opt = category(cls);
                    if (opt.isEmpty()) continue;
                    anyCat = true;
                    Category cat = opt.get();
                    if (!cat.isUnlocked(player)) cat.unlock(player);
                    if (cat.streamUnlockedSkills(player).findAny().isPresent()) {
                        cat.resetSkills(player);
                    }
                    zeroAllPoints(player, cat);
                    cat.setPointsSilently(player, STARTING_POINT_SOURCE, 1);
                    if (total > 1) {
                        cat.setPointsSilently(player, TRAINING_POINT_SOURCE, total - 1);
                    }
                }
                if (!anyCat) return 0;
                finalLeft = total;
            }
            syncAll(player);
        } finally {
            REENTRANT.remove(uuid);
        }

        clearKubeJsCache(player);
        player.sendSystemMessage(Component.literal(
            "§a已将训练技能点设为 §e" + total + "§a 点档（当前剩余 §e" + finalLeft + "§a 点），按 §bK§a 键自由加点！"
        ));
        return 1;
    }

    /**
     * Redirects parsed /trainskills add|set|reset to Java; lets /trainskills clearcd pass through.
     */
    static void onCommandHighest(CommandEvent event) {
        if (event.isCanceled()) return;
        String raw = event.getParseResults().getReader().getString();
        if (raw == null) return;
        String trimmed = raw.trim();
        if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();
        if (trimmed.isEmpty()) return;

        String[] parts = trimmed.split("\\s+");
        if (parts.length < 2 || !"trainskills".equals(parts[0])) return;

        String sub = parts[1];
        if ("clearcd".equals(sub)) return;
        if (!"reset".equals(sub) && !"add".equals(sub) && !"set".equals(sub)) return;

        CommandSourceStack src = event.getParseResults().getContext().getSource();
        if (!src.hasPermission(2)) return;
        if (!(src.getEntity() instanceof ServerPlayer player)) return;

        // Replace the resolved leaf rather than execute eagerly and cancel the Forge
        // event: Forge reports 1 for a canceled command, even when reset failed.
        // Both KubeJS and fallback registrations use this authoritative Java path.
        var parsed = event.getParseResults();
        if (parsed.getReader().canRead() || !parsed.getExceptions().isEmpty()) return;
        var leaf = parsed.getContext().getLastChild();
        if (leaf.getCommand() == null) return;
        if ("reset".equals(sub)) {
            boolean silent = parts.length == 3 && "silent".equals(parts[2]);
            if (parts.length != 2 && !silent) return;
            leaf.withCommand(ctx -> executeReset(ctx.getSource().getPlayerOrException(), silent));
            return;
        }
        if (parts.length != 3) return;
        int value;
        try {
            value = Integer.parseInt(parts[2]);
        } catch (NumberFormatException ignored) {
            return;
        }
        if ("add".equals(sub)) {
            leaf.withCommand(ctx -> executeAdd(ctx.getSource().getPlayerOrException(), value));
        } else {
            leaf.withCommand(ctx -> executeSet(ctx.getSource().getPlayerOrException(), value));
        }
    }

    /**
     * Observes /resetskills and /resetskillsall (without canceling) so obsolete trial snapshots
     * cannot undo an authoritative admin/match-end reset.
     */
    static void onCommandLowest(CommandEvent event) {
        if (event.isCanceled()) return;
        String raw = event.getParseResults().getReader().getString();
        if (raw == null) return;
        String trimmed = raw.trim();
        if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();
        if (trimmed.isEmpty()) return;

        String[] parts = trimmed.split("\\s+");
        CommandSourceStack src = event.getParseResults().getContext().getSource();
        if (!src.hasPermission(2)) return;

        if ("resetskillsall".equals(parts[0])) {
            MinecraftServer server = src.getServer();
            if (server != null) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    discardSnapshot(p);
                }
            }
        } else if ("resetskills".equals(parts[0])) {
            if (parts.length == 1 && src.getEntity() instanceof ServerPlayer self) {
                discardSnapshot(self);
            } else if (parts.length >= 2 && src.getServer() != null) {
                String targetArg = parts[1];
                if (targetArg.startsWith("@")) {
                    for (ServerPlayer p : src.getServer().getPlayerList().getPlayers()) {
                        discardSnapshot(p);
                    }
                } else {
                    ServerPlayer target = src.getServer().getPlayerList().getPlayerByName(targetArg);
                    if (target != null) discardSnapshot(target);
                }
            }
        }
    }

    /**
     * Registers fallback /trainskills command only when KubeJS did not register it (e.g. standalone QA).
     */
    static void registerFallbackCommand(RegisterCommandsEvent event) {
        if (event.getDispatcher().getRoot().getChild("trainskills") != null) return;
        event.getDispatcher().register(
            Commands.literal("trainskills")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("reset")
                    .executes(ctx -> executeReset(ctx.getSource().getPlayerOrException(), false))
                    .then(Commands.literal("silent")
                        .executes(ctx -> executeReset(ctx.getSource().getPlayerOrException(), true))))
                .then(Commands.literal("add")
                    .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX_POINTS))
                        .executes(ctx -> executeAdd(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "amount")))))
                .then(Commands.literal("set")
                    .then(Commands.argument("total", IntegerArgumentType.integer(1, MAX_POINTS))
                        .executes(ctx -> executeSet(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "total")))))
                .then(Commands.literal("clearcd")
                    .executes(ctx -> {
                        ServerPlayer p = ctx.getSource().getPlayerOrException();
                        ClassSkillsMod.clearCooldowns(p);
                        ClassSkillRegistry.get().clearPlayerStates(p);
                        return 1;
                    }))
        );
    }

    /**
     * Guards against stale pvp_class_* tags when a genuinely unclassed player unlocks a class root node.
     */
    static void beforeRootUnlock(ServerPlayer player, String classId) {
        if (player == null || classId == null || isReentrant(player)) return;
        for (String other : ALL_CLASSES) {
            if (!other.equals(classId) && isRootUnlocked(player, other)) {
                return; // Legitimate cross-class rejection; another class root is truly unlocked.
            }
        }
        // No other class root is unlocked: remove any stale pvp_class_* tags so KubeJS sees clean selection.
        stripClassTags(player);
    }

    /**
     * Removes orphaned pvp_class_* tags when no class root node is actually unlocked.
     */
    static void sanitizeOrphanedTags(ServerPlayer player) {
        if (player == null || isReentrant(player) || EXITING_FOR_SKILLS.contains(player.getUUID())) return;
        if (!ClassSkillsAPI.activeForm(player).isEmpty() || resolveActiveClass(player) != null) return;
        boolean hadClassTag = false;
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_class_")) {
                hadClassTag = true;
                break;
            }
        }
        if (!hadClassTag) return;
        UUID uuid = player.getUUID();
        if (!REENTRANT.add(uuid)) return;
        try {
            stripClassTags(player);
            for (String cls : ALL_CLASSES) {
                category(cls).ifPresent(cat -> {
                    if (!cat.isUnlocked(player)) cat.unlock(player);
                    if (cat.getSpentPoints(player) == 0 && cat.getPointsLeft(player) < 1) {
                        cat.setPointsSilently(player, STARTING_POINT_SOURCE, 1);
                    }
                });
            }
        } finally {
            REENTRANT.remove(uuid);
        }
    }

    static void onLogin(ServerPlayer player) {
        if (player == null) return;
        // Always restore leftover trial snapshot on login (covers unclean crash/disconnect even inside training_ground).
        if (!restore(player, true)) {
            if (hasSnapshot(player)) return;
            sanitizeOrphanedTags(player);
        }
        if (!ClassSkillsAPI.activeForm(player).isEmpty()) return;
        String active = resolveActiveClass(player);
        if (active != null) {
            enforceSingleClassTag(player, active);
        }
    }

    static void onLogout(ServerPlayer player) {
        if (player == null) return;
        restore(player, true);
    }

    static void onChangeDim(ServerPlayer player) {
        if (player == null) return;
        if (!inTrainingDim(player)) {
            restore(player, true);
        } else {
            sanitizeOrphanedTags(player);
        }
    }

    static void onDeath(ServerPlayer player) {
        if (player == null) return;
        restore(player, true);
    }

    static void onClone(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        if (oldPlayer == null || newPlayer == null) return;
        CompoundTag oldRoot = oldPlayer.getPersistentData();
        if (oldRoot.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag oldPersisted = oldRoot.getCompound(Player.PERSISTED_NBT_TAG);
            CompoundTag newPersisted = persisted(newPlayer);
            if (oldPersisted.contains(SNAPSHOT_KEY, Tag.TAG_COMPOUND)) {
                newPersisted.put(SNAPSHOT_KEY, oldPersisted.getCompound(SNAPSHOT_KEY).copy());
            } else {
                newPersisted.remove(SNAPSHOT_KEY);
            }
            if (oldPersisted.getBoolean(TRAINING_DIRTY_KEY)) {
                newPersisted.putBoolean(TRAINING_DIRTY_KEY, true);
            } else {
                newPersisted.remove(TRAINING_DIRTY_KEY);
            }
        }
    }

    static void onRespawn(ServerPlayer player) {
        if (player == null) return;
        if (!restore(player, true) && !hasSnapshot(player)) {
            sanitizeOrphanedTags(player);
        }
    }

    static void onServerTick(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!hasSnapshot(p)) continue;
            if (!inTrainingDim(p) || isMatchActive(p)) {
                restore(p, true);
            }
        }
    }
}
