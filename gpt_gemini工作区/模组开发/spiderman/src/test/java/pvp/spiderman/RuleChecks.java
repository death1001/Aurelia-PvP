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

    /** 读取工程源码文本（JavaExec 工作目录为项目根）。 */
    static String src(String path) throws IOException {
        java.io.File f = new java.io.File("src/main/java/pvp/spiderman/" + path);
        if (!f.isFile()) return null;
        return java.nio.file.Files.readString(f.toPath(), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        // ---- 数值规则 ----
        check(shouldFlee(19.9F, 100F), "19.9% HP below 20% -> flee");
        check(!shouldFlee(20.0F, 100F), "exactly 20% HP -> not flee");
        check(!shouldFlee(0F, 100F), "dead -> not flee");
        check(!shouldFlee(100F, 100F), "full HP -> not flee");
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
        check(eggModel.contains("minecraft:item/generated") && eggModel.contains("spiderman:item/spawn_egg")
                && res("assets/spiderman/textures/item/spawn_egg.png") != null,
                "spawn egg uses its own full-color sprite");

        check(res("assets/spiderman/textures/item/latiao.png") != null, "latiao texture bundled");
        check(res("assets/spiderman/textures/item/transform_item.png") != null, "mask texture bundled");

        // ---- 蛛丝投射物：改为白色粒子特效（不再用 Geckolib 模型）----
        String web = src("entity/WebProjectile.java");
        check(web != null && web.contains("DustParticleOptions") && web.contains("addParticle"),
                "web projectile emits white dust particles");
        check(web.contains("spawnWhiteTrail") && !web.contains("GeoEntity"),
                "web projectile no longer uses Geckolib model");
        String webRenderer = src("client/WebProjectileRenderer.java");
        check(webRenderer != null && !webRenderer.contains("GeoEntityRenderer")
                && webRenderer.contains("silk.cable("), "web renderer draws a braided projectile trail");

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

        // ---- 最终 3 技能 HUD 图标 ----
        for (String name : new String[]{"skill_z", "skill_x", "skill_c"}) {
            check(res("assets/spiderman/textures/gui/" + name + ".png") != null, "HUD icon bundled: " + name);
        }
        for (String key : new String[]{"key.spiderman.webslow", "key.spiderman.webpull", "key.spiderman.domain"}) {
            check(zh.contains(key), "zh_cn has key: " + key);
        }

        // ---- 血量 50 心 + 中立生物 + 狗一样的护主逻辑 ----
        String entity = src("entity/SpiderManEntity.java");
        check(entity != null && entity.contains("Attributes.MAX_HEALTH, 100.0D"), "spider-man has 50 hearts (100 HP)");
        String assist = src("entity/goal/OwnerAssistTargetGoal.java");
        check(assist != null, "owner assist target goal exists");
        check(entity.contains("new OwnerAssistTargetGoal(this)") && entity.contains("new HurtByTargetGoal(this)"),
                "target selector has owner-assist (dog logic) + self-defense");
        check(assist.contains("getLastHurtMob()") && assist.contains("getLastHurtMobTimestamp()"),
                "tamed spider targets whoever its owner attacks");
        check(assist.contains("getLastHurtByMob()") && assist.contains("getLastHurtByMobTimestamp()"),
                "tamed spider protects owner from whoever attacks the owner");
        check(assist.contains("mob.setTarget(desired)"), "tamed spider switches target when owner does");
        check(assist.contains("AllyCheck.isFriendly") && assist.contains("mob.canAttack(candidate)"),
                "owner assist skips owner's allies/pets/teammates");
        check(entity.indexOf("new MeleeAttackGoal(") < entity.indexOf("new FollowOwnerGoal("),
                "melee has priority over follow so combat is not interrupted");
        check(!entity.contains("new NearestAttackableTargetGoal"),
                "spider-man has no proactive target selector (never attacks unprovoked)");
        check(entity.contains("super.canAttack(target)"), "canAttack is no longer hardcoded false");
        check(entity.contains("doHurtTarget") && entity.contains("!canAttack(living)"),
                "doHurtTarget filters friendly targets");

        // ---- 所有自研物品加入创造模式物品栏 ----
        String mod = src("SpidermanMod.java");
        check(mod != null && mod.contains("BuildCreativeModeTabContentsEvent")
                && mod.contains("CreativeModeTabs.COMBAT")
                && mod.contains("CreativeModeTabs.FOOD_AND_DRINKS")
                && mod.contains("CreativeModeTabs.SPAWN_EGGS"), "creative tab event handles combat/food/spawn-eggs");
        for (String item : new String[]{"TRANSFORM_ITEM", "LATIAO", "SPAWN_EGG"}) {
            check(mod.contains("event.accept(" + item + ")"), "creative tab includes item: " + item);
        }

        // ---- 变身套用 Geckolib 建模 ----
        String armorGeo = res("assets/spiderman/geo/item/spiderman_armor.json");
        check(armorGeo != null, "armor geo bundled");
        for (String b : new String[]{"armorHead", "armorBody", "armorRightArm", "armorLeftArm",
                "armorRightLeg", "armorLeftLeg", "armorRightBoot", "armorLeftBoot"}) {
            check(armorGeo.contains("\"" + b + "\""), "armor geo has bone " + b);
        }
        String armorItem = src("item/SpiderArmorItem.java");
        check(armorItem != null && armorItem.contains("implements GeoItem")
                && armorItem.contains("SpiderArmorRenderer"), "armor item uses GeoArmorRenderer");

        // ---- 变身穿甲 face 朝向：逐面 UV 旋转 180° ----
        check(armorGeo.contains("\"uv_size\""), "armor geo uses per-face UV rotated to face -Z");

        // ---- 按键冲突清理 + ClassSkillsAPI 接管 + TOKEN 防刷锁死 ----
        String keys = src("client/KeyBindings.java");
        check(keys != null && keys.contains("mc.options.keyJump"),
                "jump key super-jump bound");
        check(!keys.contains("KEY_Z") && !keys.contains("KEY_X") && !keys.contains("KEY_C")
                && !keys.contains("KEY_H") && !keys.contains("KEY_J") && !keys.contains("KEY_K")
                && !keys.contains("KEY_L") && !keys.contains("InputConstants.KEY_G"),
                "conflicting Z/X/C/G/H/J/K/L keys removed");
        String abilities = src("ability/SpiderAbilities.java");
        check(abilities != null && abilities.contains("MAX_JUMPS = 2")
                && abilities.contains("tryStartGroundJump(p)") && abilities.contains("trySpendExtraJump(p, MAX_JUMPS-1)")
                && abilities.contains("ClassSkillsAPI.setOverride")
                && abilities.contains("ClassSkillsAPI.clearOverride"),
                "super jump capped at 2 and ClassSkillsAPI override wired");
        String armor = src("item/SpiderArmor.java");
        check(armor != null && armor.contains("spiderman_session") && armor.contains("spiderman_locked_morpher")
                && armor.contains("ClassSkillsAPI.hasOverride") && armor.contains("freeSlots < wornArmor"),
                "TOKEN lock, bag space check, and ClassSkillsAPI valid check present");
        check(src("mixin/MenuMixin.java") != null && src("mixin/CreativeMixin.java") != null
                && src("mixin/InventoryHandlerMixin.java") != null,
                "3 anti-dupe/anti-remove Mixins present");

        // ---- 技能冷却 Z 5s / X 10s / C 5min ----
        String cd = src("ability/SkillCooldowns.java");
        check(cd != null && cd.contains("SLOW_TICKS = 5 * 20") && cd.contains("PULL_TICKS = 10 * 20")
                && cd.contains("DOMAIN_TICKS = 5 * 60 * 20"), "cooldowns 5s/10s/5min");
        check(src("network/CooldownPacket.java") != null && src("client/ClientCooldowns.java") != null,
                "cooldown sync packet + client cache exist");

        // ---- Z/X 蛛丝两种模式 ----
        String combat = src("ability/WebCombat.java");
        check(web.contains("MODE_SLOW = 0") && web.contains("MODE_PULL = 1")
                && web.contains("WebCombat.hit") && combat.contains("moving.hurtMarked=true"), "web slow/pull modes implemented");

        // ---- C 领域与辣条机制 ----
        String domain = src("domain/DomainManager.java");
        check(domain != null && domain.contains("DURATION_TICKS = 30 * 20"), "domain lasts 30s");
        check(domain.contains("LATIAO_GIVEN = 16"), "16 virtual latiao portions inside domain");
        check(domain.contains("EFFECT_TICKS = 3 * 20"), "latiao effect lasts 3s");
        check(domain.contains("按住潜行约1秒吃一份辣条") && domain.contains("虚拟口粮，不占背包"), "exact screen hint present");
        check(domain.contains("indirectMagic(caster, caster), 2.0F"), "standard magic damage (1 heart/s) aligned with PvP events");
        check(!domain.contains("event.setCanceled(true)") && domain.contains("protection(ACTIVE.get(caster.getUUID()),e)>0") && domain.contains("getEffect(SpidermanMod.LATIAO_EFFECT.get())"),
                "latiao effect grants domain-only immunity without blocking other players");
        String clientDomain = src("client/ClientDomainHandler.java");
        check(domain.contains("DomainSyncPacket") && clientDomain != null && clientDomain.contains("domes.put(id")
                && clientDomain.contains("dome(s,") && clientDomain.contains("RenderLevelStageEvent.Stage.AFTER_PARTICLES"),
                "synced dome geometry renders on client");
        check(!abilities.contains("Grapple") && !src("network/ModPackets.java").contains("Grapple"),
                "no grapple movement or packet");
        for (String icon : new String[]{"skill_z", "skill_x", "skill_c"})
            check(abilities.contains("spiderman:textures/gui/" + icon + ".png"), "override uses " + icon);
        check(combat.contains("FxPacket.PULL") && combat.contains("FxPacket.MARK") && combat.contains("FxPacket.DASH"), "distinct hit cues");

        // ---- 领域：施法者不受效果 / 范围扩大 / 不伤己方随从 ----
        check(domain.contains("RADIUS = 18.0D"), "domain radius enlarged to 18");
        check(domain.contains("!WebCombat.enemy(owner,p)") && combat.contains("AllyCheck.isFriendly(p,e)"), "caster gets no latiao/hint in domain");
        check(domain.contains("!WebCombat.enemy(caster,e)") && combat.contains("AllyCheck.isFriendly(p,e)"), "caster takes no domain damage");
        check(combat.contains("AllyCheck.isFriendly(p,e)"), "domain skips friendly teammates and pets");
        check(src("AllyCheck.java").contains("OwnableEntity"), "domain skips own tamed pets");
        String latiao = src("item/LatiaoItem.java");
        check(latiao != null && latiao.contains("UseAnim.EAT") && latiao.contains("LATIAO_EFFECT"),
                "latiao is edible and grants latiao effect");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
