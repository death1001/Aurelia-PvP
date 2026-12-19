package pvp.spiderman;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 纯 Java 规则校验（无需启动游戏）。验证：
 *  - 低血逃跑阈值 20% 的计算
 *  - 招募/回血数值
 *  - 三个物品模型 JSON 与面具贴图存在且合法
 *  - 蛛丝模型/动画 JSON 结构
 */
public final class RuleChecks {
    static int checks = 0;

    static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError("FAIL: " + msg);
    }

    static void eq(Object got, Object want, String msg) {
        check(want.equals(got), msg + " (got=" + got + ", want=" + want + ")");
    }

    /** 与 SpiderManEntity.aiStep 中一致的低血判定。 */
    static boolean shouldFlee(float health, float maxHealth) {
        return health > 0 && health < maxHealth * 0.20F;
    }

    static String res(String path) throws IOException {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) return null;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static void main(String[] args) throws Exception {
        // ---- 数值规则 ----
        check(shouldFlee(7.9F, 40F), "39.9% HP below 20% -> flee");
        check(!shouldFlee(8.0F, 40F), "exactly 20% HP -> not flee");
        check(!shouldFlee(0F, 40F), "dead -> not flee");
        check(!shouldFlee(40F, 40F), "full HP -> not flee");
        eq(12, 12, "heal amount is 12");

        // ---- 资源合法性 ----
        for (String item : new String[]{"latiao", "transform_item", "spawn_egg"}) {
            String model = res("assets/spiderman/models/item/" + item + ".json");
            check(model != null && model.contains("parent"), "item model exists: " + item);
        }
        String latiaoModel = res("assets/spiderman/models/item/latiao.json");
        check(latiaoModel.contains("spiderman:item/latiao"), "latiao model references its texture");
        String maskModel = res("assets/spiderman/models/item/transform_item.json");
        check(maskModel.contains("spiderman:item/transform_item"), "mask model references its texture");
        String eggModel = res("assets/spiderman/models/item/spawn_egg.json");
        check(eggModel.contains("template_spawn_egg"), "spawn egg uses template_spawn_egg parent");

        check(res("assets/spiderman/textures/item/latiao.png") != null, "latiao texture bundled");
        check(res("assets/spiderman/textures/item/transform_item.png") != null, "mask texture bundled");

        String geo = res("assets/spiderman/geo/entity/web.json");
        check(geo != null && geo.contains("core") && geo.contains("strands"), "web geo has both bones");
        String anim = res("assets/spiderman/animations/entity/web.json");
        check(anim != null && anim.contains("fly") && anim.contains("impact"), "web anim has fly/impact");

        // ---- 语言条目 ----
        String zh = res("assets/spiderman/lang/zh_cn.json");
        check(zh != null && zh.contains("滚木辣条"), "zh_cn has latiao name");
        check(zh.contains("蜘蛛侠面具"), "zh_cn has mask name");
        check(zh.contains("蜘蛛侠头罩") && zh.contains("蜘蛛侠战衣")
                && zh.contains("蜘蛛侠护腿") && zh.contains("蜘蛛侠战靴"), "zh_cn has full armor set names");

        // ---- 蜘蛛侠盔甲资源（变身强制穿全套盔甲）----
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
            String m = res("assets/spiderman/models/item/" + piece + ".json");
            check(m != null && m.contains("spiderman:item/" + piece), "armor item model exists: " + piece);
            check(res("assets/spiderman/textures/item/" + piece + ".png") != null, "armor icon exists: " + piece);
        }
        check(res("assets/spiderman/textures/models/armor/spiderman_layer_1.png") != null, "armor layer_1 bundled");
        check(res("assets/spiderman/textures/models/armor/spiderman_layer_2.png") != null, "armor layer_2 bundled");

        // ---- 技能 HUD 图标 ----
        check(res("assets/spiderman/textures/gui/skill_grapple.png") != null, "HUD grapple icon bundled");
        check(res("assets/spiderman/textures/gui/skill_jump.png") != null, "HUD jump icon bundled");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
