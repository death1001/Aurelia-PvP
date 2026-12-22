package pvp.crescentbow;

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

@Mod(CrescentBowMod.ID)
public final class CrescentBowMod {
    public static final String ID = "crescentbow";

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<Item> CRESCENT_BOW = ITEMS.register("crescent_bow",
        () -> new CrescentBowItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<EntityType<CrescentArrowEntity>> CRESCENT_ARROW = ENTITIES.register("crescent_arrow",
        () -> EntityType.Builder.<CrescentArrowEntity>of(CrescentArrowEntity::new, MobCategory.MISC)
            .sized(0.45f, 0.45f)
            .clientTrackingRange(10)
            .updateInterval(2)
            .setShouldReceiveVelocityUpdates(true)
            .build(ID + ":crescent_arrow"));

    public CrescentBowMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::addCreative);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Tuning.SPEC);
        CrescentNet.register();
        MinecraftForge.EVENT_BUS.register(CrescentEngine.class);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CRESCENT_BOW);
        }
    }
}
