package pvp.ironman.item;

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
 * 钢铁侠变身器：右键变身 = 强制穿上全套钢铁侠盔甲（含 TOKEN 防刷锁死）。
 * 变身期间职业技能被 V/B/R 覆盖，双击空格喷气飞行 5 秒，空手右键发射蓝色激光；
 * 再次右键解除变身并卸下战甲。
 */
public class ArcReactorItem extends Item {

    public ArcReactorItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !IronManArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除钢铁侠（原护甲自动收入背包）"));
        tooltip.add(Component.literal("§e职业技能替换（V / B / R）："));
        tooltip.add(Component.literal("  §b[V] 火力全开 §7(10s CD) §f— 向前连续发射 8 道重脉冲，消耗 18 能量"));
        tooltip.add(Component.literal("  §b[B] 旋转激光 §7(15s CD) §f— 近身环切 3 秒，消耗 24 能量"));
        tooltip.add(Component.literal("  §b[R] 导弹齐射 §7(30s CD) §f— 齐射，单目标最多 6 次，消耗 34 能量"));
        tooltip.add(Component.literal("§b双击跳跃 §f方向键推进 · 空格爬升，潜行下降 · 最长 5 秒"));
        tooltip.add(Component.literal("§b空手右键 §f掌心脉冲 8 点（3s CD）· 着地后恢复反应堆"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            IronManArmor.toggle(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
