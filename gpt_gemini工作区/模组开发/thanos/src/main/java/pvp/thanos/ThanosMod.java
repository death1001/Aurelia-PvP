package pvp.thanos;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pvp.thanos.entity.ThanosEntity;
import pvp.thanos.entity.ThanosIllusionEntity;
import pvp.thanos.item.RaccoonDriftwoodItem;
import pvp.thanos.item.ThanosArmorItem;
import pvp.thanos.item.ThanosArmorMaterial;
import pvp.thanos.item.ThanosMorpherItem;
import pvp.thanos.network.ModPackets;

@Mod(ThanosMod.MODID)
public final class ThanosMod {
    public static final String MODID = "thanos";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);

    /** 灭霸实体：3.0 格高宇宙级单体 Boss / 可驯服召唤物。 */
    public static final RegistryObject<EntityType<ThanosEntity>> THANOS =
            ENTITIES.register("thanos", () -> EntityType.Builder
                    .of(ThanosEntity::new, MobCategory.CREATURE)
                    .sized(1.3F, 3.0F)
                    .clientTrackingRange(10)
                    .build("thanos"));

    /** 现实宝石虚影：无攻击力、不可驯服、10 血、10 秒消失、用于威慑与吸仇恨。 */
    public static final RegistryObject<EntityType<ThanosIllusionEntity>> THANOS_ILLUSION =
            ENTITIES.register("thanos_illusion", () -> EntityType.Builder
                    .of(ThanosIllusionEntity::new, MobCategory.MISC)
                    .sized(1.3F, 3.0F)
                    .clientTrackingRange(10)
                    .build("thanos_illusion"));

    /** 灭霸变身器：右键进入纯宝石变身形态（解除按 G 键）。 */
    public static final RegistryObject<Item> MORPHER =
            ITEMS.register("morpher", ThanosMorpherItem::new);

    /** 小浣熊的浮木：驯服灭霸的专属道具，堆叠 16。 */
    public static final RegistryObject<Item> RACCOON_DRIFTWOOD =
            ITEMS.register("raccoon_driftwood", RaccoonDriftwoodItem::new);

    /** 灭霸刷怪蛋（泰坦紫 + 无限金配色）。 */
    public static final RegistryObject<Item> SPAWN_EGG =
            ITEMS.register("spawn_egg", () -> new ForgeSpawnEggItem(
                    THANOS, 0x6A439A, 0xDFB03A, new Item.Properties()));

    /** 变身期间隐形绑定战甲（外观由 GeckoLib 全骨骼 3 格模型接管）。 */
    public static final RegistryObject<Item> HELMET =
            ITEMS.register("helmet", () -> new ThanosArmorItem(
                    ThanosArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> CHESTPLATE =
            ITEMS.register("chestplate", () -> new ThanosArmorItem(
                    ThanosArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> LEGGINGS =
            ITEMS.register("leggings", () -> new ThanosArmorItem(
                    ThanosArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> BOOTS =
            ITEMS.register("boots", () -> new ThanosArmorItem(
                    ThanosArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<SoundEvent> SOUND_TRANSFORM = registerSound("transform");
    public static final RegistryObject<SoundEvent> SOUND_POWER_PUNCH = registerSound("power_punch");
    public static final RegistryObject<SoundEvent> SOUND_SPACE_BLINK = registerSound("space_blink");
    public static final RegistryObject<SoundEvent> SOUND_TIME_DODGE = registerSound("time_dodge");
    public static final RegistryObject<SoundEvent> SOUND_REALITY_CLONE = registerSound("reality_clone");
    public static final RegistryObject<SoundEvent> SOUND_SIX_BEAM = registerSound("six_beam");
    public static final RegistryObject<SoundEvent> SOUND_SNAP = registerSound("snap");
    public static final RegistryObject<SoundEvent> SOUND_BLOCKED = registerSound("blocked");

    private static RegistryObject<SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(rl(name)));
    }

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(MODID, path);
    }

    public ThanosMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(this::createAttributes);
        bus.addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent e)->{
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_permitted_v1",()->(java.util.function.Predicate<net.minecraft.server.level.ServerPlayer>) pvp.thanos.ability.ThanosAbilities::allowsDodge);
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_accepted_v1",()->(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>) pvp.thanos.ability.ThanosAbilities::interruptForDodge);
        });
        bus.addListener(this::buildCreativeTabs);
        ModPackets.init();
    }

    private void buildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(MORPHER);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(RACCOON_DRIFTWOOD);
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }

    private void createAttributes(EntityAttributeCreationEvent event) {
        event.put(THANOS.get(), ThanosEntity.createAttributes().build());
        event.put(THANOS_ILLUSION.get(), ThanosIllusionEntity.createAttributes().build());
    }
}
