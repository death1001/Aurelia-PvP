package pvp.spiderman;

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
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.entity.WebProjectile;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.item.LatiaoItem;
import pvp.spiderman.item.LatiaoEffect;
import pvp.spiderman.item.SpiderArmorItem;
import pvp.spiderman.item.SpiderArmorMaterial;
import pvp.spiderman.item.TransformItem;

@Mod(SpidermanMod.MODID)
public final class SpidermanMod {
    public static final String MODID = "spiderman";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);

    /** 滚木辣条效果：吃掉辣条后获得 3 秒，领域内免伤。 */
    public static final RegistryObject<MobEffect> LATIAO_EFFECT =
            EFFECTS.register("latiao_effect", LatiaoEffect::new);

    public static final RegistryObject<EntityType<SpiderManEntity>> SPIDERMAN =
            ENTITIES.register("spiderman", () -> EntityType.Builder
                    .of(SpiderManEntity::new, MobCategory.CREATURE)
                    .sized(1.2f, 1.9f)          // 比史蒂夫(0.6x1.8)更宽，匹配胖体型
                    .clientTrackingRange(64)
                    .build("spiderman"));

    public static final RegistryObject<EntityType<WebProjectile>> WEB =
            ENTITIES.register("web", () -> EntityType.Builder
                    .<WebProjectile>of(WebProjectile::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("web"));

    public static final RegistryObject<Item> TRANSFORM_ITEM =
            ITEMS.register("transform_item", TransformItem::new);

    /** 滚木辣条：招募蜘蛛侠 / 回血。 */
    public static final RegistryObject<Item> LATIAO =
            ITEMS.register("latiao", LatiaoItem::new);

    /**
     * 蜘蛛侠刷怪蛋：必须用 ForgeSpawnEggItem，接受 RegistryObject 惰性引用，
     * 避免原版 SpawnEggItem 在注册阶段就调用 SPIDERMAN.get() 导致
     * "Registry Object not present: spiderman:spiderman"。
     */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    SPIDERMAN, 0xC8323F, 0x2B4F98, new Item.Properties()));

    /** 蜘蛛侠全套盔甲：变身时强制穿上并锁定，由 Geckolib 建模直接渲染。 */
    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new SpiderArmorItem(
                    SpiderArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));

    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new SpiderArmorItem(
                    SpiderArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));

    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new SpiderArmorItem(
                    SpiderArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));

    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new SpiderArmorItem(
                    SpiderArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public SpidermanMod() {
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
            event.accept(TRANSFORM_ITEM);
            event.accept(HELMET);
            event.accept(CHESTPLATE);
            event.accept(LEGGINGS);
            event.accept(BOOTS);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(LATIAO);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    /** 关键：为 SpiderManEntity 注册属性，否则生成实体时 NPE 崩溃。 */
    private void createAttributes(final EntityAttributeCreationEvent event) {
        event.put(SPIDERMAN.get(), SpiderManEntity.createAttributes().build());
    }

    private void setup(final FMLCommonSetupEvent event) {
        // 无需额外设置；属性与网络包均已静态注册
    }
}
