package pvp.classskills;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClassSkillsConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.IntValue HUD_OFFSET_X;
    public static final ForgeConfigSpec.IntValue HUD_OFFSET_Y;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("hud");
        HUD_OFFSET_X = b
            .comment("职业 3 格技能栏 HUD 水平偏移量（像素，默认紧贴快捷栏右侧）")
            .defineInRange("hudOffsetX", 0, -1000, 1000);
        HUD_OFFSET_Y = b
            .comment("职业 3 格技能栏 HUD 垂直偏移量（像素，负值向上移）")
            .defineInRange("hudOffsetY", 0, -1000, 1000);
        b.pop();
        CLIENT_SPEC = b.build();
    }

    private ClassSkillsConfig() {}
}
