package pvp.starbolt;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * High-speed magic repeating crossbow.
 * Left-click hold fires rapid soft-homing bolts (via StarboltKeys / C2SHoldPacket, zero slowdown);
 * Right-click fires an instant high-velocity heavy piercing bolt (preserves interactive block use).
 */
public final class StarboltItem extends Item {
    public StarboltItem(Properties props) {
        super(props);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            boolean fired = StarboltEngine.tryFireHeavy(sp);
            return fired ? InteractionResultHolder.consume(stack) : InteractionResultHolder.pass(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("item.starbolt.starbolt_crossbow.tip1").withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable("item.starbolt.starbolt_crossbow.tip2").withStyle(ChatFormatting.GOLD));
    }
}
