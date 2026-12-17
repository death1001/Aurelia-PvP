package pvp.playerstats;

import net.minecraftforge.common.ForgeConfigSpec;

public final class PlayerStatsConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.DoubleValue MAX_WEAPON_REDUCTION;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.BooleanValue PANEL_OPEN_BY_DEFAULT;
    public static final ForgeConfigSpec.IntValue PANEL_OFFSET_X;
    public static final ForgeConfigSpec.IntValue PANEL_OFFSET_Y;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();
        common.push("combat");
        MAX_WEAPON_REDUCTION = common
            .comment("三类武器（武器/法杖/弓箭）伤害减免上限，默认 0.80（即最高减免 80% 伤害，防止无敌死循环）")
            .defineInRange("maxWeaponDamageReduction", 0.80D, 0.0D, 0.95D);
        common.pop();
        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        client.push("ui");
        PANEL_OPEN_BY_DEFAULT = client
            .comment("首次打开物品栏时角色属性面板是否默认展开（默认 false = 收起）")
            .define("panelOpenByDefault", false);
        PANEL_OFFSET_X = client
            .comment("属性面板水平微调偏移量（像素）")
            .defineInRange("panelOffsetX", 0, -500, 500);
        PANEL_OFFSET_Y = client
            .comment("属性面板垂直微调偏移量（像素）")
            .defineInRange("panelOffsetY", 0, -500, 500);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    private PlayerStatsConfig() {}
}
