package pvp.saiyan.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 道具「月光」：超级赛亚人 3 进阶超级赛亚人 4 的必需媒介，仅在进阶成功提交时消耗 1 个。
 */
public final class MoonlightItem extends Item {
    public MoonlightItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§b超三进阶超四媒介：§f背包中持有此道具且超三怒气满 100% 时可进阶超级赛亚人 4"));
        tooltip.add(Component.literal("§7仅在进阶成功瞬间消耗 1 个；失败或中断不扣除"));
    }
}
