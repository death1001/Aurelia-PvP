package pvp.classskills.core;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import pvp.classskills.ActiveSkillSpec;

import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * 轻量不可变技能描述符，让每个技能的注册只需一行清晰声明，方便后续任意替换技能实现。
 */
public record SimpleClassSkill(
    String skillId,
    String classId,
    String tagName,
    String displayName,
    String iconItemId,
    int cooldownTicks,
    ActiveSkillSpec.TargetMode targetMode,
    String vfxId,
    ParticleOptions fallbackParticle,
    SoundEvent fallbackSound,
    BiPredicate<ServerPlayer, UUID> action
) implements ClassSkill {
    @Override
    public boolean cast(ServerPlayer caster, UUID targetUuid) {
        return action.test(caster, targetUuid);
    }
}
