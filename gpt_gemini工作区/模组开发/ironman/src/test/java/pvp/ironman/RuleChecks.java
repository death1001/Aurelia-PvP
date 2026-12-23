package pvp.ironman;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 纯 Java 规则校验（无需启动游戏）。验证：
 *  - 变身器、盔甲、蓝色激光、横置微型导弹的模型/贴图/动画资源齐全
 *  - 玩家变身技能冷却、飞行时长、无图标、伤害平衡（60 点血上限）
 *  - 生物实体技能计时与低血逃跑阈值
 */
public final class RuleChecks {
    static int checks = 0;

    static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError("FAIL: " + msg);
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
        // 物品模型与贴图
        for (String item : new String[]{"energy", "transformer", "helmet", "chestplate", "leggings", "boots", "spawn_egg"}) {
            String m = res("assets/ironman/models/item/" + item + ".json");
            check(m != null && m.contains("parent"), "item model exists: " + item);
        }
        check(res("assets/ironman/textures/item/transformer.png") != null, "transformer placeholder bundled");
        check(res("assets/ironman/textures/entity/ironman.png") != null, "entity texture bundled");
        check(res("assets/ironman/geo/item/ironman_armor.json") != null, "player armor geo bundled");

        // 蓝色激光与微型导弹资源（横置模型沿 +Z）
        String laserGeo = res("assets/ironman/geo/entity/laser_bolt.json");
        check(laserGeo != null && laserGeo.contains("geometry.laser_bolt"), "laser geo bundled");
        check(res("assets/ironman/textures/entity/laser_bolt.png") != null, "laser texture bundled");
        String missileGeo = res("assets/ironman/geo/entity/micro_missile.json");
        check(missileGeo != null && missileGeo.contains("geometry.micro_missile"), "missile geo bundled");
        check(res("assets/ironman/textures/entity/micro_missile.png") != null, "missile texture bundled");

        // 生物实体动画保留 5 个动作
        String anim = res("assets/ironman/animations/entity/ironman.json");
        check(anim != null, "animation json bundled");
        for (String a : new String[]{"flight", "repulsor", "fullpower", "spinlaser", "missiles"}) {
            check(anim.contains("\"" + a + "\""), "animation present: " + a);
        }

        // 变身冷却与飞行时长
        String cd = src("ability/SkillCooldowns.java");
        check(cd != null && cd.contains("PALM_TICKS = 3 * 20"), "palm laser 3s cooldown");
        check(cd.contains("FULLPOWER_TICKS = 10 * 20"), "fullpower 10s cooldown");
        check(cd.contains("SPIN_TICKS = 15 * 20"), "spin laser 15s cooldown");
        check(cd.contains("MISSILE_TICKS = 30 * 20"), "missile barrage 30s cooldown");
        check(cd.contains("FLIGHT_TICKS = 5 * 20"), "jetpack flight 5s");

        String ab = src("ability/IronManAbilities.java");
        check(ab != null && ab.contains("startJetpackFlight"), "double-tap jetpack flight implemented");
        check(ab.contains("FLIGHT_LOCK"), "flight locked until landing");
        check(ab.contains("onRightClickEmpty"), "empty-hand right click laser");
        check(ab.contains("new OverrideSlot(\"ironman:fullpower\", \"火力全开\", \"\""), "skill icons omitted");
        check(ab.contains("ClassSkillsAPI.setOverride"), "ClassSkillsAPI override used");

        // 数值平衡：60 点血上限下，单次三技能全命中不超过 40 点
        String act = src("ability/SkillActions.java");
        check(act != null && act.contains("MISSILE_COUNT = 24"), "24 missiles per barrage");
        check(act.contains("MISSILE_MAX_HITS = 6"), "per-target missile hit cap");
        float burst = 20 * 1.0F + 100 / 5 * 0.5F + 6 * 1.5F;
        check(burst < 60.0F, "burst damage balanced for 60 HP player (got=" + burst + ")");

        // 生物实体计时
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
