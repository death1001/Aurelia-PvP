package pvp.infinitygauntlet;

import java.util.EnumMap;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Gauntlet.ID)
public final class Gauntlet {
    public static final String ID="infinitygauntlet";
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT=DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,ID);
    static final RegistryObject<Item> GLOVE=ITEMS.register("infinity_gauntlet",()->new RelicItem(null));
    static final EnumMap<Stone,RegistryObject<Item>> STONES=new EnumMap<>(Stone.class);
    public static final RegistryObject<EntityType<RealityWall>> WALL=ENTITIES.register("reality_wall",()->
        EntityType.Builder.<RealityWall>of(RealityWall::new,MobCategory.MISC).sized(3.2f,2.7f).noSave().noSummon()
          .clientTrackingRange(9).updateInterval(20).build(ID+":reality_wall"));
    static {
        for(var s:Stone.values())STONES.put(s,ITEMS.register(s.id(),()->new RelicItem(s)));
        TABS.register("relics",()->CreativeModeTab.builder().title(Component.translatable("tab.infinitygauntlet.relics"))
          .icon(()->new ItemStack(GLOVE.get())).displayItems((params,out)->{
            out.accept(GLOVE.get()); for(var s:Stone.values())out.accept(STONES.get(s).get());
          }).build());
        LOOT.register("chest_relic",()->ChestRelics.CODEC);
    }
    public Gauntlet(){
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus); TABS.register(bus); ENTITIES.register(bus); LOOT.register(bus);
        bus.addListener((InterModProcessEvent event)->BattleBridge.receive());
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER,Settings.SPEC);
        FxNet.register();
        MinecraftForge.EVENT_BUS.register(new Effects());
    }
    public static ResourceLocation id(String path){return new ResourceLocation(ID,path);}
}
