package pvp.taotie;

/**
 * 纯 Java 规则与数值断言校验（可在无游戏环境下快速回归验证）。
 */
public final class TaotieRuleChecks {
    public static void main(String[] args) {
        assertClose(TaotieStats.bonusHealth(20), 40.0, "20 stacks health");
        assertClose(TaotieStats.bonusArmor(20), 20.0, "20 stacks armor");
        assertClose(TaotieStats.bonusSpeed(20), 0.12, "20 stacks speed");
        assertClose(TaotieStats.bonusLifesteal(20), 0.08, "20 stacks lifesteal");
        assertClose(TaotieStats.bonusDualResist(20), 0.20, "20 stacks dual resist");
        assertClose(TaotieStats.bonusDualDamage(20), 0.60, "20 stacks dual damage");
        assertClose(TaotieStats.bonusCritChance(20), 0.10, "20 stacks crit chance");
        assertClose(TaotieStats.bonusCritDamage(20), 0.30, "20 stacks crit damage");

        // 超过上限 40 层必须被安全钳制
        assertClose(TaotieStats.bonusHealth(99), 80.0, "capped health");
        assertClose(TaotieStats.bonusDualResist(99), 0.40, "capped dual resist");
        assertClose(TaotieStats.bonusSpeed(99), 0.24, "capped speed");

        // 焚纹兽铠 3D 模型、贴图、物品图与六技能 HUD 图标资源校验
        String[] requiredResources = {
            "assets/taotie/geo/armor/cinder_liturgy.geo.json",
            "assets/taotie/animations/armor/cinder_liturgy.animation.json",
            "assets/taotie/textures/entity/armor/cinder_liturgy.png",
            "assets/taotie/textures/models/armor/taotie_layer_1.png",
            "assets/taotie/textures/models/armor/taotie_layer_2.png",
            "assets/taotie/textures/item/taotie_helmet.png",
            "assets/taotie/textures/item/taotie_chestplate.png",
            "assets/taotie/textures/item/taotie_leggings.png",
            "assets/taotie/textures/item/taotie_boots.png",
            "assets/taotie/textures/item/taotie_morpher.png",
            "assets/taotie/models/item/inferno_claw.json",
            "assets/taotie/textures/item/inferno_claw.png",
            "assets/taotie/item_skins/inferno_claw.json",
            "data/taotie/capabilities/weapons/inferno_claw.json",
            "assets/taotie/textures/gui/skills/rending_dash.png",
            "assets/taotie/textures/gui/skills/claw_waves.png",
            "assets/taotie/textures/gui/skills/inferno_flurry.png",
            "assets/taotie/textures/gui/skills/soul_devour.png",
            "assets/taotie/textures/gui/skills/shadow_step.png",
            "assets/taotie/textures/gui/skills/heavenly_hunger.png",
            "assets/taotie/effeks/awaken.efkefc",
            "assets/taotie/effeks/devour_complete.efkefc",
            "assets/taotie/effeks/claw_z_dash.efkefc",
            "assets/taotie/effeks/claw_x_cast.efkefc",
            "assets/taotie/effeks/claw_x_hit.efkefc",
            "assets/taotie/effeks/claw_c_start.efkefc",
            "assets/taotie/effeks/claw_c_slash.efkefc",
            "assets/taotie/effeks/claw_c_slam.efkefc",
            "assets/taotie/effeks/skill_v_devour.efkefc",
            "assets/taotie/effeks/skill_b_arrive.efkefc",
            "assets/taotie/effeks/skill_r_absorb.efkefc",
            "assets/taotie/effeks/models/claw_cross_x.efkmodel",
            "assets/taotie/effeks/models/claw_arc_fan.efkmodel",
            "assets/taotie/effeks/models/devour_fan_vortex.efkmodel",
            "assets/taotie/effeks/models/slam_claw_pillars.efkmodel",
            "assets/taotie/effeks/models/rift_column.efkmodel",
            "assets/taotie/effeks/textures/claw_4stripe.png",
            "assets/taotie/effeks/textures/taotie_rune_ring.png",
            "assets/taotie/effeks/textures/vortex_streaks.png",
            "assets/taotie/effeks/textures/spark_shard.png",
            "assets/taotie/effeks/textures/crackle_noise.png",
            "assets/taotie/effeks/textures/rift_mask.png",
            "assets/taotie/sounds.json",
            "assets/taotie/sounds/awaken.ogg",
            "assets/taotie/sounds/devour_channel.ogg",
            "assets/taotie/sounds/claw_z_dash.ogg",
            "assets/taotie/sounds/claw_x_cast.ogg",
            "assets/taotie/sounds/claw_x_hit.ogg",
            "assets/taotie/sounds/claw_c_start.ogg",
            "assets/taotie/sounds/claw_c_slash.ogg",
            "assets/taotie/sounds/claw_c_slash_1.ogg",
            "assets/taotie/sounds/claw_c_slash_2.ogg",
            "assets/taotie/sounds/claw_c_slam.ogg",
            "assets/taotie/sounds/skill_v_devour.ogg",
            "assets/taotie/sounds/skill_b_step.ogg",
            "assets/taotie/sounds/skill_r_harvest.ogg",
            "assets/taotie/sounds/devour_complete.ogg"
        };
        ClassLoader cl = TaotieRuleChecks.class.getClassLoader();
        for (String res : requiredResources) {
            if (cl.getResource(res) == null) {
                throw new AssertionError("Missing required asset resource: " + res);
            }
        }

        System.out.println("TaotieRuleChecks PASSED (" + requiredResources.length + " assets verified).");
    }

    private static void assertClose(double actual, double expected, String label) {
        if (Math.abs(actual - expected) > 1e-6) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
