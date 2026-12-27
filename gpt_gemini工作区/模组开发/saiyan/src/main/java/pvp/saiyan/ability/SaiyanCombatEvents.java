package pvp.saiyan.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.saiyan.AllyCheck;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanMod;

/**
 * 赛亚人战斗事件管线：
 *  - 拦截变身期间左键攻击改为赛亚人三连击（禁止携带外置武器叠加伤害）
 *  - 形态与界王拳减伤（总上限 35%）及进阶起始保护 10 tick
 *  - 仅按服务端真实扣血结算受击/命中/击杀怒气，严格屏蔽自伤、队友与免疫伤害
 *  - 移动与受击均不影响施法
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID)
public final class SaiyanCombatEvents {
    private SaiyanCombatEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!SaiyanManager.isWeaponLocked(event.getEntity())) return;
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        // 变身期间屏蔽原版/外置武器直伤，改由赛亚人三连击统一结算
        SaiyanPlayerData d = SaiyanManager.getData(sp);
        if (d.isTransformed()) {
            SaiyanManager.tryTriggerCombo(sp, d);
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        // 其他模组可能跳过 AttackEntityEvent，禁止外置武器直接结算伤害。
        if (attacker instanceof ServerPlayer source && SaiyanManager.isWeaponLocked(source)
                && !SaiyanManager.isInternalSkillDamage() && source != victim
                && (event.getSource().getDirectEntity() == source
                    || event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE))) {
            event.setCanceled(true);
            return;
        }

        // 1. 赛亚人受击：进阶起始保护 10t + 形态/界王拳专属减伤（封顶 35%）
        if (victim instanceof ServerPlayer sp) {
            SaiyanPlayerData d = SaiyanManager.getDataIfPresent(sp.getUUID());
            if (d != null && d.isLocked()) {
                long now = sp.level().getGameTime();
                if (d.action == SaiyanAction.TRANSFORM && now < d.ascendProtectEndTick) {
                    event.setCanceled(true);
                    return;
                }
                if (d.isTransformed()) {
                    double dr = SaiyanManager.currentDamageReduction(sp);
                    if (dr > 0.001D) {
                        event.setAmount((float) (event.getAmount() * (1.0D - dr)));
                    }
                }
            }
        }

    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDamage(LivingDamageEvent event) {
        float actual = event.getAmount();
        if (actual <= 0.0F) return;

        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();

        // 赛亚人受击实际扣血 -> 仅有效敌方攻击才加怒气
        if (victim instanceof ServerPlayer sp) {
            SaiyanPlayerData d = SaiyanManager.getDataIfPresent(sp.getUUID());
            if (d != null && d.isTransformed()) {
                boolean validEnemyAttacker = (attacker instanceof LivingEntity le && !AllyCheck.isFriendly(sp, le));
                if (validEnemyAttacker) {
                    SaiyanManager.onValidCombatDamageTaken(sp, actual);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof ServerPlayer sp && event.getEntity() != sp) {
            SaiyanManager.onValidCombatKill(sp, event.getEntity());
        }
    }
}
