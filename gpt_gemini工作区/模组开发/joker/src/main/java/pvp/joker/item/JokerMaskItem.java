package pvp.joker.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pvp.joker.ability.JokerAbilities;

/**
 * 小丑面具：右键变身 = 强制穿上全套小丑战甲（头罩/战衣/护腿/战靴）。
 * 变身期间战甲每 tick 锁定（无法脱下/替换），同时解锁飞牌摆荡/爬墙/超级跳；
 * 再次右键解除变身并卸下战甲。不再隐身，也不再生成影子实体。
 */
public class JokerMaskItem extends Item {

    public JokerMaskItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.fail(stack);
        }

        if (JokerAbilities.isTransformed(sp)) {
            JokerAbilities.setTransformed(sp, false);
            sp.sendSystemMessage(Component.literal("§e已解除小丑变身，卸下小丑战甲。"));
        } else {
            JokerAbilities.setTransformed(sp, true);
            sp.sendSystemMessage(Component.literal(
                    "§a变身成功！Z 转圈舞(30s) / X 飞牌(3s) / C 领域(5min) / R 超级跳，再次右键面具解除。"));
        }
        return InteractionResultHolder.success(stack);
    }
}
