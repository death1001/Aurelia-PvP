package pvp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 飞鹰胸甲（qinggong:eagle_chestplate）：
 * - 基础护甲、韧性、耐久与附魔亲和度与钻石胸甲完全一致（护甲 8 / 韧性 2.0 / 耐久 528 / 附魔亲和 10）
 * - 穿戴于胸甲槽时授予 1 段基础抛物线轻功跳跃，且该次轻功起跳后的当次落地免疫摔落伤害
 */
public final class EagleChestplateItem extends ArmorItem {
    private static final String ARMOR_TEXTURE = "qinggong:textures/models/armor/eagle_layer_1.png";

    public static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(Type type) {
            // 钻石胸甲耐久：33 * 16 = 528
            return ArmorMaterials.DIAMOND.getDurabilityForType(type);
        }

        @Override
        public int getDefenseForType(Type type) {
            // 钻石胸甲护甲：8
            return ArmorMaterials.DIAMOND.getDefenseForType(type);
        }

        @Override
        public int getEnchantmentValue() {
            // 钻石附魔亲和度：10
            return ArmorMaterials.DIAMOND.getEnchantmentValue();
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_DIAMOND;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.DIAMOND);
        }

        @Override
        public String getName() {
            return "qinggong:eagle";
        }

        @Override
        public float getToughness() {
            // 钻石盔甲韧性：2.0
            return ArmorMaterials.DIAMOND.getToughness();
        }

        @Override
        public float getKnockbackResistance() {
            return ArmorMaterials.DIAMOND.getKnockbackResistance();
        }
    };

    public EagleChestplateItem() {
        super(MATERIAL, Type.CHESTPLATE, new Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return ARMOR_TEXTURE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("穿戴效果：滞空按空格触发 1 段轻功抛物线跃进（每次 4 点耐力）").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("轻功落地：由轻功起跳的当次落地免疫摔落伤害").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("防御等同钻石胸甲，可附魔（脱下即失效）").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
