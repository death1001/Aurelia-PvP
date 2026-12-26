package pvp.saiyan;

/**
 * 服务端权威动作阶段与运行时动画键常量（与 qa/runtime_manifest.json 逐字对齐）。
 */
public enum SaiyanAction {
    IDLE(0),
    COMBO(1),
    FLY(2),
    TRANSFORM(3),
    CHARGE(4),
    RELEASE(5),
    RECOVERY(6),
    COMPOSITE(7),
    UNTRANSFORM(8);

    public final int id;

    SaiyanAction(int id) {
        this.id = id;
    }

    public static SaiyanAction byId(int id) {
        for (SaiyanAction a : values()) {
            if (a.id == id) return a;
        }
        return IDLE;
    }

    public boolean blocksSkillInput() {
        return this == TRANSFORM || this == UNTRANSFORM || this == CHARGE
                || this == RELEASE || this == RECOVERY || this == COMPOSITE;
    }

    // 运行时完整动画键名（区分大小写，来自 runtime_manifest.json）
    public static final String CLIP_IDLE                 = "animation.saiyan.idle";
    public static final String CLIP_JUMP                 = "animation.saiyan.jump";
    public static final String CLIP_TRIPLE_COMBO         = "animation.saiyan.triple_combo";
    public static final String CLIP_SSJ_THRESHOLD        = "animation.saiyan.ssj_threshold";
    public static final String CLIP_KI_BLAST             = "animation.saiyan.ki_blast";
    public static final String CLIP_KI_BARRAGE           = "animation.saiyan.ki_barrage";
    public static final String CLIP_KAMEHAMEHA           = "animation.saiyan.kamehameha";
    public static final String CLIP_SUPER_KAMEHAMEHA     = "animation.saiyan.super_kamehameha_gold";
    public static final String CLIP_KAIOKEN              = "animation.saiyan.kaioken";
    public static final String CLIP_GENKI_DAMA           = "animation.saiyan.genki_dama";
    public static final String CLIP_PALM_SUN             = "animation.saiyan.palm_sun";
    public static final String CLIP_SSJ2_RADIAL_BURST    = "animation.saiyan.ssj2_radial_burst";
    public static final String CLIP_AZURE_VOLLEY         = "animation.saiyan.azure_volley";
    public static final String CLIP_THUNDER_IDLE         = "animation.saiyan.thunder_idle";
    public static final String CLIP_DRAGON_FIST          = "animation.saiyan.dragon_fist";
    public static final String CLIP_AURUM_GLIDE          = "animation.saiyan.aurum_glide";

    // 客户端附加 FX 渲染层标识
    public static final int FX_NONE              = 0;
    public static final int FX_PALM_SUN          = 1;
    public static final int FX_SSJ2_RADIAL_BURST = 2;
    public static final int FX_AZURE_VOLLEY      = 3;
}
