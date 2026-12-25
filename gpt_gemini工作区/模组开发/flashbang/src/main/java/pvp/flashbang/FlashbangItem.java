package pvp.flashbang;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FlashbangItem extends Item {
    public FlashbangItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.SNOWBALL_THROW,
                SoundSource.PLAYERS,
                0.6F,
                0.9F / (level.getRandom().nextFloat() * 0.25F + 0.85F)
        );

        if (!level.isClientSide) {
            player.getCooldowns().addCooldown(this, FlashbangConfig.COMMON.throwCooldownTicks.get());
            FlashbangEntity entity = new FlashbangEntity(level, player);
            entity.setItem(stack);
            float velocity = FlashbangConfig.COMMON.throwVelocity.get().floatValue();
            entity.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, velocity, 1.0F);
            level.addFreshEntity(entity);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.flashbang.flashbang.tooltip.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.flashbang.flashbang.tooltip.2").withStyle(ChatFormatting.YELLOW));
    }
}
