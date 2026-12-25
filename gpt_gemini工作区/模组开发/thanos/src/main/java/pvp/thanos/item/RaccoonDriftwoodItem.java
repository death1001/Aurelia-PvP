package pvp.thanos.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 小浣熊的浮木：
 *  - 堆叠 16
 *  - 驯服野生灭霸的专属物品（30% 成功率，失败消耗但不激怒）
 */
public final class RaccoonDriftwoodItem extends Item {
    public RaccoonDriftwoodItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§7驯服灭霸的道具 —— 传说中只有小浣熊才能拿到的漂浮朽木。"));
        tooltip.add(Component.literal("§e手持右键灭霸：§f30% 概率驯服（失败仅消耗物品，不会激怒灭霸）"));
    }
}
