package pvp.joker.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 小丑变身器：右键变身 = 强制穿上全套小丑战甲（含 TOKEN 防刷锁死）。
 * 变身期间职业技能被 V/B/R 覆盖（转圈舞/发射卡牌/巧克力领域），空格超级跳；
 * 再次右键解除变身并卸下战甲。与「小丑面具」功能相同，作为独立明确入口。
 */
public class TransformerItem extends Item {

    public TransformerItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !JokerArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除胖小丑（原护甲自动收入背包）"));
        tooltip.add(Component.literal("§e职业技能替换（V / B / R）："));
        tooltip.add(Component.literal("  §b[V] 转圈舞 §7(30s CD) §f— 跳起+10秒50%概率免伤，附近小丑同步跳舞"));
        tooltip.add(Component.literal("  §b[B] 发射卡牌 §7(3s CD) §f— 高速扑克牌，50米内不下坠"));
        tooltip.add(Component.literal("  §b[R] 巧克力领域 §7(5min CD) §f— 半径12格持续30s，敌方未吃巧克力每秒受1心伤害"));
        tooltip.add(Component.literal("§a机动被动：§f空格超级跳（地面免费，空中续跳消耗 4 点耐力） · 免疫摔落伤害 · 贴墙自动爬墙"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            JokerArmor.toggle(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
