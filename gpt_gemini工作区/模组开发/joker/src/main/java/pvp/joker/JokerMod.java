package pvp.joker;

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
import pvp.joker.entity.JokerEntity;
import pvp.joker.entity.CardProjectile;
import pvp.joker.network.ModPackets;
import pvp.joker.item.ChocolateItem;
import pvp.joker.item.ChocolateEffect;
import pvp.joker.item.DanceEffect;
import pvp.joker.item.JokerArmorItem;
import pvp.joker.item.JokerArmorMaterial;
import pvp.joker.item.JokerMaskItem;
import pvp.joker.item.TransformerItem;

@Mod(JokerMod.MODID)
public final class JokerMod {
    public static final String MODID = "joker";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);

    /** 巧克力效果：吃掉巧克力后获得 3 秒，领域内免伤。 */
    public static final RegistryObject<MobEffect> CHOCOLATE_EFFECT =
            EFFECTS.register("chocolate_effect", ChocolateEffect::new);

    /** 转圈舞效果：技能1（Z）获得 10 秒，期间 50% 概率免伤。 */
    public static final RegistryObject<MobEffect> DANCE_EFFECT =
            EFFECTS.register("dance_effect", DanceEffect::new);

    public static final RegistryObject<EntityType<JokerEntity>> JOKER =
            ENTITIES.register("joker", () -> EntityType.Builder
                    .of(JokerEntity::new, MobCategory.CREATURE)
                    .sized(1.2f, 1.9f)          // 比史蒂夫(0.6x1.8)更宽，匹配胖体型
                    .clientTrackingRange(64)
                    .build("joker"));

    public static final RegistryObject<EntityType<CardProjectile>> WEB =
            ENTITIES.register("card", () -> EntityType.Builder
                    .<CardProjectile>of(CardProjectile::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("card"));

    public static final RegistryObject<Item> TRANSFORM_ITEM =
            ITEMS.register("joker_mask", JokerMaskItem::new);

    /** 小丑变身器：独立明确的变身入口（右键穿上全套小丑战甲）。 */
    public static final RegistryObject<Item> TRANSFORMER =
            ITEMS.register("transformer", TransformerItem::new);

    /** 巧克力：招募小丑 / 回血。 */
    public static final RegistryObject<Item> CHOCOLATE =
            ITEMS.register("chocolate", ChocolateItem::new);

    /**
     * 小丑刷怪蛋：必须用 ForgeSpawnEggItem，接受 RegistryObject 惰性引用，
     * 避免原版 SpawnEggItem 在注册阶段就调用 JOKER.get() 导致
     * "Registry Object not present: joker:joker"。
     */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    JOKER, 0xC8323F, 0x2B4F98, new Item.Properties()));

    /** 小丑全套盔甲：变身时强制穿上并锁定，由 Geckolib 建模直接渲染。 */
    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new JokerArmorItem(
                    JokerArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));

    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new JokerArmorItem(
                    JokerArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));

    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new JokerArmorItem(
                    JokerArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));

    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new JokerArmorItem(
                    JokerArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public JokerMod() {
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
            event.accept(TRANSFORMER);
            event.accept(TRANSFORM_ITEM);
            event.accept(HELMET);
            event.accept(CHESTPLATE);
            event.accept(LEGGINGS);
            event.accept(BOOTS);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(CHOCOLATE);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    /** 关键：为 JokerEntity 注册属性，否则生成实体时 NPE 崩溃。 */
    private void createAttributes(final EntityAttributeCreationEvent event) {
        event.put(JOKER.get(), JokerEntity.createAttributes().build());
    }

    private void setup(final FMLCommonSetupEvent event) {
        // 无需额外设置；属性与网络包均已静态注册
    }
}
