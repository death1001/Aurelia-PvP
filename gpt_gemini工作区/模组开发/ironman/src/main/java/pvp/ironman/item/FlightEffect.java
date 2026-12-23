package pvp.ironman.item;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/**
 * 转圈舞效果：技能1（Z）触发后获得 10 秒。
 * 期间每次受到伤害有 50% 概率被免疫（在 DomainManager.onLivingHurt 中判定）。
 */
public final class FlightEffect extends MobEffect {
    public FlightEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE8B830);
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap map, int amplifier) {
        // 纯标记效果：免伤概率在 LivingHurtEvent 里判定
    }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap map, int amplifier) {
    }
}
