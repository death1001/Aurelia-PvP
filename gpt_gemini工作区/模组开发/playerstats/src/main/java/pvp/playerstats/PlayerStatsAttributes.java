package pvp.playerstats;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class PlayerStatsAttributes {
    public static final DeferredRegister<Attribute> REGISTRY =
        DeferredRegister.create(ForgeRegistries.ATTRIBUTES, PlayerStatsMod.MOD_ID);

    // 暴击率：默认 5% (0.05)，上限 100% (1.0)
    public static final RegistryObject<Attribute> CRIT_CHANCE = REGISTRY.register(
        "crit_chance",
        () -> new RangedAttribute("attribute.name.playerstats.crit_chance", 0.05D, 0.0D, 1.0D).setSyncable(true)
    );

    // 暴击伤害：默认 150% (1.50)，范围 100% ~ 1000%
    public static final RegistryObject<Attribute> CRIT_DAMAGE = REGISTRY.register(
        "crit_damage",
        () -> new RangedAttribute("attribute.name.playerstats.crit_damage", 1.50D, 1.0D, 10.0D).setSyncable(true)
    );

    // 物理伤害加成：默认 0% (0.0)，例如 0.25 = +25%
    public static final RegistryObject<Attribute> PHYSICAL_DAMAGE_BONUS = REGISTRY.register(
        "physical_damage_bonus",
        () -> new RangedAttribute("attribute.name.playerstats.physical_damage_bonus", 0.0D, -0.9D, 10.0D).setSyncable(true)
    );

    // 三类武器伤害加成（与技能树 pvp_dmg_* Tag 自动求和）
    public static final RegistryObject<Attribute> WEAPON_DAMAGE_BONUS = REGISTRY.register(
        "weapon_damage_bonus",
        () -> new RangedAttribute("attribute.name.playerstats.weapon_damage_bonus", 0.0D, -0.9D, 10.0D).setSyncable(true)
    );
    public static final RegistryObject<Attribute> STAFF_DAMAGE_BONUS = REGISTRY.register(
        "staff_damage_bonus",
        () -> new RangedAttribute("attribute.name.playerstats.staff_damage_bonus", 0.0D, -0.9D, 10.0D).setSyncable(true)
    );
    public static final RegistryObject<Attribute> BOW_DAMAGE_BONUS = REGISTRY.register(
        "bow_damage_bonus",
        () -> new RangedAttribute("attribute.name.playerstats.bow_damage_bonus", 0.0D, -0.9D, 10.0D).setSyncable(true)
    );

    // 三类武器伤害减免（受服务端配置上限钳制，默认最高 80%）
    public static final RegistryObject<Attribute> WEAPON_DAMAGE_REDUCTION = REGISTRY.register(
        "weapon_damage_reduction",
        () -> new RangedAttribute("attribute.name.playerstats.weapon_damage_reduction", 0.0D, 0.0D, 1.0D).setSyncable(true)
    );
    public static final RegistryObject<Attribute> STAFF_DAMAGE_REDUCTION = REGISTRY.register(
        "staff_damage_reduction",
        () -> new RangedAttribute("attribute.name.playerstats.staff_damage_reduction", 0.0D, 0.0D, 1.0D).setSyncable(true)
    );
    public static final RegistryObject<Attribute> BOW_DAMAGE_REDUCTION = REGISTRY.register(
        "bow_damage_reduction",
        () -> new RangedAttribute("attribute.name.playerstats.bow_damage_reduction", 0.0D, 0.0D, 1.0D).setSyncable(true)
    );

    private PlayerStatsAttributes() {}

    public static void register(IEventBus modBus) {
        REGISTRY.register(modBus);
        modBus.addListener(PlayerStatsAttributes::onModifyAttributes);
    }

    private static void onModifyAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, CRIT_CHANCE.get());
        event.add(EntityType.PLAYER, CRIT_DAMAGE.get());
        event.add(EntityType.PLAYER, PHYSICAL_DAMAGE_BONUS.get());
        event.add(EntityType.PLAYER, WEAPON_DAMAGE_BONUS.get());
        event.add(EntityType.PLAYER, STAFF_DAMAGE_BONUS.get());
        event.add(EntityType.PLAYER, BOW_DAMAGE_BONUS.get());
        event.add(EntityType.PLAYER, WEAPON_DAMAGE_REDUCTION.get());
        event.add(EntityType.PLAYER, STAFF_DAMAGE_REDUCTION.get());
        event.add(EntityType.PLAYER, BOW_DAMAGE_REDUCTION.get());
    }
}
