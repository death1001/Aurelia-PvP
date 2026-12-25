package pvp.hulk.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** 变身期间锁定的浩克属性战甲材质：总护甲 20（3/8/6/3）、韧性 4、总击退抗性 50%。 */
public enum HulkArmorMaterial implements ArmorMaterial {
    INSTANCE;

    private static final int[] DEFENSE = {3, 6, 8, 3}; // boots, leggings, chestplate, helmet

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return 0; // 不可损坏
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return DEFENSE[type.getSlot().getIndex()];
    }

    @Override
    public int getEnchantmentValue() {
        return 0;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }

    @Override
    public String getName() {
        return "hulk:hulk_hidden";
    }

    @Override
    public float getToughness() {
        return 4.0F;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.125F; // 4 件合计 0.50 (50%)
    }
}
