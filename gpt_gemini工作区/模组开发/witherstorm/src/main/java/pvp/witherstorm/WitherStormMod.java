package pvp.witherstorm;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod("witherstorm")
public final class WitherStormMod {
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,"witherstorm");
    static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"witherstorm");
    static final RegistryObject<EntityType<WitherBombEntity>> BOMB = TYPES.register("wither_bomb",
        () -> EntityType.Builder.<WitherBombEntity>of(WitherBombEntity::new,MobCategory.MISC)
            .sized(.45f,.45f).clientTrackingRange(6).updateInterval(1).noSave().build("witherstorm:wither_bomb"));
    static final RegistryObject<Item> DEVICE = ITEMS.register("wither_storm_morpher", Morpher::new);
    static final Map<EquipmentSlot,RegistryObject<Item>> SUIT = new EnumMap<>(EquipmentSlot.class);

    public WitherStormMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        for (ArmorItem.Type t : ArmorItem.Type.values())
            SUIT.put(t.getSlot(), ITEMS.register("wither_storm_"+t.getName(), () -> new Plate(t)));
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::creative);
        StormFx.register();
    }
    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey()==CreativeModeTabs.COMBAT) event.accept(DEVICE.get());
    }

    static final class Plate extends ArmorItem {
        Plate(Type type) { super(ArmorMaterials.NETHERITE,type,new Properties()); }
        @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> out) {
            out.accept(new StormArmorModel.Extension());
        }
        @Override public String getArmorTexture(ItemStack s,Entity e,EquipmentSlot slot,String type) {
            return "witherstorm:textures/models/armor/wither_storm_layer_"+(slot==EquipmentSlot.LEGS?2:1)+".png";
        }
        @Override public boolean onDroppedByPlayer(ItemStack s,Player p) { return false; }
        @Override public void appendHoverText(ItemStack s,Level l,List<Component> lines,TooltipFlag f) {
            lines.add(Component.translatable("tooltip.witherstorm.bound"));
        }
    }
    static final class Morpher extends Item {
        Morpher() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC)); }
        @Override public boolean onDroppedByPlayer(ItemStack s,Player p) { return !WitherStormManager.locked(s); }
        @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand) {
            ItemStack s=p.getItemInHand(hand);
            if (p instanceof ServerPlayer sp) WitherStormManager.toggle(sp,s);
            return InteractionResultHolder.sidedSuccess(s,l.isClientSide);
        }
        @Override public void appendHoverText(ItemStack s,Level l,List<Component> lines,TooltipFlag f) {
            lines.add(Component.translatable("tooltip.witherstorm.morpher"));
        }
    }
}
