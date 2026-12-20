package pvp.classskills.skills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import pvp.classskills.ActiveSkillSpec;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.core.SimpleClassSkill;
import pvp.classskills.core.SkillModule;

import java.util.*;

/**
 * 战士职业主动技能模块（4 选 3）：
 * 1. 铁壁霸体 (warrior_active_1) — 霸体免击退 + 减伤 35% + 受击回血
 * 2. 震岳裂波 (warrior_active_2) — 6.5m 震荡波浮空 + 削减敌方 50% 护盾
 * 3. 破阵冲撞 (warrior_active_3) — 直线突进聚怪 + 终点定身
 * 4. 血怒处决 (warrior_active_4) — 武器增伤 + 残血斩杀 + 击杀回血刷冷却
 */
public final class WarriorSkills implements SkillModule {
    // =========================================================================
    // ★ 战士技能调参常量区 ★
    // =========================================================================
    // 一技能：铁壁霸体
    public static final int IRON_WILL_COOLDOWN_TICKS = 360;         // 18s
    public static final int IRON_WILL_DURATION_TICKS = 100;         // 5s
    public static final float IRON_WILL_DAMAGE_REDUCTION = 0.35f;   // 减伤 35%
    public static final float IRON_WILL_HEAL_ON_HIT = 1.5f;         // 每次受击回血 1.5
    public static final int IRON_WILL_HEAL_ICD_TICKS = 10;          // 0.5s 触发间隔

    // 二技能：震岳裂波
    public static final int EARTHSHATTER_COOLDOWN_TICKS = 320;      // 16s
    public static final double EARTHSHATTER_RADIUS = 6.5;
    public static final float EARTHSHATTER_DAMAGE = 10.0f;
    public static final double EARTHSHATTER_LAUNCH_Y = 0.62;
    public static final int EARTHSHATTER_DEBUFF_TICKS = 30;         // 1.5s
    public static final float EARTHSHATTER_SHIELD_SHATTER = 0.50f;  // 削减 50% Absorption

    // 三技能：破阵冲撞
    public static final int CHARGE_COOLDOWN_TICKS = 280;            // 14s
    public static final int CHARGE_DURATION_TICKS = 10;             // 0.5s 高速突进（约 9 格）
    public static final double CHARGE_STEP_SPEED = 0.92;
    public static final float CHARGE_DAMAGE = 8.0f;
    public static final float CHARGE_DAMAGE_REDUCTION = 0.25f;      // 冲锋期间减伤 25%
    public static final double CHARGE_HIT_RADIUS = 2.2;
    public static final double CHARGE_END_ROOT_RADIUS = 3.2;
    public static final int CHARGE_ROOT_TICKS = 24;                 // 1.2s 定身

    // 四技能：血怒处决
    public static final int BLOOD_EXECUTE_COOLDOWN_TICKS = 480;     // 24s
    public static final int BLOOD_EXECUTE_DURATION_TICKS = 120;     // 6s
    public static final int BLOOD_EXECUTE_WEAPON_BONUS_PCT = 25;    // 武器全伤 +25%
    public static final float BLOOD_EXECUTE_HP_THRESHOLD = 0.45f;   // ≤45% 血量触发斩杀
    public static final float BLOOD_EXECUTE_BONUS_MULT = 1.35f;     // 额外 +35% 斩杀伤
    public static final float BLOOD_EXECUTE_KILL_HEAL_RATIO = 0.30f;// 击杀回 30% 最大生命
    public static final float BLOOD_EXECUTE_KILL_CDR_RATIO = 0.50f; // 击杀刷新 50% 其他冷却

    // VFX ID 常量
    public static final String VFX_IRON_WILL = "warrior_iron_will";
    public static final String VFX_EARTHSHATTER = "warrior_earthshatter";
    public static final String VFX_CHARGE = "warrior_charge";
    public static final String VFX_BLOOD_EXECUTE = "warrior_blood_execute";

    private static final UUID IRON_WILL_KB_UUID = UUID.fromString("a110c0de-1111-4000-8000-000000000101");
    private static final UUID CHARGE_KB_UUID = UUID.fromString("a110c0de-1111-4000-8000-000000000102");

    private static final class IronWillState {
        long expireTick;
        long nextHealTick;
        IronWillState(long expireTick) { this.expireTick = expireTick; }
    }

    private static final class ChargeState {
        final Vec3 dir;
        final long endTick;
        final Set<UUID> hitTargets = new HashSet<>();
        ChargeState(Vec3 dir, long endTick) {
            this.dir = dir;
            this.endTick = endTick;
        }
    }

    private record BloodExecuteState(long expireTick) {}

    private static final Map<UUID, IronWillState> ACTIVE_IRON_WILL = new HashMap<>();
    private static final Map<UUID, ChargeState> ACTIVE_CHARGES = new HashMap<>();
    private static final Map<UUID, BloodExecuteState> ACTIVE_BLOOD_EXECUTE = new HashMap<>();

    @Override
    public void registerSkills(ClassSkillRegistry registry) {
        registry.registerSkill(new SimpleClassSkill(
            "warrior_active_1", "warrior", "pvp_active_skill_warrior_1",
            "铁壁霸体", "classskills:textures/gui/skills/warrior_active_1.png", IRON_WILL_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_IRON_WILL,
            ParticleTypes.END_ROD, SoundEvents.TOTEM_USE,
            (caster, target) -> castIronWill(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "warrior_active_2", "warrior", "pvp_active_skill_warrior_2",
            "震岳裂波", "classskills:textures/gui/skills/warrior_active_2.png", EARTHSHATTER_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_EARTHSHATTER,
            ParticleTypes.EXPLOSION, SoundEvents.GENERIC_EXPLODE,
            (caster, target) -> castEarthshatter(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "warrior_active_3", "warrior", "pvp_active_skill_warrior_3",
            "破阵冲撞", "classskills:textures/gui/skills/warrior_active_3.png", CHARGE_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_CHARGE,
            ParticleTypes.SWEEP_ATTACK, SoundEvents.RAVAGER_ROAR,
            (caster, target) -> castCharge(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "warrior_active_4", "warrior", "pvp_active_skill_warrior_4",
            "血怒处决", "classskills:textures/gui/skills/warrior_active_4.png", BLOOD_EXECUTE_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_BLOOD_EXECUTE,
            ParticleTypes.CRIMSON_SPORE, SoundEvents.WITHER_SPAWN,
            (caster, target) -> castBloodExecute(caster)
        ));
    }

    // -------------------------------------------------------------------------
    // 一技能：铁壁霸体
    // -------------------------------------------------------------------------
    private boolean castIronWill(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        long expire = PvpCombatUtil.overworldTime(caster.server) + IRON_WILL_DURATION_TICKS;
        ACTIVE_IRON_WILL.put(caster.getUUID(), new IronWillState(expire));

        PvpCombatUtil.applyTransientAttribute(
            caster, Attributes.KNOCKBACK_RESISTANCE, IRON_WILL_KB_UUID,
            "pvp_warrior_iron_will_kb", 1.0, AttributeModifier.Operation.ADDITION
        );

        level.playSound(null, caster.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.85f, 0.85f);
        level.playSound(null, caster.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 0.9f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_IRON_WILL,
            caster.getX(), caster.getY(), caster.getZ(),
            caster.getX(), caster.getY(), caster.getZ(),
            1.8f, IRON_WILL_DURATION_TICKS,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal("§6【铁壁霸体】激活 5s：免疫击退 · 减伤 35% · 受击回血！"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 二技能：震岳裂波
    // -------------------------------------------------------------------------
    private boolean castEarthshatter(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        double cx = caster.getX(), cy = caster.getY(), cz = caster.getZ();

        AABB box = new AABB(cx - EARTHSHATTER_RADIUS, cy - 2.5, cz - EARTHSHATTER_RADIUS,
            cx + EARTHSHATTER_RADIUS, cy + 4.0, cz + EARTHSHATTER_RADIUS);
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, box, e ->
            PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(cx, cy, cz) <= EARTHSHATTER_RADIUS * EARTHSHATTER_RADIUS
        );

        int[] hitIds = new int[enemies.size()];
        int shatteredCount = 0;
        for (int i = 0; i < enemies.size(); i++) {
            LivingEntity enemy = enemies.get(i);
            hitIds[i] = enemy.getId();

            // 破盾：削减敌方当前 50% Absorption
            float shield = enemy.getAbsorptionAmount();
            if (shield > 0.1f) {
                enemy.setAbsorptionAmount(shield * (1.0f - EARTHSHATTER_SHIELD_SHATTER));
                shatteredCount++;
            }

            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), EARTHSHATTER_DAMAGE, "weapons");

            Vec3 push = enemy.position().subtract(caster.position());
            Vec3 horiz = new Vec3(push.x, 0.0, push.z);
            horiz = horiz.lengthSqr() > 1e-4 ? horiz.normalize().scale(0.45) : Vec3.ZERO;
            enemy.setDeltaMovement(horiz.x, EARTHSHATTER_LAUNCH_Y, horiz.z);
            enemy.hurtMarked = true;

            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, EARTHSHATTER_DEBUFF_TICKS, 1, false, true, true));
            enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, EARTHSHATTER_DEBUFF_TICKS, 0, false, true, true));
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.9f, 0.85f);
        level.playSound(null, caster.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.0f, 0.75f);

        PvpCombatUtil.broadcastVfx(level, cx, cy, cz, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_EARTHSHATTER,
            cx, cy, cz, cx, cy, cz,
            (float) EARTHSHATTER_RADIUS, 35,
            caster.getId(), caster.getId(), hitIds
        ));

        String shatterTip = shatteredCount > 0 ? ("，震碎 " + shatteredCount + " 名目标护盾！") : "";
        caster.displayClientMessage(Component.literal(
            String.format("§6【震岳裂波】震飞 %d 名敌人%s", enemies.size(), shatterTip)
        ), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 三技能：破阵冲撞
    // -------------------------------------------------------------------------
    private boolean castCharge(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 look = caster.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0.0, look.z);
        if (dir.lengthSqr() < 1e-4) {
            dir = Vec3.directionFromRotation(0f, caster.getYRot());
        }
        dir = dir.normalize();

        long endTick = PvpCombatUtil.overworldTime(caster.server) + CHARGE_DURATION_TICKS;
        ACTIVE_CHARGES.put(caster.getUUID(), new ChargeState(dir, endTick));

        PvpCombatUtil.applyTransientAttribute(
            caster, Attributes.KNOCKBACK_RESISTANCE, CHARGE_KB_UUID,
            "pvp_warrior_charge_kb", 1.0, AttributeModifier.Operation.ADDITION
        );

        Vec3 endEstimate = caster.position().add(dir.scale(CHARGE_STEP_SPEED * CHARGE_DURATION_TICKS));
        level.playSound(null, caster.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.75f, 1.25f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_CHARGE,
            caster.getX(), caster.getY(), caster.getZ(),
            endEstimate.x, endEstimate.y, endEstimate.z,
            (float) CHARGE_END_ROOT_RADIUS, CHARGE_DURATION_TICKS + CHARGE_ROOT_TICKS,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal("§e【破阵冲撞】全速突进破阵！"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 四技能：血怒处决
    // -------------------------------------------------------------------------
    private boolean castBloodExecute(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        long expire = PvpCombatUtil.overworldTime(caster.server) + BLOOD_EXECUTE_DURATION_TICKS;
        ACTIVE_BLOOD_EXECUTE.put(caster.getUUID(), new BloodExecuteState(expire));

        PvpCombatUtil.applyTempClassWeaponBonus(caster, "weapons", BLOOD_EXECUTE_WEAPON_BONUS_PCT, BLOOD_EXECUTE_DURATION_TICKS);

        level.playSound(null, caster.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.85f, 0.75f);
        level.playSound(null, caster.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 0.85f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_BLOOD_EXECUTE,
            caster.getX(), caster.getY(), caster.getZ(),
            caster.getX(), caster.getY(), caster.getZ(),
            2.4f, BLOOD_EXECUTE_DURATION_TICKS,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal("§c【血怒处决】激活 6s：武器伤害+25% · 残血斩杀+35% · 击杀回血刷冷却！"), true);
        return true;
    }

    // =========================================================================
    // Tick 与战斗事件钩子
    // =========================================================================
    @Override
    public void onServerTick(MinecraftServer server) {
        long now = PvpCombatUtil.overworldTime(server);

        // 1. 铁壁霸体到期清理
        if (!ACTIVE_IRON_WILL.isEmpty()) {
            Iterator<Map.Entry<UUID, IronWillState>> it = ACTIVE_IRON_WILL.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, IronWillState> en = it.next();
                if (now >= en.getValue().expireTick) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        PvpCombatUtil.removeAttributeModifier(p, Attributes.KNOCKBACK_RESISTANCE, IRON_WILL_KB_UUID);
                        p.displayClientMessage(Component.literal("§7【铁壁霸体】状态结束。"), true);
                    }
                    it.remove();
                }
            }
        }

        // 2. 血怒处决到期清理
        if (!ACTIVE_BLOOD_EXECUTE.isEmpty()) {
            Iterator<Map.Entry<UUID, BloodExecuteState>> it = ACTIVE_BLOOD_EXECUTE.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, BloodExecuteState> en = it.next();
                if (now >= en.getValue().expireTick()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        PvpCombatUtil.clearTempClassWeaponBonus(p, "weapons");
                        p.displayClientMessage(Component.literal("§7【血怒处决】状态结束。"), true);
                    }
                    it.remove();
                }
            }
        }

        // 3. 破阵冲撞逐 Tick 推演与终点定身
        if (!ACTIVE_CHARGES.isEmpty()) {
            Iterator<Map.Entry<UUID, ChargeState>> it = ACTIVE_CHARGES.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, ChargeState> en = it.next();
                ServerPlayer caster = server.getPlayerList().getPlayer(en.getKey());
                ChargeState st = en.getValue();
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }

                ServerLevel level = caster.serverLevel();
                caster.fallDistance = 0f;
                caster.setDeltaMovement(st.dir.x * CHARGE_STEP_SPEED, Math.max(-0.12, Math.min(0.15, caster.getDeltaMovement().y)), st.dir.z * CHARGE_STEP_SPEED);
                caster.hurtMarked = true;

                // 路径碰撞伤害 + 向前拖拽聚怪
                AABB hitBox = caster.getBoundingBox().inflate(CHARGE_HIT_RADIUS, 1.0, CHARGE_HIT_RADIUS);
                List<LivingEntity> pathEnemies = level.getEntitiesOfClass(LivingEntity.class, hitBox, e -> PvpCombatUtil.isValidEnemy(caster, e));
                Vec3 dragPoint = caster.position().add(st.dir.scale(1.35));
                for (LivingEntity enemy : pathEnemies) {
                    if (st.hitTargets.add(enemy.getUUID())) {
                        PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), CHARGE_DAMAGE, "weapons");
                    }
                    Vec3 pull = dragPoint.subtract(enemy.position()).scale(0.55);
                    enemy.setDeltaMovement(pull.x, Math.max(0.05, pull.y), pull.z);
                    enemy.hurtMarked = true;
                }

                // 撞墙或到期结束冲锋：终点聚拢定身
                if (now >= st.endTick || caster.horizontalCollision) {
                    PvpCombatUtil.removeAttributeModifier(caster, Attributes.KNOCKBACK_RESISTANCE, CHARGE_KB_UUID);
                    caster.setDeltaMovement(Vec3.ZERO);
                    caster.hurtMarked = true;

                    AABB endBox = caster.getBoundingBox().inflate(CHARGE_END_ROOT_RADIUS, 1.5, CHARGE_END_ROOT_RADIUS);
                    List<LivingEntity> endEnemies = level.getEntitiesOfClass(LivingEntity.class, endBox, e -> PvpCombatUtil.isValidEnemy(caster, e));
                    for (LivingEntity enemy : endEnemies) {
                        if (st.hitTargets.add(enemy.getUUID())) {
                            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), CHARGE_DAMAGE, "weapons");
                        }
                        PvpCombatUtil.applyRoot(enemy, server, CHARGE_ROOT_TICKS);
                        if (enemy instanceof ServerPlayer ep) {
                            ep.displayClientMessage(Component.literal("§c你被【破阵冲撞】震慑定身 1.2 秒！"), true);
                        }
                    }
                    level.playSound(null, caster.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 0.7f);
                    it.remove();
                }
            }
        }
    }

    @Override
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim.getServer() == null) return;
        long now = PvpCombatUtil.overworldTime(victim.getServer());

        // 1. 铁壁霸体 / 破阵冲撞减伤
        if (victim instanceof ServerPlayer sp && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) {
            IronWillState iw = ACTIVE_IRON_WILL.get(sp.getUUID());
            if (iw != null && now < iw.expireTick) {
                event.setAmount(event.getAmount() * (1.0f - IRON_WILL_DAMAGE_REDUCTION));
            } else if (ACTIVE_CHARGES.containsKey(sp.getUUID())) {
                event.setAmount(event.getAmount() * (1.0f - CHARGE_DAMAGE_REDUCTION));
            }
        }

        // 2. 血怒处决：对残血敌方额外 +35% 斩杀伤
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof ServerPlayer sp && !PvpCombatUtil.areAllies(sp, victim)) {
            BloodExecuteState be = ACTIVE_BLOOD_EXECUTE.get(sp.getUUID());
            if (be != null && now < be.expireTick()) {
                float ratio = victim.getMaxHealth() > 0 ? victim.getHealth() / victim.getMaxHealth() : 1.0f;
                if (ratio <= BLOOD_EXECUTE_HP_THRESHOLD) {
                    event.setAmount(event.getAmount() * BLOOD_EXECUTE_BONUS_MULT);
                }
            }
        }
    }

    @Override
    public void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide() || sp.getServer() == null) return;

        // 铁壁霸体受击回血（0.5s 内置间隔）
        IronWillState iw = ACTIVE_IRON_WILL.get(sp.getUUID());
        if (iw == null) return;
        long now = PvpCombatUtil.overworldTime(sp.getServer());
        Entity attacker = event.getSource().getEntity();
        if (now < iw.expireTick && now >= iw.nextHealTick && attacker instanceof LivingEntity && !PvpCombatUtil.areAllies(sp, attacker)) {
            iw.nextHealTick = now + IRON_WILL_HEAL_ICD_TICKS;
            sp.heal(IRON_WILL_HEAL_ON_HIT);
        }
    }

    @Override
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim.getServer() == null) return;
        if (!(victim instanceof ServerPlayer)) return;
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer sp) || PvpCombatUtil.areAllies(sp, victim)) return;

        long now = PvpCombatUtil.overworldTime(victim.getServer());
        BloodExecuteState be = ACTIVE_BLOOD_EXECUTE.get(sp.getUUID());
        if (be != null && now < be.expireTick() && sp.isAlive()) {
            float heal = sp.getMaxHealth() * BLOOD_EXECUTE_KILL_HEAL_RATIO;
            sp.heal(heal);
            ClassSkillsMod.reduceOtherCooldowns(sp, "warrior_active_4", BLOOD_EXECUTE_KILL_CDR_RATIO);
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85f, 1.3f);
            sp.displayClientMessage(Component.literal(
                String.format("§c【血怒处决】击杀收割！回复 %.1f 生命并刷新 50%% 技能冷却！", heal)
            ), true);
        }
    }

    @Override
    public void clearPlayerState(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        ACTIVE_IRON_WILL.remove(id);
        ACTIVE_CHARGES.remove(id);
        ACTIVE_BLOOD_EXECUTE.remove(id);
        PvpCombatUtil.removeAttributeModifier(player, Attributes.KNOCKBACK_RESISTANCE, IRON_WILL_KB_UUID);
        PvpCombatUtil.removeAttributeModifier(player, Attributes.KNOCKBACK_RESISTANCE, CHARGE_KB_UUID);
    }
}
