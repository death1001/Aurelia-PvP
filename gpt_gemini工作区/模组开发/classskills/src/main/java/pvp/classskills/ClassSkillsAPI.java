package pvp.classskills;

import net.minecraft.server.level.ServerPlayer;

/**
 * 供 KubeJS 与其他模组直接调用的公共静态接口。
 */
public final class ClassSkillsAPI {
    private ClassSkillsAPI() {}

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
