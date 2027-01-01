package pvp.captainamerica.item;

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
 * 美国队长变身器：右键变身 = 强制穿上全套美队战甲并发放绑定振金盾牌（含 TOKEN 防刷锁死）。
 * 变身期间职业技能被 V/B/R 身体格斗技覆盖，持振金盾牌可按 Z/X/C 释放盾牌专属技；
 * 再次右键解除变身并卸下战甲与振金盾牌。
 */
public class MorpherItem extends Item {

    public MorpherItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !CaptainAmericaArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除美国队长（原护甲自动收入背包，并发放绑定振金盾牌）"));
        tooltip.add(Component.literal("§e身体格斗技（V / B / R，替换职业技能，无盾可放）："));
        tooltip.add(Component.literal("  §b[V] 奔袭擒抱 §7(6s CD) §f— 水平突进 6 格，造成 14 点伤害并施加 1s 僵直"));
        tooltip.add(Component.literal("  §b[B] 格斗卸力 §7(7s CD) §f— 0.6秒内首次正面近战减伤80%，反击并储振；落空返半冷却"));
        tooltip.add(Component.literal("  §b[R] 集结号令 §7(30s CD) §f— 储振，12 格内可见友方获 10s 速度/力量/抗性 I，轻微震退敌人"));
        tooltip.add(Component.literal("§6振金盾牌技（Z / X / C，变身且主手持盾释放）："));
        tooltip.add(Component.literal("  §6[Z] 回旋飞盾 §7(6s CD) §f— 飞出 16 格穿透最多 2 敌（16 伤，共鸣首击 +8），撞墙或到上限折返回手"));
        tooltip.add(Component.literal("  §6[X] 壁垒护盾 §7(14s CD) §f— 展开 2.5s 半径 6 格屏障，首次挡敌弹可储振、友军爆炸/坠落伤害减半"));
        tooltip.add(Component.literal("  §6[C] 振金弹跳 §7(16s CD) §f— 最多 4 个可见目标，每跳 15 伤；共鸣首击 +8 后折返回手"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            CaptainAmericaArmor.toggle(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
