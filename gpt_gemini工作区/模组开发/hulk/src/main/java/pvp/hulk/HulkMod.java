package pvp.hulk;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.hulk.entity.HulkEntity;
import pvp.hulk.item.BuffetFriedRiceItem;
import pvp.hulk.item.HulkArmorItem;
import pvp.hulk.item.HulkArmorMaterial;
import pvp.hulk.item.HulkMorpherItem;
import pvp.hulk.item.HulkRageEffect;
import pvp.hulk.network.ModPackets;

@Mod(HulkMod.MODID)
public final class HulkMod {
    public static final String MODID = "hulk";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);

    /** 浩克实体：高度 3.0 格，宽度 1.4 格。 */
    public static final RegistryObject<EntityType<HulkEntity>> HULK =
            ENTITIES.register("hulk", () -> EntityType.Builder
                    .of(HulkEntity::new, MobCategory.CREATURE)
                    .sized(1.4F, 3.0F)
                    .clientTrackingRange(8)
                    .build("hulk"));

    /** 浩克狂暴状态效果（狂暴重击触发，持续 10 秒）。 */
    public static final RegistryObject<MobEffect> RAGE_EFFECT =
            EFFECTS.register("rage", HulkRageEffect::new);

    /** 浩克变身器：右键变身/解除，收纳原护甲并赋予全骨骼变身与 V/B/R 专属技能。 */
    public static final RegistryObject<Item> MORPHER =
            ITEMS.register("morpher", HulkMorpherItem::new);

    /** 自助餐炒饭：像素风炒饭，用于驯服野生浩克与给已驯服浩克回血。 */
    public static final RegistryObject<Item> BUFFET_FRIED_RICE =
            ITEMS.register("buffet_fried_rice", BuffetFriedRiceItem::new);

    /** 浩克刷怪蛋（绿皮 + 紫裤配色）。 */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    HULK, 0x3D8C34, 0x5E3B82, new Item.Properties()));

    /** 变身期间锁定的绑定属性战甲（外观由 GeckoLib 3 格全骨骼渲染接管，护甲层本身透明防穿模）。 */
    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new HulkArmorItem(
                    HulkArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new HulkArmorItem(
                    HulkArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new HulkArmorItem(
                    HulkArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new HulkArmorItem(
                    HulkArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<SoundEvent> SOUND_TRANSFORM = registerSound("transform");
    public static final RegistryObject<SoundEvent> SOUND_SUPER_JUMP = registerSound("super_jump");
    public static final RegistryObject<SoundEvent> SOUND_LAND_SLAM = registerSound("land_slam");
    public static final RegistryObject<SoundEvent> SOUND_SMASH_RAGE = registerSound("smash_rage");
    public static final RegistryObject<SoundEvent> SOUND_ROAR = registerSound("roar");

    private static RegistryObject<SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(rl(name)));
    }

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public HulkMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        EFFECTS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(this::createAttributes);
        bus.addListener(this::buildCreativeTabs);
        ModPackets.init();
    }

    private void buildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(MORPHER);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(BUFFET_FRIED_RICE);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    private void createAttributes(EntityAttributeCreationEvent event) {
        event.put(HULK.get(), HulkEntity.createAttributes().build());
    }
}
