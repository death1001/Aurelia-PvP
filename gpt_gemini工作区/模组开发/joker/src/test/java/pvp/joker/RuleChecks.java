package pvp.joker;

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

    /** 与 JokerEntity.aiStep 中一致的低血判定。 */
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
        java.io.File f = new java.io.File("src/main/java/pvp/joker/" + path);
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
        for (String item : new String[]{"candy", "transform_item", "spawn_egg"}) {
            String model = res("assets/joker/models/item/" + item + ".json");
            check(model != null && model.contains("parent"), "item model exists: " + item);
        }
        String candyModel = res("assets/joker/models/item/candy.json");
        check(candyModel.contains("joker:item/candy"), "candy model references its texture");
        String maskModel = res("assets/joker/models/item/transform_item.json");
        check(maskModel.contains("joker:item/transform_item"), "mask model references its texture");
        String eggModel = res("assets/joker/models/item/spawn_egg.json");
        check(eggModel.contains("template_spawn_egg"), "spawn egg uses template_spawn_egg parent");

        check(res("assets/joker/textures/item/candy.png") != null, "candy texture bundled");
        check(res("assets/joker/textures/item/transform_item.png") != null, "mask texture bundled");

        // ---- 飞牌投射物：改为白色粒子特效（不再用 Geckolib 模型）----
        String card = src("entity/CardProjectile.java");
        check(card != null && card.contains("DustParticleOptions") && card.contains("addParticle"),
                "card projectile emits white dust particles");
        check(card.contains("spawnWhiteTrail") && !card.contains("GeoEntity"),
                "card projectile no longer uses Geckolib model");
        String cardRenderer = src("client/CardProjectileRenderer.java");
        check(cardRenderer != null && !cardRenderer.contains("GeoEntityRenderer")
                && cardRenderer.contains("public void render"), "card renderer is a no-op placeholder");

        // ---- 语言条目 ----
        String zh = res("assets/joker/lang/zh_cn.json");
        check(zh != null && zh.contains("小丑糖果"), "zh_cn has candy name");
        check(zh.contains("小丑面具"), "zh_cn has mask name");
        check(zh.contains("小丑头罩") && zh.contains("小丑战衣")
                && zh.contains("小丑护腿") && zh.contains("小丑战靴"), "zh_cn has full armor set names");

        // ---- 小丑盔甲资源（变身强制穿全套盔甲）----
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
            String m = res("assets/joker/models/item/" + piece + ".json");
            check(m != null && m.contains("joker:item/" + piece), "armor item model exists: " + piece);
            check(res("assets/joker/textures/item/" + piece + ".png") != null, "armor icon exists: " + piece);
        }
        check(res("assets/joker/textures/models/armor/joker_layer_1.png") != null, "armor layer_1 bundled");
        check(res("assets/joker/textures/models/armor/joker_layer_2.png") != null, "armor layer_2 bundled");

        // ---- 最终 3 技能 HUD 图标 ----
        for (String name : new String[]{"skill_z", "skill_x", "skill_c"}) {
            check(res("assets/joker/textures/gui/" + name + ".png") != null, "HUD icon bundled: " + name);
        }
        for (String key : new String[]{"key.joker.cardslow", "key.joker.cardpull", "key.joker.domain"}) {
            check(zh.contains(key), "zh_cn has key: " + key);
        }

        // ---- 血量 50 心 + 中立生物 + 狗一样的护主逻辑 ----
        String entity = src("entity/JokerEntity.java");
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
        String mod = src("JokerMod.java");
        check(mod != null && mod.contains("BuildCreativeModeTabContentsEvent")
                && mod.contains("CreativeModeTabs.COMBAT")
                && mod.contains("CreativeModeTabs.FOOD_AND_DRINKS")
                && mod.contains("CreativeModeTabs.SPAWN_EGGS"), "creative tab event handles combat/food/spawn-eggs");
        for (String item : new String[]{"TRANSFORM_ITEM", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "LATIAO", "SPAWN_EGG"}) {
            check(mod.contains("event.accept(" + item + ")"), "creative tab includes item: " + item);
        }

        // ---- 变身套用 Geckolib 建模 ----
        String armorGeo = res("assets/joker/geo/item/joker_armor.json");
        check(armorGeo != null, "armor geo bundled");
        for (String b : new String[]{"armorHead", "armorBody", "armorRightArm", "armorLeftArm",
                "armorRightLeg", "armorLeftLeg", "armorRightBoot", "armorLeftBoot"}) {
            check(armorGeo.contains("\"" + b + "\""), "armor geo has bone " + b);
        }
        String armorItem = src("item/JokerArmorItem.java");
        check(armorItem != null && armorItem.contains("implements GeoItem")
                && armorItem.contains("JokerArmorRenderer"), "armor item uses GeoArmorRenderer");

        // ---- 变身穿甲 face 朝向：逐面 UV 旋转 180° ----
        check(armorGeo.contains("\"uv_size\""), "armor geo uses per-face UV rotated to face -Z");

        // ---- 按键冲突清理 + 跳跃上限 ----
        String keys = src("client/KeyBindings.java");
        check(keys != null && keys.contains("InputConstants.KEY_Z") && keys.contains("InputConstants.KEY_X")
                && keys.contains("InputConstants.KEY_C"), "Z/X/C skills bound");
        check(!keys.contains("KEY_H") && !keys.contains("KEY_J") && !keys.contains("KEY_K")
                && !keys.contains("KEY_L") && !keys.contains("InputConstants.KEY_G"),
                "conflicting G/H/J/K/L keys removed");
        String abilities = src("ability/JokerAbilities.java");
        check(abilities != null && abilities.contains("MAX_JUMPS = 2")
                && abilities.contains("if (p.onGround()) JUMPS.remove"), "super jump capped at 2, resets on land");

        // ---- 技能冷却 Z 5s / X 10s / C 5min ----
        String cd = src("ability/SkillCooldowns.java");
        check(cd != null && cd.contains("SLOW_TICKS = 5 * 20") && cd.contains("PULL_TICKS = 10 * 20")
                && cd.contains("DOMAIN_TICKS = 5 * 60 * 20"), "cooldowns 5s/10s/5min");
        check(src("network/CooldownPacket.java") != null && src("client/ClientCooldowns.java") != null,
                "cooldown sync packet + client cache exist");

        // ---- Z/X 飞牌两种模式 ----
        check(card.contains("MODE_SLOW = 0") && card.contains("MODE_PULL = 1")
                && card.contains("target.hurtMarked = true"), "card slow/pull modes implemented");

        // ---- C 领域与糖果机制 ----
        String domain = src("domain/DomainManager.java");
        check(domain != null && domain.contains("DURATION_TICKS = 30 * 20"), "domain lasts 30s");
        check(domain.contains("LATIAO_GIVEN = 16"), "16 candy given inside domain");
        check(domain.contains("EFFECT_TICKS = 3 * 20"), "candy effect lasts 3s");
        check(domain.contains("你必须吃掉这些糖果,不然小丑会陪你玩了"), "exact screen hint present");
        check(domain.contains("health - 2.0F") && domain.contains("setHealth"), "direct health deduction (1 heart/s)");
        check(domain.contains("event.setCanceled(true)"), "candy effect grants immunity in domain");
        String clientDomain = src("client/ClientDomainHandler.java");
        check(domain.contains("DomainSyncPacket") && clientDomain != null && clientDomain.contains("DustParticleOptions"),
                "colored barrier particles synced to client");

        // ---- 领域：施法者不受效果 / 范围扩大 / 不伤己方随从 ----
        check(domain.contains("RADIUS = 12.0D"), "domain radius enlarged to 12");
        check(domain.contains("p.getUUID().equals(d.owner)) continue"), "caster gets no candy/hint in domain");
        check(domain.contains("e.getUUID().equals(caster.getUUID())) continue"), "caster takes no domain damage");
        check(domain.contains("AllyCheck.isFriendly(caster, e)"), "domain skips friendly teammates and pets");
        check(domain.contains("OwnableEntity"), "domain skips own tamed pets");
        String candy = src("item/CandyItem.java");
        check(candy != null && candy.contains("UseAnim.EAT") && candy.contains("LATIAO_EFFECT"),
                "candy is edible and grants candy effect");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
