package pvp.saiyan;

/**
 * 五档 × 六键（V/B/R/Z/X/C，共 30 个槽位）技能定义表。
 * slotIndex: 0=V, 1=B, 2=R（ClassSkills 职业栏），3=Z, 4=X, 5=C（第二排扩展栏）。
 * family: 同源技能共享冷却族，避免切形态绕过同类大招/瞬移/界王拳冷却。
 */
public enum SaiyanSkillId {
    // ── 基础赛亚人 ──
    BASE_V(SaiyanForm.BASE, 0, "base_ki_blast",    "气功波",       "saiyan:textures/gui/skill_ki_blast.png",            3,   "ki_blast"),
    BASE_B(SaiyanForm.BASE, 1, "base_ki_barrage",  "连续气功波",    "saiyan:textures/gui/skill_ki_barrage.png",          5,   "ki_barrage"),
    BASE_R(SaiyanForm.BASE, 2, "base_kamehameha",  "龟派气功",     "saiyan:textures/gui/skill_kamehameha.png",          10,  "kamehameha"),
    BASE_Z(SaiyanForm.BASE, 3, "base_it",          "瞬间移动",     "saiyan:textures/gui/skill_instant_transmission.png",5,   "instant_transmission"),
    BASE_X(SaiyanForm.BASE, 4, "base_kaioken",     "界王拳",       "saiyan:textures/gui/skill_kaioken.png",             20,  "kaioken"),
    BASE_C(SaiyanForm.BASE, 5, "base_genki_dama",  "元气弹",       "saiyan:textures/gui/skill_genki_dama.png",          180, "genki_dama"),

    // ── 超级赛亚人 1 ──
    SSJ1_V(SaiyanForm.SSJ1, 0, "ssj1_blue_barrage","连续蓝波",     "saiyan:textures/gui/skill_blue_barrage.png",        5,   "ki_barrage"),
    SSJ1_B(SaiyanForm.SSJ1, 1, "ssj1_kamehameha",  "龟派气功",     "saiyan:textures/gui/skill_kamehameha.png",          5,   "kamehameha"),
    SSJ1_R(SaiyanForm.SSJ1, 2, "ssj1_it_kame",     "瞬移龟派",     "saiyan:textures/gui/skill_it_kamehameha.png",       10,  "kamehameha"),
    SSJ1_Z(SaiyanForm.SSJ1, 3, "ssj1_kaioken",     "超一界王拳",    "saiyan:textures/gui/skill_ssj1_kaioken.png",        20,  "kaioken"),
    SSJ1_X(SaiyanForm.SSJ1, 4, "ssj1_big_bang",    "大爆炸攻击",    "saiyan:textures/gui/skill_big_bang.png",            30,  "big_bang"),
    SSJ1_C(SaiyanForm.SSJ1, 5, "ssj1_super_kame",  "超级龟派",     "saiyan:textures/gui/skill_super_kamehameha.png",    60,  "super_kamehameha"),

    // ── 超级赛亚人 2 ──
    SSJ2_V(SaiyanForm.SSJ2, 0, "ssj2_kamehameha",  "龟派气功",     "saiyan:textures/gui/skill_kamehameha.png",          5,   "kamehameha"),
    SSJ2_B(SaiyanForm.SSJ2, 1, "ssj2_it_kame",     "瞬移龟派",     "saiyan:textures/gui/skill_it_kamehameha.png",       10,  "kamehameha"),
    SSJ2_R(SaiyanForm.SSJ2, 2, "ssj2_super_kame",  "超级龟派",     "saiyan:textures/gui/skill_super_kamehameha.png",    30,  "super_kamehameha"),
    SSJ2_Z(SaiyanForm.SSJ2, 3, "ssj2_radial",      "径向爆发",     "saiyan:textures/gui/skill_radial_burst.png",        20,  "radial_burst"),
    SSJ2_X(SaiyanForm.SSJ2, 4, "ssj2_volley",      "连续闪光",     "saiyan:textures/gui/skill_azure_volley.png",        15,  "azure_volley"),
    SSJ2_C(SaiyanForm.SSJ2, 5, "ssj2_full_barrage","火力全开",     "saiyan:textures/gui/skill_full_barrage.png",        180, "full_barrage"),

    // ── 超级赛亚人 3 ──
    SSJ3_V(SaiyanForm.SSJ3, 0, "ssj3_super_kame",  "超级龟派",     "saiyan:textures/gui/skill_super_kamehameha.png",    10,  "super_kamehameha"),
    SSJ3_B(SaiyanForm.SSJ3, 1, "ssj3_it_super",    "瞬移超龟",     "saiyan:textures/gui/skill_it_super_kamehameha.png", 15,  "super_kamehameha"),
    SSJ3_R(SaiyanForm.SSJ3, 2, "ssj3_prince",      "王子战法",     "saiyan:textures/gui/skill_prince_combo.png",        30,  "prince_combo"),
    SSJ3_Z(SaiyanForm.SSJ3, 3, "ssj3_limit_burst", "极限爆气",     "saiyan:textures/gui/skill_limit_burst.png",         30,  "radial_burst"),
    SSJ3_X(SaiyanForm.SSJ3, 4, "ssj3_dragon_fist", "龙拳爆发",     "saiyan:textures/gui/skill_dragon_fist.png",         60,  "dragon_fist"),
    SSJ3_C(SaiyanForm.SSJ3, 5, "ssj3_final_ki",    "最后一点气",    "saiyan:textures/gui/skill_final_ki.png",            0,   "ssj3_final_lock"),

    // ── 超级赛亚人 4 ──
    SSJ4_V(SaiyanForm.SSJ4, 0, "ssj4_it_super",    "瞬移超龟",     "saiyan:textures/gui/skill_it_super_kamehameha.png", 10,  "super_kamehameha"),
    SSJ4_B(SaiyanForm.SSJ4, 1, "ssj4_dragon_fist", "龙拳爆发",     "saiyan:textures/gui/skill_dragon_fist.png",         15,  "dragon_fist"),
    SSJ4_R(SaiyanForm.SSJ4, 2, "ssj4_full_barrage","火力全开",     "saiyan:textures/gui/skill_full_barrage.png",        30,  "full_barrage"),
    SSJ4_Z(SaiyanForm.SSJ4, 3, "ssj4_kame_10x",    "10倍超龟",     "saiyan:textures/gui/skill_kamehameha_10x.png",      30,  "kame_10x"),
    SSJ4_X(SaiyanForm.SSJ4, 4, "ssj4_limit_break", "极限爆发",     "saiyan:textures/gui/skill_ssj4_limit_break.png",    0,   "ssj4_limit_once"),
    SSJ4_C(SaiyanForm.SSJ4, 5, "ssj4_kame_100x",   "100倍超龟",    "saiyan:textures/gui/skill_kamehameha_100x.png",     0,   "ssj4_final_lock");

    public final SaiyanForm form;
    public final int slotIndex;
    public final String id;
    public final String displayName;
    public final String iconTexture;
    public final int cooldownSec;
    public final String family;

    SaiyanSkillId(SaiyanForm form, int slotIndex, String id, String displayName,
                  String iconTexture, int cooldownSec, String family) {
        this.form = form;
        this.slotIndex = slotIndex;
        this.id = id;
        this.displayName = displayName;
        this.iconTexture = iconTexture;
        this.cooldownSec = cooldownSec;
        this.family = family;
    }

    public int cooldownTicks() {
        return cooldownSec * 20;
    }

    public static SaiyanSkillId forFormSlot(SaiyanForm form, int slotIndex) {
        if (form == null || !form.isTransformed() || slotIndex < 0 || slotIndex > 5) return null;
        for (SaiyanSkillId s : values()) {
            if (s.form == form && s.slotIndex == slotIndex) return s;
        }
        return null;
    }

    public static SaiyanSkillId byId(String id) {
        if (id == null) return null;
        for (SaiyanSkillId s : values()) {
            if (s.id.equals(id)) return s;
        }
        return null;
    }
}
