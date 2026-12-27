package pvp.whitenight.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.whitenight.config.WhiteNightConfig;
import pvp.whitenight.entity.VesperAnimationState.BodyClip;
import pvp.whitenight.entity.VesperAnimationState.SwordSkill;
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
 * 白夜·圣骸骑士（Vesper Cantor）Boss 实体。
 *
 * 定位：三格敏捷中立剑士 Boss。
 * - 默认沉眠中立（dormant_idle），未受攻击时不主动追击，不显示 Boss 血条；
 * - 玩家攻击后立即进入敌对状态（wake_alert -> 战斗），并追踪仇恨列表；
 * - 高速剑技 + 普攻 + 六剑独立槽位系统 + 50% 血量二阶段「无冕圣骸」（支持近战与悬剑并发）；
 * - 所有命中判定、安全落点、遮挡与槽位状态均由服务端权威计算，客户端仅基于快照插值渲染。
 */
public class VesperCantorEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_BODY_CLIP =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_SEQ =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_ELAPSED =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> DATA_PHASE =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HOSTILE =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(
        Component.translatable("bossbar.white_night.phase1"),
        BossEvent.BossBarColor.WHITE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    // 生命周期与仇恨
    boolean arenaGuard;
    private Vec3 homePos = null;
    private final Map<UUID, Double> aggroTable = new HashMap<>();
    private int noTargetTicks = 0;

    // 阶段锁存（首次 <= 50% HP 锁存，回血不回退）
    private boolean phase2ThresholdTriggered = false;
    private boolean phase2Pending = false;
    private int actionSeqCounter = 0;

    // 冷却（tick）
    private int meleeCooldown = 0;
    private int cdHolyVerdict = 40;
    private int cdSwordPrison = 90;
    private int cdSwordHunt = 60;
    private int cdGuard = 100;
    private int cdConvergence = 180;
    private int globalActionCooldown = 0;
    private int hitReactCooldown = 0;
    private int footstepTicker = 0;
    private int customDeathTicks = 0;
    private boolean deathCleanupDone = false;

    // 近战/反刃运行时状态
    private final Set<UUID> seg1HitSet = new HashSet<>();
    private boolean guardCounterTriggered = false;
    private int currentBodyDurationOverride = -1;

    // 客户端本地动画序号去重
    private int clientLastBodySeq = -1;


    public VesperCantorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 220;
        this.setMaxUpStep(1.2F);
        this.setPersistenceRequired();
        this.bossBar.setVisible(false);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 1000.0D)
            .add(Attributes.ARMOR, 10.0D)
            .add(Attributes.ARMOR_TOUGHNESS, 4.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.72D)
            .add(Attributes.MOVEMENT_SPEED, 0.30D)
            .add(Attributes.ATTACK_DAMAGE, 14.0D)
            .add(Attributes.FOLLOW_RANGE, 44.0D);
    }

    private void applyConfiguredAttributes() {
        setAttr(Attributes.MAX_HEALTH, WhiteNightConfig.MAX_HEALTH.get());
        setAttr(Attributes.ARMOR, WhiteNightConfig.ARMOR.get());
        setAttr(Attributes.ARMOR_TOUGHNESS, WhiteNightConfig.ARMOR_TOUGHNESS.get());
        setAttr(Attributes.KNOCKBACK_RESISTANCE, WhiteNightConfig.KNOCKBACK_RESISTANCE.get());
        setAttr(Attributes.MOVEMENT_SPEED, WhiteNightConfig.WALK_SPEED.get());
        setAttr(Attributes.ATTACK_DAMAGE, WhiteNightConfig.MELEE_DAMAGE.get());
        setAttr(Attributes.FOLLOW_RANGE, WhiteNightConfig.LEASH_RANGE.get());
        if (this.getHealth() > this.getMaxHealth() || this.tickCount == 0) {
            this.setHealth(this.getMaxHealth());
        }
    }

    private void setAttr(Attribute attr, double value) {
        AttributeInstance inst = this.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_BODY_CLIP, BodyClip.DORMANT_IDLE.id);
        this.entityData.define(DATA_BODY_SEQ, 0);
        this.entityData.define(DATA_BODY_ELAPSED, 0);
        entityData.define(PATHS,new CompoundTag());
        entityData.define(EDGE,0);
        entityData.define(VOLLEY,-1);
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_HOSTILE, false);
    }

    // ==================== 同步属性访问器 ====================

    public BodyClip getBodyClip() { return BodyClip.byId(this.entityData.get(DATA_BODY_CLIP)); }
    public int getBodySeq() { return this.entityData.get(DATA_BODY_SEQ); }
    public int getBodyElapsed() { return this.entityData.get(DATA_BODY_ELAPSED); }

    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public boolean isHostile() { return this.entityData.get(DATA_HOSTILE); }

    public boolean isPhase2Visual(float partialTick) {
        return VesperAnimationState.shouldUsePhase2Texture(
            getPhase(), getBodyClip(), getBodyElapsed() + partialTick
        );
    }

    public float phaseDamageMult() {
        return getPhase() >= 2 ? WhiteNightConfig.PHASE2_DAMAGE_MULTIPLIER.get().floatValue() : 1.0F;
    }

    public void setHomePos(Vec3 pos) {
        this.homePos = pos;
    }

    private void setBodyAction(BodyClip clip, boolean forceReset) {
        BodyClip prev = getBodyClip();
        this.entityData.set(DATA_BODY_CLIP, clip.id);
        if (forceReset || prev != clip) {
            this.entityData.set(DATA_BODY_ELAPSED, 0);
            this.entityData.set(DATA_BODY_SEQ, ++actionSeqCounter);
            this.currentBodyDurationOverride = -1;
        }
    }

    private void setBodyLocomotion(BodyClip clip) {
        if (getBodyClip() != clip) {
            this.entityData.set(DATA_BODY_CLIP, clip.id);
            this.entityData.set(DATA_BODY_ELAPSED, 0);
            this.currentBodyDurationOverride = -1;
        }
    }

    @Override
    protected void registerGoals() {
        // 全状态机与移动控制由 customServerAiStep 权威驱动，避免原版 AI 抢占动作或无故主动索敌。
    }

    @Override
    public boolean removeWhenFarAway(double distToClosestPlayer) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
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


    // ==================== 受击、中立转敌对、白夜反刃 ====================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isDeadOrDying() || this.isInvulnerableTo(source)) {
            return false;
        }

        // 技能 ④ 白夜反刃：仅在 guard_hold 权威窗口 [0, 7] 内、正面可格挡近战触发一次
        if (!level().isClientSide
            && getBodyClip() == BodyClip.GUARD_HOLD
            && !guardCounterTriggered
            && VesperAnimationState.isInInclusiveWindow(getBodyElapsed(), 0, 7)
            && isBlockableFrontalMelee(source)) {
            triggerGuardCounter(source);
            return false;
        }

        boolean damaged = super.hurt(source, amount);
        if (!damaged || level().isClientSide) {
            return damaged;
        }

        LivingEntity attacker = resolveAttacker(source);
        if (attacker != null && isValidCombatTarget(attacker)) {
            recentHit=38;
            if (source.is(DamageTypeTags.IS_PROJECTILE)) evadeDelay=4+random.nextInt(4);
            aggroTable.merge(attacker.getUUID(), (double) amount + 12.0, Double::sum);
            noTargetTicks = 0;
            if (!isHostile() && isAlive()) {
                awakenAndAggro(attacker);
            }
        }

        // 死亡优先级最高：临界致死直接死亡，不触发二阶段转换
        if (this.isDeadOrDying()) {
            onEnterDeathState();
            return true;
        }

        // 二阶段首次阈值检查（<= 50% HP，回血不回退）
        if (VesperAnimationState.shouldTriggerPhase2Threshold(
                getHealth(), getMaxHealth(), WhiteNightConfig.PHASE2_HP_THRESHOLD.get(), phase2ThresholdTriggered)) {
            phase2ThresholdTriggered = true;
            phase2Pending = true;
        }

        // 非霸体技能/非转阶/非硬直期间播放短受击反馈
        BodyClip clip = getBodyClip();
        if (isHostile() && !clip.blocksNewAction() && hitReactCooldown <= 0) {
            setBodyAction(BodyClip.HIT_REACT, true);
            hitReactCooldown = 36;
        }
        return true;
    }

    /**
     * 判定是否属于白夜反刃可格挡的正面近战伤害：
     * 排除环境伤害、投射物、爆炸、火焰、闪电、魔法/持续伤害、穿甲伤害及背后偷袭。
     */
    private boolean isBlockableFrontalMelee(DamageSource source) {
        if (source == null) return false;
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)
            || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || source.is(DamageTypeTags.IS_PROJECTILE)
            || source.is(DamageTypeTags.IS_EXPLOSION)
            || source.is(DamageTypeTags.IS_FIRE)
            || source.is(DamageTypeTags.IS_DROWNING)
            || source.is(DamageTypeTags.IS_FALL)
            || source.is(DamageTypeTags.IS_LIGHTNING)
            || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return false;
        }
        String msgId = source.getMsgId();
        if (msgId.contains("magic") || msgId.contains("indirect") || msgId.contains("wither")
            || msgId.contains("poison") || msgId.contains("thorns") || msgId.contains("starve")) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        Entity causing = source.getEntity();
        if (!(direct instanceof LivingEntity) || direct != causing) {
            return false;
        }
        if (direct == this || direct.distanceToSqr(this) > 49.0) {
            return false;
        }
        // 正面扇区校验（余弦 > 0 即前 180° 正面）
        Vec3 forward = getHorizontalForward();
        Vec3 toAttacker = direct.position().subtract(this.position());
        Vec3 horiz = new Vec3(toAttacker.x, 0.0, toAttacker.z);
        if (horiz.lengthSqr() < 1.0e-4) return true;
        return forward.dot(horiz.normalize()) > 0.05;
    }

    private void triggerGuardCounter(DamageSource source) {
        guardCounterTriggered = true;
        Entity attacker = source.getEntity();
        seg1HitSet.clear();
        setBodyAction(BodyClip.GUARD_COUNTER, true);
        playSoundCue(SoundEvents.ANVIL_PLACE, 1.0F, 1.55F);
        playSoundCue(SoundEvents.SHIELD_BLOCK, 1.1F, 1.25F);
        aim=attacker==null?position():attacker.position();
        gain(2);
    }

    @Nullable
    private LivingEntity resolveAttacker(DamageSource source) {
        if (source == null) return null;
        if (source.getEntity() instanceof LivingEntity le && le != this) return le;
        if (source.getDirectEntity() instanceof LivingEntity le && le != this) return le;
        return null;
    }

    /** 玩家攻击后进入敌对状态（也可由 /whitenight aggro 调试调用）。 */
    public void awakenAndAggro(@Nullable LivingEntity target) {
        if (homePos == null) homePos = this.position();
        this.entityData.set(DATA_HOSTILE, true);
        this.bossBar.setVisible(true);
        this.noTargetTicks = 0;
        if (target != null && isValidCombatTarget(target)) {
            this.setTarget(target);
            aggroTable.merge(target.getUUID(), 20.0, Double::sum);
            facePosition(target.position());
        }
        setBodyAction(BodyClip.WAKE_ALERT, true);
        playSoundCue(SoundEvents.IRON_GOLEM_STEP, 0.9F, 1.15F);
    }

    public void forceAwakenAndAggro(@Nullable LivingEntity target) {
        if (level().isClientSide || isDeadOrDying()) return;
        awakenAndAggro(target);
    }

    /** 脱战或调试重置：回收全部悬剑、清空状态并回到满血一阶段沉眠中立态。 */
    public void resetToDormant() {
        if (level().isClientSide) return;
        cancelSwordCast();
        this.entityData.set(DATA_HOSTILE, false);
        this.entityData.set(DATA_PHASE, 1);
        this.phase2ThresholdTriggered = false;
        this.phase2Pending = false;
        this.bossBar.setName(Component.translatable("bossbar.white_night.phase1"));
        this.bossBar.setColor(BossEvent.BossBarColor.WHITE);
        this.bossBar.setVisible(false);
        this.aggroTable.clear();
        this.setTarget(null);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.noTargetTicks = 0;
        this.meleeCooldown = 0;
        entityData.set(EDGE,0);
        chain=moves=stepCd=dashCd=recentHit=focus=0;
        evadeDelay=-1;
        this.cdHolyVerdict = 40;
        this.cdSwordPrison = 90;
        this.cdSwordHunt = 60;
        this.cdGuard = 100;
        this.cdConvergence = 180;
        this.globalActionCooldown = 0;
        this.setHealth(this.getMaxHealth());
        setBodyAction(BodyClip.DORMANT_IDLE, true);
    }

    // ==================== 死亡与清理 ====================

    private void onEnterDeathState() {
        if (deathCleanupDone) return;
        deathCleanupDone = true;
        cancelSwordCast();
        this.phase2Pending = false;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.bossBar.setVisible(false);
        setBodyAction(BodyClip.DEATH, true);
        playSoundCue(SoundEvents.BEACON_DEACTIVATE, 1.1F, 0.72F);
        playSoundCue(SoundEvents.IRON_GOLEM_DEATH, 0.85F, 0.85F);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) {
            onEnterDeathState();
        }
        super.die(source);
        if (arenaGuard && !level().isClientSide && isDeadOrDying()) KnightArena.defeated(this);
    }

    @Override
    protected void tickDeath() {
        if (!level().isClientSide) {
            if (!deathCleanupDone) onEnterDeathState();
            int el = getBodyElapsed();
            if (el < BodyClip.DEATH.durationTicks) {
                this.entityData.set(DATA_BODY_ELAPSED, el + 1);
            }
        }
        customDeathTicks++;
        this.deathTime = Math.min(19, customDeathTicks / 3);
        if (customDeathTicks >= BodyClip.DEATH.durationTicks && !this.level().isClientSide && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            cancelSwordCast();
            this.bossBar.removeAllPlayers();
        }
        super.remove(reason);
    }

    // ==================== 主服务端 AI 与技能状态机 ====================

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.isDeadOrDying()) return;

        if (homePos == null) homePos = this.position();
        tickCooldowns();
        updateBossBar();

        // 中立沉眠态：不主动索敌，脱战缓慢回血，原地待命
        if (!isHostile()) {
            this.getNavigation().stop();
            if (this.getHealth() < this.getMaxHealth()) {
                float healPerTick = (float) (WhiteNightConfig.OUT_OF_COMBAT_HEAL_PER_SECOND.get() / 20.0);
                this.heal(healPerTick);
            }
            if (getBodyClip() != BodyClip.DORMANT_IDLE) {
                setBodyLocomotion(BodyClip.DORMANT_IDLE);
            }
            return;
        }

        // 先独立推进悬剑层（阶段二可与近战并发）
        tickVolley();

        // 维护目标与脱战超时检查
        LivingEntity target = refreshCombatTarget();
        if (target == null) {
            noTargetTicks++;
            if (noTargetTicks >= WhiteNightConfig.DEAGGRO_TIMEOUT_TICKS.get()) {
                resetToDormant();
                return;
            }
        } else {
            noTargetTicks = 0;
        }

        // 二阶段转换排队：等待已承诺近战与六剑全部归位后独占进入 64t phase_transition
        BodyClip bodyClip = getBodyClip();
        if (phase2Pending && !bodyClip.blocksNewAction()) {
            startPhaseTransition();
            return;
        }

        // 推进当前主体动作（唤醒/转阶/近战/反刃/受击/失衡）
        if (bodyClip.blocksNewAction() || bodyClip == BodyClip.HIT_REACT) {
            tickBodyAction(target);
            return;
        }

        // 战斗决策与走位
        if (target != null) {
            handleCombatMovementAndDecision(target);
        } else {
            // 无可见目标时缓步回到驻守点
            double homeDistSq = this.distanceToSqr(homePos);
            if (homeDistSq > 4.0) {
                this.getNavigation().moveTo(homePos.x, homePos.y, homePos.z, 1.0);
                setBodyLocomotion(BodyClip.WALK);
            } else {
                this.getNavigation().stop();
                setIdleLocomotion();
            }
        }
    }

    private void tickCooldowns() {
        if (recentHit>0) recentHit--;
        if (evadeDelay>0) evadeDelay--;
        if (dashCd>0) dashCd--;
        if (stepCd>0) stepCd--;
        if (focus>0) focus--;
        if (meleeCooldown > 0) meleeCooldown--;
        if (cdHolyVerdict > 0) cdHolyVerdict--;
        if (cdSwordPrison > 0) cdSwordPrison--;
        if (cdSwordHunt > 0) cdSwordHunt--;
        if (cdGuard > 0) cdGuard--;
        if (cdConvergence > 0) cdConvergence--;
        if (globalActionCooldown > 0) globalActionCooldown--;
        if (hitReactCooldown > 0) hitReactCooldown--;
    }

    private void updateBossBar() {
        this.bossBar.setProgress(Mth.clamp(this.getHealth() / Math.max(1.0F, this.getMaxHealth()), 0.0F, 1.0F));
        this.bossBar.setVisible(isHostile() && isAlive());
    }

    private void setIdleLocomotion() {
        if (VesperAnimationState.canPlayPhase2Idle(getPhase(), BodyClip.IDLE, SwordSkill.NONE)) {
            setBodyLocomotion(BodyClip.PHASE2_IDLE);
        } else {
            setBodyLocomotion(BodyClip.IDLE);
        }
    }

    private void startPhaseTransition() {
        cancelSwordCast();
        chain=moves=0;
        phase2Pending = false;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        setBodyAction(BodyClip.PHASE_TRANSITION, true);
        playSoundCue(SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.85F);
    }

    private void tickBodyAction(@Nullable LivingEntity target) {
        BodyClip clip = getBodyClip();
        int t = getBodyElapsed();

        switch (clip) {
            case WAKE_ALERT -> {
                this.getNavigation().stop();
                if (target != null) facePosition(target.position());
                if (t == 6) playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.15F);
                if (t == 23) playSoundCue(SoundEvents.TRIDENT_RETURN, 0.9F, 1.25F);
            }
            case PHASE_TRANSITION -> {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                if (t == 12) playSoundCue(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.1F, 0.85F);
                if (t == 20) {
                    // 权威第 20 tick 锁存二阶段，切换材质与自发光蒙版（无敌/接触伤害均禁止）
                    this.entityData.set(DATA_PHASE, 2);
                    this.bossBar.setName(Component.translatable("bossbar.white_night.phase2"));
                    this.bossBar.setColor(BossEvent.BossBarColor.PURPLE);
                    playSoundCue(SoundEvents.BEACON_ACTIVATE, 1.3F, 1.15F);
                    playSoundCue(SoundEvents.END_PORTAL_FRAME_FILL, 1.0F, 0.9F);
                }
                if (t == 50) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.78F);
                    playSoundCue(SoundEvents.BELL_RESONATE,1.1F,1.2F);
                    for (ServerPlayer viewer:bossBar.getPlayers())
                        if (viewer.distanceToSqr(this)<32*32) viewer.displayClientMessage(Component.literal("§6「长夜已尽。」"),true);
                }
            }
            case SWORD_ATTACK -> {
                this.getNavigation().stop();
                if (target != null && t <= 7) facePosition(target.position());
                if (t == 8) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 1.1F, 1.05F);
                    scored=false;
                }
                if (VesperAnimationState.isInInclusiveWindow(t, 8, 10)) {
                    performMeleeConeHit(
                        WhiteNightConfig.MELEE_REACH.get(),
                        0.25,
                        WhiteNightConfig.MELEE_DAMAGE.get().floatValue() * phaseDamageMult(),
                        0.35,
                        seg1HitSet
                    );
                }
            }
            case HOLY_VERDICT,RIFT,STEP,ARRAY,LANCE,FLASH,GUARD_COUNTER -> tickArt(clip,t,target);
            case GUARD_START -> {
                this.getNavigation().stop();
                if (target != null) facePosition(target.position());
                if (t == 0) playSoundCue(SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 1.25F);
            }
            case GUARD_HOLD -> {
                this.getNavigation().stop();
                if (target != null) facePosition(target.position());
            }
            case GUARD_FAIL, HIT_REACT, STAGGER -> {
                this.getNavigation().stop();
            }
            default -> {}
        }

        int nextTick = t + 1;
        int dur = currentBodyDurationOverride > 0 ? currentBodyDurationOverride : clip.durationTicks;
        if (nextTick >= dur) {
            if (clip == BodyClip.GUARD_START) {
                guardCounterTriggered = false;
                setBodyAction(BodyClip.GUARD_HOLD, true);
            } else if (clip == BodyClip.GUARD_HOLD) {
                // 8t 内未被正面近战触发 -> 失衡留出破绽（二阶段破绽略长）
                setBodyAction(BodyClip.GUARD_FAIL, true);
                if (getPhase() >= 2) {
                    currentBodyDurationOverride = WhiteNightConfig.GUARD_PHASE2_FAIL_RECOVERY_TICKS.get();
                }
                playSoundCue(SoundEvents.IRON_GOLEM_HURT, 0.65F, 1.35F);
            } else {
                afterAction(clip);
                setIdleLocomotion();
            }
        } else {
            this.entityData.set(DATA_BODY_ELAPSED, nextTick);
        }
    }

    private void performMeleeConeHit(double reach, double minDot, float damage, double kb, Set<UUID> hitSet) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 forward = getHorizontalForward();
        AABB box = this.getBoundingBox().inflate(reach, 1.2, reach);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!isValidDamageTarget(e) || hitSet.contains(e.getUUID())) continue;
            Vec3 delta = e.position().subtract(this.position());
            double hDistSq = delta.x * delta.x + delta.z * delta.z;
            if (hDistSq > reach * reach || Math.abs(delta.y) > 2.6) continue;
            Vec3 hDir = hDistSq > 1.0e-4 ? new Vec3(delta.x, 0.0, delta.z).normalize() : forward;
            if (forward.dot(hDir) < minDot && hDistSq > 2.25) continue;
            if (!this.hasLineOfSight(e)) continue;

            hitSet.add(e.getUUID());
            if (e.hurt(sl.damageSources().mobAttack(this), damage)) {
                score();
                e.push(hDir.x * kb, getBodyClip()==BodyClip.HOLY_VERDICT && getBodyElapsed()==20?.25:.1, hDir.z * kb);
            }
        }
    }

    // Immutable snapshots are sent only on lock, impact and cancellation.
    private static final EntityDataAccessor<CompoundTag> PATHS =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> EDGE =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VOLLEY =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);

    private final Map<UUID,Integer> flashHits = new HashMap<>();
    private final Set<UUID> struck = new HashSet<>(), volleyHits = new HashSet<>();
    private int dashCd, stepCd, chain, moves, focus, recentHit, side = 1;
    private boolean scored, returning;
    private int evadeDelay=-1;
    private Vec3 aim = Vec3.ZERO;
    private UUID marked;

    public int edge() { return entityData.get(EDGE); }
    public int volley() { return entityData.get(VOLLEY); }
    public Vec3 point(String key) {
        CompoundTag n = entityData.get(PATHS);
        return n.contains(key+"x") ? new Vec3(n.getDouble(key+"x"),n.getDouble(key+"y"),n.getDouble(key+"z")) : null;
    }
    private void putPoint(String key, Vec3 p) {
        CompoundTag n = entityData.get(PATHS).copy();
        n.putDouble(key+"x",p.x);
        n.putDouble(key+"y",p.y);
        n.putDouble(key+"z",p.z);
        entityData.set(PATHS,n);
    }
    private void cancelSwordCast() {
        entityData.set(PATHS,new CompoundTag());
        entityData.set(VOLLEY,-1);
        flashHits.clear();
        struck.clear();
        volleyHits.clear();
        marked = null;
        returning = false;
    }
    private void gain(int amount) {
        if (edge() >= 6) return;
        entityData.set(EDGE,Math.min(6,edge()+amount));
        playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME,.65f,.8f+edge()*.16f);
    }
    private void score() {
        if (!scored) {
            scored=true;
            if (getBodyClip()!=BodyClip.FLASH && getBodyClip()!=BodyClip.LANCE) gain(1);
        }
    }
    private Vec3 flat(Vec3 p) { return new Vec3(p.x,0,p.z).normalize(); }
    private Vec3 safeLine(Vec3 start, Vec3 end) {
        Vec3 last=start;
        int steps=(int)Math.ceil(start.distanceTo(end)*4);
        double limit=arenaGuard?26:WhiteNightConfig.LEASH_RANGE.get();
        for (int i=1;i<=steps;i++) {
            Vec3 p=start.lerp(end,i/(double)steps);
            if (homePos!=null && p.distanceToSqr(homePos)>limit*limit) break;
            if (!level().isLoaded(BlockPos.containing(p)) || !level().getWorldBorder().isWithinBounds(BlockPos.containing(p))) break;
            AABB box=getBoundingBox().move(p.subtract(position()));
            if (!level().noCollision(this,box) || level().noCollision(this,box.deflate(.3,0,.3).move(0,-.45,0))) break;
            last=p;
        }
        return last;
    }
    private void lock(Vec3 dest) {
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        putPoint("a",position());
        putPoint("b",safeLine(position(),new Vec3(dest.x,getY(),dest.z)));
        facePosition(point("b"));
        struck.clear();
        scored=false;
        playSoundCue(SoundEvents.TRIDENT_RETURN,.65f,1.65f);
    }
    private boolean clear(Vec3 start, Vec3 end) {
        return level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    private void sweep(Vec3 a, Vec3 b, double width, float damage, Set<UUID> hits, boolean finisher, boolean projectile) {
        if (a.distanceToSqr(b)<.001) return;
        for (LivingEntity victim:level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(width,2,width))) {
            UUID id=victim.getUUID();
            if (!isValidDamageTarget(victim)||hits.contains(id)) continue;
            Vec3 center=victim.getBoundingBox().getCenter();
            Vec3 near=a.lerp(b,Mth.clamp(center.subtract(a).dot(b.subtract(a))/a.distanceToSqr(b),0,1));
            if (!victim.getBoundingBox().inflate(width,.22,width).contains(near)||!clear(near,center)) continue;
            boolean flash=getBodyClip()==BodyClip.FLASH&&!finisher&&!projectile;
            if (flash && flashHits.getOrDefault(id,0)>=2) continue;
            hits.add(id);
            if (victim.hurt(damageSources().mobAttack(this),damage*phaseDamageMult())) {
                if (flash) flashHits.merge(id,1,Integer::sum);
                if (!projectile) score();
                if (!projectile && (finisher || getBodyClip()==BodyClip.LANCE || getBodyClip()==BodyClip.HOLY_VERDICT)) {
                    Vec3 push=flat(b.subtract(a)).scale(WhiteNightConfig.CONVERGENCE_KNOCKBACK.get());
                    victim.push(push.x,.17,push.z);
                }
            }
        }
    }
    private void dash(int frame,int length,float damage,double width) {
        Vec3 a=point("a"), b=point("b");
        if (a==null || b==null || frame<0 || frame>=length) return;
        if (frame==0) playSoundCue(SoundEvents.TRIDENT_THROW,1.1f,damage>20?.68f:1.45f);
        Vec3 before=position();
        Vec3 next=safeLine(before,a.lerp(b,(frame+1.0)/length));
        setDeltaMovement(Vec3.ZERO);
        move(net.minecraft.world.entity.MoverType.SELF,next.subtract(before));
        hasImpulse=true;
        if (damage>0) sweep(before.add(0,1,0),position().add(0,1,0),width,damage,struck,false,false);
        if (frame==length-1) {
            putPoint("b",position());
            playSoundCue(SoundEvents.IRON_GOLEM_STEP,.65f,1.6f);
        }
    }
    private Vec3 flank(Vec3 target,boolean back) {
        Vec3 d=flat(target.subtract(position()));
        Vec3 offset=new Vec3(-d.z,0,d.x).scale(side*(back?1.7:3.4));
        Vec3 base=back?target.add(d.scale(1.45)):position().add(d.scale(1.2));
        Vec3 preferred=safeLine(position(),base.add(offset));
        return preferred.distanceToSqr(position())>3?preferred:base.subtract(offset);
    }
    private void begin(BodyClip clip,Vec3 target) {
        aim=target;
        side=-side;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setBodyAction(clip,true);
        facePosition(target);
        if (clip==BodyClip.RIFT || clip==BodyClip.LANCE) {
            Vec3 d=flat(target.subtract(position()));
            double range=clip==BodyClip.LANCE?25:Math.min(17,position().distanceTo(target)+2.5);
            lock(position().add(d.scale(range)));
            if (clip==BodyClip.RIFT) dashCd=88;
        } else if (clip==BodyClip.STEP) {
            lock(flank(target,false));
            stepCd=52;
        } else if (clip==BodyClip.ARRAY || clip==BodyClip.FLASH) {
            flashHits.clear();
            double r=clip==BodyClip.FLASH?7.5:WhiteNightConfig.SWORD_PRISON_RADIUS.get()+2.25;
            double yaw=Math.atan2(target.z-getZ(),target.x-getX());
            for (int i=0;i<6;i++) {
                double angle=yaw+i*Math.PI/3;
                Vec3 node=target.add(Math.cos(angle)*r,0,Math.sin(angle)*r);
                Vec3 ground=findSafeStandingSpot((ServerLevel)level(),node);
                if (ground==null || Math.abs(ground.y-getY())>.4 || (arenaGuard && ground.distanceToSqr(homePos)>676))
                    ground=safeLine(position(),new Vec3(node.x,getY(),node.z));
                putPoint("n"+i,ground);
            }
            if (clip==BodyClip.ARRAY) {
                cdSwordPrison=WhiteNightConfig.SWORD_PRISON_COOLDOWN_TICKS.get();
                currentBodyDurationOverride=getPhase()==2?66:52;
            }
            playSoundCue(SoundEvents.BEACON_POWER_SELECT,1,.7f);
        }
        if (clip==BodyClip.LANCE || clip==BodyClip.FLASH) {
            entityData.set(EDGE,0);
            cdConvergence=WhiteNightConfig.CONVERGENCE_COOLDOWN_TICKS.get();
        }
    }
    private void arc(double range,float damage,double push) {
        scored=false;
        seg1HitSet.clear();
        playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP,1.1f,damage>=20?.73f:1.32f);
        performMeleeConeHit(range,.15,damage*phaseDamageMult(),push,seg1HitSet);
    }
    private void tickArt(BodyClip clip,int t,LivingEntity target) {
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        Vec3 to=target!=null?target.position():aim;
        switch (clip) {
            case RIFT -> {
                dash(t-7,4,14,1.32);
                if (t>=11) facePosition(to);
            }
            case LANCE -> {
                if (t<28) facePosition(point("b"));
                if (t==27) playSoundCue(SoundEvents.TRIDENT_THUNDER,.65f,1.55f);
                dash(t-28,5,WhiteNightConfig.CONVERGENCE_DAMAGE.get().floatValue(),1.9);
            }
            case STEP,GUARD_COUNTER -> {
                boolean counter=clip==BodyClip.GUARD_COUNTER;
                if (counter && t==0) lock(flank(aim,true));
                if (counter) to=aim;
                dash(t-(counter?3:4),4,0,0);
                if (t>=6 && t<=9) facePosition(to);
                if (t==(counter?11:12)) arc(counter?5.6:5,counter?WhiteNightConfig.GUARD_COUNTER_DAMAGE.get().floatValue():12,.35);
            }
            case HOLY_VERDICT -> {
                if (t==2) lock(position().add(flat(to.subtract(position())).scale(Mth.clamp(position().distanceTo(to)-2,0,2.6))));
                dash(t-3,5,0,0);
                if (t==9) arc(5.25,WhiteNightConfig.HOLY_VERDICT_DAMAGE_1.get().floatValue(),.12);
                if (t==12) lock(flank(to,false));
                dash(t-13,4,0,0);
                if (t>=16 && t<=18) facePosition(to);
                if (t==20) arc(5.5,WhiteNightConfig.HOLY_VERDICT_DAMAGE_2.get().floatValue(),.18);
                if (t==25) {
                    Vec3 lead=getPhase()==2 && target!=null?target.getDeltaMovement().scale(4):Vec3.ZERO;
                    lock(position().add(flat(to.add(lead).subtract(position())).scale(6.25)));
                }
                dash(t-32,4,WhiteNightConfig.HOLY_VERDICT_DAMAGE_3.get().floatValue(),2.0);
                if (t==32) playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP,1.2f,.65f);
            }
            case ARRAY,FLASH -> {
                boolean last=clip==BodyClip.FLASH;
                int count=last?6:getPhase()==2?3:2;
                if (t>=12 && t<12+14*count) {
                    int i=(t-12)/14,f=(t-12)%14;
                    if (f==0) {
                        lock(point("n"+SwordTiming.node(i)));
                        putPoint("s"+i,position());
                    }
                    dash(f-9,4,last?6:WhiteNightConfig.SWORD_PRISON_EDGE_DAMAGE.get().floatValue(),1.24);
                    if (f==12) putPoint("e"+i,position());
                }
                if (last && t==96) playSoundCue(SoundEvents.ARMOR_EQUIP_IRON,.88f,.6f);
                if (last && t==110) {
                    struck.clear();
                    playSoundCue(SoundEvents.ANVIL_PLACE,1,1.9f);
                    for(int i=0;i<6;i++)
                        sweep(point("s"+i).add(0,1,0),point("e"+i).add(0,1,0),1.35,24,struck,true,false);
                }
            }
            default -> {}
        }
    }

    private void hunt(LivingEntity target) {
        marked=target.getUUID();
        entityData.set(VOLLEY,0);
        cdSwordHunt=WhiteNightConfig.SWORD_HUNT_COOLDOWN_TICKS.get();
    }
    private void tickVolley() {
        int time=volley();
        if (time<0) return;
        Entity prey=((ServerLevel)level()).getEntity(marked);
        if (!(prey instanceof LivingEntity victim) || !isValidCombatTarget(victim) || time>=59) {
            entityData.set(VOLLEY,-1);
            return;
        }
        for(int i=0;i<5;i++) {
            int f=SwordTiming.flight(time,i);
            if (f==0) {
                Vec3 d=flat(victim.position().subtract(position()));
                Vec3 lateral=new Vec3(d.z,0,-d.x).scale(i%2==0?1.65:-1.65);
                Vec3 from=position().add(0,2.7,0).add(lateral);
                if (!clear(getEyePosition(),from)) from=getEyePosition();
                Vec3 end=victim.position().add(0,.85,0);
                if (i>=2) end=end.add(victim.getDeltaMovement().scale(5));
                if (i==4) end=end.add(d.scale(1.6));
                BlockHitResult hit=level().clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
                putPoint("u"+i,from);
                putPoint("v"+i,hit.getLocation());
                playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME,.72f,1+i*.14f);
            }
            if (f>=7 && f<12) {
                if (f==7) {
                    volleyHits.clear();
                    playSoundCue(SoundEvents.TRIDENT_THROW,.8f,1.7f);
                }
                Vec3 u=point("u"+i),v=point("v"+i);
                if(clear(u,u.lerp(v,(f-7)/5.0)))
                    sweep(u.lerp(v,(f-7)/5.0),u.lerp(v,(f-6)/5.0),.59,WhiteNightConfig.SWORD_HUNT_DAMAGE.get().floatValue(),volleyHits,false,true);
                if(f==11) playSoundCue(SoundEvents.TRIDENT_HIT,.65f,1.4f);
            }
        }
        entityData.set(VOLLEY,time+1);
    }
    private void handleCombatMovementAndDecision(LivingEntity target) {
        double d=distanceTo(target);
        Vec3 pos=target.position();
        facePosition(pos);
        boolean visible=hasLineOfSight(target);
        boolean retreat=target.getDeltaMovement().dot(flat(pos.subtract(position())))>.08;
        boolean fleeing=retreat || target.getHealth()<target.getMaxHealth()*.25;
        boolean second=getPhase()==2;
        if (globalActionCooldown<=0 && visible && d<25) {
            // A committed combo can redirect at most once after missing, then exposes a recovery.
            if (chain>0 && !scored && d>8 && dashCd>0) {
                globalActionCooldown=9;
                chain=moves=0;
                returning=false;
                return;
            }
            if (edge()==6 && cdConvergence<=0 && d<=WhiteNightConfig.CONVERGENCE_TRIGGER_RANGE.get() && volley()<0) {
                begin(second && d<=16?BodyClip.FLASH:BodyClip.LANCE,pos);
                return;
            }
            if (volley()<0 && cdSwordHunt<=0 && d<=WhiteNightConfig.SWORD_HUNT_TRIGGER_RANGE.get() && (d>9 || second&&d>4))
                hunt(target);
            if (volley()<0 && cdSwordPrison<=0 && d<=WhiteNightConfig.SWORD_PRISON_TRIGGER_RANGE.get() && (fleeing || d>=7 || second)) {
                begin(BodyClip.ARRAY,pos);
                return;
            }
            if (stepCd<=0 && moves<3 && evadeDelay==0 && d>6 && recentHit>0) {
                evadeDelay=-1;
                begin(BodyClip.STEP,pos);
                return;
            }
            if (d>=5 && d<=17 && moves<3 && (dashCd<=0 || second && !returning && edge()>=3 && edge()<6 && chain>0)) {
                returning=dashCd>0;
                if (returning) entityData.set(EDGE,edge()-3);
                begin(BodyClip.RIFT,pos);
                return;
            }
            if (d<=5 && recentHit>0 && cdGuard<=0 && volley()<0 && random.nextFloat()<.55f) {
                startGuard();
                return;
            }
            if (d<=6 && moves<3 && (stepCd<=0 && (recentHit>0 || chain>0 || random.nextFloat()<.33f)
                    || second && stepCd>29 && chain==1 && random.nextFloat()<.28f)) {
                begin(BodyClip.STEP,pos);
                return;
            }
            if (d<=Math.min(7.5,WhiteNightConfig.HOLY_VERDICT_TRIGGER_RANGE.get()) && moves<=1 && cdHolyVerdict<=0) {
                startHolyVerdict();
                return;
            }
            if (d<=WhiteNightConfig.MELEE_REACH.get() && meleeCooldown<=0) {
                startSwordAttack();
                return;
            }
        }
        if (!visible || d>3) {
            setAttr(Attributes.MOVEMENT_SPEED,WhiteNightConfig.RUN_SPEED.get());
            getNavigation().moveTo(target,1.0);
            setBodyLocomotion(BodyClip.RUN);
            if (++footstepTicker%7==0 && onGround()) playSoundCue(SoundEvents.IRON_GOLEM_STEP,.4f,1.5f);
        } else {
            getNavigation().stop();
            setIdleLocomotion();
        }
    }

    private void afterAction(BodyClip clip) {
        if (clip.isMeleeSkill()) {
            chain++;
            moves+=switch(clip) {
                case STEP,RIFT,GUARD_COUNTER -> 1;
                case HOLY_VERDICT -> 2;
                default -> 0;
            };
            if (chain>=3 || moves>=3 || clip==BodyClip.ARRAY || clip==BodyClip.FLASH ||
                    clip==BodyClip.LANCE || clip==BodyClip.GUARD_FAIL || clip==BodyClip.HOLY_VERDICT) {
                globalActionCooldown=clip==BodyClip.FLASH || clip==BodyClip.LANCE?2:getPhase()==2?9:13;
                moves=chain=0;
                returning=false;
            }
        }
    }

    private void startSwordAttack() {
        getNavigation().stop();
        seg1HitSet.clear();
        meleeCooldown = WhiteNightConfig.MELEE_COOLDOWN_TICKS.get();
        globalActionCooldown = 10;
        setBodyAction(BodyClip.SWORD_ATTACK, true);
    }

    private void startHolyVerdict() {
        aim=getTarget()!=null?getTarget().position():aim;
        seg1HitSet.clear();
        cdHolyVerdict = WhiteNightConfig.HOLY_VERDICT_COOLDOWN_TICKS.get();
        globalActionCooldown = 14;
        setBodyAction(BodyClip.HOLY_VERDICT, true);
    }

    private void startGuard() {
        getNavigation().stop();
        guardCounterTriggered = false;
        cdGuard = WhiteNightConfig.GUARD_COOLDOWN_TICKS.get();
        globalActionCooldown = 12;
        setBodyAction(BodyClip.GUARD_START, true);
    }
    // ==================== 调试命令入口 ====================

    public boolean debugTriggerSkill(String name, @Nullable LivingEntity target) {
        if (level().isClientSide || isDeadOrDying()) return false;
        this.noTargetTicks = 0;
        if (!isHostile() && !"death".equals(name)) {
            this.entityData.set(DATA_HOSTILE, true);
            this.bossBar.setVisible(true);
        }
        Vec3 aimPos = target != null ? target.position() : this.position().add(getHorizontalForward().scale(5.5));
        aim=aimPos;
        if (target!=null) facePosition(aimPos);
        return switch (name) {
            case "sword_attack" -> { startSwordAttack(); yield true; }
            case "holy_verdict" -> { startHolyVerdict(); yield true; }
            case "guard" -> { startGuard(); yield true; }
            case "guard_counter" -> {
                guardCounterTriggered = true;
                seg1HitSet.clear();
                aim=aimPos;
                setBodyAction(BodyClip.GUARD_COUNTER, true);
                yield true;
            }
            case "guard_fail" -> {
                setBodyAction(BodyClip.GUARD_FAIL, true);
                yield true;
            }
            case "rift","step","sword_prison","sword_convergence","six_flash" -> {
                cancelSwordCast();
                begin(switch(name) {
                    case "rift" -> BodyClip.RIFT;
                    case "step" -> BodyClip.STEP;
                    case "sword_prison" -> BodyClip.ARRAY;
                    case "sword_convergence" -> BodyClip.LANCE;
                    default -> BodyClip.FLASH;
                },aimPos);
                yield true;
            }
            case "sword_hunt" -> { if(target==null) yield false; hunt(target); yield true; }
            case "phase_transition" -> {
                cancelSwordCast();
                phase2ThresholdTriggered = true;
                startPhaseTransition();
                yield true;
            }
            case "stagger" -> {
                setBodyAction(BodyClip.STAGGER, true);
                yield true;
            }
            case "death" -> {
                this.setHealth(0.0F);
                onEnterDeathState();
                yield true;
            }
            default -> false;
        };
    }

    // ==================== 辅助几何/目标/地面校验 ====================

    @Nullable
    private LivingEntity refreshCombatTarget() {
        if (!(level() instanceof ServerLevel sl)) return null;
        double leash = arenaGuard ? 26 : WhiteNightConfig.LEASH_RANGE.get();
        double leashSq = leash * leash;
        LivingEntity best = null;
        double bestScore = -1.0;

        Iterator<Map.Entry<UUID, Double>> it = aggroTable.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Double> entry = it.next();
            Entity ent = sl.getEntity(entry.getKey());
            if (!(ent instanceof LivingEntity le) || !isValidCombatTarget(le)
                || le.distanceToSqr(homePos) > leashSq) {
                it.remove();
                continue;
            }
            double score = entry.getValue() - Math.sqrt(le.distanceToSqr(this)) * 0.6;
            if (score > bestScore) {
                bestScore = score;
                best = le;
            }
        }

        // 已经进入敌对状态后，若原仇恨目标离线/逃远，可就近接管仇恨范围内合法玩家
        if (best == null) {
            double r = WhiteNightConfig.AGGRO_RANGE.get();
            AABB box = this.getBoundingBox().inflate(r, 12.0, r);
            best = sl.getEntitiesOfClass(Player.class, box).stream()
                .filter(p -> isValidCombatTarget(p) && p.distanceToSqr(homePos) <= leashSq)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(this)))
                .orElse(null);
        }
        LivingEntity old=getTarget();
        if (isValidCombatTarget(old) && old.distanceToSqr(homePos)<=leashSq && (focus>0 || getBodyClip().blocksNewAction())) return old;
        if (best!=old) focus=48;
        this.setTarget(best);
        return best;
    }

    private boolean isValidCombatTarget(LivingEntity e) {
        if (e == null || e == this || !e.isAlive() || e.level() != this.level()) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return true;
    }

    private boolean isValidDamageTarget(LivingEntity e) {
        return isValidCombatTarget(e);
    }

    @Nullable
    private Vec3 probeGroundPoint(ServerLevel sl, Vec3 approx) {
        BlockPos base = BlockPos.containing(approx.x, approx.y, approx.z);
        if (!sl.isLoaded(base)) return null;
        for (int dy = 3; dy >= -5; dy--) {
            BlockPos foot = base.offset(0, dy, 0);
            BlockPos below = foot.below();
            BlockState belowState = sl.getBlockState(below);
            BlockState footState = sl.getBlockState(foot);
            BlockState aboveState = sl.getBlockState(foot.above());
            if (!belowState.getCollisionShape(sl, below).isEmpty()
                && footState.getCollisionShape(sl, foot).isEmpty()
                && aboveState.getCollisionShape(sl, foot.above()).isEmpty()) {
                double topY = below.getY() + belowState.getCollisionShape(sl, below).max(net.minecraft.core.Direction.Axis.Y);
                return new Vec3(approx.x, topY, approx.z);
            }
        }
        return null;
    }

    @Nullable
    private Vec3 findSafeStandingSpot(ServerLevel sl, Vec3 approx) {
        Vec3 g = probeGroundPoint(sl, approx);
        if (g == null) return null;
        BlockPos headPos = BlockPos.containing(g.x, g.y + 2.2, g.z);
        if (!sl.getBlockState(headPos).getCollisionShape(sl, headPos).isEmpty()) return null;
        AABB testBox = this.getType().getAABB(g.x, g.y, g.z);
        return sl.noCollision(this, testBox) ? g : null;
    }

    public Vec3 getHorizontalForward() {
        double rad = Math.toRadians(this.yBodyRot);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private void facePosition(Vec3 pos) {
        double dx = pos.x - this.getX();
        double dz = pos.z - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private void playSoundCue(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
            sound, this.getSoundSource(), volume, pitch);
    }

    // ==================== NBT 持久化（重启/区块重载不回退二阶段） ====================

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("KnightArenaGuard", arenaGuard);
        tag.putInt("edge",edge());
        tag.putInt("phase", getPhase());
        tag.putBoolean("thresholdTriggered", phase2ThresholdTriggered);
        tag.putBoolean("phase2Pending", phase2Pending);
        tag.putBoolean("hostile", isHostile());
        tag.putInt("savedActionId", getBodyClip().id);
        tag.putInt("elapsedTicksAtSave", getBodyElapsed());
        tag.putInt("sequenceId", actionSeqCounter);
        if (homePos != null) {
            tag.putDouble("homeX", homePos.x);
            tag.putDouble("homeY", homePos.y);
            tag.putDouble("homeZ", homePos.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arenaGuard = tag.getBoolean("KnightArenaGuard");
        entityData.set(EDGE,Mth.clamp(tag.getInt("edge"),0,6));
        int savedPhase = Math.max(1, tag.getInt("phase"));
        this.entityData.set(DATA_PHASE, savedPhase);
        this.phase2ThresholdTriggered = tag.getBoolean("thresholdTriggered") || savedPhase >= 2;
        this.phase2Pending = tag.getBoolean("phase2Pending") && savedPhase < 2;
        boolean savedHostile = tag.getBoolean("hostile");
        this.entityData.set(DATA_HOSTILE, savedHostile);
        this.actionSeqCounter = Math.max(0, tag.getInt("sequenceId"));
        if (tag.contains("homeX")) {
            this.homePos = new Vec3(tag.getDouble("homeX"), tag.getDouble("homeY"), tag.getDouble("homeZ"));
        }
        if (savedPhase >= 2) {
            this.bossBar.setName(Component.translatable("bossbar.white_night.phase2"));
            this.bossBar.setColor(BossEvent.BossBarColor.PURPLE);
        }
        this.bossBar.setVisible(savedHostile && isAlive());

        // 重启恢复：若在 phase_transition 中断则按保存进度恢复或直接落位二阶段，悬剑技能不残留
        BodyClip savedClip = BodyClip.byId(tag.getInt("savedActionId"));
        int savedElapsed = Math.max(0, tag.getInt("elapsedTicksAtSave"));
        if (savedClip == BodyClip.PHASE_TRANSITION && savedElapsed < BodyClip.PHASE_TRANSITION.durationTicks) {
            this.entityData.set(DATA_BODY_CLIP, BodyClip.PHASE_TRANSITION.id);
            this.entityData.set(DATA_BODY_ELAPSED, savedElapsed);
            this.entityData.set(DATA_BODY_SEQ, ++actionSeqCounter);
        } else if (savedHostile) {
            setIdleLocomotion();
        } else {
            setBodyLocomotion(BodyClip.DORMANT_IDLE);
        }
    }

    // ==================== GeckoLib 4 双控制器（严格零骨骼冲突） ====================

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 2, this::bodyPredicate));

    }

    private PlayState bodyPredicate(AnimationState<VesperCantorEntity> state) {
        BodyClip clip = getBodyClip();
        int seq = getBodySeq();

        // 若处于二阶段且空闲无悬剑技，自动展示 phase2_idle（此时 swords 控制器停播，零冲突）
        if (VesperAnimationState.canPlayPhase2Idle(getPhase(), clip, SwordSkill.NONE)) {
            clip = BodyClip.PHASE2_IDLE;
        }

        if (clip.holdOnLastFrame) {
            if (seq != clientLastBodySeq) {
                clientLastBodySeq = seq;
                state.getController().forceAnimationReset();
            }
            return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(clip.clipName));
        }
        if (clip.looping) {
            clientLastBodySeq = seq;
            return state.setAndContinue(RawAnimation.begin().thenLoop(clip.clipName));
        }
        if (seq != clientLastBodySeq) {
            clientLastBodySeq = seq;
            state.getController().forceAnimationReset();
        }
        return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(clip.clipName));
    }
    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
