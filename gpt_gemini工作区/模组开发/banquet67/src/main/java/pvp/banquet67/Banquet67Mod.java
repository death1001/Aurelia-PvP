package pvp.banquet67;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.banquet67.entity.ArcticShellProjectileEntity;
import pvp.banquet67.entity.BanquetCoreEntity;
import pvp.banquet67.entity.Clown67MasterEntity;
import pvp.banquet67.entity.MilkProjectileEntity;
import pvp.banquet67.entity.MjCloneEntity;
import pvp.banquet67.entity.MjMasterEntity;
import pvp.banquet67.entity.SausageProjectileEntity;
import pvp.banquet67.item.ArcticShellItem;
import pvp.banquet67.item.BanquetInvitationItem;
import pvp.banquet67.item.ChocolateSausageNoodlesItem;
import pvp.banquet67.network.ModPackets;

@Mod(Banquet67Mod.MODID)
public final class Banquet67Mod {
    public static final String MODID = "banquet67";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // ---- 物品 ----
    public static final RegistryObject<Item> CHOCOLATE_SAUSAGE_NOODLES = ITEMS.register(
            "chocolate_sausage_noodles", ChocolateSausageNoodlesItem::new);
    public static final RegistryObject<Item> ARCTIC_SHELL = ITEMS.register(
            "arctic_shell", ArcticShellItem::new);
    public static final RegistryObject<Item> BANQUET_INVITATION = ITEMS.register(
            "banquet_invitation", BanquetInvitationItem::new);
    // 仅供投掷物渲染使用的内部图标物品（不加入创造栏）
    public static final RegistryObject<Item> MILK_PROJECTILE_ITEM = ITEMS.register(
            "milk_projectile", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SAUSAGE_PROJECTILE_ITEM = ITEMS.register(
            "sausage_projectile", () -> new Item(new Item.Properties()));

    // ---- 实体 ----
    public static final RegistryObject<EntityType<BanquetCoreEntity>> BANQUET_CORE = ENTITIES.register(
            "banquet_core", () -> EntityType.Builder.<BanquetCoreEntity>of(BanquetCoreEntity::new, MobCategory.MISC)
                    .noSave().sized(1.2F, 1.8F).clientTrackingRange(8).updateInterval(2).build("banquet_core"));
    public static final RegistryObject<EntityType<MjMasterEntity>> MJ_ENTITY = ENTITIES.register(
            "mj_entity", () -> EntityType.Builder.<MjMasterEntity>of(MjMasterEntity::new, MobCategory.MISC)
                    .noSave().sized(0.85F, 1.95F).clientTrackingRange(8).updateInterval(3).build("mj_entity"));
    public static final RegistryObject<EntityType<Clown67MasterEntity>> CLOWN_67_ENTITY = ENTITIES.register(
            "clown_67_entity", () -> EntityType.Builder.<Clown67MasterEntity>of(Clown67MasterEntity::new, MobCategory.MISC)
                    .noSave().sized(0.95F, 1.95F).clientTrackingRange(8).updateInterval(3).build("clown_67_entity"));
    public static final RegistryObject<EntityType<MjCloneEntity>> MJ_CLONE = ENTITIES.register(
            "mj_clone", () -> EntityType.Builder.<MjCloneEntity>of(MjCloneEntity::new, MobCategory.MISC)
                    .noSave().sized(0.8F, 1.9F).clientTrackingRange(8).updateInterval(2).build("mj_clone"));
    public static final RegistryObject<EntityType<MilkProjectileEntity>> MILK_PROJECTILE = ENTITIES.register(
            "milk_projectile", () -> EntityType.Builder.<MilkProjectileEntity>of(MilkProjectileEntity::new, MobCategory.MISC)
                    .noSave().sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(2).build("milk_projectile"));
    public static final RegistryObject<EntityType<SausageProjectileEntity>> SAUSAGE_PROJECTILE = ENTITIES.register(
            "sausage_projectile", () -> EntityType.Builder.<SausageProjectileEntity>of(SausageProjectileEntity::new, MobCategory.MISC)
                    .noSave().sized(0.45F, 0.35F).clientTrackingRange(6).updateInterval(2).build("sausage_projectile"));
    public static final RegistryObject<EntityType<ArcticShellProjectileEntity>> ARCTIC_SHELL_PROJECTILE = ENTITIES.register(
            "arctic_shell_projectile", () -> EntityType.Builder.<ArcticShellProjectileEntity>of(ArcticShellProjectileEntity::new, MobCategory.MISC)
                    .noSave().sized(0.45F, 0.45F).clientTrackingRange(6).updateInterval(2).build("arctic_shell_projectile"));

    // ---- 音效 ----
    public static final RegistryObject<SoundEvent> SOUND_HORN_67 = SOUNDS.register(
            "horn_67", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "horn_67")));
    public static final RegistryObject<SoundEvent> SOUND_DOMAIN_OPEN = SOUNDS.register(
            "domain_open", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "domain_open")));
    public static final RegistryObject<SoundEvent> SOUND_DOMAIN_BREAK = SOUNDS.register(
            "domain_break", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "domain_break")));

    // ---- 创造栏 ----
    public static final RegistryObject<CreativeModeTab> CREATIVE_TAB = TABS.register("banquet67_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.banquet67"))
                    .icon(() -> new ItemStack(BANQUET_INVITATION.get()))
                    .displayItems((params, output) -> {
                        output.accept(BANQUET_INVITATION.get());
                        output.accept(CHOCOLATE_SAUSAGE_NOODLES.get());
                        output.accept(ARCTIC_SHELL.get());
                    })
                    .build());

    public Banquet67Mod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        StageAudio.register();
        SOUNDS.register(bus);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.CLIENT, TheatreOptions.SPEC);
        TABS.register(bus);
        bus.addListener(this::onCommonSetup);
        bus.addListener(this::onEntityAttributes);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModPackets::init);
    }

    private void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(BANQUET_CORE.get(), BanquetCoreEntity.createAttributes().build());
        event.put(MJ_ENTITY.get(), MjMasterEntity.createAttributes().build());
        event.put(CLOWN_67_ENTITY.get(), Clown67MasterEntity.createAttributes().build());
        event.put(MJ_CLONE.get(), MjCloneEntity.createAttributes().build());
    }
}
