package pvp.starbolt;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(StarboltMod.ID)
public final class StarboltMod {
    public static final String ID = "starbolt";

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<Item> STARBOLT_CROSSBOW = ITEMS.register("starbolt_crossbow",
        () -> new StarboltItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<EntityType<StarboltArrowEntity>> STARBOLT_ARROW = ENTITIES.register("starbolt_arrow",
        () -> EntityType.Builder.<StarboltArrowEntity>of(StarboltArrowEntity::new, MobCategory.MISC)
            .sized(0.45f, 0.45f)
            .clientTrackingRange(8)
            .updateInterval(1)
            .setShouldReceiveVelocityUpdates(true)
            .build(ID + ":starbolt_arrow"));

    public StarboltMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::addCreative);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Tuning.SPEC);
        StarboltNet.register();
        MinecraftForge.EVENT_BUS.register(StarboltEngine.class);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(STARBOLT_CROSSBOW);
        }
    }
}
