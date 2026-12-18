package pvp.lumenstaff;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class PiercerItem extends Item {
    PiercerItem(Properties p){super(p);}
    @Override public int getUseDuration(ItemStack stack){return 72000;}
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.BOW;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack held=p.getItemInHand(hand);
        if(p instanceof ServerPlayer sp && !BattleAccess.canCast(sp)){
            sp.displayClientMessage(Component.translatable("message.lumenstaff.inactive"),true);
            return InteractionResultHolder.fail(held);
        }
        p.startUsingItem(hand);
        if(p instanceof ServerPlayer sp) Spells.beam(sp);
        return InteractionResultHolder.consume(held);
    }
    @Override public void onUseTick(Level level,LivingEntity user,ItemStack stack,int left){
        if(user instanceof ServerPlayer sp) Spells.beam(sp);
    }
    @Override public void releaseUsing(ItemStack s,Level level,LivingEntity user,int left){
        if(user instanceof ServerPlayer sp) Spells.stopBeam(sp);
    }
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> tips,TooltipFlag flag){
        tips.add(Component.translatable("item.lumenstaff.piercer.tip").withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable("item.lumenstaff.piercer.skills").withStyle(ChatFormatting.GRAY));
    }
}
