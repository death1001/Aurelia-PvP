package pvp.taotie;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 魔武饕餮永久吞噬成长数值中心（直至死亡重置）。
 * 单层成长（每吞噬 1 把自制模组武器）：
 * - 最大生命值 +2.0
 * - 护甲值 +1.0
 * - 移动速度 +0.6% (MULTIPLY_BASE)
 * - 生命偷取 +0.4% (MULTIPLY_BASE)
 * - 双抗减免 +1.0%（物理武器/弓箭减免 +1% & 魔法抗性 +1%）
 * - 双伤加成 +3.0%（物理伤害加成 +3% & 魔法伤害加成 +3%）
 * - 暴击率 +0.5%
 * - 暴击伤害 +1.5%
 */
public final class TaotieStats {
    private TaotieStats() {}

    public static final int MAX_DEVOUR_STACKS = 40;
    public static final int DEVOUR_CHANNEL_TICKS = 24; // 1.2s 按住右键吞噬引导

    public static final double HEALTH_PER_STACK = 2.0D;
    public static final double ARMOR_PER_STACK = 1.0D;
    public static final double SPEED_PER_STACK = 0.006D;
    public static final double LIFESTEAL_PER_STACK = 0.004D;
    public static final double DUAL_RESIST_PER_STACK = 0.01D;
    public static final double DUAL_DAMAGE_PER_STACK = 0.03D;
    public static final double CRIT_CHANCE_PER_STACK = 0.005D;
    public static final double CRIT_DAMAGE_PER_STACK = 0.015D;

    // 固定 UUID，确保所有修饰符幂等覆盖与干净移除
    private static final UUID MOD_HEALTH = modUuid("max_health");
    private static final UUID MOD_ARMOR = modUuid("armor");
    private static final UUID MOD_SPEED = modUuid("move_speed");
    private static final UUID MOD_LIFESTEAL = modUuid("life_steal");
    private static final UUID MOD_WEAPON_RES = modUuid("weapon_res");
    private static final UUID MOD_BOW_RES = modUuid("bow_res");
    private static final UUID MOD_MAGIC_RES = modUuid("magic_res");
    private static final UUID MOD_PHYS_DMG = modUuid("phys_dmg");
    private static final UUID MOD_MAGIC_DMG = modUuid("magic_dmg");
    private static final UUID MOD_CRIT_CHANCE = modUuid("crit_chance");
    private static final UUID MOD_CRIT_DAMAGE = modUuid("crit_damage");

    private static final UUID HUNGER_DAMAGE = modUuid("hunger_damage");
    private static final UUID HUNGER_ARMOR = modUuid("hunger_armor");
    private static final UUID HUNGER_SPEED = modUuid("hunger_speed");
    static void applyHarvest(ServerPlayer player,int power) {
        int n = Math.max(0,Math.min(HungerRules.MAX_POWER,power));
        if (n == 0) { clearHarvest(player); return; }
        setModifier(player,Attributes.ATTACK_DAMAGE,HUNGER_DAMAGE,"taotie_hunger_damage",n,AttributeModifier.Operation.ADDITION);
        setModifier(player,Attributes.ARMOR,HUNGER_ARMOR,"taotie_hunger_armor",n,AttributeModifier.Operation.ADDITION);
        setModifier(player,Attributes.MOVEMENT_SPEED,HUNGER_SPEED,"taotie_hunger_speed",.02D*n,AttributeModifier.Operation.MULTIPLY_BASE);
        syncPlayerStatsPanel(player);
    }

    static void clearHarvest(ServerPlayer player) {
        removeModifier(player,Attributes.ATTACK_DAMAGE,HUNGER_DAMAGE);
        removeModifier(player,Attributes.ARMOR,HUNGER_ARMOR);
        removeModifier(player,Attributes.MOVEMENT_SPEED,HUNGER_SPEED);
        syncPlayerStatsPanel(player);
    }

    private static final String ATTR_LIFE_STEAL = "puffish_attributes:life_steal";
    private static final String ATTR_MAGIC_RES = "puffish_attributes:magic_resistance";
    private static final String ATTR_MAGIC_DMG = "puffish_attributes:magic_damage";
    private static final String ATTR_WEAPON_RES = "playerstats:weapon_damage_reduction";
    private static final String ATTR_BOW_RES = "playerstats:bow_damage_reduction";
    private static final String ATTR_PHYS_DMG = "playerstats:physical_damage_bonus";
    private static final String ATTR_CRIT_CHANCE = "playerstats:crit_chance";
    private static final String ATTR_CRIT_DAMAGE = "playerstats:crit_damage";

    private static UUID modUuid(String key) {
        return UUID.nameUUIDFromBytes(("taotie:attr:" + key).getBytes(StandardCharsets.UTF_8));
    }

    public static int clampStacks(int stacks) {
        return Math.max(0, Math.min(MAX_DEVOUR_STACKS, stacks));
    }

    public static double bonusHealth(int stacks) { return clampStacks(stacks) * HEALTH_PER_STACK; }
    public static double bonusArmor(int stacks) { return clampStacks(stacks) * ARMOR_PER_STACK; }
    public static double bonusSpeed(int stacks) { return clampStacks(stacks) * SPEED_PER_STACK; }
    public static double bonusLifesteal(int stacks) { return clampStacks(stacks) * LIFESTEAL_PER_STACK; }
    public static double bonusDualResist(int stacks) { return clampStacks(stacks) * DUAL_RESIST_PER_STACK; }
    public static double bonusDualDamage(int stacks) { return clampStacks(stacks) * DUAL_DAMAGE_PER_STACK; }
    public static double bonusCritChance(int stacks) { return clampStacks(stacks) * CRIT_CHANCE_PER_STACK; }
    public static double bonusCritDamage(int stacks) { return clampStacks(stacks) * CRIT_DAMAGE_PER_STACK; }

    public static void applyDevourAttributes(ServerPlayer player, int rawStacks) {
        if (player == null) return;
        int stacks = clampStacks(rawStacks);
        if (stacks <= 0) {
            clearDevourAttributes(player);
            return;
        }
        setModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH, "taotie_health", bonusHealth(stacks), AttributeModifier.Operation.ADDITION);
        setModifier(player, Attributes.ARMOR, MOD_ARMOR, "taotie_armor", bonusArmor(stacks), AttributeModifier.Operation.ADDITION);
        setModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, "taotie_speed", bonusSpeed(stacks), AttributeModifier.Operation.MULTIPLY_BASE);

        setModifierById(player, ATTR_LIFE_STEAL, MOD_LIFESTEAL, "taotie_lifesteal", bonusLifesteal(stacks), AttributeModifier.Operation.MULTIPLY_BASE);
        setModifierById(player, ATTR_WEAPON_RES, MOD_WEAPON_RES, "taotie_weapon_res", bonusDualResist(stacks), AttributeModifier.Operation.ADDITION);
        setModifierById(player, ATTR_BOW_RES, MOD_BOW_RES, "taotie_bow_res", bonusDualResist(stacks), AttributeModifier.Operation.ADDITION);
        setModifierById(player, ATTR_MAGIC_RES, MOD_MAGIC_RES, "taotie_magic_res", bonusDualResist(stacks), AttributeModifier.Operation.MULTIPLY_BASE);
        setModifierById(player, ATTR_PHYS_DMG, MOD_PHYS_DMG, "taotie_phys_dmg", bonusDualDamage(stacks), AttributeModifier.Operation.ADDITION);
        setModifierById(player, ATTR_MAGIC_DMG, MOD_MAGIC_DMG, "taotie_magic_dmg", bonusDualDamage(stacks), AttributeModifier.Operation.MULTIPLY_BASE);
        setModifierById(player, ATTR_CRIT_CHANCE, MOD_CRIT_CHANCE, "taotie_crit_chance", bonusCritChance(stacks), AttributeModifier.Operation.ADDITION);
        setModifierById(player, ATTR_CRIT_DAMAGE, MOD_CRIT_DAMAGE, "taotie_crit_damage", bonusCritDamage(stacks), AttributeModifier.Operation.ADDITION);

        syncPlayerStatsPanel(player);
    }

    public static void clearDevourAttributes(ServerPlayer player) {
        if (player == null) return;
        removeModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH);
        removeModifier(player, Attributes.ARMOR, MOD_ARMOR);
        removeModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);

        removeModifierById(player, ATTR_LIFE_STEAL, MOD_LIFESTEAL);
        removeModifierById(player, ATTR_WEAPON_RES, MOD_WEAPON_RES);
        removeModifierById(player, ATTR_BOW_RES, MOD_BOW_RES);
        removeModifierById(player, ATTR_MAGIC_RES, MOD_MAGIC_RES);
        removeModifierById(player, ATTR_PHYS_DMG, MOD_PHYS_DMG);
        removeModifierById(player, ATTR_MAGIC_DMG, MOD_MAGIC_DMG);
        removeModifierById(player, ATTR_CRIT_CHANCE, MOD_CRIT_CHANCE);
        removeModifierById(player, ATTR_CRIT_DAMAGE, MOD_CRIT_DAMAGE);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        syncPlayerStatsPanel(player);
    }

    public static void setModifier(ServerPlayer player, Attribute attr, UUID uuid, String name, double value, AttributeModifier.Operation op) {
        if (player == null || attr == null) return;
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(uuid);
        if (Math.abs(value) > 1e-6) {
            inst.addTransientModifier(new AttributeModifier(uuid, name, value, op));
        }
    }

    public static void removeModifier(ServerPlayer player, Attribute attr, UUID uuid) {
        if (player == null || attr == null) return;
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null) inst.removeModifier(uuid);
    }

    public static void setModifierById(ServerPlayer player, String attrId, UUID uuid, String name, double value, AttributeModifier.Operation op) {
        ResourceLocation rl = ResourceLocation.tryParse(attrId);
        if (rl == null) return;
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
        if (attr != null) {
            setModifier(player, attr, uuid, name, value, op);
        }
    }

    public static void removeModifierById(ServerPlayer player, String attrId, UUID uuid) {
        ResourceLocation rl = ResourceLocation.tryParse(attrId);
        if (rl == null) return;
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
        if (attr != null) {
            removeModifier(player, attr, uuid);
        }
    }

    public static void syncPlayerStatsPanel(ServerPlayer player) {
        if (player == null) return;
        try {
            Class<?> api = Class.forName("pvp.playerstats.PlayerStatsAPI");
            api.getMethod("syncToClient", ServerPlayer.class).invoke(null, player);
        } catch (Throwable ignored) {}
    }
}
