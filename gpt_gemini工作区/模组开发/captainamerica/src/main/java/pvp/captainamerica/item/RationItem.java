package pvp.captainamerica.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 能量棒：右键钢铁侠生物招募 / 回血；不再附带无逻辑读取的空壳 Buff。 */
public class RationItem extends Item {
    public RationItem() {
        super(new Item.Properties().stacksTo(64));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.literal("§e手持能量棒右键钢铁侠：招募 / 回血"), true);
        }
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }
}
