package pvp.saiyan.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 赛亚人变身期间绑定的隐形占位护甲材质（提供基础防护基准，实际形态减伤通过服务端统一受击管线封顶结算）。
 */
public final class SaiyanArmorMaterial implements ArmorMaterial {
    public static final SaiyanArmorMaterial INSTANCE = new SaiyanArmorMaterial();
    private static final int[] DEFENSE = { 3, 6, 8, 3 }; // 合计 20 护甲（等同钻石基准，不叠原护甲）

    private SaiyanArmorMaterial() {}

    @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return DEFENSE[type.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return 0; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_GENERIC; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return "saiyan:saiyan"; }
    @Override public float getToughness() { return 2.0F; }
    @Override public float getKnockbackResistance() { return 0.10F; }
}
