package pvp.zulantitan.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.entity.ZulanAnimationState.AdaptiveArmorTracker;
import pvp.zulantitan.entity.ZulanAnimationState.BodyClip;
import pvp.zulantitan.entity.ZulanAnimationState.CoreMaterial;
import pvp.zulantitan.entity.ZulanAnimationState.DamageCategory;
import pvp.zulantitan.entity.ZulanAnimationState.FormPhase;
import pvp.zulantitan.network.ZulanNetwork;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 祖蓝泰坦 · 断线守卫（六格高速重装机甲中立 Boss）。
 *
 * 核心行为契约：
 * - 默认沉眠（DORMANT），中立不主动攻击经过的玩家；
 * - 玩家攻击本体或浮游单元后进入敌对状态（WAKE_ALERT -> 追击与技能循环）；
 * - 服务端权威控制三通道动画（body / form / passive）、五主动技能、30% HP 协议失控过载/宕机露核、自适应装甲被动与 4 枚独立浮游单元；
 * - 客户端通过 SynchedEntityData 完整快照自动对齐晚进视距与重连状态。
 */
public class ZulanTitanEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_BODY_CLIP =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_SEQ =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_ELAPSED =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BODY_SPEED =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Integer> DATA_FORM_PHASE =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FORM_SEQ =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FORM_ELAPSED =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> DATA_PASSIVE_SEQ =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PASSIVE_ELAPSED =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> DATA_HOSTILE =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BASIC_MELEE =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_BEAM_BASE_YAW =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(
        Component.translatable("bossbar.zulan_titan.normal"),
        BossEvent.BossBarColor.BLUE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    // 服务端状态
    private Vec3 homePos = null;
    private final Map<UUID, Double> aggroTable = new HashMap<>();
    private final AdaptiveArmorTracker adaptiveArmor = new AdaptiveArmorTracker();
    private final UUID[] satelliteSlots = new UUID[4];
    private final Set<UUID> skillHitSet = new HashSet<>();
    private final Map<UUID, Long> beamHitCooldowns = new HashMap<>();

    private boolean overloadPhaseLocked = false;
    private int noTargetTicks = 0;
    private int globalSkillLockTicks = 0;
    private int meleeCooldown = 0;
    private int cdChargeDash = 40;
    private int cdGroundPunch = 20;
    private int cdLightSweep = 70;
    private int cdGravityPull = 100;
    private int cdDeployOrbs = 60;
    private int adaptivePlateCooldown = 0;
    private int hitReactCooldown = 0;
    private int customDeathTicks = 0;
    private boolean deathCleanupDone = false;

    // 当前技能运行时数据
    private Vec3 dashDirection = Vec3.ZERO;
    private Vec3 punchImpactPos = Vec3.ZERO;
    private float lockedSkillYaw = 0.0F;
    private int footstepTicker = 0;

    // 客户端动画去重追踪（仅在客户端使用）
    private int clientLastBodySeq = -1;
    private int clientLastFormSeq = -1;
    private int clientLastPassiveSeq = -1;

    // 客户端实时骨骼挂点缓存（由 ZulanTitanRenderer 每帧从真实 GeckoLib 骨骼矩阵更新）
    public Vec3 clientLensWorldPos = null;
    public Vec3 clientLensWorldForward = null;
    public Vec3 clientPalmLWorldPos = null;
    public Vec3 clientPalmRWorldPos = null;

    public ZulanTitanEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
        this.bossBar.setVisible(false);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 1500.0D)
            .add(Attributes.ARMOR, 12.0D)
            .add(Attributes.ARMOR_TOUGHNESS, 6.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.92D)
            .add(Attributes.MOVEMENT_SPEED, 0.28D)
            .add(Attributes.ATTACK_DAMAGE, 11.0D)
            .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    private void applyConfiguredAttributes() {
        setAttr(Attributes.MAX_HEALTH, ZulanConfig.MAX_HEALTH.get());
        setAttr(Attributes.ARMOR, ZulanConfig.ARMOR.get());
        setAttr(Attributes.ARMOR_TOUGHNESS, ZulanConfig.ARMOR_TOUGHNESS.get());
        setAttr(Attributes.KNOCKBACK_RESISTANCE, ZulanConfig.KNOCKBACK_RESISTANCE.get());
        setAttr(Attributes.MOVEMENT_SPEED, ZulanConfig.WALK_SPEED.get());
        setAttr(Attributes.ATTACK_DAMAGE, ZulanConfig.MELEE_DAMAGE.get());
        setAttr(Attributes.FOLLOW_RANGE, ZulanConfig.LEASH_RANGE.get());
        if (this.getHealth() > this.getMaxHealth() || this.tickCount == 0) {
            this.setHealth(this.getMaxHealth());
        }
    }

    private void setAttr(net.minecraft.world.entity.ai.attributes.Attribute attr, double val) {
        AttributeInstance inst = this.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_BODY_CLIP, BodyClip.DORMANT.id);
        this.entityData.define(DATA_BODY_SEQ, 0);
        this.entityData.define(DATA_BODY_ELAPSED, 0);
        this.entityData.define(DATA_BODY_SPEED, 1.0F);

        this.entityData.define(DATA_FORM_PHASE, FormPhase.NORMAL.id);
        this.entityData.define(DATA_FORM_SEQ, 0);
        this.entityData.define(DATA_FORM_ELAPSED, 0);

        this.entityData.define(DATA_PASSIVE_SEQ, 0);
        this.entityData.define(DATA_PASSIVE_ELAPSED, 999);

        this.entityData.define(DATA_HOSTILE, false);
        this.entityData.define(DATA_BASIC_MELEE, false);
        this.entityData.define(DATA_BEAM_BASE_YAW, 0.0F);
    }

    @Override
    protected void registerGoals() {
        // 由服务端状态机完全权威驱动，避免原版 Goal 抢占朝向或提前自动索敌
    }

    public BodyClip getBodyClip() {
        return BodyClip.byId(this.entityData.get(DATA_BODY_CLIP));
    }

    public int getBodySeq() {
        return this.entityData.get(DATA_BODY_SEQ);
    }

    public int getBodyElapsed() {
        return this.entityData.get(DATA_BODY_ELAPSED);
    }

    public float getBodySpeed() {
        return this.entityData.get(DATA_BODY_SPEED);
    }

    public FormPhase getFormPhase() {
        return FormPhase.byId(this.entityData.get(DATA_FORM_PHASE));
    }

    public int getFormSeq() {
        return this.entityData.get(DATA_FORM_SEQ);
    }

    public int getFormElapsed() {
        return this.entityData.get(DATA_FORM_ELAPSED);
    }

    public int getPassiveSeq() {
        return this.entityData.get(DATA_PASSIVE_SEQ);
    }

    public int getPassiveElapsed() {
        return this.entityData.get(DATA_PASSIVE_ELAPSED);
    }

    public boolean isHostile() {
        return this.entityData.get(DATA_HOSTILE);
    }

    public boolean isBasicMelee() {
        return this.entityData.get(DATA_BASIC_MELEE);
    }

    public float getBeamBaseYaw() {
        return this.entityData.get(DATA_BEAM_BASE_YAW);
    }

    public CoreMaterial getCoreMaterial(float partialTick) {
        return ZulanAnimationState.resolveCoreMaterial(getFormPhase(), getFormElapsed() + partialTick);
    }

    public void setHomePos(Vec3 pos) {
        this.homePos = pos;
    }

    private void setBodyClip(BodyClip clip, float speed, boolean basicMelee) {
        this.entityData.set(DATA_BODY_CLIP, clip.id);
        this.entityData.set(DATA_BODY_SEQ, getBodySeq() + 1);
        this.entityData.set(DATA_BODY_ELAPSED, 0);
        this.entityData.set(DATA_BODY_SPEED, speed);
        this.entityData.set(DATA_BASIC_MELEE, basicMelee);
        this.skillHitSet.clear();
        this.beamHitCooldowns.clear();
    }

    private void setBodyClipIfDifferent(BodyClip clip, float speed) {
        if (getBodyClip() != clip) {
            setBodyClip(clip, speed, false);
        } else {
            this.entityData.set(DATA_BODY_SPEED, speed);
        }
    }

    private void setFormPhase(FormPhase phase) {
        this.entityData.set(DATA_FORM_PHASE, phase.id);
        this.entityData.set(DATA_FORM_SEQ, getFormSeq() + 1);
        this.entityData.set(DATA_FORM_ELAPSED, 0);
    }

    private void triggerAdaptivePlateVisual() {
        this.entityData.set(DATA_PASSIVE_SEQ, getPassiveSeq() + 1);
        this.entityData.set(DATA_PASSIVE_ELAPSED, 0);
        this.adaptivePlateCooldown = ZulanConfig.ADAPTIVE_PLATE_COOLDOWN_TICKS.get();
        playSfx(ZulanTitanMod.SFX_ADAPTIVE_PLATE.get(), 0.90F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "adaptive_armor_flash", position(), getForward(), 1.0F, 0.25F, 6);
        }
    }

    // ==================== 受击、仇恨建立与自适应装甲 ====================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isDeadOrDying() || this.isInvulnerableTo(source)) {
            return false;
        }
        // 免疫自身与己方浮游单元的误伤
        Entity direct = source.getEntity();
        if (direct == this) return false;
        if (direct instanceof ZulanSatelliteEntity sat && this.uuid.equals(sat.getOwnerUuid())) {
            return false;
        }

        float finalAmount = amount;
        boolean bypassAll = source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL);

        if (!level().isClientSide && !bypassAll) {
            // 1. 宕机露核易伤窗口（奖励玩家抓住过热窗口集火）
            if (getFormPhase().isExposedVulnerable()) {
                finalAmount *= ZulanConfig.EXPOSED_DAMAGE_MULTIPLIER.get().floatValue();
            }

            // 2. 被动「自适应装甲」有限抗性计算
            DamageCategory cat = ZulanAnimationState.classifyDamage(source);
            AdaptiveArmorTracker.Result res = adaptiveArmor.onDamage(
                cat,
                level().getGameTime(),
                ZulanConfig.ADAPTIVE_RESIST_PER_STACK.get(),
                ZulanConfig.ADAPTIVE_MAX_STACKS.get(),
                ZulanConfig.ADAPTIVE_DECAY_TICKS.get()
            );
            finalAmount *= res.damageMultiplier();
            if (res.triggeredFeedback() && adaptivePlateCooldown <= 0) {
                triggerAdaptivePlateVisual();
            }

            // 3. 玩家/生物攻击后立即建立仇恨并唤醒进入敌对状态！
            if (direct instanceof LivingEntity attacker && isValidHostileCandidate(attacker)) {
                registerAggro(attacker, Math.max(5.0, finalAmount));
            }
        }

        boolean hurtOk = super.hurt(source, finalAmount);

        if (hurtOk && !level().isClientSide && !this.isDeadOrDying()) {
            // 仅在普通待机/移动时偶尔触发受击回弹，绝不打断技能或造成永久硬直锁死
            BodyClip clip = getBodyClip();
            if (hitReactCooldown <= 0 && (clip == BodyClip.IDLE || clip == BodyClip.WALK) && finalAmount >= 12.0F) {
                setBodyClip(BodyClip.HIT_REACT, 1.0F, false);
                hitReactCooldown = 60;
            }
            // 检查 30% 血量协议失控初次触发
            checkOverloadTrigger();
        }
        return hurtOk;
    }

    public void onSatelliteDamagedBy(LivingEntity attacker) {
        if (!level().isClientSide && !isDeadOrDying() && isValidHostileCandidate(attacker)) {
            registerAggro(attacker, 12.0);
        }
    }

    private void registerAggro(LivingEntity attacker, double threat) {
        aggroTable.merge(attacker.getUUID(), threat, Double::sum);
        noTargetTicks = 0;
        boolean wasHostile = isHostile();
        this.entityData.set(DATA_HOSTILE, true);
        if (!wasHostile || getBodyClip() == BodyClip.DORMANT) {
            beginWakeAlert(attacker);
        }
        if (getTarget() == null || !isValidHostileCandidate(getTarget())) {
            setTarget(attacker);
        }
    }

    private void beginWakeAlert(@Nullable LivingEntity target) {
        this.entityData.set(DATA_HOSTILE, true);
        this.bossBar.setVisible(true);
        if (target != null) {
            faceTowards(target.position(), 180.0F);
        }
        setBodyClip(BodyClip.WAKE_ALERT, 1.0F, false);
        playSfx(ZulanTitanMod.SFX_WAKE_ALERT.get(), 1.05F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "wake_pulse", position(), getForward(), 1.0F, 0.55F, 12);
        }
    }

    public void forceAwakenAndAggro(@Nullable LivingEntity target) {
        if (level().isClientSide) return;
        this.entityData.set(DATA_HOSTILE, true);
        this.noTargetTicks = 0;
        if (target != null && target.isAlive()) {
            aggroTable.merge(target.getUUID(), 50.0, Double::sum);
            setTarget(target);
        }
        beginWakeAlert(target);
    }

    public void resetToDormant() {
        if (level().isClientSide) return;
        this.aggroTable.clear();
        this.setTarget(null);
        this.entityData.set(DATA_HOSTILE, false);
        this.overloadPhaseLocked = false;
        this.adaptiveArmor.reset();
        this.discardAllSatellites();
        this.setFormPhase(FormPhase.NORMAL);
        this.setBodyClip(BodyClip.DORMANT, 1.0F, false);
        this.setHealth(this.getMaxHealth());
        this.bossBar.setVisible(false);
        this.getNavigation().stop();
        if (homePos != null) {
            this.moveTo(homePos.x, homePos.y, homePos.z, this.getYRot(), 0.0F);
        }
    }

    /**
     * 供 /zulantitan skill 与实机自动化验收调用。
     */
    public boolean debugTriggerSkill(String name, @Nullable LivingEntity target) {
        if (level().isClientSide) return false;
        this.entityData.set(DATA_HOSTILE, true);
        this.bossBar.setVisible(true);
        this.noTargetTicks = 0;
        if (target != null && target.isAlive()) {
            setTarget(target);
            faceTowards(target.position(), 180.0F);
        }
        return switch (name.toLowerCase()) {
            case "wake", "wake_alert" -> { beginWakeAlert(target); yield true; }
            case "charge_dash" -> { startChargeDash(target); yield true; }
            case "ground_punch" -> { startGroundPunch(target); yield true; }
            case "light_sweep" -> { startLightSweep(target); yield true; }
            case "gravity_pull" -> { startGravityPull(target); yield true; }
            case "deploy_orbs" -> { startDeployOrbs(); yield true; }
            case "overload" -> {
                overloadPhaseLocked = true;
                enterOverload();
                yield true;
            }
            case "exposed" -> {
                overloadPhaseLocked = true;
                setFormPhase(FormPhase.OVERLOAD_EXHAUSTED);
                playSfx(ZulanTitanMod.SFX_OVERLOAD_EXHAUSTED.get(), 1.5F, 1.0F);
                yield true;
            }
            case "adaptive" -> {
                triggerAdaptivePlateVisual();
                yield true;
            }
            case "death" -> {
                this.setHealth(0.0F);
                this.die(damageSources().genericKill());
                yield true;
            }
            default -> false;
        };
    }

    // ==================== 服务端主循环 ====================

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            tickClientAmbientParticles();
            return;
        }
        if (homePos == null) {
            homePos = position();
        }
        if (isDeadOrDying()) {
            return;
        }

        // 递增三通道计时器
        int bodyElapsed = getBodyElapsed() + 1;
        this.entityData.set(DATA_BODY_ELAPSED, bodyElapsed);
        int formElapsed = getFormElapsed() + 1;
        this.entityData.set(DATA_FORM_ELAPSED, formElapsed);
        int passiveElapsed = getPassiveElapsed();
        if (passiveElapsed < 40) {
            this.entityData.set(DATA_PASSIVE_ELAPSED, passiveElapsed + 1);
        }

        // 冷却递减
        double cdScale = getFormPhase().isOverloadedCombat() ? ZulanConfig.OVERLOAD_COOLDOWN_MULTIPLIER.get() : 1.0;
        int cdStep = (cdScale < 0.85 && (tickCount % 3 == 0)) ? 2 : 1;
        if (globalSkillLockTicks > 0) globalSkillLockTicks--;
        if (meleeCooldown > 0) meleeCooldown--;
        if (cdChargeDash > 0) cdChargeDash = Math.max(0, cdChargeDash - cdStep);
        if (cdGroundPunch > 0) cdGroundPunch = Math.max(0, cdGroundPunch - cdStep);
        if (cdLightSweep > 0) cdLightSweep = Math.max(0, cdLightSweep - cdStep);
        if (cdGravityPull > 0) cdGravityPull = Math.max(0, cdGravityPull - cdStep);
        if (cdDeployOrbs > 0) cdDeployOrbs = Math.max(0, cdDeployOrbs - cdStep);
        if (adaptivePlateCooldown > 0) adaptivePlateCooldown--;
        if (hitReactCooldown > 0) hitReactCooldown--;

        adaptiveArmor.tickDecay(level().getGameTime(), ZulanConfig.ADAPTIVE_DECAY_TICKS.get());
        pruneSatelliteSlots();
        tickFormPhaseMachine(formElapsed);
        updateBossBar();

        // 处理主动/过渡动作（不可被基础移动打断）
        BodyClip clip = getBodyClip();
        if (clip == BodyClip.WAKE_ALERT) {
            this.getNavigation().stop();
            if (bodyElapsed >= clip.durationTicks) {
                setBodyClip(BodyClip.IDLE, 1.0F, false);
            }
            return;
        }
        if (clip == BodyClip.HIT_REACT) {
            if (bodyElapsed >= clip.durationTicks) {
                setBodyClip(BodyClip.IDLE, 1.0F, false);
            }
            return;
        }
        if (clip == BodyClip.TURN_LEFT || clip == BodyClip.TURN_RIGHT) {
            LivingEntity t = getTarget();
            if (t != null) faceTowards(t.position(), 12.0F);
            if (bodyElapsed >= clip.durationTicks) {
                setBodyClip(BodyClip.IDLE, 1.0F, false);
            }
            return;
        }
        if (clip.isSkill()) {
            tickActiveSkill(clip, bodyElapsed);
            return;
        }

        // 未敌对状态：保持沉眠或返回守卫出生点
        if (!isHostile()) {
            tickNeutralDormant();
            return;
        }

        // 敌对状态：维护仇恨目标
        LivingEntity target = resolvePrimaryTarget();
        if (target == null) {
            noTargetTicks++;
            if (noTargetTicks >= ZulanConfig.DEAGGRO_TIMEOUT_TICKS.get()) {
                exitCombatToHome();
                return;
            }
            setBodyClipIfDifferent(BodyClip.IDLE, 1.0F);
            this.getNavigation().stop();
            return;
        }
        noTargetTicks = 0;
        setTarget(target);

        // 宕机露核阶段前 80 tick：机甲过热散热，降低压制力给予玩家输出窗口
        if (getFormPhase() == FormPhase.OVERLOAD_EXPOSED_HOLD && getFormElapsed() < 80) {
            this.getNavigation().stop();
            faceTowards(target.position(), 4.5F);
            setBodyClipIfDifferent(BodyClip.IDLE, 0.75F);
            return;
        }

        // 决定释放技能或追击
        double dist = this.distanceTo(target);
        if (globalSkillLockTicks <= 0 && trySelectAndCastSkill(target, dist)) {
            return;
        }

        // 追击移动与转向
        tickCombatLocomotion(target, dist);
    }

    private void tickNeutralDormant() {
        this.bossBar.setVisible(false);
        double distHome = homePos != null ? position().distanceTo(homePos) : 0.0;
        if (distHome > 2.5) {
            this.getNavigation().moveTo(homePos.x, homePos.y, homePos.z, 1.0);
            setBodyClipIfDifferent(BodyClip.WALK, 1.0F);
            tickFootsteps(32);
        } else {
            this.getNavigation().stop();
            setBodyClipIfDifferent(BodyClip.DORMANT, 1.0F);
        }
        // 脱战平稳回血
        if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
            heal(ZulanConfig.OUT_OF_COMBAT_HEAL_PER_SECOND.get().floatValue());
        }
    }

    private void exitCombatToHome() {
        this.aggroTable.clear();
        this.setTarget(null);
        this.entityData.set(DATA_HOSTILE, false);
        this.adaptiveArmor.reset();
        this.discardAllSatellites();
        this.noTargetTicks = 0;
        // 若处于过载/露核态，规范切入 OVERLOAD_EXIT -> NORMAL
        FormPhase fp = getFormPhase();
        if (fp == FormPhase.OVERLOAD_EXPOSED_HOLD || fp == FormPhase.OVERLOAD_EXHAUSTED) {
            setFormPhase(FormPhase.OVERLOAD_EXIT);
        } else if (fp != FormPhase.NORMAL && fp != FormPhase.OVERLOAD_EXIT) {
            setFormPhase(FormPhase.OVERLOAD_EXHAUSTED);
        }
    }

    private boolean isValidHostileCandidate(@Nullable LivingEntity e) {
        if (e == null || !e.isAlive() || e == this) return false;
        if (e instanceof ZulanSatelliteEntity sat && this.uuid.equals(sat.getOwnerUuid())) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return e.level() == this.level();
    }

    @Nullable
    private LivingEntity resolvePrimaryTarget() {
        double leash = ZulanConfig.LEASH_RANGE.get();
        double leashSq = leash * leash;
        LivingEntity best = null;
        double bestScore = -1.0;

        Iterator<Map.Entry<UUID, Double>> it = aggroTable.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Double> en = it.next();
            Entity raw = ((ServerLevel) level()).getEntity(en.getKey());
            if (!(raw instanceof LivingEntity le) || !isValidHostileCandidate(le)) {
                it.remove();
                continue;
            }
            if (homePos != null && le.position().distanceToSqr(homePos) > leashSq * 1.44) {
                continue;
            }
            double d = Math.max(1.0, this.distanceTo(le));
            if (d > ZulanConfig.AGGRO_RANGE.get() * 1.3) continue;
            double score = en.getValue() / (0.45 + d * 0.08);
            if (score > bestScore) {
                bestScore = score;
                best = le;
            }
        }
        return best;
    }

    public List<LivingEntity> getHostileTargets(double maxRange) {
        List<LivingEntity> result = new ArrayList<>();
        double rSq = maxRange * maxRange;
        if (!(level() instanceof ServerLevel sl)) return result;
        for (UUID id : aggroTable.keySet()) {
            Entity raw = sl.getEntity(id);
            if (raw instanceof LivingEntity le && isValidHostileCandidate(le) && le.distanceToSqr(this) <= rSq) {
                result.add(le);
            }
        }
        // 同时将正在交战范围内的近身玩家纳入 AoE 判定（保证多人争夺公平）
        if (isHostile()) {
            for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(maxRange))) {
                if (isValidHostileCandidate(p) && !result.contains(p)) {
                    result.add(p);
                }
            }
        }
        result.sort(Comparator.comparingDouble(this::distanceToSqr));
        return result;
    }

    private void tickCombatLocomotion(LivingEntity target, double dist) {
        boolean overloaded = getFormPhase().isOverloadedCombat();
        double speedMult = overloaded ? ZulanConfig.OVERLOAD_SPEED_MULTIPLIER.get() : 1.0;
        boolean shouldRun = dist > 8.0 || overloaded;
        double baseSpeed = shouldRun ? ZulanConfig.RUN_SPEED.get() : ZulanConfig.WALK_SPEED.get();
        setAttr(Attributes.MOVEMENT_SPEED, baseSpeed * speedMult);

        // 检查原地大角度转身动作
        float angleDiff = computeYawDiffTo(target.position());
        if (dist < 7.0 && Math.abs(angleDiff) > 68.0F && getDeltaMovement().horizontalDistanceSqr() < 0.008) {
            this.getNavigation().stop();
            setBodyClip(angleDiff > 0 ? BodyClip.TURN_RIGHT : BodyClip.TURN_LEFT, 1.0F, false);
            return;
        }

        if (dist > 3.6) {
            this.getNavigation().moveTo(target, 1.0);
            faceTowards(target.position(), shouldRun ? 14.0F : 9.0F);
            setBodyClipIfDifferent(shouldRun ? BodyClip.RUN : BodyClip.WALK, (float) speedMult);
            tickFootsteps(shouldRun ? 10 : 16);
        } else {
            this.getNavigation().stop();
            faceTowards(target.position(), 12.0F);
            setBodyClipIfDifferent(BodyClip.IDLE, 1.0F);
        }
    }

    private void tickFootsteps(int intervalTicks) {
        footstepTicker++;
        if (footstepTicker >= intervalTicks) {
            footstepTicker = 0;
            playSfx(ZulanTitanMod.SFX_FOOTSTEP_HEAVY.get(), 0.62F, 0.92F + random.nextFloat() * 0.14F);
            if (level() instanceof ServerLevel sl) {
                ZulanNetwork.sendCameraShake(sl, position(), 0.18F, 4, 15.0F);
            }
        }
    }

    // ==================== 五大主动技能 + 普通近战 ====================

    private boolean trySelectAndCastSkill(LivingEntity target, double dist) {
        // 优先级智能挑选：兼顾距离、节奏、浮游单元数量与多目标压迫
        if (cdDeployOrbs <= 0 && countAliveSatellites() < ZulanConfig.MAX_SATELLITES.get() && dist <= 26.0) {
            startDeployOrbs();
            return true;
        }
        if (cdGravityPull <= 0 && dist >= 4.5 && dist <= ZulanConfig.GRAVITY_PULL_RADIUS.get() - 1.0) {
            startGravityPull(target);
            return true;
        }
        if (cdChargeDash <= 0 && dist >= 7.5 && dist <= 22.0) {
            startChargeDash(target);
            return true;
        }
        if (cdGroundPunch <= 0 && dist <= ZulanConfig.GROUND_PUNCH_RADIUS.get() * 0.85) {
            startGroundPunch(target);
            return true;
        }
        if (cdLightSweep <= 0 && dist >= 5.0 && dist <= ZulanConfig.LIGHT_SWEEP_RANGE.get() - 1.5) {
            startLightSweep(target);
            return true;
        }
        if (meleeCooldown <= 0 && dist <= ZulanConfig.MELEE_REACH.get()) {
            startBasicMelee(target);
            return true;
        }
        return false;
    }

    private void startBasicMelee(@Nullable LivingEntity target) {
        this.getNavigation().stop();
        if (target != null) faceTowards(target.position(), 90.0F);
        meleeCooldown = ZulanConfig.MELEE_COOLDOWN_TICKS.get();
        globalSkillLockTicks = 24;
        // 复用重拳动作加快播放，标记 basicMelee=true，绝不触发震波判定！
        setBodyClip(BodyClip.GROUND_PUNCH, 1.45F, true);
    }

    private void startChargeDash(@Nullable LivingEntity target) {
        this.getNavigation().stop();
        if (target != null) faceTowards(target.position(), 180.0F);
        cdChargeDash = ZulanConfig.CHARGE_DASH_COOLDOWN.get();
        globalSkillLockTicks = 48;
        dashDirection = flatForward();
        setBodyClip(BodyClip.CHARGE_DASH, 1.0F, false);
    }

    private void startGroundPunch(@Nullable LivingEntity target) {
        this.getNavigation().stop();
        if (target != null) faceTowards(target.position(), 120.0F);
        cdGroundPunch = ZulanConfig.GROUND_PUNCH_COOLDOWN.get();
        globalSkillLockTicks = 58;
        setBodyClip(BodyClip.GROUND_PUNCH, 1.0F, false);
    }

    private void startLightSweep(@Nullable LivingEntity target) {
        this.getNavigation().stop();
        if (target != null) faceTowards(target.position(), 180.0F);
        lockedSkillYaw = this.getYRot();
        this.entityData.set(DATA_BEAM_BASE_YAW, lockedSkillYaw);
        cdLightSweep = ZulanConfig.LIGHT_SWEEP_COOLDOWN.get();
        globalSkillLockTicks = 86;
        setBodyClip(BodyClip.LIGHT_SWEEP, 1.0F, false);
    }

    private void startGravityPull(@Nullable LivingEntity target) {
        this.getNavigation().stop();
        if (target != null) faceTowards(target.position(), 120.0F);
        cdGravityPull = ZulanConfig.GRAVITY_PULL_COOLDOWN.get();
        globalSkillLockTicks = 90;
        setBodyClip(BodyClip.GRAVITY_PULL, 1.0F, false);
    }

    private void startDeployOrbs() {
        this.getNavigation().stop();
        cdDeployOrbs = ZulanConfig.DEPLOY_ORBS_COOLDOWN.get();
        globalSkillLockTicks = 68;
        setBodyClip(BodyClip.DEPLOY_ORBS, 1.0F, false);
    }

    private void tickActiveSkill(BodyClip clip, int t) {
        ServerLevel sl = (ServerLevel) level();
        LivingEntity target = getTarget();

        // 普通近战占位分支（不发震波）
        if (clip == BodyClip.GROUND_PUNCH && isBasicMelee()) {
            this.getNavigation().stop();
            if (t <= 14 && target != null) faceTowards(target.position(), 16.0F);
            if (t == 17) {
                Vec3 hitCenter = position().add(flatForward().scale(2.8)).add(0, 1.6, 0);
                float dmg = ZulanConfig.MELEE_DAMAGE.get().floatValue();
                for (LivingEntity e : getHostileTargets(ZulanConfig.MELEE_REACH.get() + 0.8)) {
                    if (e.position().distanceTo(hitCenter) <= 3.4) {
                        e.hurt(damageSources().mobAttack(this), dmg);
                        Vec3 kb = e.position().subtract(position()).normalize().scale(0.95);
                        e.push(kb.x, 0.35, kb.z);
                        e.hurtMarked = true;
                    }
                }
                playSfx(ZulanTitanMod.SFX_FOOTSTEP_HEAVY.get(), 0.95F, 0.78F);
                ZulanNetwork.sendCameraShake(sl, hitCenter, 0.55F, 7, 20.0F);
            }
            if (t >= 34) {
                setBodyClip(BodyClip.IDLE, 1.0F, false);
            }
            return;
        }

        switch (clip) {
            case CHARGE_DASH -> tickChargeDash(sl, target, t);
            case GROUND_PUNCH -> tickGroundPunch(sl, target, t);
            case LIGHT_SWEEP -> tickLightSweep(sl, t);
            case GRAVITY_PULL -> tickGravityPull(sl, target, t);
            case DEPLOY_ORBS -> tickDeployOrbs(sl, t);
            default -> {}
        }

        if (t >= clip.durationTicks) {
            setBodyClip(BodyClip.IDLE, 1.0F, false);
        }
    }

    private void tickChargeDash(ServerLevel sl, @Nullable LivingEntity target, int t) {
        if (t < 8) {
            this.getNavigation().stop();
            if (target != null) faceTowards(target.position(), 20.0F);
            dashDirection = flatForward();
        } else if (t == 8) {
            if (target != null) faceTowards(target.position(), 35.0F);
            dashDirection = flatForward();
            playSfx(ZulanTitanMod.SFX_CHARGE_DASH.get(), 1.05F, 1.0F);
            ZulanNetwork.sendCameraShake(sl, position(), 0.45F, 8, 26.0F);
        } else if (t == 12) {
            // 冲锋正式爆发：Mach 激波锥 + 高强度推进振动
            Vec3 chest = position().add(0, 2.7, 0);
            ZulanNetwork.sendVfxBurst(sl, "charge_dash_burst", chest, dashDirection, 1.15F, 0.95F, 14);
        }

        if (t >= 12 && t <= 23) {
            this.getNavigation().stop();
            double spd = ZulanConfig.CHARGE_DASH_SPEED.get()
                * (getFormPhase().isOverloadedCombat() ? ZulanConfig.OVERLOAD_SPEED_MULTIPLIER.get() : 1.0);
            this.setDeltaMovement(dashDirection.x * spd, this.getDeltaMovement().y, dashDirection.z * spd);
            this.hurtMarked = true;

            // 沿途碰撞判定（单目标去重）
            AABB hitBox = this.getBoundingBox().inflate(1.35, 0.4, 1.35);
            float dmg = ZulanConfig.CHARGE_DASH_DAMAGE.get().floatValue();
            double kb = ZulanConfig.CHARGE_DASH_KNOCKBACK.get();
            for (LivingEntity e : getHostileTargets(8.0)) {
                if (skillHitSet.contains(e.getUUID())) continue;
                if (e.getBoundingBox().intersects(hitBox)) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(damageSources().mobAttack(this), dmg);
                    Vec3 side = e.position().subtract(position());
                    Vec3 push = new Vec3(dashDirection.x * 0.7 + side.x * 0.3, 0.0, dashDirection.z * 0.7 + side.z * 0.3);
                    if (push.lengthSqr() > 1e-4) push = push.normalize();
                    e.setDeltaMovement(push.x * kb, 0.62, push.z * kb);
                    e.hurtMarked = true;
                    ZulanNetwork.sendVfxBurst(sl, "charge_dash_impact", e.position().add(0, 1.2, 0), dashDirection, 1.05F, 1.25F, 12);
                }
            }
            // 撞到障碍墙时提前制动
            if (this.horizontalCollision) {
                this.setDeltaMovement(Vec3.ZERO);
            }
        } else if (t > 23 && t <= 30) {
            Vec3 m = getDeltaMovement();
            this.setDeltaMovement(m.x * 0.65, m.y, m.z * 0.65);
        }
    }

    private void tickGroundPunch(ServerLevel sl, @Nullable LivingEntity target, int t) {
        this.getNavigation().stop();
        if (t <= 16 && target != null) {
            faceTowards(target.position(), 14.0F);
        }
        if (t == 24) {
            // 24 tick 拳触地：落拳直接重击 + 震波爆发 + 超强震屏
            punchImpactPos = position().add(flatForward().scale(2.5));
            playSfx(ZulanTitanMod.SFX_GROUND_PUNCH.get(), 1.15F, 0.96F);
            String waveFx = getFormPhase().isOverloadedCombat() ? "ground_punch_wave_overload" : "ground_punch_wave";
            ZulanNetwork.sendVfxBurst(sl, waveFx, punchImpactPos, flatForward(), 1.15F, 1.50F, 16);

            float directDmg = ZulanConfig.GROUND_PUNCH_DIRECT_DAMAGE.get().floatValue();
            for (LivingEntity e : getHostileTargets(6.0)) {
                if (e.position().distanceTo(punchImpactPos) <= 3.6) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(damageSources().mobAttack(this), directDmg);
                    Vec3 out = e.position().subtract(punchImpactPos);
                    Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0, out.z).normalize() : flatForward();
                    e.setDeltaMovement(dir.x * 1.15, 0.58, dir.z * 1.15);
                    e.hurtMarked = true;
                }
            }
        } else if (t >= 25 && t <= 37) {
            // 25..37 tick 蓝色/红炽环形震波向外扩散，跳跃高度 >= 1.05 格即可躲避！
            double maxR = ZulanConfig.GROUND_PUNCH_RADIUS.get();
            double frac = (t - 24) / 13.0;
            double curR = 2.4 + (maxR - 2.4) * frac;
            double prevR = Math.max(0.0, curR - 1.9);
            double jumpClear = ZulanConfig.GROUND_PUNCH_JUMP_CLEAR_HEIGHT.get();
            float waveDmg = ZulanConfig.GROUND_PUNCH_WAVE_DAMAGE.get().floatValue();

            for (LivingEntity e : getHostileTargets(maxR + 3.0)) {
                if (skillHitSet.contains(e.getUUID())) continue;
                double dx = e.getX() - punchImpactPos.x;
                double dz = e.getZ() - punchImpactPos.z;
                double hDist = Math.sqrt(dx * dx + dz * dz);
                double dy = e.getY() - punchImpactPos.y;
                if (hDist >= prevR && hDist <= curR && dy >= -1.5 && dy < jumpClear) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(damageSources().mobAttack(this), waveDmg);
                    Vec3 dir = hDist > 1e-4 ? new Vec3(dx / hDist, 0, dz / hDist) : flatForward();
                    e.setDeltaMovement(dir.x * 0.95, 0.46, dir.z * 0.95);
                    e.hurtMarked = true;
                }
            }
        }
    }

    private void tickLightSweep(ServerLevel sl, int t) {
        this.getNavigation().stop();
        // 锁定躯干基准航向，不与动画胸核横扫叠加
        this.setYRot(lockedSkillYaw);
        this.yBodyRot = lockedSkillYaw;
        this.yHeadRot = lockedSkillYaw;

        if (t == 6) {
            playSfx(ZulanTitanMod.SFX_LIGHT_SWEEP_CHARGE.get(), 0.95F, 1.0F);
            Vec3 opticPos = computeApproxLensPos();
            ZulanNetwork.sendVfxBurst(sl, "light_sweep_charge", opticPos, flatForward(), 1.05F, 0.35F, 14);
        } else if (t == 22) {
            playSfx(ZulanTitanMod.SFX_LIGHT_SWEEP_BEAM.get(), 1.10F, 1.0F);
            ZulanNetwork.sendCameraShake(sl, position(), 1.05F, 30, 32.0F);
        } else if (t > 22 && t < 53 && t % 2 == 0) {
            // 计算当前横扫光束射线（与客户端 3D 体积激光完全同源）
            float prog = ZulanAnimationState.lightSweepProgress(t);
            double arc = ZulanConfig.LIGHT_SWEEP_ARC_DEGREES.get();
            double sweepOffsetDeg = (prog - 0.5) * arc;
            double yawRad = Math.toRadians(lockedSkillYaw + sweepOffsetDeg);
            Vec3 dir = new Vec3(-Math.sin(yawRad), -0.14, Math.cos(yawRad)).normalize();

            Vec3 origin = computeApproxLensPos();
            double range = ZulanConfig.LIGHT_SWEEP_RANGE.get();
            Vec3 end = origin.add(dir.scale(range));

            // 地形方块可遮挡光束，给玩家明确掩体反制
            HitResult hit = sl.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                end = hit.getLocation();
            }

            float dmg = ZulanConfig.LIGHT_SWEEP_DAMAGE.get().floatValue();
            long now = sl.getGameTime();
            double segLen = origin.distanceTo(end);
            for (LivingEntity e : getHostileTargets(range + 2.0)) {
                Long lastHit = beamHitCooldowns.get(e.getUUID());
                if (lastHit != null && now - lastHit < 8L) continue;
                Vec3 toE = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(origin);
                double proj = toE.dot(dir);
                if (proj < 0.8 || proj > segLen + 0.6) continue;
                Vec3 closest = origin.add(dir.scale(proj));
                if (closest.distanceToSqr(e.position().add(0, e.getBbHeight() * 0.5, 0)) <= 1.75 * 1.75) {
                    beamHitCooldowns.put(e.getUUID(), now);
                    e.hurt(damageSources().indirectMagic(this, this), dmg);
                    e.setSecondsOnFire(2);
                    Vec3 kb = dir.scale(0.75);
                    e.push(kb.x, 0.25, kb.z);
                    e.hurtMarked = true;
                }
            }
        }
    }

    private void tickGravityPull(ServerLevel sl, @Nullable LivingEntity target, int t) {
        this.getNavigation().stop();
        if (t <= 14 && target != null) {
            faceTowards(target.position(), 12.0F);
        }
        if (t == 9) {
            playSfx(ZulanTitanMod.SFX_GRAVITY_PULL.get(), 1.05F, 1.0F);
            ZulanNetwork.sendVfxBurst(sl, "gravity_pull_field", position(), flatForward(), 1.10F, 0.55F, 22);
        }
        if (t >= 10 && t <= 31 && t % 2 == 0) {
            double pullR = ZulanConfig.GRAVITY_PULL_RADIUS.get();
            double strength = ZulanConfig.GRAVITY_PULL_STRENGTH.get();
            Vec3 center = position().add(0, 1.2, 0);
            boolean overloaded = getFormPhase().isOverloadedCombat();

            Vec3 right = flatForward().cross(new Vec3(0, 1, 0)).normalize();
            Vec3 palmL = position().add(0, 3.3, 0).add(right.scale(-2.1)).add(flatForward().scale(1.4));
            Vec3 palmR = position().add(0, 3.3, 0).add(right.scale(2.1)).add(flatForward().scale(1.4));

            int idx = 0;
            for (LivingEntity e : getHostileTargets(pullR)) {
                Vec3 toBoss = center.subtract(e.position());
                double d = toBoss.length();
                if (d > 2.8 && d <= pullR) {
                    Vec3 pull = toBoss.normalize().scale(strength);
                    Vec3 cur = e.getDeltaMovement();
                    // 平滑叠加并钳制速度，给玩家冲刺/位移技能反制窗口
                    double nx = Mth.clamp(cur.x + pull.x, -0.95, 0.95);
                    double ny = Mth.clamp(cur.y + 0.06, -0.5, 0.45);
                    double nz = Mth.clamp(cur.z + pull.z, -0.95, 0.95);
                    e.setDeltaMovement(nx, ny, nz);
                    e.hurtMarked = true;
                    Vec3 palm = (idx++ % 2 == 0) ? palmL : palmR;
                    ZulanNetwork.sendBeamLink(sl, 1, palm, e.position().add(0, 1.0, 0), overloaded, 5);
                }
            }
        }
        if (t == 40) {
            // 40 tick 打击警告脉冲
            ZulanNetwork.sendVfxBurst(sl, "wake_pulse", position(), flatForward(), 1.15F, 0.65F, 8);
        }
        if (t == 51) {
            // 51 tick 重击环爆发 + 强烈震屏
            playSfx(ZulanTitanMod.SFX_GRAVITY_SLAM.get(), 1.15F, 1.0F);
            ZulanNetwork.sendVfxBurst(sl, "gravity_slam_ring", position(), flatForward(), 1.20F, 1.60F, 16);

            double slamR = ZulanConfig.GRAVITY_SLAM_RADIUS.get();
            float dmg = ZulanConfig.GRAVITY_SLAM_DAMAGE.get().floatValue();
            for (LivingEntity e : getHostileTargets(slamR)) {
                e.hurt(damageSources().mobAttack(this), dmg);
                Vec3 out = e.position().subtract(position());
                Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0, out.z).normalize() : flatForward();
                e.setDeltaMovement(dir.x * 1.25, 0.72, dir.z * 1.25);
                e.hurtMarked = true;
            }
        }
    }

    private void tickDeployOrbs(ServerLevel sl, int t) {
        this.getNavigation().stop();
        if (t == 14) {
            playSfx(ZulanTitanMod.SFX_DEPLOY_ORBS.get(), 0.95F, 1.0F);
        }
        int slot = switch (t) {
            case 18 -> 0;
            case 23 -> 1;
            case 28 -> 2;
            case 33 -> 3;
            default -> -1;
        };
        if (slot >= 0 && slot < ZulanConfig.MAX_SATELLITES.get()) {
            spawnSatelliteInSlot(sl, slot);
        }
    }

    private void spawnSatelliteInSlot(ServerLevel sl, int slot) {
        if (slot < 0 || slot >= satelliteSlots.length) return;
        if (satelliteSlots[slot] != null) {
            Entity existing = sl.getEntity(satelliteSlots[slot]);
            if (existing instanceof ZulanSatelliteEntity sat && sat.isAlive()) {
                return;
            }
        }
        Vec3 fwd = flatForward();
        Vec3 right = fwd.cross(new Vec3(0, 1, 0)).normalize();
        double sideSign = (slot % 2 == 0) ? -1.0 : 1.0;
        Vec3 bayPos = position().add(0, 4.4, 0).add(fwd.scale(-1.1)).add(right.scale(sideSign * 1.15));

        ZulanSatelliteEntity sat = ZulanTitanMod.ZULAN_SATELLITE.get().create(sl);
        if (sat == null) return;
        sat.moveTo(bayPos.x, bayPos.y, bayPos.z, this.getYRot(), 0.0F);
        sat.bindToTitan(this.uuid, slot);
        sat.setDeltaMovement(right.scale(sideSign * 0.45).add(0, 0.35, 0).add(fwd.scale(-0.2)));
        sl.addFreshEntity(sat);
        satelliteSlots[slot] = sat.getUUID();

        ZulanNetwork.sendVfxBurst(sl, "orb_launch_flash", bayPos, right.scale(sideSign), 0.95F, 0.30F, 6);
    }

    private void pruneSatelliteSlots() {
        if (!(level() instanceof ServerLevel sl)) return;
        for (int i = 0; i < satelliteSlots.length; i++) {
            UUID id = satelliteSlots[i];
            if (id == null) continue;
            Entity e = sl.getEntity(id);
            if (!(e instanceof ZulanSatelliteEntity sat) || !sat.isAlive()) {
                satelliteSlots[i] = null;
            }
        }
    }

    private int countAliveSatellites() {
        int c = 0;
        for (UUID id : satelliteSlots) {
            if (id != null) c++;
        }
        return c;
    }

    private void discardAllSatellites() {
        if (!(level() instanceof ServerLevel sl)) return;
        for (int i = 0; i < satelliteSlots.length; i++) {
            UUID id = satelliteSlots[i];
            if (id != null) {
                Entity e = sl.getEntity(id);
                if (e != null) e.discard();
                satelliteSlots[i] = null;
            }
        }
    }

    // ==================== 终极技能：协议失控状态链 ====================

    private void checkOverloadTrigger() {
        if (overloadPhaseLocked || !isHostile()) return;
        double ratio = getHealth() / Math.max(1.0, getMaxHealth());
        if (ratio <= ZulanConfig.OVERLOAD_HP_THRESHOLD.get()) {
            overloadPhaseLocked = true;
            enterOverload();
        }
    }

    private void enterOverload() {
        setFormPhase(FormPhase.OVERLOAD_ENTER);
        playSfx(ZulanTitanMod.SFX_OVERLOAD_ENTER.get(), 1.18F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "overload_ignite", position(), flatForward(), 1.25F, 1.65F, 20);
        }
    }

    private void tickFormPhaseMachine(int elapsed) {
        FormPhase phase = getFormPhase();
        switch (phase) {
            case NORMAL -> {}
            case OVERLOAD_ENTER -> {
                if (elapsed >= phase.durationTicks) {
                    setFormPhase(FormPhase.OVERLOAD_LOOP);
                }
            }
            case OVERLOAD_LOOP -> {
                if (elapsed >= ZulanConfig.OVERLOAD_DURATION_TICKS.get() || !isHostile()) {
                    setFormPhase(FormPhase.OVERLOAD_EXHAUSTED);
                    playSfx(ZulanTitanMod.SFX_OVERLOAD_EXHAUSTED.get(), 1.00F, 1.0F);
                    if (level() instanceof ServerLevel sl) {
                        ZulanNetwork.sendCameraShake(sl, position(), 0.50F, 10, 24.0F);
                    }
                }
            }
            case OVERLOAD_EXHAUSTED -> {
                if (elapsed >= phase.durationTicks) {
                    setFormPhase(FormPhase.OVERLOAD_EXPOSED_HOLD);
                }
            }
            case OVERLOAD_EXPOSED_HOLD -> {
                if (!isHostile()) {
                    setFormPhase(FormPhase.OVERLOAD_EXIT);
                } else if (elapsed >= ZulanConfig.EXPOSED_HOLD_DURATION_TICKS.get()) {
                    setFormPhase(FormPhase.OVERLOAD_REIGNITE);
                    playSfx(ZulanTitanMod.SFX_OVERLOAD_ENTER.get(), 1.10F, 1.05F);
                    if (level() instanceof ServerLevel sl) {
                        ZulanNetwork.sendVfxBurst(sl, "overload_ignite", position(), flatForward(), 1.15F, 1.35F, 16);
                    }
                }
            }
            case OVERLOAD_REIGNITE -> {
                if (elapsed >= phase.durationTicks) {
                    setFormPhase(FormPhase.OVERLOAD_LOOP);
                }
            }
            case OVERLOAD_EXIT -> {
                if (elapsed >= phase.durationTicks) {
                    setFormPhase(FormPhase.NORMAL);
                }
            }
        }
    }

    // ==================== 死亡停机倒下（66 tick） ====================

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !deathCleanupDone) {
            deathCleanupDone = true;
            this.aggroTable.clear();
            this.setTarget(null);
            this.getNavigation().stop();
            this.discardAllSatellites();
            this.setBodyClip(BodyClip.DEATH_SHUTDOWN, 1.0F, false);
            this.playSfx(ZulanTitanMod.SFX_DEATH_SHUTDOWN.get(), 1.15F, 1.0F);
            if (level() instanceof ServerLevel sl) {
                ZulanNetwork.sendCameraShake(sl, position(), 0.90F, 14, 32.0F);
            }
        }
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        customDeathTicks++;
        if (!level().isClientSide) {
            this.entityData.set(DATA_BODY_ELAPSED, customDeathTicks);
            if (customDeathTicks == 38 && level() instanceof ServerLevel sl) {
                // 38 tick knee_impact 膝盖砸地冲击波 + 强震
                ZulanNetwork.sendVfxBurst(sl, "death_overload_collapse", position(), flatForward(), 1.15F, 1.35F, 14);
            }
            if (customDeathTicks >= BodyClip.DEATH_SHUTDOWN.durationTicks + 14) {
                this.bossBar.removeAllPlayers();
                this.remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            this.bossBar.removeAllPlayers();
            if (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) {
                discardAllSatellites();
            }
        }
        super.remove(reason);
    }

    // ==================== Boss 血条与客户端环境粒子 ====================

    private void updateBossBar() {
        this.bossBar.setProgress(Mth.clamp(getHealth() / Math.max(1.0F, getMaxHealth()), 0.0F, 1.0F));
        this.bossBar.setVisible(isHostile() && !isDeadOrDying());
        FormPhase fp = getFormPhase();
        if (fp.isOverloadedCombat()) {
            this.bossBar.setColor(BossEvent.BossBarColor.RED);
            this.bossBar.setName(Component.translatable("bossbar.zulan_titan.overload"));
        } else if (fp.isExposedVulnerable()) {
            this.bossBar.setColor(BossEvent.BossBarColor.YELLOW);
            this.bossBar.setName(Component.translatable("bossbar.zulan_titan.exposed"));
        } else {
            this.bossBar.setColor(BossEvent.BossBarColor.BLUE);
            this.bossBar.setName(Component.translatable("bossbar.zulan_titan.normal"));
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    private void tickClientAmbientParticles() {
        if (isDeadOrDying()) return;
        CoreMaterial mat = getCoreMaterial(0.0F);
        if (mat == CoreMaterial.OVERLOAD_RED && tickCount % 2 == 0) {
            DustParticleOptions red = new DustParticleOptions(new Vector3f(1.00F, 0.12F, 0.14F), 1.65F);
            double ox = (random.nextDouble() - 0.5) * 2.8;
            double oz = (random.nextDouble() - 0.5) * 2.8;
            level().addParticle(red, getX() + ox, getY() + 3.2 + random.nextDouble() * 1.6, getZ() + oz, 0, 0.08, 0);
        } else if (mat == CoreMaterial.EXHAUSTED_AMBER && tickCount % 2 == 0) {
            DustParticleOptions amber = new DustParticleOptions(new Vector3f(1.00F, 0.62F, 0.08F), 1.55F);
            double ox = (random.nextDouble() - 0.5) * 2.2;
            double oz = (random.nextDouble() - 0.5) * 2.2;
            level().addParticle(amber, getX() + ox, getY() + 3.6 + random.nextDouble() * 1.0, getZ() + oz, 0, 0.11, 0);
        }
    }

    // ==================== 辅助方法 ====================

    private Vec3 flatForward() {
        double rad = Math.toRadians(this.getYRot());
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    public Vec3 computeApproxLensPos() {
        return position().add(0, 3.85, 0).add(flatForward().scale(1.15));
    }

    private float computeYawDiffTo(Vec3 targetPos) {
        double dx = targetPos.x - getX();
        double dz = targetPos.z - getZ();
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        return Mth.wrapDegrees(targetYaw - this.getYRot());
    }

    private void faceTowards(Vec3 targetPos, float maxStepDeg) {
        float diff = computeYawDiffTo(targetPos);
        float step = Mth.clamp(diff, -maxStepDeg, maxStepDeg);
        this.setYRot(Mth.wrapDegrees(this.getYRot() + step));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
    }

    private void playSfx(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY() + 2.8, this.getZ(), sound, this.getSoundSource(), volume, pitch);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // 严格对齐 combined_culling_bounds.json [-5, -0.25, -5] .. [5, 8.75, 5]，防止 6 格巨型机甲抬手被裁剪
        return new AABB(
            getX() - 5.0, getY() - 0.25, getZ() - 5.0,
            getX() + 5.0, getY() + 8.75, getZ() + 5.0
        );
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (homePos != null) {
            tag.putDouble("HomeX", homePos.x);
            tag.putDouble("HomeY", homePos.y);
            tag.putDouble("HomeZ", homePos.z);
        }
        tag.putBoolean("Hostile", isHostile());
        tag.putBoolean("OverloadLocked", overloadPhaseLocked);
        tag.putInt("FormPhase", getFormPhase().id);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HomeX")) {
            homePos = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        }
        boolean h = tag.getBoolean("Hostile");
        this.entityData.set(DATA_HOSTILE, h);
        this.overloadPhaseLocked = tag.getBoolean("OverloadLocked");
        FormPhase fp = FormPhase.byId(tag.getInt("FormPhase"));
        this.entityData.set(DATA_FORM_PHASE, fp.id);
        this.bossBar.setVisible(h);
        if (!h) {
            this.entityData.set(DATA_BODY_CLIP, BodyClip.DORMANT.id);
        }
    }

    // ==================== GeckoLib 4 三通道独立控制器 ====================

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 1. body 通道：独占基础动作与五大技能（绝不写入 8 个甲片子骨）
        controllers.add(new AnimationController<>(this, "body", 3, this::bodyPredicate));
        // 2. form 通道：独占 6 个过载/泄压胸背甲片子骨
        controllers.add(new AnimationController<>(this, "form", 2, this::formPredicate));
        // 3. passive 通道：独占 2 个前臂 adaptive_guard 子骨
        controllers.add(new AnimationController<>(this, "passive", 1, this::passivePredicate));
    }

    private PlayState bodyPredicate(AnimationState<ZulanTitanEntity> state) {
        BodyClip clip = getBodyClip();
        int seq = getBodySeq();
        AnimationController<ZulanTitanEntity> ctrl = state.getController();
        ctrl.setAnimationSpeed(Math.max(0.25, getBodySpeed()));

        if (seq != clientLastBodySeq) {
            clientLastBodySeq = seq;
            ctrl.forceAnimationReset();
        }

        RawAnimation anim = RawAnimation.begin();
        if (clip.holdOnLastFrame) {
            anim.thenPlayAndHold(clip.clipName);
        } else if (clip.looping) {
            anim.thenLoop(clip.clipName);
        } else {
            anim.thenPlay(clip.clipName);
        }
        return state.setAndContinue(anim);
    }

    private PlayState formPredicate(AnimationState<ZulanTitanEntity> state) {
        FormPhase phase = getFormPhase();
        if (phase == FormPhase.NORMAL || phase.clipName.isEmpty()) {
            clientLastFormSeq = getFormSeq();
            return PlayState.STOP;
        }
        int seq = getFormSeq();
        AnimationController<ZulanTitanEntity> ctrl = state.getController();
        if (seq != clientLastFormSeq) {
            clientLastFormSeq = seq;
            ctrl.forceAnimationReset();
        }
        RawAnimation anim = RawAnimation.begin();
        if (phase.looping) {
            anim.thenLoop(phase.clipName);
        } else {
            anim.thenPlayAndHold(phase.clipName);
        }
        return state.setAndContinue(anim);
    }

    private PlayState passivePredicate(AnimationState<ZulanTitanEntity> state) {
        int seq = getPassiveSeq();
        if (seq <= 0 || getPassiveElapsed() > 14) {
            return PlayState.STOP;
        }
        AnimationController<ZulanTitanEntity> ctrl = state.getController();
        if (seq != clientLastPassiveSeq) {
            clientLastPassiveSeq = seq;
            ctrl.forceAnimationReset();
        }
        return state.setAndContinue(RawAnimation.begin().thenPlay("animation.zulan_titan.adaptive_plate"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
