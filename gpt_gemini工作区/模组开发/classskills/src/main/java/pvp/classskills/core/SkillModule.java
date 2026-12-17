package pvp.classskills.core;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 职业技能模块生命周期接口。
 * 每个职业（战士/法师/弓箭手/辅助）独立维护自己的技能注册、Tick 状态、受击/击杀回调与状态清理，
 * 后续更换或扩展任意技能时只需修改对应职业模块文件。
 */
public interface SkillModule {
    /** 向全局注册表注册该职业的全部主动技能 */
    void registerSkills(ClassSkillRegistry registry);

    /** 每服务端 Tick 末尾维护（持续区域、投射物、冲锋、限时 Buff 等） */
    default void onServerTick(MinecraftServer server) {}

    /** 伤害计算前钩子（霸体减伤、斩杀增伤、猎鹰易伤等） */
    default void onLivingHurt(LivingHurtEvent event) {}

    /** 实际扣血后钩子（受击回血、破盾检测等） */
    default void onLivingDamage(LivingDamageEvent event) {}

    /** 击杀/死亡钩子（如血怒处决击杀刷新冷却与回血） */
    default void onLivingDeath(LivingDeathEvent event) {}

    /** 玩家死亡、重生、下线、/resetskills 时清理该玩家的所有职业状态与属性修饰符 */
    default void clearPlayerState(ServerPlayer player) {}
}
