package pvp.banquet67.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 巧克力红肠拌面：领域内食用触发 banquet_finished；普通场景仅回复 3 点饥饿。
 */
public class ChocolateSausageNoodlesItem extends DomainItem {
    public ChocolateSausageNoodlesItem() {
        super(new Properties()
                .stacksTo(16)
                .food(new FoodProperties.Builder()
                        .nutrition(3)
                        .saturationMod(0.3F)
                        .alwaysEat()
                        .build()));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 24; // 略快于原版 32 ticks，适配 PvP 实战节奏
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("67的特制拌面").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("吃下它，宴席才会允许你离开").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("【领域内食用生效，普通场景食用仅回复少量饥饿】").withStyle(ChatFormatting.GRAY));
    }
}
