package pvp.lumenstaff;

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

@Mod(LumenStaff.ID)
public final class LumenStaff {
    public static final String ID = "lumenstaff";
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> PIERCER = ITEMS.register("piercer",
        () -> new PiercerItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public LumenStaff() {
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::creative);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Tuning.SPEC);
        StaffNet.register();
        MinecraftForge.EVENT_BUS.register(Spells.class);
    }
    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey()==CreativeModeTabs.COMBAT) event.accept(PIERCER);
    }
}
