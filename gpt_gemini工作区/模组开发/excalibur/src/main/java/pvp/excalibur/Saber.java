package pvp.excalibur;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Saber.ID)
public final class Saber {
    public static final String ID="excalibur";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    public static final RegistryObject<Item> SWORD=ITEMS.register("excalibur",()->new SwordItem(Tiers.DIAMOND,3,-2.4f,new Item.Properties().rarity(Rarity.EPIC)));
    public static boolean holding(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(SWORD.get());}
    public Saber(){var bus=FMLJavaModLoadingContext.get().getModEventBus(); ITEMS.register(bus); bus.addListener(this::tab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        Net.init(); Motions.install(bus); MinecraftForge.EVENT_BUS.register(Magic.class);}
    private void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.COMBAT)e.accept(SWORD);}
}
