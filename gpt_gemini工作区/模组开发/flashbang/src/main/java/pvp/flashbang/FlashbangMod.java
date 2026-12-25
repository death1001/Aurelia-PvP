package pvp.flashbang;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import pvp.flashbang.client.FlashbangClient;

@Mod(FlashbangMod.MODID)
public final class FlashbangMod {
    public static final String MODID = "flashbang";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    public static final RegistryObject<Item> FLASHBANG_ITEM = ITEMS.register(
            "flashbang",
            () -> new FlashbangItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<EntityType<FlashbangEntity>> FLASHBANG_ENTITY = ENTITIES.register(
            "flashbang",
            () -> EntityType.Builder.<FlashbangEntity>of(FlashbangEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("flashbang")
    );

    public FlashbangMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        FlashbangSounds.SOUND_EVENTS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, FlashbangConfig.COMMON_SPEC);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onBuildCreativeTab);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FlashbangClient.register(modBus));
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FlashbangNetwork.register();
            FlashbangVariants.reloadFromClasspath();
        });
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(FLASHBANG_ITEM);
        }
    }
}
