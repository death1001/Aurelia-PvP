package pvp.captainamerica;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.captainamerica.entity.CaptainAmericaEntity;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import pvp.captainamerica.item.CaptainAmericaArmorItem;
import pvp.captainamerica.item.CaptainAmericaArmorMaterial;
import pvp.captainamerica.item.CaptainShieldItem;
import pvp.captainamerica.item.MorpherItem;
import pvp.captainamerica.item.RationItem;
import pvp.captainamerica.network.ModPackets;

/** 美国队长：生物 NPC + 玩家变身 + 振金盾牌（EpicFight 武器 / Z/X/C 技能）。 */
@Mod(CaptainAmericaMod.MODID)
public final class CaptainAmericaMod {
    public static final String MODID = "captainamerica";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<CaptainAmericaEntity>> CAPTAIN =
            ENTITIES.register("captain_america", () -> EntityType.Builder
                    .of(CaptainAmericaEntity::new, MobCategory.CREATURE)
                    .sized(1.2f, 1.9f)
                    .clientTrackingRange(8)
                    .build("captain_america"));

    /** 回旋振金盾牌投射物（NPC 远距投掷 / 玩家 Z 回旋飞盾 / C 振金弹跳共用）。 */
    public static final RegistryObject<EntityType<CaptainShieldProjectile>> SHIELD_PROJECTILE =
            ENTITIES.register("shield_projectile", () -> EntityType.Builder
                    .<CaptainShieldProjectile>of(CaptainShieldProjectile::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("shield_projectile"));

    /** 变身器：右键穿上全套美队战甲并得到振金盾牌，接管 V/B/R 身体技，再次右键解除。 */
    public static final RegistryObject<Item> MORPHER =
            ITEMS.register("morpher", MorpherItem::new);

    /** 能量棒：招募生物 / 回血。 */
    public static final RegistryObject<Item> RATION =
            ITEMS.register("ration", RationItem::new);

    /** 振金盾牌：EpicFight 武器（SwordItem 类别），持盾按 Z/X/C 释放盾牌专属技（近战 10.5 点 = 原 7.0 × 1.5）。 */
    private static final net.minecraft.world.item.Tier VIBRANIUM_SHIELD_TIER = new net.minecraft.world.item.Tier() {
        @Override public int getUses() { return Tiers.IRON.getUses(); }
        @Override public float getSpeed() { return Tiers.IRON.getSpeed(); }
        @Override public float getAttackDamageBonus() { return 2.5F; }
        @Override public int getLevel() { return Tiers.IRON.getLevel(); }
        @Override public int getEnchantmentValue() { return Tiers.IRON.getEnchantmentValue(); }
        @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() { return Tiers.IRON.getRepairIngredient(); }
    };

    public static final RegistryObject<Item> SHIELD =
            ITEMS.register("shield", () -> new CaptainShieldItem(
                    VIBRANIUM_SHIELD_TIER, 7, -2.0F, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));

    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    CAPTAIN, 0x2E66AC, 0xCD282E, new Item.Properties()));

    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new CaptainAmericaArmorItem(
                    CaptainAmericaArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new CaptainAmericaArmorItem(
                    CaptainAmericaArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new CaptainAmericaArmorItem(
                    CaptainAmericaArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new CaptainAmericaArmorItem(
                    CaptainAmericaArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public CaptainAmericaMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::createAttributes);
        bus.addListener(this::buildCreativeTabs);
        ModPackets.init();
    }

    private void buildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(MORPHER);
            event.accept(SHIELD);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(RATION);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    private void createAttributes(EntityAttributeCreationEvent event) {
        event.put(CAPTAIN.get(), CaptainAmericaEntity.createAttributes().build());
    }
}
