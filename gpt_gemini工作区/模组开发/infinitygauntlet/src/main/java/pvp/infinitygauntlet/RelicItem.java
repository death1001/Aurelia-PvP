package pvp.infinitygauntlet;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class RelicItem extends Item {
    private static final Multimap<Attribute, AttributeModifier> MELEE =
        ImmutableMultimap.of(
            Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Gauntlet damage", 7, AttributeModifier.Operation.ADDITION),
            Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Gauntlet speed", -2.4, AttributeModifier.Operation.ADDITION));

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return stone == null && slot == EquipmentSlot.MAINHAND ? MELEE : super.getDefaultAttributeModifiers(slot);
    }

    final Stone stone;
    RelicItem(@Nullable Stone s){super(new Properties().stacksTo(s==null?1:16).rarity(s==null?Rarity.EPIC:Rarity.RARE));stone=s;}
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player p,InteractionHand h){
        ItemStack held=p.getItemInHand(h);
        if(h!=InteractionHand.MAIN_HAND||p.isSpectator())return InteractionResultHolder.pass(held);
        if(stone==null){
            // Real vanilla gameMode.useItem is intercepted ahead of creative's "restore stack count".
            // This path is also useful to other mods which legitimately call the item's use directly.
            if(!world.isClientSide && p instanceof ServerPlayer sp && Snap.use(sp))
                return InteractionResultHolder.success(p.getMainHandItem());
            return InteractionResultHolder.sidedSuccess(held,world.isClientSide);
        }
        if(!world.isClientSide && p instanceof ServerPlayer sp){
            if(!Effects.cast(sp,stone))return InteractionResultHolder.fail(held);
            // One time anchor/return per physical press. Holding the key cannot immediately consume a new anchor.
            if(stone==Stone.TIME)sp.startUsingItem(h);
        }else if(stone==Stone.TIME)p.startUsingItem(h);
        return InteractionResultHolder.sidedSuccess(held,world.isClientSide);
    }
    @Override public int getUseDuration(ItemStack stack){return stone==Stone.TIME?72000:0;}
    @Override public void appendHoverText(ItemStack stack,@Nullable Level level,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable(getDescriptionId()+".hint").withStyle(ChatFormatting.GRAY));
    }
}
