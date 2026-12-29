package pvp.thanos.ability;

/** 灭霸 6 技能与生物技能冷却常量（单位：tick，20 tick = 1 秒）。 */
public final class SkillCooldowns {
    public static final int POWER_TICKS=100, SPACE_TICKS=100, TIME_BUFF_TICKS=80, TIME_CD_TICKS=180,
        REALITY_TICKS=320, BEAM_TICKS=360, BEAM_DURATION=54, BEAM_MAX_HITS=5, SNAP_TICKS=1000,
        SNAP_WINDUP=10, UNTRANSFORM_TRANSITION=20;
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
