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
import pvp.ironman.network.ModPackets;
import pvp.ironman.item.EnergyItem;
import pvp.ironman.item.EnergyEffect;
import pvp.ironman.item.FlightEffect;
import pvp.ironman.item.IronManArmorItem;
import pvp.ironman.item.IronManArmorMaterial;
import pvp.ironman.item.ArcReactorItem;
import pvp.ironman.item.ArcReactorItem;

@Mod(IronManMod.MODID)
public final class IronManMod {
    public static final String MODID = "ironman";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);

    /** 巧克力效果：吃掉巧克力后获得 3 秒，领域内免伤。 */
    public static final RegistryObject<MobEffect> ENERGY_EFFECT =
            EFFECTS.register("energy_effect", EnergyEffect::new);

    /** 转圈舞效果：技能1（Z）获得 10 秒，期间 50% 概率免伤。 */
    public static final RegistryObject<MobEffect> FLIGHT_EFFECT =
            EFFECTS.register("flight_effect", FlightEffect::new);

    public static final RegistryObject<EntityType<IronManEntity>> IRONMAN =
            ENTITIES.register("ironman", () -> EntityType.Builder
                    .of(IronManEntity::new, MobCategory.CREATURE)
                    .sized(1.2f, 1.9f)          // 比史蒂夫(0.6x1.8)更宽，匹配胖体型
                    .clientTrackingRange(6)
                    .build("ironman"));

    public static final RegistryObject<EntityType<RepulsorBolt>> WEB =
            ENTITIES.register("card", () -> EntityType.Builder
                    .<RepulsorBolt>of(RepulsorBolt::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(5)
                    .updateInterval(1)
                    .build("card"));

    public static final RegistryObject<Item> ARC_REACTOR =
            ITEMS.register("ironman_mask", ArcReactorItem::new);

    /** 小丑变身器：独立明确的变身入口（右键穿上全套小丑战甲）。 */
    public static final RegistryObject<Item> ARC_REACTOR2 =
            ITEMS.register("transformer", ArcReactorItem::new);

    /** 巧克力：招募小丑 / 回血。 */
    public static final RegistryObject<Item> ENERGY =
            ITEMS.register("energy", EnergyItem::new);

    /**
     * 小丑刷怪蛋：必须用 ForgeSpawnEggItem，接受 RegistryObject 惰性引用，
     * 避免原版 SpawnEggItem 在注册阶段就调用 IRONMAN.get() 导致
     * "Registry Object not present: ironman:ironman"。
     */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    IRONMAN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    /** 小丑全套盔甲：变身时强制穿上并锁定，由 Geckolib 建模直接渲染。 */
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
        // 不再注册空的 FORGE 总线监听器（此前无任何 @SubscribeEvent 方法会抛异常）
    }

    /** 把所有自研物品加入原版创造模式物品栏，创造模式可直接取用（不再只能靠 /give）。 */
    private void buildCreativeTabs(final BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ARC_REACTOR2);
            event.accept(ARC_REACTOR);
            event.accept(HELMET);
            event.accept(CHESTPLATE);
            event.accept(LEGGINGS);
            event.accept(BOOTS);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ENERGY);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    /** 关键：为 IronManEntity 注册属性，否则生成实体时 NPE 崩溃。 */
    private void createAttributes(final EntityAttributeCreationEvent event) {
        event.put(IRONMAN.get(), IronManEntity.createAttributes().build());
    }

    private void setup(final FMLCommonSetupEvent event) {
        // 无需额外设置；属性与网络包均已静态注册
    }
}
