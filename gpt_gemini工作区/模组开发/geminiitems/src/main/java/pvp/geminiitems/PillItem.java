package pvp.geminiitems;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Fast-eating high-stakes Pill consumable (always edible, no cooldown, exact 1/50/49 roll). */
public final class PillItem extends Item {
    private static final int USE_DURATION_TICKS = 16; // 0.8s fast eat
    private static final FoodProperties PILL_FOOD = new FoodProperties.Builder()
        .nutrition(0)
        .saturationMod(0.0F)
        .alwaysEat()
        .build();

    public PillItem() {
        super(new Item.Properties()
            .stacksTo(16)
            .rarity(Rarity.UNCOMMON)
            .food(PILL_FOOD));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // Consume 1 pill before applying lethal outcomes so it cannot duplicate as a death drop.
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            PillEffects.applyRandomEffect(player);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.geminiitems.pill.header").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.geminiitems.pill.gain").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.geminiitems.pill.lose").withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.geminiitems.pill.death").withStyle(ChatFormatting.DARK_RED));
        tooltip.add(Component.translatable("tooltip.geminiitems.pill.reset").withStyle(ChatFormatting.DARK_GRAY));
    }
}
