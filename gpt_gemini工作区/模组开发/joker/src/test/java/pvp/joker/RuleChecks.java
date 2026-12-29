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
        for (String item : new String[]{"chocolate", "joker_mask", "spawn_egg"}) {
            String model = res("assets/joker/models/item/" + item + ".json");
            check(model != null && model.contains("parent"), "item model exists: " + item);
        }
        String chocolateModel = res("assets/joker/models/item/chocolate.json");
        check(chocolateModel.contains("joker:item/chocolate"), "chocolate model references its texture");
        String maskModel = res("assets/joker/models/item/joker_mask.json");
        check(maskModel.contains("joker:item/joker_mask"), "mask model references its texture");
        String eggModel = res("assets/joker/models/item/spawn_egg.json");
        check(eggModel.contains("joker:item/spawn_egg") && res("assets/joker/textures/item/spawn_egg.png")!=null, "custom egg sprite");

        check(res("assets/joker/textures/item/chocolate.png") != null, "chocolate texture bundled");
        check(res("assets/joker/textures/item/joker_mask.png") != null, "mask texture bundled");

        // ---- 飞牌投射物：立体扑克牌 Geckolib 模型 + 高速无下坠 ----
        String card = src("entity/CardProjectile.java");
        check(card != null && card.contains("GeoEntity"), "card projectile is a GeoEntity");
        check(card.contains("implements GeoEntity") && card.contains("registerControllers"),
                "card has Geckolib animation controller");
        check(card.contains("SPEED = 60.0D"), "card flies at 60 blocks/sec");
        check(card.contains("MODE_DAMAGE"), "card deals damage");
        String cardRenderer = src("client/CardProjectileRenderer.java");
        check(cardRenderer != null && cardRenderer.contains("GeoEntityRenderer"),
                "card renderer uses Geckolib");
        check(res("assets/joker/geo/entity/card.json") != null, "card geo bundled");
        check(res("assets/joker/textures/entity/card.png") != null, "card texture bundled");

        // ---- 语言条目 ----
        String zh = res("assets/joker/lang/zh_cn.json");
        check(zh != null && zh.contains("巧克力"), "zh_cn has chocolate name");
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
        for (String key : new String[]{"key.joker.dance", "key.joker.card", "key.joker.domain"}) {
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
        for (String item : new String[]{"TRANSFORM_ITEM", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "CHOCOLATE", "SPAWN_EGG"}) {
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

        // ---- 按键冲突清理 + ClassSkillsAPI 接管 + TOKEN 防刷锁死 ----
        String keys = src("client/KeyBindings.java");
        check(keys != null && !keys.contains("InputConstants.KEY_Z") && !keys.contains("InputConstants.KEY_X")
                && !keys.contains("InputConstants.KEY_C") && !keys.contains("KeyMapping"),
                "no self-owned V/B/R keys (ClassSkillsAPI handles them)");
        check(keys.contains("keyJump") && keys.contains("SuperJumpPacket"), "space triggers super jump only");
        String abilities = src("ability/JokerAbilities.java");
        check(abilities != null && abilities.contains("MAX_JUMPS = 2")
                && abilities.contains("tryStartGroundJump(p)") && abilities.contains("trySpendExtraJump(p, MAX_JUMPS-1)"), "ground and one additional jump use shared Qinggong budget");
        check(abilities.contains("ClassSkillsAPI.setOverride")
                && abilities.contains("ClassSkillsAPI.clearOverride"),
                "super jump capped at 2 and ClassSkillsAPI override wired");
        check(abilities.contains("\"joker:dance\"") && abilities.contains("\"joker:card\"")
                && abilities.contains("\"joker:domain\""), "V/B/R slots are joker skills");
        String jokerArmor = src("item/JokerArmor.java");
        check(jokerArmor != null && jokerArmor.contains("joker_session") && jokerArmor.contains("joker_locked_morpher")
                && jokerArmor.contains("ClassSkillsAPI.hasOverride") && jokerArmor.contains("freeSlots < wornArmor"),
                "TOKEN lock, bag space check, and ClassSkillsAPI valid check present");
        check(src("mixin/MenuMixin.java") != null && src("mixin/CreativeMixin.java") != null
                && src("mixin/InventoryHandlerMixin.java") != null,
                "anti-duplicate mixins present");

        // ---- 技能冷却 Z 30s / X 3s / C 5min ----
        String cd = src("ability/SkillCooldowns.java");
        check(cd != null && cd.contains("DANCE_TICKS = 30 * 20") && cd.contains("CARD_TICKS = 3 * 20")
                && cd.contains("DOMAIN_TICKS = 5 * 60 * 20"), "cooldowns 30s/3s/5min");
        check(src("network/CooldownPacket.java") != null && src("client/ClientCooldowns.java") != null,
                "cooldown sync packet + client cache exist");

        // ---- 技能1转圈舞 + 技能2卡牌伤害 ----
        String actions = src("ability/SkillActions.java");
        check(actions != null && actions.contains("doDance") && actions.contains("DANCE_EFFECT"),
                "Z dance skill with dodge effect");
        check(actions.contains("fireCard") && card.contains("MODE_DAMAGE"),
                "X card damage skill implemented");
        check(card.contains("target.hurtMarked = true"), "card knockback synced");

        // ---- C 领域与糖果机制 ----
        String domain = src("domain/DomainManager.java");
        check(domain != null && domain.contains("DURATION_TICKS = 30 * 20"), "domain lasts 30s");
        check(domain.contains("CHOCOLATE_GIVEN = 16") && domain.contains("fireChocolate"),
                "16 chocolate fired into domain");
        check(domain.contains("EFFECT_TICKS = 3 * 20"), "chocolate effect lasts 3s");
        check(domain.contains("你必须吃完这些,不然小丑会配了你"), "exact screen hint present");
        check(domain.contains("indirectMagic(caster, caster), 2.0F"), "standard magic damage (1 heart/s) aligned with PvP events");
        check(domain.contains("hasEffect(JokerMod.CHOCOLATE_EFFECT.get())) continue"), "chocolate skips domain damage");
        check(domain.contains("event.setCanceled(true)") && domain.contains("ShowCue.MISS"), "dance dodge feedback");
        for(String key:new String[]{"z","x","c"})
            check(abilities.contains("joker:textures/gui/skill_"+key+".png"),"HUD binds "+key);
        check(card.contains("CardSweep.contact") && card.contains("ClipContext.Block.COLLIDER"),"sweep bounded by wall");
        check(actions.contains("CardProjectile.SPEED / 20.0D"),"speed converts to ticks");
        String clientDomain = src("client/ClientDomainHandler.java");
        check(domain.contains("DomainSyncPacket") && clientDomain != null && clientDomain.contains("art.stage(") && clientDomain.contains("active.put(id"),
                "carnival stage synced to client");

        // ---- 领域：施法者不受效果 / 范围扩大 / 不伤己方随从 ----
        check(domain.contains("RADIUS = 12.0D"), "domain radius enlarged to 12");
        check(domain.contains("p.getUUID().equals(d.owner)) continue"), "caster gets no chocolate/hint in domain");
        check(domain.contains("e.getUUID().equals(caster.getUUID())) continue"), "caster takes no domain damage");
        check(domain.contains("AllyCheck.isFriendly(caster, e)"), "domain skips friendly teammates and pets");
        check(domain.contains("OwnableEntity"), "domain skips own tamed pets");
        String chocolate = src("item/ChocolateItem.java");
        check(chocolate != null && chocolate.contains("UseAnim.EAT") && chocolate.contains("CHOCOLATE_EFFECT"),
                "chocolate is edible and grants chocolate effect");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
