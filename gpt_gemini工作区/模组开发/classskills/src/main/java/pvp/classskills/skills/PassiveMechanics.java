package pvp.classskills.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.core.SkillModule;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 通用机制型小节点与四职业二选一终极基石（Keystone）被动执行模块：
 * - pvp_mech_outcombat_regen：脱战 5s 后每秒回复 1 点生命
 * - pvp_mech_kill_haste：击杀敌方玩家获得 3.5s 移速 +25%
 * - pvp_keystone_warrior_bastion：生命 ≤50% 时额外 +15% 全免伤，每秒回复 1 点生命
 * - pvp_keystone_warrior_rampage：击杀敌方玩家获得 4s 移速 +25% 并缩减 25% 职业技能冷却
 * - pvp_keystone_archer_sniper：距离 ≥18 格命中敌方时伤害额外 +25%
 */
public final class PassiveMechanics implements SkillModule {
    public static final String TAG_OUTCOMBAT_REGEN = "pvp_mech_outcombat_regen";
    public static final String TAG_KILL_HASTE = "pvp_mech_kill_haste";

    public static final String TAG_WARRIOR_BASTION = "pvp_keystone_warrior_bastion";
    public static final String TAG_WARRIOR_RAMPAGE = "pvp_keystone_warrior_rampage";
    public static final String TAG_MAGE_SINGULARITY = "pvp_keystone_mage_singularity";
    public static final String TAG_MAGE_ASTRAL = "pvp_keystone_mage_astral";
    public static final String TAG_ARCHER_SNIPER = "pvp_keystone_archer_sniper";
    public static final String TAG_ARCHER_SKIRMISHER = "pvp_keystone_archer_skirmisher";
    public static final String TAG_SUPPORT_SANCTUARY = "pvp_keystone_support_sanctuary";
    public static final String TAG_SUPPORT_COMMANDER = "pvp_keystone_support_commander";

    private static final UUID KILL_HASTE_UUID = UUID.fromString("d440c0de-4444-4000-8000-000000000401");
    private static final int OUTCOMBAT_DELAY_TICKS = 100; // 5s

    private static final Map<UUID, Long> LAST_COMBAT_TICK = new HashMap<>();

    @Override
    public void registerSkills(ClassSkillRegistry registry) {
        // 纯被动与基石机制模块，不注册主动槽位技能
    }

    @Override
    public void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        long now = PvpCombatUtil.overworldTime(server);

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            float hp = sp.getHealth();
            float maxHp = sp.getMaxHealth();
            if (hp >= maxHp) continue;

            // 1. 脱战快速回血（连续 5s 未受伤害且未攻击敌方）
            if (sp.getTags().contains(TAG_OUTCOMBAT_REGEN)) {
                long last = LAST_COMBAT_TICK.getOrDefault(sp.getUUID(), 0L);
                if (now - last >= OUTCOMBAT_DELAY_TICKS) {
                    sp.heal(1.0f);
                }
            }

            // 2. 战士基石·不屈壁垒：生命 ≤50% 时每秒回复 1 点生命
            if (sp.getTags().contains(TAG_WARRIOR_BASTION) && maxHp > 0 && (hp / maxHp) <= 0.50f) {
                sp.heal(1.0f);
            }
        }
    }

    @Override
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim.getServer() == null) return;

        long now = PvpCombatUtil.overworldTime(victim.getServer());
        Entity attacker = event.getSource().getEntity();

        if (victim instanceof ServerPlayer vp) {
            LAST_COMBAT_TICK.put(vp.getUUID(), now);

            // 战士基石·不屈壁垒：生命 ≤50% 时额外 +15% 全免伤
            if (!event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                && vp.getTags().contains(TAG_WARRIOR_BASTION)
                && vp.getMaxHealth() > 0
                && (vp.getHealth() / vp.getMaxHealth()) <= 0.50f) {
                event.setAmount(event.getAmount() * 0.85f);
            }
        }

        if (attacker instanceof ServerPlayer ap && !PvpCombatUtil.areAllies(ap, victim)) {
            LAST_COMBAT_TICK.put(ap.getUUID(), now);

            // 弓箭手基石·远距狙神：距离 ≥18 格命中敌方伤害额外 +25%
            if (ap.getTags().contains(TAG_ARCHER_SNIPER) && ap.distanceToSqr(victim) >= 18.0 * 18.0) {
                event.setAmount(event.getAmount() * 1.25f);
            }
        }
    }

    @Override
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim.getServer() == null) return;
        if (!(victim instanceof ServerPlayer)) return;
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer sp) || !sp.isAlive() || PvpCombatUtil.areAllies(sp, victim)) return;

        // 战士基石·狂怒破阵：击杀加速 4s +25% 并缩减 25% 职业技能冷却
        if (sp.getTags().contains(TAG_WARRIOR_RAMPAGE)) {
            PvpCombatUtil.grantTempSpeed(sp, KILL_HASTE_UUID, "pvp_keystone_rampage_haste", 0.25, 80);
            ClassSkillsMod.reduceOtherCooldowns(sp, "", 0.25f);
            sp.displayClientMessage(Component.literal("§c【狂怒破阵】击杀触发：移速+25%（4s）且技能冷却-25%！"), true);
            return;
        }

        // 通用机制·击杀短加速：3.5s 移速 +25%
        if (sp.getTags().contains(TAG_KILL_HASTE)) {
            PvpCombatUtil.grantTempSpeed(sp, KILL_HASTE_UUID, "pvp_mech_kill_haste", 0.25, 70);
            sp.displayClientMessage(Component.literal("§e【追猎加速】击杀触发：移速+25%（3.5s）！"), true);
        }
    }

    @Override
    public void clearPlayerState(ServerPlayer player) {
        if (player != null) {
            LAST_COMBAT_TICK.remove(player.getUUID());
        }
    }
}
