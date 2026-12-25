package pvp.taotie;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 魔武饕餮统一特效调度中心（服务端发包 -> 客户端播放）。
 * 当前使用原版粒子完整占位跑通；每个 ID 均对应独立钩子，
 * 后续 GPT 可直接按 README_ASSETS.md 替换为 AAA Particles (.efkefc) / Photon 特效。
 */
public final class TaotieVfx {
    private TaotieVfx() {}

    public static final int AWAKEN = 1;               // 右键觉醒爆发
    public static final int DEVOUR_CHANNEL = 2;       // 按住右键吞噬引导吸力
    public static final int DEVOUR_COMPLETE = 3;      // 吞噬完成强化脉冲
    public static final int CLAW_BASIC_HIT = 4;       // 炼狱爪普攻魔焰命中
    public static final int CLAW_Z_DASH = 5;          // [Z] 狱炎裂爪突进爪痕
    public static final int CLAW_X_CAST = 6;          // [X] 魔爪贯空起手
    public static final int CLAW_X_HIT = 7;           // [X] 魔爪剑气波命中
    public static final int CLAW_C_START = 8;         // [C] 炼狱乱舞起势
    public static final int CLAW_C_SLASH = 9;         // [C] 炼狱乱舞高速爪斩
    public static final int CLAW_C_SLAM = 10;         // [C] 炼狱乱舞重爪地裂
    public static final int SKILL_V_DEVOUR = 11;      // [V] 饕餮噬魂漩涡牵引
    public static final int SKILL_B_ECHO = 17;
    public static final int SKILL_B_ARRIVE = 18;
    public static final int SKILL_R_SIPHON = 19;
    public static final int SKILL_R_ABSORB = 20;

    public static void emit(ServerPlayer source, int effectId, Vec3 pos, Vec3 dir, int extra) {
        if (source == null || pos == null) return;
        Vec3 d = dir != null ? dir : Vec3.ZERO;
        TaotieNet.sendToTracking(source, new TaotieNet.VfxS2C(effectId, pos.x, pos.y, pos.z, d.x, d.y, d.z, extra));
    }

}
