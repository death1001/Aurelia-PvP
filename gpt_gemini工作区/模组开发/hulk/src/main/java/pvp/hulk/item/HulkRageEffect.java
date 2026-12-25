package pvp.hulk.item;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 浩克狂暴增益：由「狂暴重击」触发，持续 10 秒。
 * 除骨骼动作速率提升 50%（客户端由同步状态驱动）外，同步提升攻击速度 50% 与移动速度 25%，
 * 让视觉节奏与实际挥拳/追击手感保持一致。
 */
public final class HulkRageEffect extends MobEffect {
    public static final String ATTACK_SPEED_UUID = "7d3e2f1a-41b8-4c9a-9f12-202612250001";
    public static final String MOVE_SPEED_UUID   = "7d3e2f1a-41b8-4c9a-9f12-202612250002";

    public HulkRageEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x39D948);
        this.addAttributeModifier(
                Attributes.ATTACK_SPEED, ATTACK_SPEED_UUID, 0.50D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED, MOVE_SPEED_UUID, 0.25D, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}
