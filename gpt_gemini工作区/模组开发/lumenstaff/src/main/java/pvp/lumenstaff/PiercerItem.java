package pvp.lumenstaff;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** Rapid left-button beam runs through the owner-only hold channel; right click is ordinary use. */
public final class PiercerItem extends Item {
    PiercerItem(Properties p){super(p);}
    @Override public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState s,Level l,net.minecraft.core.BlockPos pos,Player p){return false;}
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> tips,TooltipFlag flag){
        tips.add(Component.translatable("item.lumenstaff.piercer.tip").withStyle(ChatFormatting.AQUA));
    }
}
