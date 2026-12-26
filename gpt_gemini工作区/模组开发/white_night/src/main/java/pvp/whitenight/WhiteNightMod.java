package pvp.whitenight;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.whitenight.config.WhiteNightConfig;
import pvp.whitenight.entity.VesperCantorEntity;
import pvp.whitenight.network.WhiteNightNetwork;
import software.bernie.geckolib.GeckoLib;

@Mod(WhiteNightMod.MOD_ID)
public final class WhiteNightMod {
    public static final String MOD_ID = "white_night";

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);

    /**
     * 白夜·圣骸骑士：精确 3 格身高，本体碰撞箱 0.95 x 3.0，翼展不扩大碰撞箱。
     */
    public static final RegistryObject<EntityType<VesperCantorEntity>> VESPER_CANTOR = ENTITY_TYPES.register(
        "vesper_cantor",
        () -> EntityType.Builder.of(VesperCantorEntity::new, MobCategory.MONSTER)
            .sized(0.95F, 3.0F)
            .fireImmune()
            .clientTrackingRange(12)
            .updateInterval(2)
            .build(new ResourceLocation(MOD_ID, "vesper_cantor").toString())
    );

    public static final RegistryObject<Item> VESPER_CANTOR_SPAWN_EGG = ITEMS.register(
        "vesper_cantor_spawn_egg",
        () -> new ForgeSpawnEggItem(VESPER_CANTOR, 0xD8DCE6, 0xA887E8, new Item.Properties())
    );

    public WhiteNightMod() {
        GeckoLib.initialize();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, WhiteNightConfig.SPEC, "white_night-common.toml");

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onRegisterAttributes);
        modBus.addListener(this::onBuildCreativeTab);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onStartTracking);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(WhiteNightNetwork::register);
    }

    private void onRegisterAttributes(EntityAttributeCreationEvent event) {
        event.put(VESPER_CANTOR.get(), VesperCantorEntity.createAttributes().build());
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(VESPER_CANTOR_SPAWN_EGG);
        }
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        WhiteNightCommands.register(event.getDispatcher());
    }

    /** 迟加入/重进视距玩家立即获取当前权威悬剑快照，按 elapsedTicks 直接恢复相位。 */
    private void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof VesperCantorEntity boss && event.getEntity() instanceof ServerPlayer player) {
            boss.syncActiveSwordCastTo(player);
        }
    }
}
