package pvp.hulk.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 自助餐炒饭：像素风炒饭物品，可食用，核心用途是右键驯服野生成体浩克与为已驯服浩克回血。
 */
public final class BuffetFriedRiceItem extends Item {
    public BuffetFriedRiceItem() {
        super(new Item.Properties()
                .stacksTo(64)
                .rarity(Rarity.UNCOMMON)
                .food(new FoodProperties.Builder()
                        .nutrition(6)
                        .saturationMod(0.8F)
                        .build()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("§6香喷喷的自助餐蛋炒饭，浩克的最爱！"));
        tooltip.add(Component.literal("§a右键野生浩克：§f尝试驯服（最多 3 次必成功）"));
        tooltip.add(Component.literal("§b右键已驯服浩克：§f恢复 25 点生命值"));
    }
}
