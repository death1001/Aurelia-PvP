package pvp.taotie;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 魔武饕餮（taotie）模组主入口：
 * - 变身器：taotie:taotie_morpher（创造栏仅暴露此物品）
 * - 自带武器：taotie:inferno_claw（炼狱爪，变身锁定发放）
 * - 4 件绑定战甲：taotie:taotie_helmet / chestplate / leggings / boots
 * - 投射物实体：taotie:claw_wave（魔爪贯空剑气波）
 */
@Mod(TaotieMod.MOD_ID)
public final class TaotieMod {
    public static final String MOD_ID = "taotie";

    public static final TagKey<Item> DEVOURABLE_WEAPONS = ItemTags.create(new ResourceLocation(MOD_ID, "devourable_weapons"));

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);

    public static final RegistryObject<Item> MORPHER = ITEMS.register("taotie_morpher", MorpherItem::new);
    public static final RegistryObject<Item> INFERNO_CLAW = ITEMS.register("inferno_claw", InfernoClawItem::new);

    public static final Map<EquipmentSlot, RegistryObject<Item>> SUIT = new EnumMap<>(EquipmentSlot.class);

    static {
        SUIT.put(EquipmentSlot.HEAD, ITEMS.register("taotie_helmet", () -> new TaotieArmorItem(ArmorItem.Type.HELMET)));
        SUIT.put(EquipmentSlot.CHEST, ITEMS.register("taotie_chestplate", () -> new TaotieArmorItem(ArmorItem.Type.CHESTPLATE)));
        SUIT.put(EquipmentSlot.LEGS, ITEMS.register("taotie_leggings", () -> new TaotieArmorItem(ArmorItem.Type.LEGGINGS)));
        SUIT.put(EquipmentSlot.FEET, ITEMS.register("taotie_boots", () -> new TaotieArmorItem(ArmorItem.Type.BOOTS)));
    }

    public static final RegistryObject<EntityType<ClawWaveEntity>> CLAW_WAVE = ENTITIES.register("claw_wave",
        () -> EntityType.Builder.<ClawWaveEntity>of(ClawWaveEntity::new, MobCategory.MISC)
            .sized(1.4F, 0.7F)
            .clientTrackingRange(64)
            .updateInterval(1)
            .build(new ResourceLocation(MOD_ID, "claw_wave").toString())
    );

    public TaotieMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> { if (net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) EpicClawVisual.register(modBus); });
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TaotieSounds.SOUNDS.register(modBus);
        modBus.addListener(this::addCreative);
        modBus.addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent e)->{
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_accepted_v1",()->(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>) pvp.taotie.TaotieManager::interruptForDodge);
        });
        TaotieNet.init();
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            // 按变身器模板规范：仅暴露变身器，不暴露绑定战甲与绑定武器
            event.accept(MORPHER);
        }
    }

    /** 魔武饕餮基础战甲材质（总计 14 基础护甲 + 6 韧性，保障 0 层前期不被秒杀） */
    public static final ArmorMaterial TAOTIE_ARMOR_MATERIAL = new ArmorMaterial() {
        private final int[] defense = { 3, 5, 4, 2 }; // 脚、腿、胸、头 = 14

        @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
        @Override public int getDefenseForType(ArmorItem.Type type) { return defense[type.getSlot().getIndex()]; }
        @Override public int getEnchantmentValue() { return 0; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        @Override public String getName() { return MOD_ID + ":taotie"; }
        @Override public float getToughness() { return 1.5F; } // 4 件共 6.0 韧性
        @Override public float getKnockbackResistance() { return 0.05F; } // 4 件共 20% 抗击退
    };

    public static final class TaotieArmorItem extends ArmorItem implements GeoItem {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        public TaotieArmorItem(ArmorItem.Type type) {
            super(TAOTIE_ARMOR_MATERIAL, type, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }

        @Override
        public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                private TaotieArmorRenderer renderer;

                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                                                              EquipmentSlot slot, HumanoidModel<?> base) {
                    if (renderer == null) renderer = new TaotieArmorRenderer();
                    renderer.prepForRender(entity, stack, slot, base);
                    return renderer;
                }
            });
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
            registrar.add(new AnimationController<>(this, "armor", 20, state -> PlayState.CONTINUE));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
            return slot == EquipmentSlot.LEGS
                ? MOD_ID + ":textures/models/armor/taotie_layer_2.png"
                : MOD_ID + ":textures/models/armor/taotie_layer_1.png";
        }
    }

    public static final class MorpherItem extends Item {
        public MorpherItem() {
            super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        }

        @Override
        public boolean onDroppedByPlayer(ItemStack item, Player player) {
            return !TaotieManager.locked(item);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                TaotieManager.activate(sp, stack);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("右键觉醒为【魔武饕餮】，穿戴绑定战甲并获得【炼狱爪】").withStyle(ChatFormatting.DARK_RED));
            tip.add(Component.literal("普通局内重生保留形态、清空吞噬层数；淘汰或结束对局后解除").withStyle(ChatFormatting.RED));
            tip.add(Component.literal("被动·万兵吞噬：禁用一切其它武器，且不吃任何职业加成").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("手持自制模组武器按住右键 1.2s 吞噬，每层永久获得：").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal(" +2血 / +1甲 / +0.6%移速 / +0.4%吸血 / +1%双抗 / +3%双伤 / +0.5%暴率 / +1.5%暴伤").withStyle(ChatFormatting.YELLOW));
            tip.add(Component.translatable("item.taotie.morpher.skills").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("武器技(Z/X/C)：狱炎裂爪 / 魔爪贯空 / 炼狱乱舞").withStyle(ChatFormatting.AQUA));
        }
    }
}
