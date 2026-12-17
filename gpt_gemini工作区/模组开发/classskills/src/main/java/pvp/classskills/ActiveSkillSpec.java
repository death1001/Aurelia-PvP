package pvp.classskills;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import pvp.classskills.core.ClassSkill;
import pvp.classskills.core.ClassSkillRegistry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 主动技能元数据统一外观层：
 * 直接从 {@link ClassSkillRegistry} 读取各职业模块注册的技能元数据，
 * 确保后续替换或修改任意技能只需修改对应职业模块一处，不会出现元数据不同步。
 */
public final class ActiveSkillSpec {
    public enum TargetMode {
        INSTANT(0),
        ALLY_ONLY(1),
        ALLY_OR_SELF(2);

        public final int id;
        TargetMode(int id) { this.id = id; }

        public static TargetMode byId(int id) {
            for (TargetMode m : values()) {
                if (m.id == id) return m;
            }
            return INSTANT;
        }
    }

    public record Entry(
        String skillNodeId,
        String classId,
        String tagName,
        String displayName,
        String iconItemId,
        int defaultCooldownTicks,
        TargetMode targetMode,
        ParticleOptions particle,
        SoundEvent sound
    ) {}

    private ActiveSkillSpec() {}

    private static Entry toEntry(ClassSkill skill) {
        return new Entry(
            skill.skillId(),
            skill.classId(),
            skill.tagName(),
            skill.displayName(),
            skill.iconItemId(),
            skill.cooldownTicks(),
            skill.targetMode(),
            skill.fallbackParticle(),
            skill.fallbackSound()
        );
    }

    public static boolean isActiveSkillNode(String classId, String skillNodeId) {
        if (skillNodeId == null || classId == null) return false;
        ClassSkill registered = ClassSkillRegistry.get().find(skillNodeId);
        if (registered != null && classId.equals(registered.classId())) return true;
        return skillNodeId.startsWith(classId + "_active_");
    }

    public static Entry resolve(String classId, String skillNodeId) {
        ClassSkill registered = ClassSkillRegistry.get().find(skillNodeId);
        if (registered != null) {
            return toEntry(registered);
        }
        String suffix = skillNodeId.startsWith(classId + "_active_")
            ? skillNodeId.substring((classId + "_active_").length())
            : skillNodeId;
        String tag = "pvp_active_skill_" + classId + "_" + suffix;
        return new Entry(
            skillNodeId,
            classId,
            tag,
            skillNodeId,
            "minecraft:nether_star",
            100,
            TargetMode.INSTANT,
            ParticleTypes.ENCHANT,
            SoundEvents.EXPERIENCE_ORB_PICKUP
        );
    }

    public static Map<String, Entry> allRegistered() {
        Map<String, Entry> map = new LinkedHashMap<>();
        for (ClassSkill skill : ClassSkillRegistry.get().allSkills()) {
            map.put(skill.skillId(), toEntry(skill));
        }
        return Collections.unmodifiableMap(map);
    }
}
