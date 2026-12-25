package pvp.hulk.ability;

/** 浩克变身技能与狂暴持续时间常量（20 ticks = 1 秒）。 */
public final class SkillCooldowns {
    public static final int SUPER_JUMP_TICKS = 10 * 20;  // 10s
    public static final int RAGE_SMASH_TICKS = 20 * 20;  // 20s
    public static final int HULK_ROAR_TICKS  = 30 * 20;  // 30s
    public static final int RAGE_DURATION_TICKS = 10 * 20; // 10s 狂暴增益

    private SkillCooldowns() {}
}
