package pvp.classskills.core;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import pvp.classskills.ActiveSkillSpec;

import java.util.UUID;

/**
 * 单个职业主动技能的标准契约。
 * 后续若要替换、重做或新增任意职业技能，只需替换/注册一个实现该接口的技能对象即可，无需改动核心调度逻辑。
 */
public interface ClassSkill {
    /** 对应 Puffish Skills 技能节点 ID，例如 "warrior_active_1" */
    String skillId();

    /** 所属职业 ID："warrior" | "mage" | "archer" | "support" */
    String classId();

    /** Puffish Skills 授予的 Tag，例如 "pvp_active_skill_warrior_1" */
    String tagName();

    /** HUD 与提示中显示的正式中文名 */
    String displayName();

    /** HUD 槽位图标物品 ID，例如 "minecraft:shield" */
    String iconItemId();

    /** 默认冷却时间（tick，20 tick = 1 秒） */
    int cooldownTicks();

    /** 目标选择模式：瞬发 / 仅队友 / 队友或自己 */
    default ActiveSkillSpec.TargetMode targetMode() {
        return ActiveSkillSpec.TargetMode.INSTANT;
    }

    /** 客户端特效 ID（供 ClassVfxRenderer / SupportVfxRenderer 分发） */
    String vfxId();

    /** 兜底粒子与音效（供旧接口或占位兼容使用） */
    ParticleOptions fallbackParticle();

    SoundEvent fallbackSound();

    /**
     * 执行技能主逻辑。
     *
     * @param caster     施法者
     * @param targetUuid 若为目标选择型技能则为选中目标 UUID，否则为 ZERO_UUID
     * @return true 表示成功释放并进入冷却；false 表示取消释放且不消耗冷却
     */
    boolean cast(ServerPlayer caster, UUID targetUuid);
}
