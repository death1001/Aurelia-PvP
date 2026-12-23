package pvp.ironman;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.common.ForgeSpawnEggItem;
import pvp.ironman.entity.IronManEntity;
import pvp.ironman.entity.RepulsorBolt;
import pvp.ironman.entity.MicroMissile;
import pvp.ironman.network.ModPackets;
import pvp.ironman.item.EnergyItem;
import pvp.ironman.item.EnergyEffect;
import pvp.ironman.item.ArcReactorItem;
import pvp.ironman.item.IronManArmorItem;
import pvp.ironman.item.IronManArmorMaterial;

@Mod(IronManMod.MODID)
public final class IronManMod {
    public static final String MODID = "ironman";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);

    /** 能量棒效果：吃掉能量棒后获得 3 秒，领域内免伤。 */
    public static final RegistryObject<MobEffect> ENERGY_EFFECT =
            EFFECTS.register("energy_effect", EnergyEffect::new);

    public static final RegistryObject<EntityType<IronManEntity>> IRONMAN =
            ENTITIES.register("ironman", () -> EntityType.Builder
                    .of(IronManEntity::new, MobCategory.CREATURE)
                    .sized(1.2f, 1.9f)
                    .clientTrackingRange(6)
                    .build("ironman"));

    /** 蓝色激光弹体（空手右键与火力全开共用）。 */
    public static final RegistryObject<EntityType<RepulsorBolt>> LASER =
            ENTITIES.register("laser", () -> EntityType.Builder
                    .<RepulsorBolt>of(RepulsorBolt::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .build("laser"));

    /** 横置微型导弹弹体（技能3：短距追踪）。 */
    public static final RegistryObject<EntityType<MicroMissile>> MICRO_MISSILE =
            ENTITIES.register("micro_missile", () -> EntityType.Builder
                    .<MicroMissile>of(MicroMissile::new, MobCategory.MISC)
                    .sized(0.35f, 0.35f)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .build("micro_missile"));

    /** 钢铁侠变身器：右键穿上全套钢铁侠盔甲并接管 V/B/R 技能，再次右键解除。图标暂用占位。 */
    public static final RegistryObject<Item> TRANSFORMER =
            ITEMS.register("transformer", ArcReactorItem::new);

    /** 能量棒：招募钢铁侠 / 回血。 */
    public static final RegistryObject<Item> ENERGY =
            ITEMS.register("energy", EnergyItem::new);

    /** 钢铁侠刷怪蛋：使用 ForgeSpawnEggItem 惰性引用，避免注册阶段实体未就绪。 */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    IRONMAN, 0xB71C1C, 0xFFD54F, new Item.Properties()));

    /** 钢铁侠全套盔甲：变身时强制穿上并锁定，由 Geckolib 盔甲建模直接渲染到玩家身上。 */
    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new IronManArmorItem(
                    IronManArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));

    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new IronManArmorItem(
                    IronManArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));

    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new IronManArmorItem(
                    IronManArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));

    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new IronManArmorItem(
                    IronManArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public IronManMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        EFFECTS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::createAttributes);
        bus.addListener(this::buildCreativeTabs);
        ModPackets.init();
    }

    /** 创造模式物品栏：仅暴露变身器、能量棒与刷怪蛋（战甲为绑定装备，不可自由取出）。 */
    private void buildCreativeTabs(final BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(TRANSFORMER);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ENERGY);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    /** 为 IronManEntity 注册属性，否则生成实体时 NPE 崩溃。 */
    private void createAttributes(final EntityAttributeCreationEvent event) {
        event.put(IRONMAN.get(), IronManEntity.createAttributes().build());
    }

    private void setup(final FMLCommonSetupEvent event) {
        // 属性与网络包均已静态注册
    }
}
