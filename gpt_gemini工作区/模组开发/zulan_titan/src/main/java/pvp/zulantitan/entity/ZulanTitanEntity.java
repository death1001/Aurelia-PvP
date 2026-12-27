package pvp.zulantitan.entity;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import pvp.zulantitan.ZulanAllyUtil;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 祖蓝泰坦 · 断线守卫（支持野生六格中立 Boss 与 0.55x 友方微型伴战泰坦双模式）。
 *
 * - 野生模式：默认沉眠中立，玩家攻击后进入敌对状态；30% 过载全图播报；击杀后向击杀方全队发放瞬回+护盾+120s「泰坦协议」增益，并掉落微型召唤器、反应核与基础补给。
 * - 友方微型模式（OwnableEntity）：350 HP、全技能伤害为原版 1/3、体型 0.55x、不限时直至战毁、紧随主人作战、完整接入 Aurelia-PvP 友军豁免体系。
 */
public class ZulanTitanEntity extends PathfinderMob implements GeoEntity, OwnableEntity {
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

    private static final EntityDataAccessor<Boolean> DATA_MINI_ALLY =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
        SynchedEntityData.defineId(ZulanTitanEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(
        Component.translatable("bossbar.zulan_titan.normal"),
        BossEvent.BossBarColor.BLUE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    boolean arenaGuard = false;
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
    private int miniAgeTicks = 0;
    private boolean deathCleanupDone = false;

    private Vec3 dashDirection = Vec3.ZERO;
    private Vec3 punchImpactPos = Vec3.ZERO;
    private float lockedSkillYaw = 0.0F;
    private int footstepTicker = 0;

    private int clientLastBodySeq = -1;
    private int clientLastFormSeq = -1;
    private int clientLastPassiveSeq = -1;

    public ZulanTitanEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
        this.bossBar.setVisible(false);
        if (!level.isClientSide) {
            applyConfiguredAttributes(false);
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

    private void applyConfiguredAttributes(boolean mini) {
        if (mini) {
            setAttr(Attributes.MAX_HEALTH, ZulanConfig.MINI_TITAN_HEALTH.get());
            setAttr(Attributes.ARMOR, ZulanConfig.MINI_TITAN_ARMOR.get());
            setAttr(Attributes.ARMOR_TOUGHNESS, ZulanConfig.MINI_TITAN_TOUGHNESS.get());
            setAttr(Attributes.KNOCKBACK_RESISTANCE, ZulanConfig.MINI_TITAN_KB_RESIST.get());
            setAttr(Attributes.MOVEMENT_SPEED, ZulanConfig.WALK_SPEED.get() * 1.08);
            setAttr(Attributes.ATTACK_DAMAGE, ZulanConfig.MELEE_DAMAGE.get() * ZulanConfig.MINI_TITAN_DAMAGE_SCALE.get());
            setAttr(Attributes.FOLLOW_RANGE, 32.0D);
        } else {
            setAttr(Attributes.MAX_HEALTH, ZulanConfig.MAX_HEALTH.get());
            setAttr(Attributes.ARMOR, ZulanConfig.ARMOR.get());
            setAttr(Attributes.ARMOR_TOUGHNESS, ZulanConfig.ARMOR_TOUGHNESS.get());
            setAttr(Attributes.KNOCKBACK_RESISTANCE, ZulanConfig.KNOCKBACK_RESISTANCE.get());
            setAttr(Attributes.MOVEMENT_SPEED, ZulanConfig.WALK_SPEED.get());
            setAttr(Attributes.ATTACK_DAMAGE, ZulanConfig.MELEE_DAMAGE.get());
            setAttr(Attributes.FOLLOW_RANGE, ZulanConfig.LEASH_RANGE.get());
        }
        if (this.getHealth() > this.getMaxHealth() || this.tickCount == 0) {
            this.setHealth(this.getMaxHealth());
        }
    }

    private void setAttr(Attribute attr, double val) {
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

        this.entityData.define(DATA_MINI_ALLY, false);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_MINI_ALLY.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions base = super.getDimensions(pose);
        if (isMiniAlly()) {
            float sc = getRenderScale();
            return base.scale(sc, sc);
        }
        return base;
    }

    @Override
    protected void registerGoals() {
        // 由服务端状态机权威驱动
    }

    // ==================== 友方微型模式配置（OwnableEntity） ====================

    public void configureAsFriendlyMini(Player owner) {
        this.entityData.set(DATA_MINI_ALLY, true);
        this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        this.entityData.set(DATA_HOSTILE, true);
        this.xpReward = 0;
        this.bossBar.setVisible(false);
        this.bossBar.removeAllPlayers();
        applyConfiguredAttributes(true);
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
        this.setCustomName(Component.translatable("entity.zulan_titan.mini_titan_named", owner.getDisplayName())
            .withStyle(ChatFormatting.AQUA));
        this.setCustomNameVisible(true);
        setBodyClip(BodyClip.WAKE_ALERT, 1.2F, false);
        playSfx(ZulanTitanMod.SFX_WAKE_ALERT.get(), 0.80F, 1.18F);
    }

    public boolean isMiniAlly() {
        return this.entityData.get(DATA_MINI_ALLY);
    }

    public float getRenderScale() {
        return isMiniAlly() ? ZulanConfig.MINI_TITAN_RENDER_SCALE.get().floatValue() : 1.0F;
    }

    public float getSkillDamageScale() {
        return isMiniAlly() ? ZulanConfig.MINI_TITAN_DAMAGE_SCALE.get().floatValue() : 1.0F;
    }

    private float getVfxScale() {
        return isMiniAlly() ? 0.58F : 1.0F;
    }

    private float getShakeScale() {
        return isMiniAlly() ? 0.35F : 1.0F;
    }

    @Override
    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    @Override
    @Nullable
    public LivingEntity getOwner() {
        UUID id = getOwnerUUID();
        if (id == null) return null;
        if (level() instanceof ServerLevel sl && sl.getServer() != null) {
            ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(id);
            if (sp != null) return sp;
        }
        return level().getPlayerByUUID(id);
    }

    public BodyClip getBodyClip() { return BodyClip.byId(this.entityData.get(DATA_BODY_CLIP)); }
    public int getBodySeq() { return this.entityData.get(DATA_BODY_SEQ); }
    public int getBodyElapsed() { return this.entityData.get(DATA_BODY_ELAPSED); }
    public float getBodySpeed() { return this.entityData.get(DATA_BODY_SPEED); }
    public FormPhase getFormPhase() { return FormPhase.byId(this.entityData.get(DATA_FORM_PHASE)); }
    public int getFormSeq() { return this.entityData.get(DATA_FORM_SEQ); }
    public int getFormElapsed() { return this.entityData.get(DATA_FORM_ELAPSED); }
    public int getPassiveSeq() { return this.entityData.get(DATA_PASSIVE_SEQ); }
    public int getPassiveElapsed() { return this.entityData.get(DATA_PASSIVE_ELAPSED); }
    public boolean isHostile() { return this.entityData.get(DATA_HOSTILE); }
    public boolean isBasicMelee() { return this.entityData.get(DATA_BASIC_MELEE); }
    public float getBeamBaseYaw() { return this.entityData.get(DATA_BEAM_BASE_YAW); }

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
        playSfx(ZulanTitanMod.SFX_ADAPTIVE_PLATE.get(), isMiniAlly() ? 0.65F : 0.90F, isMiniAlly() ? 1.15F : 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "adaptive_armor_flash", position(), flatForward(), getVfxScale(), 0.25F * getShakeScale(), 6);
        }
    }

    // ==================== 受击、仇恨建立与自适应装甲 ====================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isDeadOrDying() || this.isInvulnerableTo(source)) {
            return false;
        }
        Entity direct = source.getEntity();
        if (direct == this) return false;
        if (direct instanceof ZulanSatelliteEntity sat && this.uuid.equals(sat.getOwnerUuid())) {
            return false;
        }
        // 友方微型泰坦免疫主人及所有队友误伤
        if (isMiniAlly() && direct != null && ZulanAllyUtil.areAllies(this, direct)) {
            return false;
        }

        float finalAmount = amount;
        boolean bypassAll = source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL);

        if (!level().isClientSide && !bypassAll) {
            if (getFormPhase().isExposedVulnerable()) {
                finalAmount *= ZulanConfig.EXPOSED_DAMAGE_MULTIPLIER.get().floatValue();
            }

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

            if (direct instanceof LivingEntity attacker && isValidHostileCandidate(attacker)) {
                registerAggro(attacker, Math.max(5.0, finalAmount));
            }
        }

        boolean hurtOk = super.hurt(source, finalAmount);

        if (hurtOk && !level().isClientSide && !this.isDeadOrDying()) {
            BodyClip clip = getBodyClip();
            if (hitReactCooldown <= 0 && (clip == BodyClip.IDLE || clip == BodyClip.WALK) && finalAmount >= 12.0F) {
                setBodyClip(BodyClip.HIT_REACT, 1.0F, false);
                hitReactCooldown = 60;
            }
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
        if (isMiniAlly()) {
            if (getTarget() == null || !isValidHostileCandidate(getTarget())) {
                setTarget(attacker);
            }
            return;
        }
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
        if (!isMiniAlly()) {
            this.bossBar.setVisible(true);
        }
        if (target != null) {
            faceTowards(target.position(), 180.0F);
        }
        setBodyClip(BodyClip.WAKE_ALERT, 1.0F, false);
        playSfx(ZulanTitanMod.SFX_WAKE_ALERT.get(), 1.05F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "wake_pulse", position(), flatForward(), getVfxScale(), 0.55F * getShakeScale(), 12);
        }
    }

    public void forceAwakenAndAggro(@Nullable LivingEntity target) {
        if (level().isClientSide) return;
        this.entityData.set(DATA_HOSTILE, true);
        this.noTargetTicks = 0;
        if (target != null && target.isAlive() && isValidHostileCandidate(target)) {
            aggroTable.merge(target.getUUID(), 50.0, Double::sum);
            setTarget(target);
        }
        beginWakeAlert(target);
    }

    public void resetToDormant() {
        if (level().isClientSide || isMiniAlly()) return;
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

    public boolean debugTriggerSkill(String name, @Nullable LivingEntity target) {
        if (level().isClientSide) return false;
        this.entityData.set(DATA_HOSTILE, true);
        if (!isMiniAlly()) this.bossBar.setVisible(true);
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
                playSfx(ZulanTitanMod.SFX_OVERLOAD_EXHAUSTED.get(), 1.00F, 1.0F);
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

        // 友方微型泰坦：默认不限时（lifetimeTicks==0）；若用户配置了正数则按时长停机
        if (isMiniAlly()) {
            miniAgeTicks++;
            int maxLife = ZulanConfig.MINI_TITAN_LIFETIME_TICKS.get();
            if (maxLife > 0 && miniAgeTicks >= maxLife) {
                this.setHealth(0.0F);
                this.die(damageSources().genericKill());
                return;
            }
        }

        int bodyElapsed = getBodyElapsed() + 1;
        this.entityData.set(DATA_BODY_ELAPSED, bodyElapsed);
        int formElapsed = getFormElapsed() + 1;
        this.entityData.set(DATA_FORM_ELAPSED, formElapsed);
        int passiveElapsed = getPassiveElapsed();
        if (passiveElapsed < 40) {
            this.entityData.set(DATA_PASSIVE_ELAPSED, passiveElapsed + 1);
        }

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
        if (!isMiniAlly()) {
            updateBossBar();
        }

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

        if (isMiniAlly()) {
            tickFriendlyMiniAI();
            return;
        }

        if (!isHostile()) {
            tickNeutralDormant();
            return;
        }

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

        if (getFormPhase() == FormPhase.OVERLOAD_EXPOSED_HOLD && getFormElapsed() < 80) {
            this.getNavigation().stop();
            faceTowards(target.position(), 4.5F);
            setBodyClipIfDifferent(BodyClip.IDLE, 0.75F);
            return;
        }

        double dist = this.distanceTo(target);
        if (globalSkillLockTicks <= 0 && trySelectAndCastSkill(target, dist)) {
            return;
        }
        tickCombatLocomotion(target, dist);
    }

    // ==================== 友方微型泰坦跟随与护航 AI ====================

    private void tickFriendlyMiniAI() {
        LivingEntity owner = getOwner();
        double tpDist = ZulanConfig.MINI_TITAN_FOLLOW_TELEPORT_DIST.get();

        // 若主人离太远，优先瞬移归队防走丢
        if (owner != null && owner.isAlive() && owner.level() == this.level()) {
            double ownerDist = this.distanceTo(owner);
            if (ownerDist > tpDist) {
                Vec3 back = owner.position().add(owner.getLookAngle().multiply(-1, 0, -1).normalize().scale(2.5));
                this.moveTo(back.x, owner.getY(), back.z, owner.getYRot(), 0.0F);
                this.getNavigation().stop();
                this.setTarget(null);
                return;
            }
        }

        LivingEntity target = resolveFriendlyMiniTarget(owner);
        if (target != null) {
            setTarget(target);
            if (getFormPhase() == FormPhase.OVERLOAD_EXPOSED_HOLD && getFormElapsed() < 60) {
                this.getNavigation().stop();
                faceTowards(target.position(), 6.0F);
                setBodyClipIfDifferent(BodyClip.IDLE, 0.75F);
                return;
            }
            double dist = this.distanceTo(target);
            if (globalSkillLockTicks <= 0 && trySelectAndCastSkill(target, dist)) {
                return;
            }
            tickCombatLocomotion(target, dist);
            return;
        }

        // 无敌对目标：紧随主人待命
        setTarget(null);
        if (owner != null && owner.isAlive() && owner.level() == this.level()) {
            double ownerDist = this.distanceTo(owner);
            if (ownerDist > 4.2) {
                boolean run = ownerDist > 8.5;
                setAttr(Attributes.MOVEMENT_SPEED, (run ? ZulanConfig.RUN_SPEED.get() : ZulanConfig.WALK_SPEED.get()) * 1.12);
                this.getNavigation().moveTo(owner, 1.0);
                faceTowards(owner.position(), 14.0F);
                setBodyClipIfDifferent(run ? BodyClip.RUN : BodyClip.WALK, 1.12F);
                tickFootsteps(run ? 10 : 16);
            } else {
                this.getNavigation().stop();
                setBodyClipIfDifferent(BodyClip.IDLE, 1.0F);
            }
        } else {
            this.getNavigation().stop();
            setBodyClipIfDifferent(BodyClip.IDLE, 1.0F);
        }
    }

    @Nullable
    private LivingEntity resolveFriendlyMiniTarget(@Nullable LivingEntity owner) {
        double r = ZulanConfig.MINI_TITAN_AGGRO_RADIUS.get();
        double rSq = r * r;
        Vec3 anchor = (owner != null && owner.isAlive() && owner.level() == this.level()) ? owner.position() : position();

        // 1. 主人刚攻击或刚被攻击的目标最优先
        if (owner != null) {
            LivingEntity hurtBy = owner.getLastHurtByMob();
            if (isValidHostileCandidate(hurtBy) && hurtBy.position().distanceToSqr(anchor) <= rSq * 1.3) return hurtBy;
            LivingEntity hurt = owner.getLastHurtMob();
            if (isValidHostileCandidate(hurt) && hurt.position().distanceToSqr(anchor) <= rSq * 1.3) return hurt;
        }
        // 2. 攻击过本微型泰坦的目标
        LivingEntity fromAggro = resolvePrimaryTarget();
        if (fromAggro != null && fromAggro.position().distanceToSqr(anchor) <= rSq * 1.3) return fromAggro;

        // 3. 主动索敌 18 格内非友军玩家或敌怪（不打沉眠野生祖蓝）
        List<LivingEntity> list = level().getEntitiesOfClass(LivingEntity.class,
            new AABB(anchor.x - r, anchor.y - 10, anchor.z - r, anchor.x + r, anchor.y + 10, anchor.z + r),
            e -> isValidHostileCandidate(e) && (e instanceof Player || e instanceof Enemy));
        return list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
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
        if (e.level() != this.level()) return false;
        if (isMiniAlly()) {
            if (!ZulanAllyUtil.isValidFriendlyUnitTarget(this, e)) return false;
            if (e instanceof ZulanTitanEntity zt && !zt.isMiniAlly() && !zt.isHostile()) return false;
        }
        return true;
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
            if (!isMiniAlly() && homePos != null && le.position().distanceToSqr(homePos) > leashSq * 1.44) {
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

        if (isMiniAlly()) {
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(maxRange))) {
                if (isValidHostileCandidate(e) && (e instanceof Player || e instanceof Enemy || aggroTable.containsKey(e.getUUID()) || e == getTarget())) {
                    result.add(e);
                }
            }
            result.sort(Comparator.comparingDouble(this::distanceToSqr));
            return result;
        }

        for (UUID id : aggroTable.keySet()) {
            Entity raw = sl.getEntity(id);
            if (raw instanceof LivingEntity le && isValidHostileCandidate(le) && le.distanceToSqr(this) <= rSq) {
                result.add(le);
            }
        }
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
        double speedMult = (overloaded ? ZulanConfig.OVERLOAD_SPEED_MULTIPLIER.get() : 1.0) * (isMiniAlly() ? 1.12 : 1.0);
        boolean shouldRun = dist > (isMiniAlly() ? 6.0 : 8.0) || overloaded;
        double baseSpeed = shouldRun ? ZulanConfig.RUN_SPEED.get() : ZulanConfig.WALK_SPEED.get();
        setAttr(Attributes.MOVEMENT_SPEED, baseSpeed * speedMult);

        float angleDiff = computeYawDiffTo(target.position());
        if (dist < 6.0 && Math.abs(angleDiff) > 68.0F && getDeltaMovement().horizontalDistanceSqr() < 0.008) {
            this.getNavigation().stop();
            setBodyClip(angleDiff > 0 ? BodyClip.TURN_RIGHT : BodyClip.TURN_LEFT, 1.0F, false);
            return;
        }

        double stopDist = isMiniAlly() ? 2.4 : 3.6;
        if (dist > stopDist) {
            this.getNavigation().moveTo(target, 1.0);
            faceTowards(target.position(), shouldRun ? 15.0F : 10.0F);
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
            playSfx(ZulanTitanMod.SFX_FOOTSTEP_HEAVY.get(), isMiniAlly() ? 0.32F : 0.62F,
                (isMiniAlly() ? 1.20F : 0.92F) + random.nextFloat() * 0.14F);
            if (!isMiniAlly() && level() instanceof ServerLevel sl) {
                ZulanNetwork.sendCameraShake(sl, position(), 0.18F, 4, 15.0F);
            }
        }
    }

    // ==================== 五大主动技能 + 普通近战（按 getSkillDamageScale 自动 1/3 缩放） ====================

    private int maxAllowedSatellites() {
        return isMiniAlly() ? ZulanConfig.MINI_TITAN_MAX_SATELLITES.get() : ZulanConfig.MAX_SATELLITES.get();
    }

    private boolean trySelectAndCastSkill(LivingEntity target, double dist) {
        if (cdDeployOrbs <= 0 && countAliveSatellites() < maxAllowedSatellites() && dist <= 22.0) {
            startDeployOrbs();
            return true;
        }
        double pullRange = ZulanConfig.GRAVITY_PULL_RADIUS.get() * (isMiniAlly() ? 0.72 : 1.0);
        if (cdGravityPull <= 0 && dist >= 4.0 && dist <= pullRange - 1.0) {
            startGravityPull(target);
            return true;
        }
        if (cdChargeDash <= 0 && dist >= 6.5 && dist <= 20.0) {
            startChargeDash(target);
            return true;
        }
        double punchRange = ZulanConfig.GROUND_PUNCH_RADIUS.get() * (isMiniAlly() ? 0.72 : 1.0);
        if (cdGroundPunch <= 0 && dist <= punchRange * 0.85) {
            startGroundPunch(target);
            return true;
        }
        double sweepRange = ZulanConfig.LIGHT_SWEEP_RANGE.get() * (isMiniAlly() ? 0.75 : 1.0);
        if (cdLightSweep <= 0 && dist >= 4.5 && dist <= sweepRange - 1.5) {
            startLightSweep(target);
            return true;
        }
        double reach = ZulanConfig.MELEE_REACH.get() * (isMiniAlly() ? 0.70 : 1.0);
        if (meleeCooldown <= 0 && dist <= reach) {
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

    private DamageSource makeCombatDamage(boolean magic) {
        LivingEntity credit = isMiniAlly() && getOwner() != null ? getOwner() : this;
        return magic ? damageSources().indirectMagic(this, credit) : damageSources().mobAttack(credit);
    }

    private void tickActiveSkill(BodyClip clip, int t) {
        ServerLevel sl = (ServerLevel) level();
        LivingEntity target = getTarget();
        float dmgScale = getSkillDamageScale();

        if (clip == BodyClip.GROUND_PUNCH && isBasicMelee()) {
            this.getNavigation().stop();
            if (t <= 14 && target != null) faceTowards(target.position(), 16.0F);
            if (t == 17) {
                float rScale = getRenderScale();
                Vec3 hitCenter = position().add(flatForward().scale(2.8 * rScale)).add(0, 1.6 * rScale, 0);
                float dmg = ZulanConfig.MELEE_DAMAGE.get().floatValue() * dmgScale;
                for (LivingEntity e : getHostileTargets(ZulanConfig.MELEE_REACH.get() * rScale + 1.0)) {
                    if (e.position().distanceTo(hitCenter) <= 3.4 * Math.max(0.75, rScale)) {
                        e.hurt(makeCombatDamage(false), dmg);
                        Vec3 kb = e.position().subtract(position()).normalize().scale(0.85 * Math.max(0.65, rScale));
                        e.push(kb.x, 0.30, kb.z);
                        e.hurtMarked = true;
                    }
                }
                playSfx(ZulanTitanMod.SFX_FOOTSTEP_HEAVY.get(), isMiniAlly() ? 0.65F : 0.95F, isMiniAlly() ? 1.05F : 0.78F);
                ZulanNetwork.sendCameraShake(sl, hitCenter, 0.55F * getShakeScale(), 7, 20.0F);
            }
            if (t >= 34) {
                setBodyClip(BodyClip.IDLE, 1.0F, false);
            }
            return;
        }

        switch (clip) {
            case CHARGE_DASH -> tickChargeDash(sl, target, t, dmgScale);
            case GROUND_PUNCH -> tickGroundPunch(sl, target, t, dmgScale);
            case LIGHT_SWEEP -> tickLightSweep(sl, t, dmgScale);
            case GRAVITY_PULL -> tickGravityPull(sl, target, t, dmgScale);
            case DEPLOY_ORBS -> tickDeployOrbs(sl, t);
            default -> {}
        }

        if (t >= clip.durationTicks) {
            setBodyClip(BodyClip.IDLE, 1.0F, false);
        }
    }

    private void tickChargeDash(ServerLevel sl, @Nullable LivingEntity target, int t, float dmgScale) {
        if (t < 8) {
            this.getNavigation().stop();
            if (target != null) faceTowards(target.position(), 20.0F);
            dashDirection = flatForward();
        } else if (t == 8) {
            if (target != null) faceTowards(target.position(), 35.0F);
            dashDirection = flatForward();
            playSfx(ZulanTitanMod.SFX_CHARGE_DASH.get(), isMiniAlly() ? 0.72F : 1.05F, isMiniAlly() ? 1.15F : 1.0F);
            ZulanNetwork.sendCameraShake(sl, position(), 0.45F * getShakeScale(), 8, 26.0F);
        } else if (t == 12) {
            Vec3 chest = position().add(0, 2.7 * getRenderScale(), 0);
            ZulanNetwork.sendVfxBurst(sl, "charge_dash_burst", chest, dashDirection, 1.15F * getVfxScale(), 0.95F * getShakeScale(), 14);
        }

        if (t >= 12 && t <= 23) {
            this.getNavigation().stop();
            double spd = ZulanConfig.CHARGE_DASH_SPEED.get() * (isMiniAlly() ? 0.85 : 1.0)
                * (getFormPhase().isOverloadedCombat() ? ZulanConfig.OVERLOAD_SPEED_MULTIPLIER.get() : 1.0);
            this.setDeltaMovement(dashDirection.x * spd, this.getDeltaMovement().y, dashDirection.z * spd);
            this.hurtMarked = true;

            AABB hitBox = this.getBoundingBox().inflate(isMiniAlly() ? 0.95 : 1.35, 0.4, isMiniAlly() ? 0.95 : 1.35);
            float dmg = ZulanConfig.CHARGE_DASH_DAMAGE.get().floatValue() * dmgScale;
            double kb = ZulanConfig.CHARGE_DASH_KNOCKBACK.get() * (isMiniAlly() ? 0.65 : 1.0);
            for (LivingEntity e : getHostileTargets(8.0)) {
                if (skillHitSet.contains(e.getUUID())) continue;
                if (e.getBoundingBox().intersects(hitBox)) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(makeCombatDamage(false), dmg);
                    Vec3 side = e.position().subtract(position());
                    Vec3 push = new Vec3(dashDirection.x * 0.7 + side.x * 0.3, 0.0, dashDirection.z * 0.7 + side.z * 0.3);
                    if (push.lengthSqr() > 1e-4) push = push.normalize();
                    e.setDeltaMovement(push.x * kb, isMiniAlly() ? 0.45 : 0.62, push.z * kb);
                    e.hurtMarked = true;
                    ZulanNetwork.sendVfxBurst(sl, "charge_dash_impact", e.position().add(0, 1.2, 0), dashDirection, 1.05F * getVfxScale(), 1.25F * getShakeScale(), 12);
                }
            }
            if (this.horizontalCollision) {
                this.setDeltaMovement(Vec3.ZERO);
            }
        } else if (t > 23 && t <= 30) {
            Vec3 m = getDeltaMovement();
            this.setDeltaMovement(m.x * 0.65, m.y, m.z * 0.65);
        }
    }

    private void tickGroundPunch(ServerLevel sl, @Nullable LivingEntity target, int t, float dmgScale) {
        this.getNavigation().stop();
        if (t <= 16 && target != null) {
            faceTowards(target.position(), 14.0F);
        }
        double rangeScale = isMiniAlly() ? 0.68 : 1.0;
        if (t == 24) {
            punchImpactPos = position().add(flatForward().scale(2.5 * getRenderScale()));
            playSfx(ZulanTitanMod.SFX_GROUND_PUNCH.get(), isMiniAlly() ? 0.78F : 1.15F, isMiniAlly() ? 1.15F : 0.96F);
            String waveFx = getFormPhase().isOverloadedCombat() ? "ground_punch_wave_overload" : "ground_punch_wave";
            ZulanNetwork.sendVfxBurst(sl, waveFx, punchImpactPos, flatForward(), 1.15F * getVfxScale(), 1.50F * getShakeScale(), 16);

            float directDmg = ZulanConfig.GROUND_PUNCH_DIRECT_DAMAGE.get().floatValue() * dmgScale;
            for (LivingEntity e : getHostileTargets(6.0)) {
                if (e.position().distanceTo(punchImpactPos) <= 3.6 * rangeScale) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(makeCombatDamage(false), directDmg);
                    Vec3 out = e.position().subtract(punchImpactPos);
                    Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0, out.z).normalize() : flatForward();
                    e.setDeltaMovement(dir.x * 0.95 * rangeScale, 0.48, dir.z * 0.95 * rangeScale);
                    e.hurtMarked = true;
                }
            }
        } else if (t >= 25 && t <= 37) {
            double maxR = ZulanConfig.GROUND_PUNCH_RADIUS.get() * rangeScale;
            double frac = (t - 24) / 13.0;
            double curR = 1.8 + (maxR - 1.8) * frac;
            double prevR = Math.max(0.0, curR - 1.9);
            double jumpClear = ZulanConfig.GROUND_PUNCH_JUMP_CLEAR_HEIGHT.get();
            float waveDmg = ZulanConfig.GROUND_PUNCH_WAVE_DAMAGE.get().floatValue() * dmgScale;

            for (LivingEntity e : getHostileTargets(maxR + 3.0)) {
                if (skillHitSet.contains(e.getUUID())) continue;
                double dx = e.getX() - punchImpactPos.x;
                double dz = e.getZ() - punchImpactPos.z;
                double hDist = Math.sqrt(dx * dx + dz * dz);
                double dy = e.getY() - punchImpactPos.y;
                if (hDist >= prevR && hDist <= curR && dy >= -1.5 && dy < jumpClear) {
                    skillHitSet.add(e.getUUID());
                    e.hurt(makeCombatDamage(false), waveDmg);
                    Vec3 dir = hDist > 1e-4 ? new Vec3(dx / hDist, 0, dz / hDist) : flatForward();
                    e.setDeltaMovement(dir.x * 0.85 * rangeScale, 0.42, dir.z * 0.85 * rangeScale);
                    e.hurtMarked = true;
                }
            }
        }
    }

    private void tickLightSweep(ServerLevel sl, int t, float dmgScale) {
        this.getNavigation().stop();
        this.setYRot(lockedSkillYaw);
        this.yBodyRot = lockedSkillYaw;
        this.yHeadRot = lockedSkillYaw;

        if (t == 6) {
            playSfx(ZulanTitanMod.SFX_LIGHT_SWEEP_CHARGE.get(), isMiniAlly() ? 0.65F : 0.95F, isMiniAlly() ? 1.15F : 1.0F);
            ZulanNetwork.sendVfxBurst(sl, "light_sweep_charge", computeApproxLensPos(), flatForward(), 1.05F * getVfxScale(), 0.35F * getShakeScale(), 14);
        } else if (t == 22) {
            playSfx(ZulanTitanMod.SFX_LIGHT_SWEEP_BEAM.get(), isMiniAlly() ? 0.72F : 1.10F, isMiniAlly() ? 1.12F : 1.0F);
            ZulanNetwork.sendCameraShake(sl, position(), 1.05F * getShakeScale(), 30, 32.0F);
        } else if (t > 22 && t < 53 && t % 2 == 0) {
            float prog = ZulanAnimationState.lightSweepProgress(t);
            double arc = ZulanConfig.LIGHT_SWEEP_ARC_DEGREES.get();
            double sweepOffsetDeg = (prog - 0.5) * arc;
            double yawRad = Math.toRadians(lockedSkillYaw + sweepOffsetDeg);
            Vec3 dir = new Vec3(-Math.sin(yawRad), -0.10, Math.cos(yawRad)).normalize();

            Vec3 origin = computeApproxLensPos();
            double range = ZulanConfig.LIGHT_SWEEP_RANGE.get() * (isMiniAlly() ? 0.72 : 1.0);
            Vec3 end = origin.add(dir.scale(range));
            HitResult hit = sl.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                end = hit.getLocation();
            }

            float dmg = ZulanConfig.LIGHT_SWEEP_DAMAGE.get().floatValue() * dmgScale;
            long now = sl.getGameTime();
            double segLen = origin.distanceTo(end);
            double hitRad = isMiniAlly() ? 1.25 : 1.75;
            for (LivingEntity e : getHostileTargets(range + 2.0)) {
                Long lastHit = beamHitCooldowns.get(e.getUUID());
                if (lastHit != null && now - lastHit < 8L) continue;
                Vec3 toE = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(origin);
                double proj = toE.dot(dir);
                if (proj < 0.6 || proj > segLen + 0.6) continue;
                Vec3 closest = origin.add(dir.scale(proj));
                if (closest.distanceToSqr(e.position().add(0, e.getBbHeight() * 0.5, 0)) <= hitRad * hitRad) {
                    beamHitCooldowns.put(e.getUUID(), now);
                    e.hurt(makeCombatDamage(true), dmg);
                    e.setSecondsOnFire(2);
                    Vec3 kb = dir.scale(0.55);
                    e.push(kb.x, 0.22, kb.z);
                    e.hurtMarked = true;
                }
            }
        }
    }

    private void tickGravityPull(ServerLevel sl, @Nullable LivingEntity target, int t, float dmgScale) {
        this.getNavigation().stop();
        if (t <= 14 && target != null) {
            faceTowards(target.position(), 12.0F);
        }
        double rScale = isMiniAlly() ? 0.68 : 1.0;
        if (t == 9) {
            playSfx(ZulanTitanMod.SFX_GRAVITY_PULL.get(), isMiniAlly() ? 0.70F : 1.05F, isMiniAlly() ? 1.15F : 1.0F);
            ZulanNetwork.sendVfxBurst(sl, "gravity_pull_field", position(), flatForward(), 1.10F * getVfxScale(), 0.55F * getShakeScale(), 22);
        }
        if (t >= 10 && t <= 31 && t % 2 == 0) {
            double pullR = ZulanConfig.GRAVITY_PULL_RADIUS.get() * rScale;
            double strength = ZulanConfig.GRAVITY_PULL_STRENGTH.get() * (isMiniAlly() ? 0.75 : 1.0);
            Vec3 center = position().add(0, 1.0, 0);
            boolean overloaded = getFormPhase().isOverloadedCombat();

            Vec3 right = flatForward().cross(new Vec3(0, 1, 0)).normalize();
            float sc = getRenderScale();
            Vec3 palmL = position().add(0, 3.3 * sc, 0).add(right.scale(-2.1 * sc)).add(flatForward().scale(1.4 * sc));
            Vec3 palmR = position().add(0, 3.3 * sc, 0).add(right.scale(2.1 * sc)).add(flatForward().scale(1.4 * sc));

            int idx = 0;
            for (LivingEntity e : getHostileTargets(pullR)) {
                Vec3 toBoss = center.subtract(e.position());
                double d = toBoss.length();
                if (d > 2.4 * rScale && d <= pullR) {
                    Vec3 pull = toBoss.normalize().scale(strength);
                    Vec3 cur = e.getDeltaMovement();
                    e.setDeltaMovement(
                        Mth.clamp(cur.x + pull.x, -0.85, 0.85),
                        Mth.clamp(cur.y + 0.05, -0.5, 0.42),
                        Mth.clamp(cur.z + pull.z, -0.85, 0.85)
                    );
                    e.hurtMarked = true;
                    Vec3 palm = (idx++ % 2 == 0) ? palmL : palmR;
                    ZulanNetwork.sendBeamLink(sl, 1, palm, e.position().add(0, 1.0, 0), overloaded, 5);
                }
            }
        }
        if (t == 40) {
            ZulanNetwork.sendVfxBurst(sl, "wake_pulse", position(), flatForward(), 1.15F * getVfxScale(), 0.65F * getShakeScale(), 8);
        }
        if (t == 51) {
            playSfx(ZulanTitanMod.SFX_GRAVITY_SLAM.get(), isMiniAlly() ? 0.78F : 1.15F, isMiniAlly() ? 1.15F : 1.0F);
            ZulanNetwork.sendVfxBurst(sl, "gravity_slam_ring", position(), flatForward(), 1.20F * getVfxScale(), 1.60F * getShakeScale(), 16);

            double slamR = ZulanConfig.GRAVITY_SLAM_RADIUS.get() * rScale;
            float dmg = ZulanConfig.GRAVITY_SLAM_DAMAGE.get().floatValue() * dmgScale;
            for (LivingEntity e : getHostileTargets(slamR)) {
                e.hurt(makeCombatDamage(false), dmg);
                Vec3 out = e.position().subtract(position());
                Vec3 dir = out.horizontalDistanceSqr() > 1e-4 ? new Vec3(out.x, 0, out.z).normalize() : flatForward();
                e.setDeltaMovement(dir.x * 1.10 * rScale, isMiniAlly() ? 0.52 : 0.72, dir.z * 1.10 * rScale);
                e.hurtMarked = true;
            }
        }
    }

    private void tickDeployOrbs(ServerLevel sl, int t) {
        this.getNavigation().stop();
        if (t == 14) {
            playSfx(ZulanTitanMod.SFX_DEPLOY_ORBS.get(), isMiniAlly() ? 0.68F : 0.95F, isMiniAlly() ? 1.15F : 1.0F);
        }
        int slot = switch (t) {
            case 18 -> 0;
            case 23 -> 1;
            case 28 -> 2;
            case 33 -> 3;
            default -> -1;
        };
        if (slot >= 0 && slot < maxAllowedSatellites()) {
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
        float sc = getRenderScale();
        Vec3 fwd = flatForward();
        Vec3 right = fwd.cross(new Vec3(0, 1, 0)).normalize();
        double sideSign = (slot % 2 == 0) ? -1.0 : 1.0;
        Vec3 bayPos = position().add(0, 4.4 * sc, 0).add(fwd.scale(-1.1 * sc)).add(right.scale(sideSign * 1.15 * sc));

        ZulanSatelliteEntity sat = ZulanTitanMod.ZULAN_SATELLITE.get().create(sl);
        if (sat == null) return;
        sat.moveTo(bayPos.x, bayPos.y, bayPos.z, this.getYRot(), 0.0F);
        sat.bindToTitan(this.uuid, slot, getOwnerUUID(), isMiniAlly());
        sat.setDeltaMovement(right.scale(sideSign * 0.42).add(0, 0.30, 0).add(fwd.scale(-0.2)));
        sl.addFreshEntity(sat);
        satelliteSlots[slot] = sat.getUUID();

        ZulanNetwork.sendVfxBurst(sl, "orb_launch_flash", bayPos, right.scale(sideSign), 0.95F * getVfxScale(), 0.30F * getShakeScale(), 6);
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
        if (overloadPhaseLocked || (!isMiniAlly() && !isHostile())) return;
        double ratio = getHealth() / Math.max(1.0, getMaxHealth());
        if (ratio <= ZulanConfig.OVERLOAD_HP_THRESHOLD.get()) {
            overloadPhaseLocked = true;
            enterOverload();
        }
    }

    private void enterOverload() {
        setFormPhase(FormPhase.OVERLOAD_ENTER);
        playSfx(ZulanTitanMod.SFX_OVERLOAD_ENTER.get(), isMiniAlly() ? 0.80F : 1.18F, isMiniAlly() ? 1.12F : 1.0F);
        if (level() instanceof ServerLevel sl) {
            ZulanNetwork.sendVfxBurst(sl, "overload_ignite", position(), flatForward(), 1.25F * getVfxScale(), 1.65F * getShakeScale(), 20);
            if (!isMiniAlly() && ZulanConfig.OVERLOAD_BROADCAST_ENABLED.get() && sl.getServer() != null) {
                Component alert = Component.translatable("message.zulan_titan.overload_broadcast")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                sl.getServer().getPlayerList().broadcastSystemMessage(alert, false);
            }
        }
    }

    private void tickFormPhaseMachine(int elapsed) {
        FormPhase phase = getFormPhase();
        switch (phase) {
            case NORMAL -> {}
            case OVERLOAD_ENTER -> {
                if (elapsed >= phase.durationTicks) setFormPhase(FormPhase.OVERLOAD_LOOP);
            }
            case OVERLOAD_LOOP -> {
                if (elapsed >= ZulanConfig.OVERLOAD_DURATION_TICKS.get() || (!isMiniAlly() && !isHostile())) {
                    setFormPhase(FormPhase.OVERLOAD_EXHAUSTED);
                    playSfx(ZulanTitanMod.SFX_OVERLOAD_EXHAUSTED.get(), isMiniAlly() ? 0.68F : 1.00F, isMiniAlly() ? 1.12F : 1.0F);
                    if (level() instanceof ServerLevel sl) {
                        ZulanNetwork.sendCameraShake(sl, position(), 0.50F * getShakeScale(), 10, 24.0F);
                    }
                }
            }
            case OVERLOAD_EXHAUSTED -> {
                if (elapsed >= phase.durationTicks) setFormPhase(FormPhase.OVERLOAD_EXPOSED_HOLD);
            }
            case OVERLOAD_EXPOSED_HOLD -> {
                if (!isMiniAlly() && !isHostile()) {
                    setFormPhase(FormPhase.OVERLOAD_EXIT);
                } else if (elapsed >= ZulanConfig.EXPOSED_HOLD_DURATION_TICKS.get()) {
                    setFormPhase(FormPhase.OVERLOAD_REIGNITE);
                    playSfx(ZulanTitanMod.SFX_OVERLOAD_ENTER.get(), isMiniAlly() ? 0.72F : 1.10F, isMiniAlly() ? 1.15F : 1.05F);
                    if (level() instanceof ServerLevel sl) {
                        ZulanNetwork.sendVfxBurst(sl, "overload_ignite", position(), flatForward(), 1.15F * getVfxScale(), 1.35F * getShakeScale(), 16);
                    }
                }
            }
            case OVERLOAD_REIGNITE -> {
                if (elapsed >= phase.durationTicks) setFormPhase(FormPhase.OVERLOAD_LOOP);
            }
            case OVERLOAD_EXIT -> {
                if (elapsed >= phase.durationTicks) setFormPhase(FormPhase.NORMAL);
            }
        }
    }

    // ==================== 死亡停机倒下 + PvP 团队击杀奖励 ====================

    @Override
    protected boolean shouldDropLoot() {
        return !isMiniAlly();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !deathCleanupDone) {
            deathCleanupDone = true;
            this.aggroTable.clear();
            this.setTarget(null);
            this.getNavigation().stop();
            this.discardAllSatellites();
            this.setBodyClip(BodyClip.DEATH_SHUTDOWN, 1.0F, false);
            this.playSfx(ZulanTitanMod.SFX_DEATH_SHUTDOWN.get(), isMiniAlly() ? 0.75F : 1.15F, isMiniAlly() ? 1.15F : 1.0F);
            if (level() instanceof ServerLevel sl) {
                ZulanNetwork.sendCameraShake(sl, position(), 0.90F * getShakeScale(), 14, 32.0F);
                if (arenaGuard) {
                    TitanArena.defeated(this);
                }
                if (!isMiniAlly()) {
                    grantWildBossKillRewards(sl, source);
                }
            }
        }
        super.die(source);
    }

    private void grantWildBossKillRewards(ServerLevel sl, DamageSource source) {
        ServerPlayer killer = resolveKillerPlayer(source);
        if (killer == null) return;

        List<ServerPlayer> team = ZulanAllyUtil.collectTeammates(killer);
        int protocolDuration = ZulanConfig.PROTOCOL_DURATION_TICKS.get();
        double missingRatio = ZulanConfig.KILL_HEAL_MISSING_RATIO.get();
        int shieldTicks = ZulanConfig.KILL_SHIELD_DURATION_TICKS.get();

        for (ServerPlayer ally : team) {
            // 1. 瞬回 25% 已损生命值（防螳螂捕蝉被收割）
            float missing = Math.max(0.0F, ally.getMaxHealth() - ally.getHealth());
            if (missing > 0.01F && missingRatio > 0.0) {
                ally.heal((float) (missing * missingRatio));
            }
            // 2. 6 点（3 颗心）短时吸收护盾（6 秒）
            if (shieldTicks > 0) {
                ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, shieldTicks, 1, false, true, true));
                ally.setAbsorptionAmount(Math.max(ally.getAbsorptionAmount(), 6.0F));
            }
            // 3. 120 秒全队推进增益「泰坦协议」（关闭原版挡脸气泡，保留右上角 HUD 图标与柔和腰部粒子）
            ally.addEffect(new MobEffectInstance(
                ZulanTitanMod.TITAN_PROTOCOL_EFFECT.get(),
                protocolDuration,
                0,
                true,
                false,
                true
            ));
        }

        if (sl.getServer() != null) {
            Component msg = Component.translatable("message.zulan_titan.kill_broadcast", killer.getDisplayName())
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            sl.getServer().getPlayerList().broadcastSystemMessage(msg, false);
        }
    }

    @Nullable
    private ServerPlayer resolveKillerPlayer(DamageSource source) {
        Entity direct = source.getEntity();
        Entity resolved = ZulanAllyUtil.resolveOwner(direct);
        if (resolved instanceof ServerPlayer sp) return sp;
        LivingEntity credit = this.getKillCredit();
        if (credit instanceof ServerPlayer sp) return sp;
        if (this.lastHurtByPlayer instanceof ServerPlayer sp) return sp;
        return null;
    }

    @Override
    protected void tickDeath() {
        customDeathTicks++;
        if (!level().isClientSide) {
            this.entityData.set(DATA_BODY_ELAPSED, customDeathTicks);
            if (customDeathTicks == 38 && level() instanceof ServerLevel sl) {
                ZulanNetwork.sendVfxBurst(sl, "death_overload_collapse", position(), flatForward(), 1.15F * getVfxScale(), 1.35F * getShakeScale(), 14);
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

    private void updateBossBar() {
        this.bossBar.setProgress(Mth.clamp(getHealth() / Math.max(1.0F, getMaxHealth()), 0.0F, 1.0F));
        this.bossBar.setVisible(!isMiniAlly() && isHostile() && !isDeadOrDying());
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
        if (!isMiniAlly()) {
            this.bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    private void tickClientAmbientParticles() {
        if (isDeadOrDying()) return;
        float sc = getRenderScale();
        CoreMaterial mat = getCoreMaterial(0.0F);
        if (mat == CoreMaterial.OVERLOAD_RED && tickCount % 2 == 0) {
            DustParticleOptions red = new DustParticleOptions(new Vector3f(1.00F, 0.12F, 0.14F), 1.65F * sc);
            double ox = (random.nextDouble() - 0.5) * 2.8 * sc;
            double oz = (random.nextDouble() - 0.5) * 2.8 * sc;
            level().addParticle(red, getX() + ox, getY() + (3.2 + random.nextDouble() * 1.6) * sc, getZ() + oz, 0, 0.08, 0);
        } else if (mat == CoreMaterial.EXHAUSTED_AMBER && tickCount % 2 == 0) {
            DustParticleOptions amber = new DustParticleOptions(new Vector3f(1.00F, 0.62F, 0.08F), 1.55F * sc);
            double ox = (random.nextDouble() - 0.5) * 2.2 * sc;
            double oz = (random.nextDouble() - 0.5) * 2.2 * sc;
            level().addParticle(amber, getX() + ox, getY() + (3.6 + random.nextDouble() * 1.0) * sc, getZ() + oz, 0, 0.11, 0);
        }
    }

    private Vec3 flatForward() {
        double rad = Math.toRadians(this.getYRot());
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    public Vec3 computeApproxLensPos() {
        float sc = getRenderScale();
        return position().add(0, 3.85 * sc, 0).add(flatForward().scale(1.15 * sc));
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
        this.level().playSound(null, this.getX(), this.getY() + 2.8 * getRenderScale(), this.getZ(), sound, this.getSoundSource(), volume, pitch);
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
        double sc = getRenderScale();
        return new AABB(
            getX() - 5.0 * sc, getY() - 0.25, getZ() - 5.0 * sc,
            getX() + 5.0 * sc, getY() + 8.75 * sc, getZ() + 5.0 * sc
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
        tag.putBoolean("ArenaGuard", arenaGuard);
        tag.putBoolean("MiniAlly", isMiniAlly());
        UUID pid = getOwnerUUID();
        if (pid != null) tag.putUUID("OwnerPlayer", pid);
        tag.putInt("MiniAge", miniAgeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HomeX")) {
            homePos = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        }
        this.arenaGuard = tag.getBoolean("ArenaGuard");
        boolean mini = tag.getBoolean("MiniAlly");
        this.entityData.set(DATA_MINI_ALLY, mini);
        if (tag.hasUUID("OwnerPlayer")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("OwnerPlayer")));
        }
        this.miniAgeTicks = tag.getInt("MiniAge");
        if (mini) {
            this.xpReward = 0;
            this.bossBar.setVisible(false);
            applyConfiguredAttributes(true);
            this.refreshDimensions();
        }
        boolean h = tag.getBoolean("Hostile");
        this.entityData.set(DATA_HOSTILE, h);
        this.overloadPhaseLocked = tag.getBoolean("OverloadLocked");
        FormPhase fp = FormPhase.byId(tag.getInt("FormPhase"));
        this.entityData.set(DATA_FORM_PHASE, fp.id);
        this.bossBar.setVisible(!mini && h);
        if (!mini && !h) {
            this.entityData.set(DATA_BODY_CLIP, BodyClip.DORMANT.id);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 3, this::bodyPredicate));
        controllers.add(new AnimationController<>(this, "form", 2, this::formPredicate));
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
