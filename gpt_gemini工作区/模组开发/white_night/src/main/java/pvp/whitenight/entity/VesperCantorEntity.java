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
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;
import pvp.whitenight.entity.VesperBladeTrajectory.Anchors;
import pvp.whitenight.entity.VesperBladeTrajectory.Pose;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;
import pvp.whitenight.network.WhiteNightNetwork;
import pvp.whitenight.network.WhiteNightNetwork.SwordCastSyncS2C;
import pvp.whitenight.network.WhiteNightNetwork.VisualCueS2C;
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
 * - 五大核心技能 + 普攻 + 六剑独立槽位系统 + 40% 血量二阶段「无冕圣骸」（支持近战与悬剑并发）；
 * - 所有命中判定、安全落点、遮挡与槽位状态均由服务端权威计算，客户端仅基于快照插值渲染。
 */
public class VesperCantorEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_BODY_CLIP =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_SEQ =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BODY_ELAPSED =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> DATA_SWORD_SKILL =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SWORD_SEQ =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SWORD_ELAPSED =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_SWORD_MASK =
        SynchedEntityData.defineId(VesperCantorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DETACHED_SWORD_MASK =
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

    // 阶段锁存（首次 <= 40% HP 锁存，回血不回退）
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
    private final Set<UUID> seg2HitSet = new HashSet<>();
    private final Set<UUID> seg3HitSet = new HashSet<>();
    private boolean silverWaveFired = false;
    private boolean guardCounterTriggered = false;
    private UUID guardAttackerUuid = null;
    private int currentBodyDurationOverride = -1;

    // 独立悬剑施法权威状态
    private UUID activeCastId = null;
    private int activeCastSeq = 0;
    private Anchors activeAnchors = null;
    private final UUID[] huntTargetUuids = new UUID[3];
    private final boolean[] huntBladeHitDone = new boolean[3];
    private final Set<UUID> swordAoEHitSet = new HashSet<>();
    private final Map<UUID, Long> prisonEdgeCooldowns = new HashMap<>();
    private Vec3d convergenceResolvedImpact = null;
    private boolean convergenceImpactCueSent = false;

    // 客户端本地动画序号去重
    private int clientLastBodySeq = -1;
    private int clientLastSwordSeq = -1;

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
            .add(Attributes.ATTACK_DAMAGE, 7.0D)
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
        this.entityData.define(DATA_SWORD_SKILL, SwordSkill.NONE.id);
        this.entityData.define(DATA_SWORD_SEQ, 0);
        this.entityData.define(DATA_SWORD_ELAPSED, 0);
        this.entityData.define(DATA_ACTIVE_SWORD_MASK, 0);
        this.entityData.define(DATA_DETACHED_SWORD_MASK, 0);
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_HOSTILE, false);
    }

    // ==================== 同步属性访问器 ====================

    public BodyClip getBodyClip() { return BodyClip.byId(this.entityData.get(DATA_BODY_CLIP)); }
    public int getBodySeq() { return this.entityData.get(DATA_BODY_SEQ); }
    public int getBodyElapsed() { return this.entityData.get(DATA_BODY_ELAPSED); }

    public SwordSkill getSwordSkill() { return SwordSkill.byId(this.entityData.get(DATA_SWORD_SKILL)); }
    public int getSwordSeq() { return this.entityData.get(DATA_SWORD_SEQ); }
    public int getSwordElapsed() { return this.entityData.get(DATA_SWORD_ELAPSED); }
    public int getActiveSwordMask() { return this.entityData.get(DATA_ACTIVE_SWORD_MASK); }
    public int getDetachedSwordMask() { return this.entityData.get(DATA_DETACHED_SWORD_MASK); }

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

    /** 迟加入/重进视距同步当前权威悬剑快照，防止重播过期特效或双显。 */
    public void syncActiveSwordCastTo(ServerPlayer player) {
        if (level().isClientSide) return;
        SwordSkill skill = getSwordSkill();
        if (skill != SwordSkill.NONE && activeCastId != null && activeAnchors != null) {
            WhiteNightNetwork.sendSwordCastToPlayer(player, buildSwordCastPacket(false));
        }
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

        // 二阶段首次阈值检查（<= 40% HP，回血不回退）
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
        guardAttackerUuid = attacker != null ? attacker.getUUID() : null;
        seg1HitSet.clear();
        setBodyAction(BodyClip.GUARD_COUNTER, true);
        playSoundCue(SoundEvents.ANVIL_PLACE, 1.0F, 1.55F);
        playSoundCue(SoundEvents.SHIELD_BLOCK, 1.1F, 1.25F);
        if (level() instanceof ServerLevel sl) {
            Vec3 cuePos = this.position().add(0, 1.7, 0).add(getHorizontalForward().scale(0.8));
            WhiteNightNetwork.sendVisualCue(sl, VisualCueS2C.KIND_GUARD_CLANG,
                cuePos, getHorizontalForward(), 1.8F, getPhase() >= 2);
        }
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
        tickSwordSkill();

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

        // 二阶段转换排队：等待已承诺近战与六剑全部归位后独占进入 48t phase_transition
        BodyClip bodyClip = getBodyClip();
        if (phase2Pending && !bodyClip.blocksNewAction() && getSwordSkill() == SwordSkill.NONE) {
            startPhaseTransition();
            return;
        }

        // 推进当前主体动作（唤醒/转阶/近战/反刃/受击/失衡）
        if (bodyClip.blocksNewAction() || bodyClip == BodyClip.HIT_REACT) {
            tickBodyAction(target);
            // 二阶段允许在普通近战/圣裁期间安全并行释放一项独立悬剑技（反刃/转阶/唤醒/失衡期间不叠加）
            if (VesperAnimationState.canOverlapMeleeAndSword(getPhase())
                && !phase2Pending
                && (bodyClip == BodyClip.SWORD_ATTACK || bodyClip == BodyClip.HOLY_VERDICT)
                && getSwordSkill() == SwordSkill.NONE
                && target != null) {
                tryStartSwordSkill(target);
            }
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
        if (VesperAnimationState.canPlayPhase2Idle(getPhase(), BodyClip.IDLE, getSwordSkill())) {
            setBodyLocomotion(BodyClip.PHASE2_IDLE);
        } else {
            setBodyLocomotion(BodyClip.IDLE);
        }
    }

    private void startPhaseTransition() {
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
                    if (level() instanceof ServerLevel sl) {
                        WhiteNightNetwork.sendVisualCue(sl, VisualCueS2C.KIND_PHASE2_BURST,
                            this.position().add(0, 1.5, 0), getHorizontalForward(), 4.5F, true);
                    }
                }
                if (t == 29) playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.78F);
            }
            case SWORD_ATTACK -> {
                this.getNavigation().stop();
                if (target != null && t <= 7) facePosition(target.position());
                if (t == 8) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 1.1F, 1.05F);
                    emitSlashArcCue(WhiteNightConfig.MELEE_REACH.get().floatValue());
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
            case HOLY_VERDICT -> {
                if (target != null && (t <= 7 || (t >= 14 && t <= 19) || (t >= 25 && t <= 31))) {
                    facePosition(target.position());
                }
                // [3, 7] 限定踏步追近（走服务端物理碰撞，不穿墙不瞬移）
                if (VesperAnimationState.isInInclusiveWindow(t, 3, 7) && target != null) {
                    double dist = this.distanceTo(target);
                    if (dist > 2.4) {
                        Vec3 step = target.position().subtract(this.position());
                        Vec3 horiz = new Vec3(step.x, 0.0, step.z);
                        if (horiz.lengthSqr() > 1.0e-4) {
                            Vec3 v = horiz.normalize().scale(0.52);
                            this.setDeltaMovement(v.x, this.getDeltaMovement().y, v.z);
                        }
                    } else {
                        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
                    }
                } else {
                    this.getNavigation().stop();
                }

                if (t == 9) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 1.15F, 1.12F);
                    emitSlashArcCue(4.3F);
                }
                if (VesperAnimationState.isInInclusiveWindow(t, 9, 11)) {
                    performMeleeConeHit(4.3, 0.15,
                        WhiteNightConfig.HOLY_VERDICT_DAMAGE_1.get().floatValue() * phaseDamageMult(),
                        0.25, seg1HitSet);
                }
                if (t == 20) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.28F);
                    emitSlashArcCue(4.4F);
                }
                if (VesperAnimationState.isInInclusiveWindow(t, 20, 22)) {
                    performMeleeConeHit(4.4, 0.15,
                        WhiteNightConfig.HOLY_VERDICT_DAMAGE_2.get().floatValue() * phaseDamageMult(),
                        0.30, seg2HitSet);
                }
                if (t == 27) {
                    playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME, 1.1F, 1.45F);
                }
                if (t == 33 && !silverWaveFired) {
                    silverWaveFired = true;
                    fireHolyVerdictSilverWave();
                }
                if (VesperAnimationState.isInInclusiveWindow(t, 33, 35)) {
                    performMeleeConeHit(4.6, 0.20,
                        WhiteNightConfig.HOLY_VERDICT_DAMAGE_3.get().floatValue() * phaseDamageMult(),
                        0.55, seg3HitSet);
                }
            }
            case GUARD_START -> {
                this.getNavigation().stop();
                if (target != null) facePosition(target.position());
                if (t == 0) playSoundCue(SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 1.25F);
            }
            case GUARD_HOLD -> {
                this.getNavigation().stop();
                if (target != null) facePosition(target.position());
            }
            case GUARD_COUNTER -> {
                this.getNavigation().stop();
                if (t == 5) {
                    if (!performSafeCounterFlankShift()) {
                        // 攻击者已死亡/离开/跨维度：安全取消反击
                        setIdleLocomotion();
                        return;
                    }
                }
                if (t == 9) {
                    playSoundCue(SoundEvents.PLAYER_ATTACK_CRIT, 1.25F, 1.18F);
                    playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 1.15F, 1.32F);
                    emitSlashArcCue(4.6F);
                }
                if (VesperAnimationState.isInInclusiveWindow(t, 9, 11)) {
                    performMeleeConeHit(4.6, 0.05,
                        WhiteNightConfig.GUARD_COUNTER_DAMAGE.get().floatValue() * phaseDamageMult(),
                        0.65, seg1HitSet);
                }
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
                setIdleLocomotion();
            }
        } else {
            this.entityData.set(DATA_BODY_ELAPSED, nextTick);
        }
    }

    private void emitSlashArcCue(float reach) {
        if (level() instanceof ServerLevel sl) {
            Vec3 origin = this.position().add(0.0, 1.55, 0.0);
            WhiteNightNetwork.sendVisualCue(sl, VisualCueS2C.KIND_SLASH_ARC,
                origin, getHorizontalForward(), reach, getPhase() >= 2);
        }
    }

    /** 圣裁第 33t 一次性银白剑气（墙体阻挡，单段每目标最多命中一次）。 */
    private void fireHolyVerdictSilverWave() {
        if (!(level() instanceof ServerLevel sl)) return;
        double waveRange = WhiteNightConfig.HOLY_VERDICT_WAVE_RANGE.get();
        Vec3 start = this.position().add(0.0, 1.5, 0.0);
        Vec3 dir = getHorizontalForward();
        Vec3 rawEnd = start.add(dir.scale(waveRange));
        BlockHitResult hit = sl.clip(new ClipContext(start, rawEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : rawEnd;
        double actualLen = start.distanceTo(end);

        playSoundCue(SoundEvents.PLAYER_ATTACK_STRONG, 1.25F, 1.22F);
        playSoundCue(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 1.35F);
        WhiteNightNetwork.sendVisualCue(sl, VisualCueS2C.KIND_SILVER_WAVE,
            start, dir, (float) actualLen, getPhase() >= 2);

        AABB search = new AABB(start, end).inflate(1.6, 1.6, 1.6);
        float dmg = WhiteNightConfig.HOLY_VERDICT_DAMAGE_3.get().floatValue() * phaseDamageMult();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, search)) {
            if (!isValidDamageTarget(e) || seg3HitSet.contains(e.getUUID())) continue;
            Vec3 center = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            double proj = center.subtract(start).dot(dir);
            if (proj < 0.0 || proj > actualLen + 0.6) continue;
            Vec3 closest = start.add(dir.scale(Mth.clamp(proj, 0.0, actualLen)));
            if (center.distanceToSqr(closest) <= 1.45 * 1.45) {
                seg3HitSet.add(e.getUUID());
                e.hurt(sl.damageSources().mobAttack(this), dmg);
                e.push(dir.x * 0.45, 0.14, dir.z * 0.45);
            }
        }
    }

    /**
     * 白夜反刃第 5t 服务端安全侧移：
     * - 攻击者死亡/离开 > 12 格/跨维度 -> 返回 false 取消反击；
     * - 有安全侧翼落点 -> 侧移并朝向攻击者；
     * - 无安全落点 -> 原地保留反斩（返回 true）。
     */
    private boolean performSafeCounterFlankShift() {
        if (!(level() instanceof ServerLevel sl) || guardAttackerUuid == null) return false;
        Entity ent = sl.getEntity(guardAttackerUuid);
        if (!(ent instanceof LivingEntity attacker) || !isValidCombatTarget(attacker)) {
            return false;
        }
        if (attacker.level() != sl || attacker.distanceToSqr(this) > 144.0) {
            return false;
        }

        Vec3 fromAtk = this.position().subtract(attacker.position());
        Vec3 horiz = new Vec3(fromAtk.x, 0.0, fromAtk.z);
        Vec3 forward = horiz.lengthSqr() > 1.0e-4 ? horiz.normalize() : getHorizontalForward().scale(-1);
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);

        Vec3[] candidates = new Vec3[] {
            attacker.position().add(side.scale(2.15)).subtract(forward.scale(0.55)),
            attacker.position().subtract(side.scale(2.15)).subtract(forward.scale(0.55)),
            attacker.position().subtract(forward.scale(2.1))
        };

        for (Vec3 cand : candidates) {
            Vec3 safe = findSafeStandingSpot(sl, cand);
            if (safe != null) {
                this.teleportTo(safe.x, safe.y, safe.z);
                this.setDeltaMovement(Vec3.ZERO);
                facePosition(attacker.position());
                playSoundCue(SoundEvents.ENDERMAN_TELEPORT, 0.75F, 1.55F);
                return true;
            }
        }
        // 无安全侧翼时原地反斩
        facePosition(attacker.position());
        return true;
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
                e.push(hDir.x * kb, 0.10, hDir.z * kb);
            }
        }
    }

    // ==================== 独立悬剑技能系统（剑牢 / 御剑巡猎 / 六剑归一） ====================

    private void tickSwordSkill() {
        SwordSkill skill = getSwordSkill();
        if (skill == SwordSkill.NONE) return;
        if (!(level() instanceof ServerLevel sl) || activeAnchors == null) {
            cancelSwordCast();
            return;
        }

        int t = getSwordElapsed();
        int activeMask = getActiveSwordMask();
        int detached = VesperAnimationState.computeDetachedMask(skill, activeMask, t);
        this.entityData.set(DATA_DETACHED_SWORD_MASK, detached);

        switch (skill) {
            case SWORD_PRISON -> tickSwordPrison(sl, t);
            case SWORD_HUNT -> tickSwordHunt(sl, t, activeMask);
            case SWORD_CONVERGENCE -> tickSwordConvergence(sl, t);
            default -> {}
        }

        int nextTick = t + 1;
        if (nextTick >= skill.durationTicks) {
            finishSwordCast();
        } else {
            this.entityData.set(DATA_SWORD_ELAPSED, nextTick);
        }
    }

    private void tickSwordPrison(ServerLevel sl, int t) {
        if (t == 28 || t == 30 || t == 32) {
            playSoundCue(SoundEvents.ANVIL_LAND, 0.55F, 1.65F);
        }
        // FIELD_ON [32, 70)：仅六边形边缘接触伤害（允许跳跃与位移脱离）
        if (t >= 32 && t < 70) {
            Vec3d[] verts = activeAnchors.floorVertices;
            // 按六边形顺时针连接顺序取出顶点
            Vec3d[] ring = new Vec3d[6];
            for (int k = 0; k < 6; k++) {
                ring[k] = verts[SwordSlot.PRISON_VERTEX_ORDER[k].index];
            }
            double r = WhiteNightConfig.SWORD_PRISON_RADIUS.get();
            Vec3d c = activeAnchors.origin;
            AABB box = new AABB(c.x() - r - 1.5, c.y() - 2.0, c.z() - r - 1.5,
                c.x() + r + 1.5, c.y() + 3.2, c.z() + r + 1.5);
            long now = sl.getGameTime();
            int interval = WhiteNightConfig.SWORD_PRISON_EDGE_INTERVAL_TICKS.get();
            float dmg = WhiteNightConfig.SWORD_PRISON_EDGE_DAMAGE.get().floatValue() * phaseDamageMult();

            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!isValidDamageTarget(e)) continue;
                // 允许玩家跳离地面结界高度
                if (e.getY() > c.y() + 2.25 || e.getY() + e.getBbHeight() < c.y() - 0.5) continue;
                double edgeDist = minDistanceToPolygonEdgesXZ(e.getX(), e.getZ(), ring);
                if (edgeDist <= 0.72) {
                    long last = prisonEdgeCooldowns.getOrDefault(e.getUUID(), Long.MIN_VALUE);
                    if (now - last >= interval) {
                        prisonEdgeCooldowns.put(e.getUUID(), now);
                        e.hurt(sl.damageSources().indirectMagic(this, this), dmg);
                        playSoundCue(SoundEvents.AMETHYST_BLOCK_HIT, 0.7F, 1.55F);
                    }
                }
            }
        }
        if (t == 70) {
            playSoundCue(SoundEvents.TRIDENT_RETURN, 0.9F, 1.15F);
        }
    }

    private void tickSwordHunt(ServerLevel sl, int t, int activeMask) {
        for (int h = 0; h < 3; h++) {
            SwordSlot slot = SwordSlot.HUNT_SLOTS[h];
            if ((activeMask & slot.bit) == 0) continue;
            int detach = slot.detachTick(SwordSkill.SWORD_HUNT);
            int reacquire = slot.huntReacquireTick();
            int strike = slot.huntStrikeTick();

            if (t == detach) {
                playSoundCue(SoundEvents.TRIDENT_THROW, 0.95F, 1.35F);
            }
            if (t == reacquire) {
                UUID targetId = huntTargetUuids[h];
                if (targetId != null) {
                    Entity ent = sl.getEntity(targetId);
                    if (ent instanceof LivingEntity le && isValidCombatTarget(le)
                        && le.level() == sl && le.distanceToSqr(this) <= 26.0 * 26.0
                        && this.hasLineOfSight(le)) {
                        activeAnchors.huntRefreshPoints[h] = new Vec3d(
                            le.getX(), le.getY() + le.getBbHeight() * 0.55, le.getZ()
                        );
                        activeAnchors.huntHasRefresh[h] = true;
                        WhiteNightNetwork.sendSwordCastToTracking(this, buildSwordCastPacket(false));
                    }
                }
            }
            if (t == strike && !huntBladeHitDone[h]) {
                huntBladeHitDone[h] = true;
                Vec3d tgt = (activeAnchors.huntHasRefresh[h] && activeAnchors.huntRefreshPoints[h] != null)
                    ? activeAnchors.huntRefreshPoints[h]
                    : activeAnchors.huntStrikePoints[h];
                if (tgt == null) continue;
                Vec3 targetPt = new Vec3(tgt.x(), tgt.y(), tgt.z());
                // 从骑士肩翼到目标点做墙体遮挡检查（不穿墙）
                Vec3 from = this.position().add(0.0, 2.1, 0.0);
                BlockHitResult wallHit = sl.clip(new ClipContext(from, targetPt,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                Vec3 effectivePt = wallHit.getType() != HitResult.Type.MISS ? wallHit.getLocation() : targetPt;
                playSoundCue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.45F);

                if (wallHit.getType() == HitResult.Type.MISS || effectivePt.distanceToSqr(targetPt) <= 1.2 * 1.2) {
                    float dmg = WhiteNightConfig.SWORD_HUNT_DAMAGE.get().floatValue() * phaseDamageMult();
                    AABB box = new AABB(targetPt, targetPt).inflate(1.45);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                        if (!isValidDamageTarget(e)) continue;
                        if (e.getBoundingBox().inflate(0.55).distanceToSqr(targetPt) <= 1.45 * 1.45) {
                            e.hurt(sl.damageSources().mobAttack(this), dmg);
                            break; // 每柄每轮最多一次有效命中
                        }
                    }
                }
            }
        }
    }

    private void tickSwordConvergence(ServerLevel sl, int t) {
        if (t == 18) playSoundCue(SoundEvents.TRIDENT_THROW, 1.1F, 0.95F);
        if (t == 48) playSoundCue(SoundEvents.BEACON_POWER_SELECT, 1.25F, 1.35F);
        if (t == 62) playSoundCue(SoundEvents.TRIDENT_RIPTIDE_3, 1.2F, 1.10F);

        // 69-71t 落点冲击：竖直路径求交（屋顶/墙体可遮挡）+ 5 格半径每目标一次魔法伤害与轻度击退
        if (t >= 69 && t <= 71) {
            if (convergenceResolvedImpact == null) {
                Vec3 top = new Vec3(activeAnchors.origin.x(), activeAnchors.origin.y() + 6.4, activeAnchors.origin.z());
                Vec3 bottom = new Vec3(activeAnchors.origin.x(), activeAnchors.origin.y() + 0.1, activeAnchors.origin.z());
                BlockHitResult hit = sl.clip(new ClipContext(top, bottom,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                Vec3 resolved = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : bottom;
                convergenceResolvedImpact = new Vec3d(resolved.x, resolved.y, resolved.z);
            }
            if (!convergenceImpactCueSent) {
                convergenceImpactCueSent = true;
                Vec3 imp = new Vec3(convergenceResolvedImpact.x(), convergenceResolvedImpact.y(), convergenceResolvedImpact.z());
                playSoundCue(SoundEvents.GENERIC_EXPLODE, 0.9F, 1.25F);
                playSoundCue(SoundEvents.ANVIL_LAND, 1.0F, 0.78F);
                WhiteNightNetwork.sendVisualCue(sl, VisualCueS2C.KIND_CONVERGENCE_IMPACT,
                    imp, getHorizontalForward(), WhiteNightConfig.CONVERGENCE_RADIUS.get().floatValue(), getPhase() >= 2);
            }

            double r = WhiteNightConfig.CONVERGENCE_RADIUS.get();
            Vec3 imp = new Vec3(convergenceResolvedImpact.x(), convergenceResolvedImpact.y(), convergenceResolvedImpact.z());
            Vec3 losOrigin = imp.add(0.0, 0.85, 0.0);
            AABB box = new AABB(imp.x - r, imp.y - 1.5, imp.z - r, imp.x + r, imp.y + 3.2, imp.z + r);
            float dmg = WhiteNightConfig.CONVERGENCE_DAMAGE.get().floatValue() * phaseDamageMult();
            double kb = WhiteNightConfig.CONVERGENCE_KNOCKBACK.get();

            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!isValidDamageTarget(e) || swordAoEHitSet.contains(e.getUUID())) continue;
                double dx = e.getX() - imp.x;
                double dz = e.getZ() - imp.z;
                if (dx * dx + dz * dz > r * r) continue;
                // 墙体遮挡校验
                Vec3 targetEye = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                BlockHitResult wall = sl.clip(new ClipContext(losOrigin, targetEye,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (wall.getType() != HitResult.Type.MISS) continue;

                swordAoEHitSet.add(e.getUUID());
                if (e.hurt(sl.damageSources().indirectMagic(this, this), dmg)) {
                    Vec3 push = new Vec3(dx, 0.0, dz);
                    Vec3 pDir = push.lengthSqr() > 1.0e-4 ? push.normalize() : getHorizontalForward();
                    e.push(pDir.x * kb, 0.28, pDir.z * kb);
                }
            }
        }
        if (t == 80) playSoundCue(SoundEvents.TRIDENT_RETURN, 1.0F, 1.05F);
    }

    private void finishSwordCast() {
        this.entityData.set(DATA_SWORD_SKILL, SwordSkill.NONE.id);
        this.entityData.set(DATA_SWORD_ELAPSED, 0);
        this.entityData.set(DATA_ACTIVE_SWORD_MASK, 0);
        this.entityData.set(DATA_DETACHED_SWORD_MASK, 0);
        this.activeCastId = null;
        this.activeAnchors = null;
        this.swordAoEHitSet.clear();
        this.prisonEdgeCooldowns.clear();
        this.convergenceResolvedImpact = null;
        this.convergenceImpactCueSent = false;
    }

    private void cancelSwordCast() {
        boolean hadCast = getSwordSkill() != SwordSkill.NONE && activeCastId != null;
        if (hadCast && !level().isClientSide) {
            WhiteNightNetwork.sendSwordCastToTracking(this, buildSwordCastPacket(true));
        }
        finishSwordCast();
    }

    private SwordCastSyncS2C buildSwordCastPacket(boolean cancelled) {
        Anchors a = activeAnchors;
        Vec3d origin = a != null ? a.origin : new Vec3d(getX(), getY(), getZ());
        float heading = a != null ? (float) a.headingRad : (float) Math.toRadians(this.yBodyRot);
        Vec3d[] verts = a != null ? a.floorVertices : new Vec3d[6];
        Vec3d[] strikes = a != null ? a.huntStrikePoints : new Vec3d[3];
        Vec3d[] refreshes = a != null ? a.huntRefreshPoints : new Vec3d[3];
        boolean[] hasRef = a != null ? a.huntHasRefresh : new boolean[3];
        return new SwordCastSyncS2C(
            this.getId(),
            activeCastId != null ? activeCastId : UUID.randomUUID(),
            activeCastSeq,
            getSwordSkill().id,
            getSwordElapsed(),
            getPhase(),
            getActiveSwordMask(),
            cancelled,
            origin.x(), origin.y(), origin.z(),
            heading,
            verts, strikes, refreshes, hasRef
        );
    }

    // ==================== 战斗走位与技能调度 ====================

    private void handleCombatMovementAndDecision(LivingEntity target) {
        double dist = this.distanceTo(target);
        facePosition(target.position());

        boolean swordBusy = getSwordSkill() != SwordSkill.NONE;
        boolean canStartMelee = globalActionCooldown <= 0
            && (!swordBusy || VesperAnimationState.canOverlapMeleeAndSword(getPhase()));
        boolean canStartSword = globalActionCooldown <= 0 && !swordBusy && !phase2Pending;

        // 1. 优先判定悬剑技能（远/中距离或二阶段压迫）
        if (canStartSword) {
            if (tryStartSwordSkill(target)) {
                globalActionCooldown = 12;
                if (!VesperAnimationState.canOverlapMeleeAndSword(getPhase())) {
                    this.getNavigation().stop();
                    return;
                }
            }
        }

        // 2. 近战技能与白夜反刃调度
        if (canStartMelee) {
            // 白夜反刃：近距离对峙时有概率举剑架势
            if (cdGuard <= 0 && dist <= 5.5 && this.random.nextFloat() < 0.22F) {
                startGuard();
                return;
            }
            // ① 圣裁：8 格内三连斩
            if (cdHolyVerdict <= 0 && dist <= WhiteNightConfig.HOLY_VERDICT_TRIGGER_RANGE.get() && this.hasLineOfSight(target)) {
                startHolyVerdict();
                return;
            }
            // 普通攻击：4 格内偏锋斩
            if (meleeCooldown <= 0 && dist <= WhiteNightConfig.MELEE_REACH.get() && this.hasLineOfSight(target)) {
                startSwordAttack();
                return;
            }
        }

        // 3. 敏捷步态追击（不抢占技能，保持压迫感）
        double desiredDist = 3.0;
        if (dist > desiredDist) {
            boolean shouldRun = dist > 6.5;
            double speed = shouldRun ? WhiteNightConfig.RUN_SPEED.get() : WhiteNightConfig.WALK_SPEED.get();
            setAttr(Attributes.MOVEMENT_SPEED, speed);
            this.getNavigation().moveTo(target, 1.0);
            BodyClip moveClip = shouldRun ? BodyClip.RUN : BodyClip.WALK;
            setBodyLocomotion(moveClip);
            footstepTicker++;
            int stepMod = shouldRun ? 9 : 14;
            if (footstepTicker % stepMod == 0 && onGround()) {
                playSoundCue(SoundEvents.IRON_GOLEM_STEP, 0.45F, shouldRun ? 1.35F : 1.15F);
            }
        } else {
            this.getNavigation().stop();
            setIdleLocomotion();
        }
    }

    private boolean tryStartSwordSkill(LivingEntity target) {
        double dist = this.distanceTo(target);
        // ⑤ 六剑归一：冷却好且 16 格内可见目标
        if (cdConvergence <= 0 && dist <= WhiteNightConfig.CONVERGENCE_TRIGGER_RANGE.get() && this.hasLineOfSight(target)) {
            if (startSwordConvergence(target.position())) {
                return true;
            }
        }
        // ② 剑牢：14 格内可见目标
        if (cdSwordPrison <= 0 && dist <= WhiteNightConfig.SWORD_PRISON_TRIGGER_RANGE.get() && this.hasLineOfSight(target)) {
            if (startSwordPrison(target.position())) {
                return true;
            }
        }
        // ③ 御剑巡猎：20 格内
        if (cdSwordHunt <= 0 && dist <= WhiteNightConfig.SWORD_HUNT_TRIGGER_RANGE.get()) {
            if (startSwordHunt(target)) {
                return true;
            }
        }
        return false;
    }

    private void startSwordAttack() {
        seg1HitSet.clear();
        meleeCooldown = WhiteNightConfig.MELEE_COOLDOWN_TICKS.get();
        globalActionCooldown = 10;
        setBodyAction(BodyClip.SWORD_ATTACK, true);
    }

    private void startHolyVerdict() {
        seg1HitSet.clear();
        seg2HitSet.clear();
        seg3HitSet.clear();
        silverWaveFired = false;
        cdHolyVerdict = WhiteNightConfig.HOLY_VERDICT_COOLDOWN_TICKS.get();
        globalActionCooldown = 14;
        setBodyAction(BodyClip.HOLY_VERDICT, true);
    }

    private void startGuard() {
        guardCounterTriggered = false;
        guardAttackerUuid = null;
        cdGuard = WhiteNightConfig.GUARD_COOLDOWN_TICKS.get();
        globalActionCooldown = 12;
        setBodyAction(BodyClip.GUARD_START, true);
    }

    /** 启动 ② 剑牢：服务端探地校验全部 6 个六边形顶点，不合格则起手前取消。 */
    private boolean startSwordPrison(Vec3 targetPos) {
        if (!(level() instanceof ServerLevel sl)) return false;
        double headingRad = Math.toRadians(this.yBodyRot);
        Vec3 centerGround = probeGroundPoint(sl, targetPos);
        if (centerGround == null) return false;

        Vec3d origin = new Vec3d(centerGround.x, centerGround.y, centerGround.z);
        Vec3d[] rawVerts = VesperBladeTrajectory.computePrisonHexVertices(
            origin, headingRad, WhiteNightConfig.SWORD_PRISON_RADIUS.get()
        );
        Vec3d[] resolvedVerts = new Vec3d[6];
        for (int i = 0; i < 6; i++) {
            Vec3 vGround = probeGroundPoint(sl, new Vec3(rawVerts[i].x(), centerGround.y, rawVerts[i].z()));
            if (vGround == null) return false; // 任一顶点无安全落点 -> 施法前整套取消
            resolvedVerts[i] = new Vec3d(vGround.x, vGround.y, vGround.z);
        }

        commitSwordCast(
            SwordSkill.SWORD_PRISON,
            SwordSlot.ALL_MASK,
            new Anchors(origin, headingRad, resolvedVerts, new Vec3d[3], new Vec3d[3], new boolean[3])
        );
        cdSwordPrison = WhiteNightConfig.SWORD_PRISON_COOLDOWN_TICKS.get();
        playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME, 1.1F, 1.2F);
        return true;
    }

    /** 启动 ③ 御剑巡猎：最多锁定 3 名不同目标，按距离再按 UUID 排序，绝不重复锁定同一玩家。 */
    private boolean startSwordHunt(@Nullable LivingEntity fallbackTarget) {
        if (!(level() instanceof ServerLevel sl)) return false;
        double range = WhiteNightConfig.SWORD_HUNT_TRIGGER_RANGE.get();
        AABB box = this.getBoundingBox().inflate(range, 12.0, range);
        List<LivingEntity> candidates = new ArrayList<>();
        for (Player p : sl.getEntitiesOfClass(Player.class, box)) {
            if (isValidCombatTarget(p) && this.distanceToSqr(p) <= range * range) {
                candidates.add(p);
            }
        }
        // 单机/非玩家测试目标兜底
        if (candidates.isEmpty() && fallbackTarget != null && isValidCombatTarget(fallbackTarget)
            && this.distanceToSqr(fallbackTarget) <= range * range) {
            candidates.add(fallbackTarget);
        }
        if (candidates.isEmpty()) return false;

        candidates.sort(Comparator
            .comparingDouble((LivingEntity e) -> e.distanceToSqr(this))
            .thenComparing(Entity::getUUID));

        Vec3d[] strikes = new Vec3d[3];
        Vec3d[] refreshes = new Vec3d[3];
        boolean[] hasRef = new boolean[3];
        int mask = 0;
        for (int h = 0; h < 3; h++) {
            huntTargetUuids[h] = null;
            huntBladeHitDone[h] = false;
            if (h < candidates.size()) {
                LivingEntity tgt = candidates.get(h);
                huntTargetUuids[h] = tgt.getUUID();
                strikes[h] = new Vec3d(tgt.getX(), tgt.getY() + tgt.getBbHeight() * 0.55, tgt.getZ());
                mask |= SwordSlot.HUNT_SLOTS[h].bit;
            }
        }
        if (mask == 0) return false;

        Vec3d origin = new Vec3d(getX(), getY(), getZ());
        commitSwordCast(
            SwordSkill.SWORD_HUNT,
            mask,
            new Anchors(origin, Math.toRadians(this.yBodyRot), new Vec3d[6], strikes, refreshes, hasRef)
        );
        cdSwordHunt = WhiteNightConfig.SWORD_HUNT_COOLDOWN_TICKS.get();
        playSoundCue(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.38F);
        return true;
    }

    /** 启动 ⑤ 六剑归一：锁定服务端验证地面落点，全程不追踪玩家瞬移。 */
    private boolean startSwordConvergence(Vec3 targetPos) {
        if (!(level() instanceof ServerLevel sl)) return false;
        Vec3 ground = probeGroundPoint(sl, targetPos);
        if (ground == null) return false;

        Vec3d origin = new Vec3d(ground.x, ground.y, ground.z);
        commitSwordCast(
            SwordSkill.SWORD_CONVERGENCE,
            SwordSlot.ALL_MASK,
            new Anchors(origin, Math.toRadians(this.yBodyRot), new Vec3d[6], new Vec3d[3], new Vec3d[3], new boolean[3])
        );
        cdConvergence = WhiteNightConfig.CONVERGENCE_COOLDOWN_TICKS.get();
        playSoundCue(SoundEvents.BEACON_AMBIENT, 1.15F, 1.25F);
        return true;
    }

    private void commitSwordCast(SwordSkill skill, int activeMask, Anchors anchors) {
        this.activeCastId = UUID.randomUUID();
        this.activeCastSeq = ++actionSeqCounter;
        this.activeAnchors = anchors;
        this.swordAoEHitSet.clear();
        this.prisonEdgeCooldowns.clear();
        this.convergenceResolvedImpact = null;
        this.convergenceImpactCueSent = false;

        this.entityData.set(DATA_SWORD_SKILL, skill.id);
        this.entityData.set(DATA_SWORD_SEQ, activeCastSeq);
        this.entityData.set(DATA_SWORD_ELAPSED, 0);
        this.entityData.set(DATA_ACTIVE_SWORD_MASK, activeMask);
        this.entityData.set(DATA_DETACHED_SWORD_MASK, 0);

        WhiteNightNetwork.sendSwordCastToTracking(this, buildSwordCastPacket(false));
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
        return switch (name) {
            case "sword_attack" -> { startSwordAttack(); yield true; }
            case "holy_verdict" -> { startHolyVerdict(); yield true; }
            case "guard" -> { startGuard(); yield true; }
            case "guard_counter" -> {
                guardCounterTriggered = true;
                guardAttackerUuid = target != null ? target.getUUID() : null;
                seg1HitSet.clear();
                setBodyAction(BodyClip.GUARD_COUNTER, true);
                yield true;
            }
            case "guard_fail" -> {
                setBodyAction(BodyClip.GUARD_FAIL, true);
                yield true;
            }
            case "sword_prison" -> {
                cancelSwordCast();
                yield startSwordPrison(aimPos);
            }
            case "sword_hunt" -> {
                cancelSwordCast();
                yield startSwordHunt(target);
            }
            case "sword_convergence" -> {
                cancelSwordCast();
                yield startSwordConvergence(aimPos);
            }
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
        double leash = WhiteNightConfig.LEASH_RANGE.get();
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

    private static double minDistanceToPolygonEdgesXZ(double px, double pz, Vec3d[] ring) {
        double bestSq = Double.MAX_VALUE;
        for (int i = 0; i < ring.length; i++) {
            Vec3d a = ring[i];
            Vec3d b = ring[(i + 1) % ring.length];
            double abx = b.x() - a.x();
            double abz = b.z() - a.z();
            double lenSq = abx * abx + abz * abz;
            double t = lenSq > 1.0e-6 ? Mth.clamp(((px - a.x()) * abx + (pz - a.z()) * abz) / lenSq, 0.0, 1.0) : 0.0;
            double cx = a.x() + abx * t;
            double cz = a.z() + abz * t;
            double dx = px - cx;
            double dz = pz - cz;
            bestSq = Math.min(bestSq, dx * dx + dz * dz);
        }
        return Math.sqrt(bestSq);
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
        controllers.add(new AnimationController<>(this, "swords", 1, this::swordsPredicate));
    }

    private PlayState bodyPredicate(AnimationState<VesperCantorEntity> state) {
        BodyClip clip = getBodyClip();
        int seq = getBodySeq();

        // 若处于二阶段且空闲无悬剑技，自动展示 phase2_idle（此时 swords 控制器停播，零冲突）
        if (VesperAnimationState.canPlayPhase2Idle(getPhase(), clip, getSwordSkill())) {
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

    private PlayState swordsPredicate(AnimationState<VesperCantorEntity> state) {
        BodyClip bodyClip = getBodyClip();
        SwordSkill skill = getSwordSkill();
        // 死亡与转阶独占全骨骼，悬剑层立即让出控制权
        if (skill == SwordSkill.NONE || bodyClip == BodyClip.DEATH || bodyClip == BodyClip.PHASE_TRANSITION) {
            clientLastSwordSeq = -1;
            return PlayState.STOP;
        }
        int seq = getSwordSeq();
        if (seq != clientLastSwordSeq) {
            clientLastSwordSeq = seq;
            state.getController().forceAnimationReset();
        }
        return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(skill.clipName));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
