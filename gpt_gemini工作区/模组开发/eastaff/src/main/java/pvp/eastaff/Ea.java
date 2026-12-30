package pvp.eastaff;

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

@Mod(Ea.ID)
public final class Ea {
    public static final String ID="eastaff";
    static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<net.minecraft.world.entity.EntityType<GateSword>> SWORD=ENTITIES.register("gate_sword",()->net.minecraft.world.entity.EntityType.Builder.<GateSword>of(GateSword::new,net.minecraft.world.entity.MobCategory.MISC).sized(.16f,.16f).clientTrackingRange(6).updateInterval(1).noSave().noSummon().build("eastaff:gate_sword"));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,ID);
    public static final RegistryObject<Item> STAFF=ITEMS.register("ea",()->new SwordItem(Tiers.DIAMOND,4,-2.6f,new Item.Properties().setNoRepair().rarity(Rarity.EPIC)){
        @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> sink){
            pvp.eastaff.client.Relic.install(sink);
        }
        @Override public boolean isDamageable(ItemStack stack){return false;}
    });
    static final RegistryObject<SoundEvent> RIFT=voice("rift"),CHAIN=voice("chain"),GATE=voice("gate"),VOLLEY=voice("volley"),FLIGHT=voice("flight"),SUMMON=voice("summon");
    public static final RegistryObject<SoundEvent> REQUIEM=voice("requiem");
    private static RegistryObject<SoundEvent> voice(String path){return SOUNDS.register(path,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(ID,path)));}
    public static boolean holding(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(STAFF.get());}
    public Ea(){var bus=FMLJavaModLoadingContext.get().getModEventBus(); ENTITIES.register(bus); ITEMS.register(bus); SOUNDS.register(bus); bus.addListener(this::tab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        if(net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))EpicArts.init(bus);
        Net.init(); MinecraftForge.EVENT_BUS.register(Magic.class);}
    private void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.COMBAT)e.accept(STAFF);}
}
