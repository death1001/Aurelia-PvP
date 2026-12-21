package pvp.banquet67;

import pvp.banquet67.domain.BanquetRules;

import java.io.InputStream;
import java.util.List;

/**
 * 纯 Java 规则断言（不依赖游戏运行时，离线环境 ./gradlew ruleChecks 直接验证）。
 */
public final class RuleChecks {
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("RuleCheck FAILED: " + msg);
    }

    public static void main(String[] args) {
        // 1. 圆柱体范围与垂直高度限制（防立体地图穿楼）
        check(BanquetRules.isInsideDomain(0, 64, 0, 18, 10, 64, 10), "inside radius should be true");
        check(!BanquetRules.isInsideDomain(0, 64, 0, 18, 19, 64, 0), "outside radius should be false");
        check(!BanquetRules.isInsideDomain(0, 64, 0, 18, 0, 59, 0), "below min Y offset should be false");
        check(!BanquetRules.isInsideDomain(0, 64, 0, 18, 0, 77, 0), "above max Y offset should be false");
        check(BanquetRules.isInsideDomain(0, 64, 0, 18, 0, 76, 0), "at max Y offset should be true");

        check(BanquetRules.DEFAULT_RADIUS == 24, "default radius");
        check(BanquetRules.isInsideDomain(0,64,0,BanquetRules.DEFAULT_RADIUS,24,64,0), "24 included");
        check(!BanquetRules.isInsideDomain(0,64,0,BanquetRules.DEFAULT_RADIUS,24.01,64,0), "24.01 excluded");
        check(!BanquetRules.hungerDue(0) && BanquetRules.hungerDue(20)
                && !BanquetRules.hungerDue(19), "no instant hunger loss");
        check(BanquetRules.computePullStrength(1,24,false)>0,"pull near core");
        check(BanquetRules.restrictMaster(559,true) && !BanquetRules.restrictMaster(560,true)
                && !BanquetRules.restrictMaster(80,false), "master ban until judgment");
        for(float base : new float[]{1,3,12}) {
            check(Math.abs(BanquetRules.scaleDamage(base,true,true)-base*.3F)<.001F,"fed finale");
            check(BanquetRules.scaleDamage(base,false,true)==base,"normal projectile");
            check(BanquetRules.scaleDamage(base,true,false)==base,"full damage");
        }

        // 2. 同队双人共振融合判定（同队 16 格内融合 / 敌对不融合 / 超距不融合）
        check(BanquetRules.canFuse(true, true, true, 12.0), "same-team partner within 16 blocks must fuse");
        check(!BanquetRules.canFuse(false, true, true, 5.0), "enemy partner must NOT fuse");
        check(!BanquetRules.canFuse(true, true, true, 16.5), "partner beyond 16 blocks must NOT fuse");
        check(!BanquetRules.canFuse(true, false, true, 4.0), "inactive partner domain must NOT fuse");

        // 3. 吃拌面后减伤 70%（仅承受 30%）与解除拉扯/折磨
        check(Math.abs(BanquetRules.computeFinisherDamage(false) - 12.0F) < 0.001F, "unfinished full damage");
        check(Math.abs(BanquetRules.computeFinisherDamage(true) - 3.6F) < 0.001F, "finished 30% damage");
        check(BanquetRules.computePullStrength(17.0, 18.0, false) > 0.3, "unfinished near edge must pull hard");
        check(BanquetRules.computePullStrength(17.0, 18.0, true) == 0.0, "finished must have zero pull");
        check(BanquetRules.shouldActivateTorment(true, false, 5), "hunger < 6 must activate torment");
        check(!BanquetRules.shouldActivateTorment(true, true, 2), "finished player must not suffer torment");
        check(!BanquetRules.shouldActivateTorment(true, false, 6), "hunger == 6 must not activate torment");

        // 4. 竞技反制：任一联合施法者阵亡/离线即溃散
        check(BanquetRules.shouldCollapseOnCasterLoss(true), "any co-caster loss must collapse domain");
        check(!BanquetRules.shouldCollapseOnCasterLoss(false), "non-caster loss must not collapse domain");

        check(!BanquetRules.allies(1, 2, () -> true), "battle opponents override FTB");
        check(BanquetRules.allies(3, 3, () -> false), "battle allies");
        check(!BanquetRules.allies(0, 0, () -> false), "missing FTB cannot authorize fusion");
        check(BanquetRules.allies(0, 0, () -> true), "fallback when no roster");
        check(!BanquetRules.allies(1, 0, () -> true), "partial roster");
        check(BanquetRules.team(java.util.Set.of("al_t3")) == 3, "team tags");
        var id = java.util.UUID.randomUUID();
        check(BanquetRules.matches(id, id), "matching item");
        check(!BanquetRules.matches(id, null), "legacy item");
        check(!BanquetRules.matches(id, java.util.UUID.randomUUID()), "foreign item");
        int[] starts = {0, 40, 120, 500, 560, 620};
        for (int i = 0; i < starts.length; i++) {
            check(BanquetRules.phaseAt(starts[i]).ordinal() == i, "phase start " + i);
            if (i > 0) check(BanquetRules.phaseAt(starts[i] - 1).ordinal() == i - 1, "phase end " + i);
        }

        float[] health = {80,61,60,41,40,21,20,1};
        for (int i = 0; i < health.length; i++)
            check(BanquetRules.coreStage(health[i]) == i/2, "relic tier " + health[i]);

        // 5. 资源资产完整性检查（确保贴图/模型/语言/音效全部打包到位）
        List<String> requiredResources = List.of(
                "META-INF/mods.toml",
                "assets/banquet67/lang/zh_cn.json",
                "assets/banquet67/lang/en_us.json",
                "assets/banquet67/sounds.json",
                "assets/banquet67/models/item/chocolate_sausage_noodles.json",
                "assets/banquet67/models/item/arctic_shell.json",
                "assets/banquet67/models/item/banquet_invitation.json",
                "assets/banquet67/models/item/milk_projectile.json",
                "assets/banquet67/models/item/sausage_projectile.json",
                "assets/banquet67/textures/item/chocolate_sausage_noodles.png",
                "assets/banquet67/textures/item/arctic_shell.png",
                "assets/banquet67/textures/item/banquet_invitation.png",
                "assets/banquet67/textures/item/milk_projectile.png",
                "assets/banquet67/textures/item/sausage_projectile.png",
                "assets/banquet67/textures/entity/regalia.png",
                "assets/banquet67/textures/entity/regalia_glowmask.png",
                "assets/banquet67/textures/item/regalia.png",
                "assets/banquet67/geo/entity/marshal.geo.json",
                "assets/banquet67/geo/entity/maestro.geo.json",
                "assets/banquet67/geo/entity/echo.geo.json",
                "assets/banquet67/geo/entity/relic0.geo.json",
                "assets/banquet67/geo/entity/relic1.geo.json",
                "assets/banquet67/geo/entity/relic2.geo.json",
                "assets/banquet67/geo/entity/relic3.geo.json",
                "assets/banquet67/animations/entity/marshal.animation.json",
                "assets/banquet67/animations/entity/maestro.animation.json",
                "assets/banquet67/animations/entity/echo.animation.json",
                "assets/banquet67/animations/entity/relic.animation.json",
                "assets/banquet67/models/item/chocolate_sausage_noodles_held.json",
                "assets/banquet67/models/item/arctic_shell_held.json",
                "assets/banquet67/models/item/banquet_invitation_held.json",
                "assets/banquet67/models/item/milk_projectile_held.json",
                "assets/banquet67/models/item/sausage_projectile_held.json"
        );
        ClassLoader cl = RuleChecks.class.getClassLoader();
        for (String res : requiredResources) {
            try (InputStream in = cl.getResourceAsStream(res)) {
                check(in != null, "Missing required resource: " + res);
            } catch (Exception e) {
                throw new AssertionError("Error reading resource: " + res, e);
            }
        }
        System.out.println("Banquet67 RuleChecks PASSED (" + requiredResources.size() + " resources verified).");
    }
}
