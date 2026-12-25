package pvp.thanos.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** 灭霸变身绑定战甲属性：护甲 20（3+8+6+3）、韧性 4（每件 1.0）、击退抗性 60%（每件 0.15）。 */
public enum ThanosArmorMaterial implements ArmorMaterial {
    INSTANCE;

    private static final int[] DEFENSE = {3, 6, 8, 3}; // boots, leggings, chestplate, helmet => 20

    @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return DEFENSE[type.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return 0; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return "thanos:thanos_hidden"; }
    @Override public float getToughness() { return 1.0F; }
    @Override public float getKnockbackResistance() { return 0.15F; }
}
