package pvp.saiyan.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.jetbrains.annotations.Nullable;

/**
 * 变身期间锁死在 4 个护甲槽的隐形战意护甲，防止玩家脱卸/穿戴外置护甲叠加防御。
 */
public final class SaiyanArmorItem extends ArmorItem {
    public SaiyanArmorItem(ArmorItem.Type type) {
        super(SaiyanArmorMaterial.INSTANCE, type, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return slot == EquipmentSlot.LEGS
                ? "saiyan:textures/models/armor/saiyan_layer_2.png"
                : "saiyan:textures/models/armor/saiyan_layer_1.png";
    }
}
