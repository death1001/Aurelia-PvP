package pvp.zulantitan;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.entity.ZulanSatelliteEntity;
import pvp.zulantitan.entity.ZulanTitanEntity;
import pvp.zulantitan.item.ZulanMiniSummonerItem;
import pvp.zulantitan.item.ZulanReactorCoreItem;
import pvp.zulantitan.network.ZulanNetwork;
import software.bernie.geckolib.GeckoLib;

@Mod(ZulanTitanMod.MOD_ID)
public final class ZulanTitanMod {
    public static final String MOD_ID = "zulan_titan";

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
        DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MOD_ID);

    public static final RegistryObject<EntityType<ZulanTitanEntity>> ZULAN_TITAN = ENTITY_TYPES.register(
        "zulan_titan",
        () -> EntityType.Builder.of(ZulanTitanEntity::new, MobCategory.MONSTER)
            .sized(2.3F, 5.8F)
            .fireImmune()
            .clientTrackingRange(12)
            .updateInterval(2)
            .build(new ResourceLocation(MOD_ID, "zulan_titan").toString())
    );

    public static final RegistryObject<EntityType<ZulanSatelliteEntity>> ZULAN_SATELLITE = ENTITY_TYPES.register(
        "zulan_satellite",
        () -> EntityType.Builder.of(ZulanSatelliteEntity::new, MobCategory.MONSTER)
            .sized(0.95F, 0.95F)
            .fireImmune()
            .clientTrackingRange(10)
            .updateInterval(2)
            .build(new ResourceLocation(MOD_ID, "zulan_satellite").toString())
    );

    public static final RegistryObject<Item> ZULAN_TITAN_SPAWN_EGG = ITEMS.register(
        "zulan_titan_spawn_egg",
        () -> new ForgeSpawnEggItem(ZULAN_TITAN, 0x104B8C, 0x1EF0FF, new Item.Properties())
    );

    public static final RegistryObject<Item> ZULAN_MINI_SUMMONER = ITEMS.register(
        "zulan_mini_summoner",
        ZulanMiniSummonerItem::new
    );

    public static final RegistryObject<Item> ZULAN_REACTOR_CORE = ITEMS.register(
        "zulan_reactor_core",
        ZulanReactorCoreItem::new
    );

    public static final RegistryObject<MobEffect> TITAN_PROTOCOL_EFFECT = MOB_EFFECTS.register(
        "titan_protocol",
        TitanProtocolEffect::new
    );

    public static final RegistryObject<SoundEvent> SFX_WAKE_ALERT = regSound("wake_alert");
    public static final RegistryObject<SoundEvent> SFX_FOOTSTEP_HEAVY = regSound("footstep_heavy");
    public static final RegistryObject<SoundEvent> SFX_CHARGE_DASH = regSound("charge_dash");
    public static final RegistryObject<SoundEvent> SFX_GROUND_PUNCH = regSound("ground_punch");
    public static final RegistryObject<SoundEvent> SFX_LIGHT_SWEEP_CHARGE = regSound("light_sweep_charge");
    public static final RegistryObject<SoundEvent> SFX_LIGHT_SWEEP_BEAM = regSound("light_sweep_beam");
    public static final RegistryObject<SoundEvent> SFX_GRAVITY_PULL = regSound("gravity_pull");
    public static final RegistryObject<SoundEvent> SFX_GRAVITY_SLAM = regSound("gravity_slam");
    public static final RegistryObject<SoundEvent> SFX_DEPLOY_ORBS = regSound("deploy_orbs");
    public static final RegistryObject<SoundEvent> SFX_OVERLOAD_ENTER = regSound("overload_enter");
    public static final RegistryObject<SoundEvent> SFX_OVERLOAD_EXHAUSTED = regSound("overload_exhausted");
    public static final RegistryObject<SoundEvent> SFX_ADAPTIVE_PLATE = regSound("adaptive_plate");
    public static final RegistryObject<SoundEvent> SFX_SATELLITE_FIRE = regSound("satellite_fire");
    public static final RegistryObject<SoundEvent> SFX_DEATH_SHUTDOWN = regSound("death_shutdown");

    private static RegistryObject<SoundEvent> regSound(String name) {
        ResourceLocation id = new ResourceLocation(MOD_ID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public ZulanTitanMod() {
        GeckoLib.initialize();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        MOB_EFFECTS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ZulanConfig.SPEC, "zulan_titan-common.toml");

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onRegisterAttributes);
        modBus.addListener(this::onBuildCreativeTab);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ZulanNetwork::register);
    }

    private void onRegisterAttributes(EntityAttributeCreationEvent event) {
        event.put(ZULAN_TITAN.get(), ZulanTitanEntity.createAttributes().build());
        event.put(ZULAN_SATELLITE.get(), ZulanSatelliteEntity.createAttributes().build());
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ZULAN_TITAN_SPAWN_EGG);
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ZULAN_MINI_SUMMONER);
            event.accept(ZULAN_REACTOR_CORE);
        }
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        ZulanCommands.register(event.getDispatcher());
    }
}
