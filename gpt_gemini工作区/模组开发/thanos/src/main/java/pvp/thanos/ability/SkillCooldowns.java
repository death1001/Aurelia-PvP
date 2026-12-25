package pvp.thanos.ability;

/** 灭霸 6 技能与生物技能冷却常量（单位：tick，20 tick = 1 秒）。 */
public final class SkillCooldowns {
    public static final int POWER_TICKS   = 5 * 20;    // V 力量宝石：5 秒
    public static final int SPACE_TICKS   = 5 * 20;    // B 空间宝石：5 秒
    public static final int TIME_BUFF_TICKS = 10 * 20; // R 时间宝石预知持续：10 秒
    public static final int TIME_CD_TICKS = 10 * 20;   // R 时间宝石冷却：10 秒
    public static final int REALITY_TICKS = 20 * 20;   // Z 现实宝石：20 秒
    public static final int BEAM_TICKS    = 30 * 20;   // X 六宝石射线：30 秒
    public static final int BEAM_DURATION = 5 * 20;    // X 持续 5 秒
    public static final int BEAM_MAX_HITS = 5;         // 单目标最多命中 5 次（上限 30 伤）
    public static final int SNAP_TICKS    = 300 * 20;  // C 打响指：5 分钟
    public static final int SNAP_WINDUP   = 20;        // C 打响指不可打断前摇：1 秒
    public static final int UNTRANSFORM_TRANSITION = 20; // 解除变身 1 秒还原过渡

    // 玩家 NBT 冷却键名（统一存储“恢复时刻” gameTime，避免服务器 tick 漂移）
    public static final String NBT_POWER_CD   = "thanos_power_cd";
    public static final String NBT_SPACE_CD   = "thanos_space_cd";
    public static final String NBT_TIME_BUFF  = "thanos_time_buff";
    public static final String NBT_TIME_CD    = "thanos_time_cd";
    public static final String NBT_REALITY_CD = "thanos_reality_cd";
    public static final String NBT_BEAM_CD    = "thanos_beam_cd";
    public static final String NBT_SNAP_CD    = "thanos_snap_cd";

    public static final String TAG_TRANSFORMED = "thanos_transformed";

    private SkillCooldowns() {}
}
