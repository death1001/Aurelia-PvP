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
 * 浩克变身器：右键变身 / 解除浩克（等身完整 GeckoLib 骨骼替换渲染，收纳原护甲并赋予属性与 V/B/R 专属技能）。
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
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除浩克（原护甲自动收入背包，保留原生身高与伤势比例）"));
        tooltip.add(Component.literal("§b变身加成：§f护甲 20 · 韧性 16 · 击退抗性 50% · 最大生命 +20 · 攻击力 +4"));
        tooltip.add(Component.literal("§e专属技能（V / B / R，替换职业技能栏）："));
        tooltip.add(Component.literal("  §a[V] 裂地飞跃 §7(10s) §f向前跃出，空中再按下砸 · 内16 外10"));
        tooltip.add(Component.literal("  §a[B] 粉碎重拳 §7(14s) §f按住蓄力，松手出拳 · 14 / 16 / 20"));
        tooltip.add(Component.literal("  §a空手连击 §7直拳 → 横扫 → 肩冲 → 砸地，1.2 秒内接续"));
        tooltip.add(Component.literal("  §6消耗 40 怒气：§f狂暴 8 秒，近战 +15% · 攻速 +25% · 移速 +15%"));
        tooltip.add(Component.literal("  §a[R] 伽马咆哮 §7(30s) §f预警 0.45 秒，前方 100° 扇形 16 格 · 20 伤害"));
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
