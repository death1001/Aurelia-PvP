package pvp.classskills;

import net.minecraft.server.level.ServerPlayer;

/**
 * 供 KubeJS 与其他模组直接调用的公共静态接口。
 */
public final class ClassSkillsAPI {
    private ClassSkillsAPI() {}

    /** Server-thread only. Call before consuming a transformation device or moving gear. */
    public static boolean canActivateForm(ServerPlayer p, String formId) {
        return HeroFormRoutes.canEnter(p, formId);
    }

    /** Canonical hero id (e.g. "saiyan") or empty; ignores training/class-only loadouts. */
    public static String activeForm(ServerPlayer p) {
        return HeroFormRoutes.activeForm(p);
    }

    /** End regular hero sessions via their owners. King retains its separate raid/journal lifecycle. */
    public static boolean exitHeroForms(ServerPlayer p) {
        return HeroFormRoutes.exitRegularForms(p);
    }

    public record OverrideSlot(String skillId, String displayName, String iconItemId,
                               int cooldownRemain, int cooldownTotal) {}

    @FunctionalInterface
    public interface OverrideCastHandler {
        void cast(ServerPlayer player, int slot);
    }

    public record OverrideLoadout(String overrideClassId, java.util.List<OverrideSlot> slots,
                                  OverrideCastHandler handler) {
        public OverrideLoadout {
            slots = java.util.List.copyOf(slots);
            if (slots.size() != ClassSkillsMod.MAX_SLOTS || overrideClassId.isBlank())
                throw new IllegalArgumentException("Expected class id and three slots");
            java.util.Objects.requireNonNull(handler);
        }
    }

    // Server thread only. The underlying equipped skills remain untouched.
    public static void setOverride(ServerPlayer player, OverrideLoadout loadout) {
        ClassSkillsMod.OVERRIDES.put(player.getUUID(), new ClassSkillsMod.TimedOverride(loadout, player.level().getGameTime()));
        syncToClient(player);
    }

    public static boolean hasOverride(ServerPlayer player, String id) {
        var current = ClassSkillsMod.OVERRIDES.get(player.getUUID());
        return current != null && current.loadout().overrideClassId().equals(id);
    }

    public static void clearOverride(ServerPlayer player, String id) {
        if (hasOverride(player, id)) {
            ClassSkillsMod.OVERRIDES.remove(player.getUUID());
            syncToClient(player);
        }
    }

    public static void clearSlots(ServerPlayer player) {
        if (player == null) return;
        ClassSkillsMod.clearPlayerSlots(player);
    }

    public static void syncToClient(ServerPlayer player) {
        if (player == null) return;
        ClassSkillsMod.syncPlayer(player);
    }

    public static String[] getEquippedSlots(ServerPlayer player) {
        if (player == null) return new String[] { "", "", "" };
        return ClassSkillsMod.readSlots(player);
    }

    public static int getEquippedCount(ServerPlayer player) {
        if (player == null) return 0;
        return ClassSkillsMod.countFilled(ClassSkillsMod.readSlots(player));
    }
}
