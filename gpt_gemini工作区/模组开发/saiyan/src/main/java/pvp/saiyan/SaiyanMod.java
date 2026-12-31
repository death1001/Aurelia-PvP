package pvp.saiyan;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.client.ClientSetup;
import pvp.saiyan.entity.DragonFistEntity;
import pvp.saiyan.entity.KiProjectileEntity;
import pvp.saiyan.item.MoonlightItem;
import pvp.saiyan.item.SaiyanArmorItem;
import pvp.saiyan.item.SaiyanMorphStorage;
import pvp.saiyan.item.SaiyanMorpherItem;
import pvp.saiyan.network.ModPackets;
import software.bernie.geckolib.GeckoLib;

@Mod(SaiyanMod.MODID)
public final class SaiyanMod {
    public static final String MODID = "saiyan";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<Item> SAIYAN_MORPHER = ITEMS.register("saiyan_morpher", SaiyanMorpherItem::new);
    public static final RegistryObject<Item> MOONLIGHT = ITEMS.register("moonlight", MoonlightItem::new);

    public static final RegistryObject<Item> HELMET = ITEMS.register("saiyan_helmet",
            () -> new SaiyanArmorItem(ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> CHESTPLATE = ITEMS.register("saiyan_chestplate",
            () -> new SaiyanArmorItem(ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> LEGGINGS = ITEMS.register("saiyan_leggings",
            () -> new SaiyanArmorItem(ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> BOOTS = ITEMS.register("saiyan_boots",
            () -> new SaiyanArmorItem(ArmorItem.Type.BOOTS));

    public static final RegistryObject<EntityType<KiProjectileEntity>> KI_PROJECTILE = ENTITIES.register("ki_projectile",
            () -> EntityType.Builder.<KiProjectileEntity>of(KiProjectileEntity::new, MobCategory.MISC)
                    .sized(0.75F, 0.75F)
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .fireImmune()
                    .build("ki_projectile"));

    public static final RegistryObject<EntityType<DragonFistEntity>> DRAGON_FIST = ENTITIES.register("dragon_fist",
            () -> EntityType.Builder.<DragonFistEntity>of(DragonFistEntity::new, MobCategory.MISC)
                    .sized(2.6F, 2.6F)
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .fireImmune()
                    .build("dragon_fist"));

    public static final RegistryObject<CreativeModeTab> SAIYAN_TAB = TABS.register("saiyan_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saiyan"))
                    .icon(() -> new ItemStack(SAIYAN_MORPHER.get()))
                    .displayItems((params, output) -> {
                        output.accept(SAIYAN_MORPHER.get());
                        output.accept(MOONLIGHT.get());
                    })
                    .build());

    public SaiyanMod() {
        GeckoLib.initialize();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent e)->{
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_permitted_v1",()->(java.util.function.Predicate<net.minecraft.server.level.ServerPlayer>) pvp.saiyan.ability.SaiyanSkills::allowsDodge);
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_accepted_v1",()->(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>) pvp.saiyan.ability.SaiyanSkills::interruptForDodge);
        });
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SaiyanConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SaiyanConfig.CLIENT_SPEC);

        modBus.addListener(this::onCommonSetup);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSetup.init(modBus));

        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopping);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModPackets::register);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        SaiyanCommands.register(event.getDispatcher());
    }

    private void onServerStopping(ServerStoppingEvent event) {
        SaiyanManager.clearAll();
        SaiyanMorphStorage.clearAll();
    }

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }
}
