package pvp.spiderman.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.ability.SpiderAbilities;

/**
 * 蜘蛛侠面具：右键变身（方案 A · 影子实体）。
 * 生成一个由玩家控制的蜘蛛侠实体，实体每 tick 跟随玩家位置与朝向；
 * 玩家获得隐身效果隐藏原身，视角仍留在玩家身上（可正常交互、攻击）。
 * 再次右键解除：移除隐身、拆除影子实体。
 *
 * 说明：这是骨架实现。第一人称手部模型、影子实体代发攻击等属于进阶项，
 * 已在 README 中标出，可按需继续完善。
 */
public class TransformItem extends Item {

    public TransformItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        ServerLevel sl = (ServerLevel) level;

        // 已变身 => 解除
        SpiderManEntity existing = findShadow(sl, player);
        if (existing != null) {
            existing.discard();
            player.removeEffect(MobEffects.INVISIBILITY);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                SpiderAbilities.setTransformed(sp, false);
            }
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§e已解除蜘蛛侠变身。"));
            return InteractionResultHolder.success(stack);
        }

        // 生成影子实体并绑定玩家
        SpiderManEntity sp = SpidermanMod.SPIDERMAN.get().create(sl);
        if (sp == null) {
            return InteractionResultHolder.fail(stack);
        }
        sp.setPos(player.getX(), player.getY(), player.getZ());
        sp.setOwner(player);
        sp.setInvulnerable(true);
        sp.setSilent(true);
        sl.addFreshEntity(sp);

        // 隐藏玩家本体（无限时长隐身，解除时移除）
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20 * 60 * 60, 0, false, false));
        spiderAbilitiesOn(player);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§a变身成功！/spiderman taunt 拍肚子、victory 跳舞；再次右键面具解除。"));
        return InteractionResultHolder.success(stack);
    }

    private static SpiderManEntity findShadow(ServerLevel level, Player player) {
        for (SpiderManEntity e : level.getEntitiesOfClass(SpiderManEntity.class,
                player.getBoundingBox().inflate(8.0))) {
            if (e.isPlayerControlled() && player.getUUID().equals(e.getOwnerUUID())) {
                return e;
            }
        }
        return null;
    }

    private static void spiderAbilitiesOn(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            SpiderAbilities.setTransformed(sp, true);
        }
    }
}
