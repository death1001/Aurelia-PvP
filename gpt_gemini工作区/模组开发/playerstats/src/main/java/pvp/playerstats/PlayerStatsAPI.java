package pvp.playerstats;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.puffish.attributesmod.api.DynamicModification;
import net.puffish.attributesmod.api.PuffishAttributes;

/**
 * 供 KubeJS（pvp_weapon_damage.js / pvp_classes_and_reset.js）及其他模组直接调用的角色属性统一读取接口。
 */
public final class PlayerStatsAPI {
    private PlayerStatsAPI() {}

    private static double safeAttr(LivingEntity entity, Attribute attr, double fallback) {
        if (entity == null || attr == null) return fallback;
        AttributeInstance inst = entity.getAttribute(attr);
        return inst != null ? inst.getValue() : fallback;
    }

    private static double safeDynamicRelative(LivingEntity entity, Attribute attr) {
        if (entity == null || attr == null) return 0.0D;
        try {
            return DynamicModification.create().withPositive(attr, entity).relativeTo(1.0D);
        } catch (Throwable t) {
            return 0.0D;
        }
    }

    public static double getCritChance(LivingEntity entity) {
        return Math.max(0.0D, Math.min(1.0D, safeAttr(entity, PlayerStatsAttributes.CRIT_CHANCE.get(), 0.05D)));
    }

    public static double getCritDamage(LivingEntity entity) {
        return Math.max(1.0D, safeAttr(entity, PlayerStatsAttributes.CRIT_DAMAGE.get(), 1.50D));
    }

    public static double getPhysicalDamageBonus(LivingEntity entity) {
        return safeAttr(entity, PlayerStatsAttributes.PHYSICAL_DAMAGE_BONUS.get(), 0.0D);
    }

    public static double getMagicDamageBonus(LivingEntity entity) {
        return safeDynamicRelative(entity, PuffishAttributes.MAGIC_DAMAGE);
    }

    public static double getMeleeDamageBonus(LivingEntity entity) {
        return safeDynamicRelative(entity, PuffishAttributes.MELEE_DAMAGE);
    }

    public static double getRangedDamageBonus(LivingEntity entity) {
        return safeDynamicRelative(entity, PuffishAttributes.RANGED_DAMAGE);
    }

    public static double getResistance(LivingEntity entity) {
        return Math.max(0.0D, safeDynamicRelative(entity, PuffishAttributes.RESISTANCE));
    }

    public static double getLifeSteal(LivingEntity entity) {
        return Math.max(0.0D, safeDynamicRelative(entity, PuffishAttributes.LIFE_STEAL));
    }

    public static double getSprintingSpeedBonus(LivingEntity entity) {
        return safeDynamicRelative(entity, PuffishAttributes.SPRINTING_SPEED);
    }

    public static double getAttributeWeaponDamageBonus(LivingEntity entity, String weaponCat) {
        if (entity == null || weaponCat == null) return 0.0D;
        return switch (weaponCat) {
            case "weapons" -> safeAttr(entity, PlayerStatsAttributes.WEAPON_DAMAGE_BONUS.get(), 0.0D);
            case "staves" -> safeAttr(entity, PlayerStatsAttributes.STAFF_DAMAGE_BONUS.get(), 0.0D);
            case "bows" -> safeAttr(entity, PlayerStatsAttributes.BOW_DAMAGE_BONUS.get(), 0.0D);
            default -> 0.0D;
        };
    }

    public static double getMaxWeaponReductionCap() {
        try {
            return PlayerStatsConfig.MAX_WEAPON_REDUCTION.get();
        } catch (Throwable t) {
            return 0.80D;
        }
    }

    public static double getRawWeaponDamageReduction(LivingEntity entity, String weaponCat) {
        if (entity == null || weaponCat == null) return 0.0D;
        return switch (weaponCat) {
            case "weapons" -> Math.max(0.0D, safeAttr(entity, PlayerStatsAttributes.WEAPON_DAMAGE_REDUCTION.get(), 0.0D));
            case "staves" -> Math.max(0.0D, safeAttr(entity, PlayerStatsAttributes.STAFF_DAMAGE_REDUCTION.get(), 0.0D));
            case "bows" -> Math.max(0.0D, safeAttr(entity, PlayerStatsAttributes.BOW_DAMAGE_REDUCTION.get(), 0.0D));
            default -> 0.0D;
        };
    }

    public static double getWeaponDamageReduction(LivingEntity entity, String weaponCat) {
        return Math.min(getMaxWeaponReductionCap(), getRawWeaponDamageReduction(entity, weaponCat));
    }

    public static void syncToClient(ServerPlayer player) {
        if (player == null) return;
        PlayerStatsMod.syncPlayer(player);
    }
}
