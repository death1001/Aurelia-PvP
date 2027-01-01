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
        for (String icon : new String[]{"fullpower", "spin", "missile"}) {
            check(res("assets/ironman/textures/gui/" + icon + ".png") != null, "skill icon bundled: " + icon);
        }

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
        check(ab.contains("\"ironman:textures/gui/fullpower.png\"")
                && ab.contains("\"ironman:textures/gui/spin.png\"")
                && ab.contains("\"ironman:textures/gui/missile.png\""), "skill icons wired to ClassSkillsAPI");
        check(ab.contains("ClassSkillsAPI.setOverride"), "ClassSkillsAPI override used");

        // 数值平衡：60 点血上限下，单次三技能全命中不超过 40 点
        String act = src("ability/SkillActions.java");
        check(act != null && act.contains("MISSILE_COUNT = 24"), "24 missiles per barrage");
        check(act.contains("MISSILE_MAX_HITS = 6"), "per-target missile hit cap");
        check(ab.contains("FULLPOWER_BOLTS = 8")&&ab.contains("FULLPOWER_DAMAGE = 5.0F")&&ab.contains("PALM_DAMAGE = 8.0F"),"concentrated physical pulses");
        check(ab.contains("SPIN_DISC_DAMAGE = 3.5F")&&act.contains("MISSILE_DAMAGE = 6.0F"),"new ring and salvo damage");
        check(ab.contains("hasLineOfSight(e)")&&ab.contains("Reactor.pay("),"line of sight and shared capacitor");
        check(ab.contains("collideBoundingBox")&&ab.contains("INPUT_TICK")&&ab.contains("stopFlight(sp)"),"bounded directional flight");
        check(src("client/KeyBindings.java").contains("keyUp.isDown")&&src("network/ReactorPacket.java").contains("Dist.CLIENT"),"rebindable control and private state");

        // 生物实体计时
        String ent = src("entity/IronManEntity.java");
        check(ent != null && ent.contains("isFlying"), "entity has flight");
        check(ent.contains("attackTimer = 30"), "repulsor 1.5s cooldown");
        check(ent.contains("fullpowerTimer = 200"), "fullpower 10s cooldown");
        check(ent.contains("spinTimer = 600"), "spin laser 30s cooldown");
        check(ent.contains("missileTimer = 1200"), "missile 60s cooldown");
        check(ent.contains("TODO 特效"), "FX TODO comments present");

        // ===== 代码审查修复回归校验（v1.2.1，防止同类漏洞复发）=====
        check(ent.contains("Attributes.ATTACK_DAMAGE, 4.0D"), "NPC registers ATTACK_DAMAGE to avoid melee crash");
        check(ent.contains("boolean combat = tgt != null && !isPlayerControlled()"),
                "NPC skills only trigger with a combat target");
        check(ent.contains("fireRepulsor(tgt)"), "NPC basic attack uses projectile (no double direct damage)");
        check(ent.contains("damageSources().mobAttack(this)"), "NPC damage attributes kill to NPC");
        check(ent.contains("setFlying(false)"), "NPC can land after losing target");
        check(ent.contains("if (combat) flyTicks = 0;"), "flyTicks reset while combat");
        check(ent.contains("this.getLastHurtByMob() != e"), "disc hits target or actual provoker");
        check(ent.contains("new MicroMissile("), "NPC missile barrage spawns real missiles");

        String ab2 = src("ability/IronManAbilities.java");
        check(ab2.contains("FLIGHT_GRACE_TICKS"), "flight onGround race grace window");
        check(ab2.contains("\"f_9737_\"") && ab2.contains("\"aboveGroundTickCount\""),
                "flight anti-kick reset resolves both SRG and dev field names");
        check(ab2.contains("aboveGroundResolved = true;"), "reflection resolved only once");
        check(ab2.contains("if (!IronManArmor.valid(p, token))"), "startJetpackFlight validates armor token");
        check(ab2.contains("FLIGHT_ASCENDING"), "flight supports hover/descend");
        check(ab2.contains("indirectMagic(sp, sp)"), "spin disc damage binds caster");
        check(ab2.contains("dx * dx + dz * dz > r * r"), "spin disc uses horizontal cylinder");
        check(ab2.contains("invulnerableTime = 0"), "i-frame bypass for multi-hit skills");
        check(!ab2.contains("onLogout"), "no duplicate PlayerLoggedOutEvent in IronManAbilities");

        String cmd = src("IronManCommands.java");
        check(cmd.contains("src.hasPermission(2)"), "debug command requires OP");

        String emoteGoal = src("entity/goal/FunnyEmoteGoal.java");
        check(!emoteGoal.contains("\"repulsor\""), "idle emotes never fire real projectiles");
        String fleeGoal = src("entity/goal/FleeOwnerGoal.java");
        check(fleeGoal.contains("mob.setFleeing(false)"), "flee goal clears fleeing state on stop");

        String bolt = src("entity/RepulsorBolt.java");
        String missile = src("entity/MicroMissile.java");
        check(bolt.contains("pierceIFrames"), "laser pierces i-frames for multi-hit");
        check(bolt.contains("shooter instanceof IronManEntity") && missile.contains("shooter instanceof IronManEntity"),
                "projectiles apply NPC friend-fire filter");
        check(missile.contains("recordMissileHit"), "missile hit counted only after real damage");
        check(src("client/RepulsorBoltRenderer.java").contains("Mth.lerp(partialTick, entity.yRotO")
                && src("client/MicroMissileRenderer.java").contains("Mth.lerp(partialTick, entity.yRotO"),
                "projectiles render with interpolated yaw/pitch");
        String pkt = src("network/PalmLaserPacket.java");
        check(pkt != null && pkt.contains("InteractionHand.MAIN_HAND") && pkt.contains("OFF_HAND"),
                "server validates empty hands for palm laser");
        check(src("client/ClientInteractHandler.java").contains("evt.getHand() != InteractionHand.MAIN_HAND"),
                "client only sends main-hand right click");

        String armor = src("item/IronManArmor.java");
        check(armor.contains("putBoolean(\"Unbreakable\", true)"), "bound armor is Unbreakable");
        check(armor.contains("broadcastChanges"), "toss cancellation syncs inventory");
        check(src("mixin/MenuMixin.java").contains("sendAllDataToRemote"), "menu cancellation syncs client");
        check(src("client/ClientAbilityState.java").contains("LoggingOut"), "client cache clears on disconnect");
        check(src("ability/SkillCooldowns.java").contains("PlayerEvent.Clone"), "cooldowns survive death");

        for (String dead : new String[]{"item/EnergyEffect.java", "entity/FlyGoal.java",
                "entity/goal/BellyBashGoal.java", "client/AbilityHud.java"}) {
            check(src(dead) == null, "dead code removed: " + dead);
        }
        String readme = new String(java.nio.file.Files.readAllBytes(new java.io.File("README.md").toPath()),
                StandardCharsets.UTF_8);
        check(readme.contains("钢铁侠") && !readme.contains("方块胖小丑"), "README describes ironman");

        String fx = src("ability/IronManFx.java");
        check(fx != null && fx.contains("tickSpinDisc") && fx.contains("tickJetpackTrail")
                && fx.contains("playMissileImpact"), "IronManFx provides spin/jetpack/missile VFX and SFX");
        check(ab2.contains("IronManFx.tickSpinDisc") && ab2.contains("IronManFx.tickJetpackTrail"),
                "IronManAbilities renders spin disc and jetpack trail");
        check(res("assets/ironman/textures/entity/ironman_glowmask.png") != null
                && res("assets/ironman/textures/entity/laser_bolt_glowmask.png") != null
                && res("assets/ironman/textures/entity/micro_missile_glowmask.png") != null,
                "GeckoLib glowmasks bundled");
        check(res("assets/ironman/textures/vfx/ironman_vfx.png") != null,
                "IronMan 4x4 VFX atlas bundled");
        check(src("client/IronManArmorRenderer.java").contains("AutoGlowingGeoLayer")
                && src("client/IronManRenderer.java").contains("AutoGlowingGeoLayer")
                && src("client/RepulsorBoltRenderer.java").contains("AutoGlowingGeoLayer")
                && src("client/MicroMissileRenderer.java").contains("AutoGlowingGeoLayer"),
                "AutoGlowingGeoLayer attached to IronMan renderers");
        check(src("client/IronManVfxClient.java") != null
                && src("client/IronManDraw.java") != null
                && src("network/IronManVfxPacket.java") != null,
                "Client S2C VFX renderer pipeline present");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
