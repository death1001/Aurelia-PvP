package pvp.thanos.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 灭霸变身器：
 *  - 未变身时右键进入“宝石形态”（3 格全骨骼变身，仅原护甲托管，主/副手可以正常使用）
 *  - 变身后再使用手中变身器触发 1 秒过渡解除并原位还原物品
 */
public final class ThanosMorpherItem extends Item {
    public ThanosMorpherItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !ThanosMorphStorage.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tip.thanos.morpher.toggle"));
        tooltip.add(Component.literal("§d自由使用武器，绑定战甲会在解除后还原。"));
        tooltip.add(Component.literal("§bV/B/R：力量震拳、空间折跃、时间预知"));
        tooltip.add(Component.literal("§eZ/X/C：现实裂像、六宝石射线、无限响指"));
        tooltip.add(Component.literal("§7若手持专属武器，武器技能优先。"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // The client forwards one use-key edge, independently of the crosshair target and combat mode.
        // Vanilla auto-repeat must not submit a second toggle.
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
