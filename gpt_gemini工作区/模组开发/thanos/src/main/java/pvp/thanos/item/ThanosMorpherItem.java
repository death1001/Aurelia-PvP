package pvp.thanos.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 *  - 未变身时右键进入“宝石形态”（3 格全骨骼变身，主/副手与原护甲安全托管，完全禁用外置武器与消耗品）
 *  - 变身后按专属解除键（默认 G 键）触发 1 秒过渡解除并原位还原物品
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
        tooltip.add(Component.literal("§6右键使用：§f变身灭霸“宝石形态”（3 格全骨骼，按 §eG§f 键解除）"));
        tooltip.add(Component.literal("§d宝石形态规则：§f主副手置空锁定，禁止使用一切外置武器/工具/消耗品"));
        tooltip.add(Component.literal("§b变身加成：§f护甲 20 · 韧性 4 · 击退抗性 60% · 最大生命 +20 · 空手基础伤害 8"));
        tooltip.add(Component.literal("§e六宝石技能（V/B/R 接管职业栏 + Z/X/C 专属第二排）："));
        tooltip.add(Component.literal("  §5[V] 力量宝石 §7(5s)  §f强化挥拳 200% 伤害 + 强击退"));
        tooltip.add(Component.literal("  §b[B] 空间宝石 §7(5s)  §f瞬移至 20 格内可视安全落点"));
        tooltip.add(Component.literal("  §a[R] 时间宝石 §7(10s) §f10s 预知未来，完全闪避下次伤害"));
        tooltip.add(Component.literal("  §c[Z] 现实宝石 §7(20s) §f召唤 3 个 10 血灭霸虚影吸仇恨（10s）"));
        tooltip.add(Component.literal("  §e[X] 六宝石射线 §7(30s) §f持续 5s 可转向光束（0.5s/6伤，单目标上限 30）"));
        tooltip.add(Component.literal("  §6[C] 打响指 §7(5min) §f1s 不可打断前摇，10 格内 20 穿甲伤害 + 击退"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            ThanosMorphStorage.activateFromMorpher(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
