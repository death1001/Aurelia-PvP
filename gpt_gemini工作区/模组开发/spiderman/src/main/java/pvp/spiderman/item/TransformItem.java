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
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !SpiderArmor.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6右键使用：§f变身 / 解除方块胖蜘蛛侠"));
        tooltip.add(Component.literal("§7· 强制穿戴全套绑定蜘蛛侠战甲（需足够背包空位收纳原护甲，解除/死亡/对局结束自动卸下）"));
        tooltip.add(Component.literal("§e· 变身期间接入职业技能栏（ClassSkillsAPI）替换 V / B / R 与 UI："));
        tooltip.add(Component.literal("  §b[V] §f蛛丝减速 §7(5s CD) — 命中施加缓慢 II"));
        tooltip.add(Component.literal("  §b[B] §f蛛丝拉扯 §7(10s CD) — 将命中敌人拉向自身"));
        tooltip.add(Component.literal("  §b[R] §f展开领域 §7(5min CD) — 半径12格持续30秒，未吃辣条每秒扣1心"));
        tooltip.add(Component.literal("§a· 机动被动：§f普通跳跃(空格)替换为超级跳（空中最多2段，免疫摔落），贴墙自动爬墙"));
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
