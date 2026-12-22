package pvp.crescentbow;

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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import pvp.crescentbow.client.CrescentKeys;

/**
 * Crescent Moon Divine Bow.
 * Right-click starts low-slowdown rhythm draw (preserves interactive blocks);
 * Left-click triggers close-range 3-arrow Flowing Cloud fan repel shot (via CrescentKeys).
 */
public final class CrescentBowItem extends Item {
    public CrescentBowItem(Properties props) {
        super(props);
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            private pvp.crescentbow.client.MoonBow model;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (model == null) model = new pvp.crescentbow.client.MoonBow();
                return model;
            }
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity player, InteractionHand hand, ItemStack stack) {
                return hand == InteractionHand.MAIN_HAND && pvp.crescentbow.client.MoonFx.drawing(player.getId())
                    ? net.minecraft.client.model.HumanoidModel.ArmPose.BOW_AND_ARROW : null;
            }
        });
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
        if (level.isClientSide()) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> CrescentKeys::beginDraw);
        } else if (player instanceof ServerPlayer sp) {
            CrescentEngine.onDrawPacket(sp, true);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("item.crescentbow.crescent_bow.tip1").withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("item.crescentbow.crescent_bow.tip2").withStyle(ChatFormatting.AQUA));
    }
}
