package pvp.spiderman;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.entity.WebProjectile;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.item.LatiaoItem;
import pvp.spiderman.item.TransformItem;

@Mod(SpidermanMod.MODID)
public final class SpidermanMod {
    public static final String MODID = "spiderman";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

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
                    .updateInterval(10)
                    .build("web"));

    public static final RegistryObject<Item> TRANSFORM_ITEM =
            ITEMS.register("transform_item", TransformItem::new);

    /** 滚木辣条：招募蜘蛛侠 / 回血。 */
    public static final RegistryObject<Item> LATIAO =
            ITEMS.register("latiao", LatiaoItem::new);

    /** 蜘蛛侠刷怪蛋。 */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new net.minecraft.world.item.SpawnEggItem(
                    SPIDERMAN.get(), 0xC8323F, 0x2B4F98,
                    new Item.Properties()));

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public SpidermanMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::setup);
        ModPackets.init();
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void setup(final FMLCommonSetupEvent event) {
        // 属性在实体类里通过 createAttributes 提供，无需额外注册
    }
}
