package pvp.ironman.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import pvp.ironman.IronManMod;
import pvp.ironman.domain.DomainManager;

/**
 * 巧克力：
 *  - 右键小丑：未招募则招募（消耗 1 个），已招募且属于自己的则回血（消耗 1 个）；
 *  - 自己吃下（右键空气）：消耗 1 个，获得 3 秒「巧克力效果」，
 *    领域内拥有此效果时不会受伤，否则每秒扣 1 颗心。
 */
public class EnergyItem extends Item {
    public EnergyItem() {
        super(new Item.Properties().stacksTo(64));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 32;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            sp.addEffect(new MobEffectInstance(
                    IronManMod.ENERGY_EFFECT.get(), DomainManager.EFFECT_TICKS, 0));
            pvp.ironman.network.ShowCue.send(sp,pvp.ironman.network.ShowCue.SHIELD);
            sp.displayClientMessage(Component.literal("§a巧克力效果：3 秒"), true);
        }
        if (!(entity instanceof Player p && p.getAbilities().instabuild)) stack.shrink(1);
        return stack;
    }
}
