package pvp.captainamerica.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * 振金盾牌：作为 EpicFight 武器（SwordItem 类别，可被 EpicFight 武器能力识别与播放挥砍动作），
 * 变身态手持时按 Z / X / C 释放盾牌专属技（回旋飞盾 / 壁垒护盾 / 振金弹跳）。
 */
public final class CaptainShieldItem extends SwordItem {
    public CaptainShieldItem(Tier tier, int attackDamage, float attackSpeed, Properties properties) {
        super(tier, attackDamage, attackSpeed, properties);
    }

    /** 左键攻击不破坏方块（避免持盾误挖地形）。 */
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) {
        return !CaptainAmericaArmor.locked(item);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.literal("§6[Z] 回旋飞盾  [X] 壁垒护盾  [C] 振金弹跳")
                .withStyle(ChatFormatting.GOLD));
        tips.add(Component.literal("§7格挡反击、壁垒首挡或集结可储振；6 秒内飞盾首击 +8").withStyle(ChatFormatting.GRAY));
    }
}
