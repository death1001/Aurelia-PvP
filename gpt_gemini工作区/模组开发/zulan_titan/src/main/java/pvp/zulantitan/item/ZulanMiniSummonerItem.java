package pvp.zulantitan.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.entity.ZulanTitanEntity;
import pvp.zulantitan.network.ZulanNetwork;

import java.util.List;

/**
 * 祖蓝微型召唤器（唯一掉落 ×1，消耗品）：
 * 右键召唤 1 台跟随主人的友方微型祖蓝泰坦（350 HP，全技能伤害为原版 Boss 的 1/3，不限时直至战毁，绝不误伤队友）。
 */
public final class ZulanMiniSummonerItem extends Item {
    public ZulanMiniSummonerItem() {
        super(new Properties()
            .stacksTo(1)
            .rarity(Rarity.EPIC)
            .fireResistant());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            // 每名玩家同时最多存在 1 台友方微型泰坦：若已有旧实例，令其停机退场再部署新机体
            for (ZulanTitanEntity existing : sl.getEntitiesOfClass(
                ZulanTitanEntity.class, player.getBoundingBox().inflate(128.0))) {
                if (existing.isMiniAlly() && player.getUUID().equals(existing.getOwnerUUID())) {
                    existing.discard();
                }
            }

            Vec3 fwd = player.getLookAngle();
            Vec3 flatFwd = new Vec3(fwd.x, 0.0, fwd.z);
            if (flatFwd.lengthSqr() < 1e-4) flatFwd = new Vec3(0, 0, 1);
            flatFwd = flatFwd.normalize();
            Vec3 spawnPos = player.position().add(flatFwd.scale(2.6));

            ZulanTitanEntity mini = ZulanTitanMod.ZULAN_TITAN.get().create(sl);
            if (mini == null) return InteractionResultHolder.fail(stack);

            mini.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), 0.0F);
            mini.yBodyRot = player.getYRot();
            mini.yHeadRot = player.getYRot();
            mini.configureAsFriendlyMini(player);
            sl.addFreshEntity(mini);

            ZulanNetwork.sendVfxBurst(sl, "wake_pulse", spawnPos, flatFwd, 0.65F, 0.45F, 10);
            player.displayClientMessage(
                Component.translatable("message.zulan_titan.mini_summoned").withStyle(ChatFormatting.AQUA),
                true
            );
            player.getCooldowns().addCooldown(this, 40);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.zulan_titan.mini_summoner.stats")
            .withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.zulan_titan.mini_summoner.desc")
            .withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.zulan_titan.mini_summoner.persist")
            .withStyle(ChatFormatting.GREEN));
    }
}
