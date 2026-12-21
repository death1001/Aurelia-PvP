package pvp.banquet67.item;

import net.minecraft.ChatFormatting;
import pvp.banquet67.domain.DomainManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pvp.banquet67.entity.ArcticShellProjectileEntity;

import java.util.List;

/**
 * 北极贝：可 Q 键丢出或右键抛掷，命中宴席核心 banquet_core 后立刻击碎领域。
 */
public class ArcticShellItem extends DomainItem {
    public ArcticShellItem() {
        super(new Properties().stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && !DomainManager.isDomainActive(DomainManager.itemDomain(stack))) {
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7F, 0.9F);
        if (!level.isClientSide) {
            ArcticShellProjectileEntity proj = new ArcticShellProjectileEntity(level, player);
            proj.setItem(stack.copyWithCount(1));
            proj.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.35F, 0.5F);
            if (!level.addFreshEntity(proj)) return InteractionResultHolder.fail(stack);
            DomainManager.trackProjectile(DomainManager.itemDomain(stack), proj.getUUID());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("来自深海的北极贝").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("将它丢向或右键抛向宴席核心，可以打断这场宴席").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("仅在【67会员制餐厅】领域内生效").withStyle(ChatFormatting.GRAY));
    }
}
