package pvp.saiyan;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

/**
 * 赛亚人五形态离线规则与资产完整性校验（通过 ./gradlew ruleChecks 执行）。
 */
public final class RuleChecks {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
        passed++;
    }

    private static void checkResource(String path) {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            check(in != null, "Missing resource on classpath: " + path);
        } catch (Exception e) {
            throw new AssertionError("Failed reading resource: " + path, e);
        }
    }

    public static void main(String[] args) {
        // 1. 怒气半点运算与封顶
        check(SaiyanMath.rageGainFromDamageTaken(1.0D) == 4, "1 damage taken -> +2 rage (4 half)");
        check(SaiyanMath.rageGainFromDamageTaken(100.0D) == 40, "damage taken rage capped at 20 (40 half)");
        check(SaiyanMath.rageGainFromDamageDealt(1.0D) == 3, "1 damage dealt -> +1.5 rage (3 half)");
        check(SaiyanMath.rageGainFromDamageDealt(50.0D) == 40, "damage dealt rage capped at 20 (40 half)");
        check(SaiyanMath.rageDisplayPercent(199) == 99, "199 half -> 99%");
        check(SaiyanMath.rageDisplayPercent(200) == 100, "200 half -> 100%");
        check(SaiyanMath.clampRageHalf(-5) == 0 && SaiyanMath.clampRageHalf(250) == 200, "rage clamp");

        // 2. 倍率与减伤封顶（防叠加漏洞）
        check(Math.abs(SaiyanMath.computeTotalDamageMult(SaiyanForm.SSJ4, 1.40D, 1.80D) - 1.80D) < 1e-6,
                "SSJ4 + boost capped at 1.80");
        check(Math.abs(SaiyanMath.computeTotalDamageMult(SaiyanForm.BASE, 1.00D, 1.80D) - 1.00D) < 1e-6,
                "BASE unboosted = 1.00");
        check(Math.abs(SaiyanMath.computeDamageReduction(SaiyanForm.SSJ4, 0.30D, 0.35D) - 0.35D) < 1e-6,
                "SSJ4 + Kaioken DR capped at 35%");
        check(Math.abs(SaiyanMath.computeDamageReduction(SaiyanForm.SSJ1, 0.0D, 0.35D) - 0.05D) < 1e-6,
                "SSJ1 base DR = 5%");

        // 3. 聚合技能单目标总伤裁剪
        check(Math.abs(SaiyanMath.clampRawAccumulatedDamage(45.0D, 10.0D, 50.0D) - 5.0D) < 1e-6, "clamp remaining cap");
        check(Math.abs(SaiyanMath.clampRawAccumulatedDamage(50.0D, 10.0D, 50.0D) - 0.0D) < 1e-6, "cap exhausted -> 0");

        // 4. 衰减伤害与瞬移正后方坐标
        check(Math.abs(SaiyanMath.radialFalloffDamage(0.0D, 14.0D, 30.0D, 8.0D) - 30.0D) < 1e-6, "center dmg = 30");
        check(Math.abs(SaiyanMath.radialFalloffDamage(14.0D, 14.0D, 30.0D, 8.0D) - 8.0D) < 1e-6, "edge dmg = 8");
        check(Math.abs(SaiyanMath.radialFalloffDamage(15.0D, 14.0D, 30.0D, 8.0D) - 0.0D) < 1e-6, "outside radius = 0");

        double[] behindSouth = SaiyanMath.behindOffsetXZ(0.0F, 1.5D);
        check(Math.abs(behindSouth[0]) < 1e-6 && Math.abs(behindSouth[1] + 1.5D) < 1e-6,
                "yaw=0 (south +Z) behind is -Z");

        // 5. 五档 × 六键 = 30 技能完整性及图标贴图存在性
        check(SaiyanSkillId.values().length == 30, "Exactly 30 form*slot skills");
        Set<String> ids = new HashSet<>();
        for (SaiyanForm f : SaiyanForm.values()) {
            if (!f.isTransformed()) continue;
            for (int slot = 0; slot < 6; slot++) {
                SaiyanSkillId sk = SaiyanSkillId.forFormSlot(f, slot);
                check(sk != null, "Missing skill for " + f + " slot " + slot);
                check(ids.add(sk.id), "Duplicate skill id: " + sk.id);
                check(sk.iconTexture.startsWith("saiyan:textures/gui/") && sk.iconTexture.endsWith(".png"),
                        "Invalid icon path: " + sk.iconTexture);
                checkResource("assets/saiyan/" + sk.iconTexture.substring("saiyan:".length()));
            }
        }

        // 6. FX 附加层规则（超二绝不叠播外置层，超三/超四正确启用）
        check(!SaiyanForm.SSJ2.needsExternalRadialBurstFx() && !SaiyanForm.SSJ2.needsExternalAzureVolleyFx(),
                "SSJ2 must use embedded FX");
        check(SaiyanForm.SSJ3.needsExternalRadialBurstFx() && SaiyanForm.SSJ3.needsExternalAzureVolleyFx(),
                "SSJ3 uses external radial + azure FX");
        check(!SaiyanForm.SSJ4.needsExternalRadialBurstFx() && SaiyanForm.SSJ4.needsExternalAzureVolleyFx(),
                "SSJ4 uses external azure FX");

        // 7. 核心运行时 GeckoLib 资源存在性 + 禁止打包 big_bang_reference 几何
        for (String formKey : new String[] { "base", "ssj1", "ssj2", "ssj3", "ssj4" }) {
            checkResource("assets/saiyan/geo/" + formKey + ".geo.json");
            checkResource("assets/saiyan/animations/" + formKey + ".animation.json");
            checkResource("assets/saiyan/textures/entity/" + formKey + ".png");
        }
        for (String extra : new String[] { "dragon", "fx_palm_sun", "fx_ssj2_radial_burst", "fx_azure_volley" }) {
            checkResource("assets/saiyan/geo/" + extra + ".geo.json");
            checkResource("assets/saiyan/animations/" + extra + ".animation.json");
        }
        checkResource("assets/saiyan/textures/entity/dragon.png");
        checkResource("assets/saiyan/textures/entity/big_bang_reference.png");
        check(RuleChecks.class.getClassLoader().getResource("assets/saiyan/geo/big_bang_reference.geo.json") == null,
                "big_bang_reference.geo.json must NOT be packaged");

        checkResource("data/saiyan/tags/items/external_weapons.json");
        checkResource("saiyan.mixins.json");

        // 8. 物品与 HUD 贴图存在性
        checkResource("assets/saiyan/textures/item/saiyan_morpher_transform.png");
        checkResource("assets/saiyan/textures/item/saiyan_morpher_untransform.png");
        checkResource("assets/saiyan/textures/item/moonlight.png");
        checkResource("assets/saiyan/textures/gui/rage_orb.png");
        checkResource("assets/saiyan/textures/gui/rage_flow_mask.png");

        for (int original = 0; original <= 600; original++) {
            int actual = SaiyanMath.windup(original);
            check(actual * 2 >= original && actual * 2 <= original+1,"ceil windup " + original);
        }
        for (SaiyanForm f : SaiyanForm.values()) {
            for (float raw : new float[]{.5F,4F, 8F, 18F, 60F,75F}) {
                float capped = (float)(raw*SaiyanMath.computeTotalDamageMult(f,1.4,1.8));
                check(SaiyanMath.outgoing(capped)==2*capped,"outgoing single multiplier "+f);
            }
        }
        check(SaiyanPoseClock.at(SaiyanAction.CLIP_KAMEHAMEHA,6,6,24,46)==34.4,"beam release landmark");
        check(SaiyanPoseClock.at(SaiyanAction.CLIP_TRIPLE_COMBO,3,0,0,27)==5 &&
                SaiyanPoseClock.at(SaiyanAction.CLIP_TRIPLE_COMBO,11,0,0,27)==13 &&
                SaiyanPoseClock.at(SaiyanAction.CLIP_TRIPLE_COMBO,20,0,0,27)==22,"combo contact timing");
        check(SaiyanPoseClock.at(SaiyanAction.CLIP_DRAGON_FIST,17,20,39,55)==34,"dragon spawn landmark");
        check(SaiyanPoseClock.at(SaiyanAction.CLIP_IDLE,8,0,0,40)<0,"idle unchanged");
        System.out.println("Saiyan RuleChecks PASSED (" + passed + " assertions)");
    }
}
