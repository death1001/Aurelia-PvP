package pvp.thanos.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import javax.annotation.Nullable;

/** 变身期间锁定的隐形属性战甲：护甲层使用全透明贴图，外观由 GeckoLib 3 格全骨骼接管。 */
public final class ThanosArmorItem extends ArmorItem {
    public ThanosArmorItem(ArmorMaterial material, Type type, Properties props) {
        super(material, type, props.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return slot == EquipmentSlot.LEGS
                ? "thanos:textures/models/armor/thanos_hidden_layer_2.png"
                : "thanos:textures/models/armor/thanos_hidden_layer_1.png";
    }
}
