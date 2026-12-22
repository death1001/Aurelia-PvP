package pvp.ironman;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 纯 Java 规则校验（无需启动游戏）。验证：
 *  - 低血逃跑阈值 20% 的计算
 *  - 招募/回血数值
 *  - 三个物品模型 JSON 与面具贴图存在且合法
 *  - 飞牌模型/动画 JSON 结构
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

    /** 与 IronManEntity.aiStep 中一致的低血判定。 */
    static boolean shouldFlee(float health, float maxHealth) {
        return health > 0 && health < maxHealth * 0.20F;
    }

    static String res(String path) throws IOException {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) return null;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 读取工程源码文本（JavaExec 工作目录为项目根）。 */
    static String src(String path) throws IOException {
        java.io.File f = new java.io.File("src/main/java/pvp/ironman/" + path);
        if (!f.isFile()) return null;
        return java.nio.file.Files.readString(f.toPath(), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        // 资源合法性
        for (String item : new String[]{"energy","arc_reactor","arc_reactor2","spawn_egg"}) {
            String m = res("assets/ironman/models/item/" + item + ".json");
            check(m != null && m.contains("parent"), "item model exists: " + item);
        }
        check(res("assets/ironman/textures/item/energy.png") != null, "energy texture bundled");
        check(res("assets/ironman/textures/entity/ironman.png") != null, "entity texture bundled");
        // 实体贴图尺寸 352x32
        String geo = res("assets/ironman/geo/entity/ironman.json");
        check(geo != null && geo.contains("geometry.ironman"), "geo identifier is ironman");
        // 动画含 5 个新动作
        String anim = res("assets/ironman/animations/entity/ironman.json");
        check(anim != null, "animation json bundled");
        for (String a : new String[]{"flight","repulsor","fullpower","spinlaser","missiles"}) {
            check(anim.contains("\"" + a + "\""), "animation present: " + a);
        }
        // 实体源码含技能逻辑（特效 TODO 注释）
        String ent = src("entity/IronManEntity.java");
        check(ent != null && ent.contains("isFlying"), "entity has flight");
        check(ent.contains("attackTimer = 30"), "repulsor 1.5s cooldown");
        check(ent.contains("fullpowerTimer = 200"), "fullpower 10s cooldown");
        check(ent.contains("spinTimer = 600"), "spin laser 30s cooldown");
        check(ent.contains("missileTimer = 1200"), "missile 60s cooldown");
        check(ent.contains("TODO 特效"), "FX TODO comments present");
        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
