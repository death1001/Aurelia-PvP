package pvp.classskills.core;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import pvp.classskills.SupportSkills;
import pvp.classskills.skills.ArcherSkills;
import pvp.classskills.skills.MageSkills;
import pvp.classskills.skills.PassiveMechanics;
import pvp.classskills.skills.WarriorSkills;

import java.util.*;

/**
 * 全职业主动技能统一注册中心与事件路由器。
 * - 想替换某个技能？只需在对应职业模块中修改/替换一条 register(...) 即可。
 * - 想新增新职业？只需新增一个 SkillModule 并在此处 registerModule(...) 即可。
 */
public final class ClassSkillRegistry {
    private static final ClassSkillRegistry INSTANCE = new ClassSkillRegistry();

    private final List<SkillModule> modules = new ArrayList<>();
    private final Map<String, ClassSkill> skillsById = new LinkedHashMap<>();
    private boolean initialized = false;

    private ClassSkillRegistry() {}

    public static ClassSkillRegistry get() {
        INSTANCE.ensureInitialized();
        return INSTANCE;
    }

    public synchronized void ensureInitialized() {
        if (initialized) return;
        initialized = true;
        registerModule(new WarriorSkills());
        registerModule(new MageSkills());
        registerModule(new ArcherSkills());
        registerModule(SupportSkills.asModule());
        registerModule(new PassiveMechanics());
    }

    public void registerModule(SkillModule module) {
        if (module == null) return;
        modules.add(module);
        module.registerSkills(this);
    }

    public void registerSkill(ClassSkill skill) {
        if (skill == null || skill.skillId() == null) return;
        skillsById.put(skill.skillId(), skill);
    }

    public ClassSkill find(String skillId) {
        ensureInitialized();
        return skillsById.get(skillId);
    }

    public Collection<ClassSkill> allSkills() {
        ensureInitialized();
        return Collections.unmodifiableCollection(skillsById.values());
    }

    public boolean tryExecute(ServerPlayer caster, String skillNodeId, UUID targetUuid) {
        ensureInitialized();
        ClassSkill skill = skillsById.get(skillNodeId);
        if (skill == null) return false;
        return skill.cast(caster, targetUuid);
    }

    public void tickAll(MinecraftServer server) {
        ensureInitialized();
        PvpCombatUtil.tickServer(server);
        for (SkillModule module : modules) {
            module.onServerTick(server);
        }
    }

    public void onLivingHurt(LivingHurtEvent event) {
        ensureInitialized();
        for (SkillModule module : modules) {
            module.onLivingHurt(event);
        }
    }

    public void onLivingDamage(LivingDamageEvent event) {
        ensureInitialized();
        for (SkillModule module : modules) {
            module.onLivingDamage(event);
        }
    }

    public void onLivingDeath(LivingDeathEvent event) {
        ensureInitialized();
        for (SkillModule module : modules) {
            module.onLivingDeath(event);
        }
    }

    public void clearPlayerStates(ServerPlayer player) {
        ensureInitialized();
        PvpCombatUtil.clearPlayerSharedStates(player);
        for (SkillModule module : modules) {
            module.clearPlayerState(player);
        }
    }
}
