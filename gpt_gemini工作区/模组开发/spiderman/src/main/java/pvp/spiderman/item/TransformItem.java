package pvp.spiderman.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import pvp.spiderman.ability.SpiderAbilities;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 蜘蛛侠面具：右键变身 = 强制穿上全套蜘蛛侠战甲（头罩/战衣/护腿/战靴）。
 * 变身期间战甲每 tick 锁定（无法脱下/替换），替换职业技能(V/B/R)与职业技能 UI，
 * 普通跳跃（空格）替换为超级跳，贴墙自动爬墙；再次右键解除变身并卸下战甲。
 */
public class TransformItem extends Item {

    public TransformItem() {
        super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !SpiderArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除方块胖蜘蛛侠（原护甲自动收入背包）"));
        tooltip.add(Component.literal("§b套装属性：§f总护甲 20 §7(头3/胸8/腿6/脚3) §f· 韧性 0 · 击退抗性 0% §7(全套绑定)"));
        tooltip.add(Component.literal("§e职业技能替换（V / B / R）："));
        tooltip.add(Component.literal("  §b[V] 蛛网缠身 §7(5s CD) §f— 快速蛛丝，6点魔法伤害、减速II 2s、标记6s"));
        tooltip.add(Component.literal("  §b[B] 蛛丝突袭 §7(10s CD) §f— 优先标记敌人；近拉敌、远前冲，4点魔法伤害"));
        tooltip.add(Component.literal("  §b[R] 辣条领域 §7(5min CD) §f— 半径18格持续30s，敌方每秒受1心魔法伤害；潜行1秒食用虚拟辣条，免领域伤害3秒"));
        tooltip.add(Component.literal("§a机动被动：§f方向弹射跳（地面免费，空中续跳消耗4耐力） · 免疫摔落伤害 · 主动攀墙/蹬墙"));
        tooltip.add(Component.literal("§f蜘蛛感应：§7靠近的可见威胁提示，不免伤。"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            SpiderArmor.toggle(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
