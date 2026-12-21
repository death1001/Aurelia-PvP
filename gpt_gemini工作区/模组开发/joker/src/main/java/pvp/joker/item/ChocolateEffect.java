package pvp.joker.item;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/** 巧克力效果：吃 1 个巧克力获得 3 秒；领域内拥有此效果时不会受伤。 */
public final class ChocolateEffect extends MobEffect {
    public ChocolateEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xC8323F);
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap map, int amplifier) {
        // 纯标记效果，不改属性
    }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap map, int amplifier) {
        // 纯标记效果，不改属性
    }
}
