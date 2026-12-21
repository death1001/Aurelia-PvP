package pvp.banquet67.item;

import net.minecraft.ChatFormatting;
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
import org.jetbrains.annotations.Nullable;
import pvp.banquet67.BanquetBridge;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.domain.DomainManager;

import java.util.List;

/**
 * 67 会员制餐厅邀请函（单人/战利品兜底入口）：
 * 常规玩法推荐同队小丑 + 蜘蛛侠双人按 C 共振融合；此道具允许已变身任一角色（或创造模式）单人展开。
 */
public class BanquetInvitationItem extends Item {
    public BanquetInvitationItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!sp.isCreative() && !BanquetBridge.isEitherTransformed(sp)) {
                sp.displayClientMessage(Component.literal(
                        "§c需要处于【小丑】或【蜘蛛侠】变身状态才能使用邀请函！"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (DomainManager.hasActiveDomainForCaster(sp.getUUID())) {
                sp.displayClientMessage(Component.literal("§c你已维持着一个【双主共宴】领域！"), true);
                return InteractionResultHolder.fail(stack);
            }
            boolean ok = DomainManager.activate(sp.serverLevel(), sp.position(), BanquetRules.DEFAULT_RADIUS, List.of(sp));
            if (ok) {
                if (!sp.isCreative()) {
                    sp.getCooldowns().addCooldown(this, BanquetRules.INVITATION_COOLDOWN_TICKS);
                }
                return InteractionResultHolder.success(stack);
            }
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("67 会员制餐厅【双主共宴】").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("常规触发：同队小丑与蜘蛛侠在 16 格内先后按 C 共振融合").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("兜底触发：变身小丑/蜘蛛侠后右键直接展开（冷却 90 秒）").withStyle(ChatFormatting.GRAY));
    }
}
