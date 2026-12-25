package pvp.hulk.item;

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
 * 浩克变身器：右键变身 / 解除浩克（3 格完整 GeckoLib 骨骼替换渲染，收纳原护甲并赋予属性与 V/B/R 专属技能）。
 */
public final class HulkMorpherItem extends Item {
    public HulkMorpherItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !HulkArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除浩克（原护甲自动收入背包，体型变为 3 格）"));
        tooltip.add(Component.literal("§b变身加成：§f护甲 20 · 韧性 4 · 击退抗性 50% · 最大生命 +20 · 攻击力 +4"));
        tooltip.add(Component.literal("§e专属技能（V / B / R，替换职业技能栏）："));
        tooltip.add(Component.literal("  §a[V] 超级跳跃 §7(10s CD) §f— 强化跃起高达 20 格，落地触发半径 6 格冲击波（10 伤+击飞）"));
        tooltip.add(Component.literal("  §a[B] 狂暴重击 §7(20s CD) §f— 重击触发 10s 狂暴：待机/走/跑/普攻动作速率 +50%"));
        tooltip.add(Component.literal("  §a[R] 浩克怒吼 §7(30s CD) §f— 正前方 90° 扇形 14 格内造成 20 伤害并强力击飞数十格"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            HulkArmor.toggle(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
