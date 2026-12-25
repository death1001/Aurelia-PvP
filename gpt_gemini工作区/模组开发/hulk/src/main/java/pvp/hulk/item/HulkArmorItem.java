package pvp.hulk.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * 变身期绑定占位护甲：提供护甲/韧性/击退抗性加成与防脱锁死，外观全部由 GeckoLib 3 格全骨骼玩家渲染器接管。
 */
public final class HulkArmorItem extends ArmorItem {
    public HulkArmorItem(ArmorMaterial material, Type type, Properties props) {
        super(material, type, props.stacksTo(1));
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return false;
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "hulk:textures/models/armor/hulk_hidden_layer_1.png";
    }
}
