package pvp.malga;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod("malga")
public final class Malga {
    static final DeferredRegister<EntityType<?>> MOBS=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"malga");
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"malga");
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"malga");
    static final Map<String,RegistryObject<SoundEvent>> BANK=new HashMap<>();
    public static final RegistryObject<EntityType<Duke>> DUKE=MOBS.register("ashen_grand_duke",()->
        EntityType.Builder.of(Duke::new,MobCategory.CREATURE).sized(2,5.5f).clientTrackingRange(12).updateInterval(1)
            .fireImmune().build("malga:ashen_grand_duke"));
    public static final RegistryObject<Item> DUKE_SPAWN_EGG=ITEMS.register("ashen_grand_duke_spawn_egg",()->
        new ForgeSpawnEggItem(DUKE,0x3D2724,0xFF7A28,new Item.Properties()));
    static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("malga",path);}
    public Malga(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        for(String key:List.of("wind","iron","shackle","quake","drag","charge","vent"))
            BANK.put(key,SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(id(key))));
        MOBS.register(bus);SOUNDS.register(bus);ITEMS.register(bus);
        bus.addListener(this::onBuildCreativeTab);
        ctx.registerConfig(ModConfig.Type.SERVER,Tuning.SPEC);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(DUKE.get(),Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH,DukeVitality.HP).add(Attributes.ARMOR,12).add(Attributes.ARMOR_TOUGHNESS,4)
            .add(Attributes.MOVEMENT_SPEED,.28).add(Attributes.FOLLOW_RANGE,48)
            .add(Attributes.KNOCKBACK_RESISTANCE,.95).build()));
    }
    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS)e.accept(DUKE_SPAWN_EGG.get());
    }
}
