package pvp.guandao;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Saber.ID)
public final class Saber {
    public static final String ID="guandao";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    public static final RegistryObject<Item> SWORD=ITEMS.register("guandao",()->new SwordItem(Tiers.NETHERITE,5,-3.0f,new Item.Properties().rarity(Rarity.EPIC)));
    public static boolean holding(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(SWORD.get());}
    private static final net.minecraftforge.common.ForgeConfigSpec.Builder DISPLAY=new net.minecraftforge.common.ForgeConfigSpec.Builder();
    public static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue SHAKE=DISPLAY.define("heavyHitCamera",true);
    public static final net.minecraftforge.common.ForgeConfigSpec.IntValue QUALITY=DISPLAY
        .comment("0 follows particles, 1 low, 2 normal, 3 high").defineInRange("visualQuality",0,0,3);
    public static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue VOLUME=DISPLAY.defineInRange("soundVolume",.85,0.,1.);
    public Saber(){
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT,DISPLAY.build());
        var bus=FMLJavaModLoadingContext.get().getModEventBus(); ITEMS.register(bus); AudioBank.REG.register(bus); bus.addListener(this::tab);

        Net.init(); Motions.install(bus);  MinecraftForge.EVENT_BUS.register(Magic.class);}
    private void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.COMBAT)e.accept(SWORD);}
}
