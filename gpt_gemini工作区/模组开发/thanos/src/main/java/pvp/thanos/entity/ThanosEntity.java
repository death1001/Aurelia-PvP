package pvp.thanos.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pvp.thanos.AllyCheck;
import pvp.thanos.ThanosMath;
import pvp.thanos.ThanosMod;
import pvp.thanos.entity.goal.ThanosCombatGoal;
import pvp.thanos.entity.goal.ThanosFollowOwnerGoal;
import pvp.thanos.entity.goal.ThanosHomeStrollGoal;
import pvp.thanos.entity.goal.ThanosOwnerAssistTargetGoal;
import pvp.thanos.network.ThanosVfxPacket;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 灭霸实体（3.0 格高 Boss / 可驯服召唤物）：
 *  - 漫游：围绕生成点半径 16 格游走，僵尸级缓慢压迫感，对中立生物不主动攻击，对玩家只注视
 *  - 锁敌追击：索敌 32 格（>48 格或目标死亡脱离），切 run（walk 1.6 倍速）
 *  - 近战挥拳：3.5 格距离、1.2s 间隔、12 基础伤害、轻微击退
 *  - 六宝石射线：4~20 格、25% 概率、8s CD、直线穿透最多 3 目标（各 8 伤）、遇方块中断
 *  - 闪现：血量 <40% 或距目标 >10 格、5s CD、朝向目标 10 格、最多 5 次安全落点回退
 *  - 力量宝石增伤：10s CD、下一击前 0.5s 紫光蓄力 + 头顶“蓄力”提示、下一击 ×150%（近战/射线同享）
 *  - 死亡亡语打响指：血量归零瞬间不可打断播放 1s snap，结束对半径 10 格造 20 点穿甲可抗性减免伤害 + 推开 3~5 格 + 橙色爆散，不掉宝石
 *  - 驯服：手持【小浣熊的浮木】右键 30% 成功（失败仅耗物品不激怒），驯服后可右键切换坐下/跟随（20 格跟随半径）
 */
public class ThanosEntity extends PathfinderMob implements GeoEntity, OwnableEntity {

    public static final int ACT_NONE   = 0;
    public static final int ACT_ATTACK = 1;
    public static final int ACT_BEAM   = 2;
    public static final int ACT_BLINK  = 3;
    public static final int ACT_SNAP   = 4;
    public static final int ACT_JUMP   = 5;

    public static final int DYING_SNAP_TICKS = 20; // 1.0 秒不可打断亡语前摇

    private static final DustParticleOptions PURPLE_POWER_DUST =
            new DustParticleOptions(new Vector3f(0.75F, 0.25F, 1.0F), 1.35F);

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_SEQ =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RUNNING =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TAMED =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SITTING =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POWER_CHARGED =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DYING_SNAP =
            SynchedEntityData.defineId(ThanosEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_IDLE   = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK   = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN    = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation ANIM_JUMP   = RawAnimation.begin().thenPlay("jump");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_BEAM   = RawAnimation.begin().thenLoop("beam");
    private static final RawAnimation ANIM_BLINK  = RawAnimation.begin().thenPlay("blink");
    private static final RawAnimation ANIM_SNAP   = RawAnimation.begin().thenPlay("snap");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID ownerUUID;
    @Nullable
    private BlockPos homePos;
    private int actionTimer = 0;
    private int dyingSnapTimer = 0;
    @Nullable
    private DamageSource pendingFatalSource;
    private boolean deathSnapCompleted = false;
    private int clientLastSeq = -1;
    private boolean showingChargeLabel = false;

    public ThanosEntity(EntityType<? extends ThanosEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.25F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 240.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D) // 普通僵尸级别慢速压迫感
                .add(Attributes.FOLLOW_RANGE, 48.0D)   // 32 格索敌、48 格脱离
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D)
                .add(Attributes.ARMOR, 10.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ThanosCombatGoal(this));
        this.goalSelector.addGoal(2, new ThanosFollowOwnerGoal(this, 1.25D, 4.0F, 20.0F));
        this.goalSelector.addGoal(3, new ThanosHomeStrollGoal(this, 0.85D, 16));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(0, new ThanosOwnerAssistTargetGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, ACT_NONE);
        this.entityData.define(DATA_ACTION_SEQ, 0);
        this.entityData.define(DATA_RUNNING, false);
        this.entityData.define(DATA_TAMED, false);
        this.entityData.define(DATA_SITTING, false);
        this.entityData.define(DATA_POWER_CHARGED, false);
        this.entityData.define(DATA_DYING_SNAP, false);
    }

    // ---------- 状态读写 ----------

    public int getAction() { return this.entityData.get(DATA_ACTION); }
    public int getActionSeq() { return this.entityData.get(DATA_ACTION_SEQ); }
    public boolean isRunningMode() { return this.entityData.get(DATA_RUNNING); }
    public boolean isTamed() { return this.entityData.get(DATA_TAMED); }
    public boolean isOrderedToSit() { return this.entityData.get(DATA_SITTING); }
    public boolean isPowerCharged() { return this.entityData.get(DATA_POWER_CHARGED); }
    public boolean isDyingSnap() { return this.entityData.get(DATA_DYING_SNAP); }

    public void setRunningMode(boolean running) {
        if (!level().isClientSide && this.entityData.get(DATA_RUNNING) != running) {
            this.entityData.set(DATA_RUNNING, running);
        }
    }

    public void setOrderedToSit(boolean sit) {
        if (!level().isClientSide) {
            this.entityData.set(DATA_SITTING, sit);
            if (sit) {
                this.navigation.stop();
                this.setTarget(null);
                this.homePos = this.blockPosition();
            }
        }
    }

    public void setPowerCharged(boolean charged) {
        if (level().isClientSide) return;
        this.entityData.set(DATA_POWER_CHARGED, charged);
        if (charged) {
            if (!this.hasCustomName()) {
                this.setCustomName(Component.literal("§d⚡ 蓄力"));
                this.setCustomNameVisible(true);
                this.showingChargeLabel = true;
            }
        } else if (this.showingChargeLabel) {
            this.setCustomName(null);
            this.setCustomNameVisible(false);
            this.showingChargeLabel = false;
        }
    }

    public BlockPos getHomePos() {
        if (homePos == null) {
            homePos = this.blockPosition();
        }
        return homePos;
    }

    public void setTamedBy(Player player) {
        this.ownerUUID = player.getUUID();
        this.entityData.set(DATA_TAMED, true);
        this.entityData.set(DATA_SITTING, false);
        this.setTarget(null);
        this.homePos = this.blockPosition();
    }

    @Nullable
    @Override
    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    @Nullable
    public LivingEntity getOwnerLiving() {
        if (ownerUUID == null || !(level() instanceof ServerLevel sl)) return null;
        return sl.getServer().getPlayerList().getPlayer(ownerUUID);
    }

    public void startAction(int action, int durationTicks) {
        if (level().isClientSide) return;
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_SEQ, this.entityData.get(DATA_ACTION_SEQ) + 1);
        this.actionTimer = durationTicks;
    }

    // ---------- 战斗技能结算 ----------

    /** 近战挥拳：基础 12 伤（力量宝石增伤 ×150% = 18），命中带轻微击退。 */
    public void executeMeleePunch(LivingEntity target) {
        if (!(level() instanceof ServerLevel sl) || !target.isAlive() || !canAttack(target)) return;
        boolean boosted = isPowerCharged();
        float dmg = boosted ? 18.0F : 12.0F;
        boolean hit = target.hurt(this.damageSources().mobAttack(this), dmg);
        if (hit) {
            Vec3 away = target.position().subtract(this.position()).multiply(1.0D, 0.0D, 1.0D);
            if (away.lengthSqr() > 1.0e-4D) {
                away = away.normalize();
                double kb = boosted ? 0.85D : 0.48D;
                target.push(away.x * kb, boosted ? 0.30D : 0.18D, away.z * kb);
                target.hurtMarked = true;
            }
            if (boosted) {
                setPowerCharged(false);
                sl.playSound(null, target.blockPosition(), ThanosMod.SOUND_POWER_PUNCH.get(), SoundSource.HOSTILE, 1.2F, 0.92F);
                ThanosVfxPacket.sendToTracking(sl, target.getBoundingBox().getCenter(),
                        ThanosVfxPacket.TYPE_POWER_IMPACT, 2.5F, this.getLookAngle());
            }
        }
    }

    /** 六宝石射线：直线穿透最多 3 目标，每目标 8 伤（力量增伤 12 伤），长 20 格，遇方块中断。 */
    public void executeSixStoneBeam(LivingEntity target) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 start = getHandCastOrigin();
        Vec3 dir = target.getBoundingBox().getCenter().subtract(start);
        if (dir.lengthSqr() < 1.0e-5D) dir = this.getLookAngle();

        boolean boosted = isPowerCharged();
        float dmg = boosted ? 12.0F : 8.0F;

        ThanosMath.BeamTrace trace = ThanosMath.traceBeam(
                sl, this, start, dir, 20.0D, 0.75D, 3,
                e -> e != this && e.isAlive() && canAttack(e));

        boolean hitAny = false;
        for (LivingEntity victim : trace.targets()) {
            if (victim.hurt(this.damageSources().mobAttack(this), dmg)) {
                hitAny = true;
            }
        }
        if (boosted && hitAny) {
            setPowerCharged(false);
            ThanosVfxPacket.sendToTracking(sl, trace.end(), ThanosVfxPacket.TYPE_POWER_IMPACT, 2.0F, dir.normalize());
        }

        sl.playSound(null, blockPosition(), ThanosMod.SOUND_SIX_BEAM.get(), SoundSource.HOSTILE, 1.3F, 1.0F);
        ThanosVfxPacket.sendBeamToTracking(sl, start, trace.end(), trace.hitBlock(), 12);
    }

    /** 闪现：固定 10 格向目标瞬移，最多 5 次安全落点回退，原地紫色收缩 + 落点爆散 + blink。 */
    public boolean executeBlinkToward(LivingEntity target) {
        if (!(level() instanceof ServerLevel sl)) return false;
        Vec3 dir = target.position().subtract(this.position());
        Vec3 spot = ThanosMath.findMobBlinkSpot(sl, this, dir, 10.0D, 5);
        if (spot == null) return false;

        Vec3 oldPos = this.position();
        ThanosVfxPacket.sendToTracking(sl, oldPos, ThanosVfxPacket.TYPE_BLINK_OUT, 2.0F, dir.normalize());
        this.teleportTo(spot.x, spot.y, spot.z);
        this.navigation.stop();
        this.startAction(ACT_BLINK, 8);
        sl.playSound(null, blockPosition(), ThanosMod.SOUND_SPACE_BLINK.get(), SoundSource.HOSTILE, 1.25F, 1.0F);
        ThanosVfxPacket.sendToTracking(sl, spot, ThanosVfxPacket.TYPE_BLINK_IN, 2.2F, dir.normalize());
        return true;
    }

    /** 死亡亡语打响指结算：半径 10 格 20 点伤害（无视护甲，可抗性减免）+ 推开 3~5 格 + 橙色爆散。 */
    private void executeDeathSnapExplosion() {
        if (!(level() instanceof ServerLevel sl)) return;
        double radius = 10.0D;
        AABB box = this.getBoundingBox().inflate(radius, 6.0D, radius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && canAttack(e) && e.distanceTo(this) <= radius);

        DamageSource snapSrc = ThanosMath.snapDamageSource(sl, this);
        Vec3 center = this.position();
        for (LivingEntity v : victims) {
            v.hurt(snapSrc, 20.0F);
            ThanosMath.pushAway3To5Blocks(center, v);
        }
        sl.playSound(null, blockPosition(), ThanosMod.SOUND_SNAP.get(), SoundSource.HOSTILE, 2.0F, 0.95F);
        ThanosVfxPacket.sendToTracking(sl, center.add(0.0D, 1.6D, 0.0D),
                ThanosVfxPacket.TYPE_SNAP_BURST, (float) radius, this.getLookAngle());
    }

    public Vec3 getHandCastOrigin() {
        Vec3 look = this.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (right.lengthSqr() > 1.0e-4D) right = right.normalize();
        // 左手无限手套位置：眼高略下 + 向前 0.9 格 + 向左 0.55 格
        return this.position().add(0.0D, 2.05D, 0.0D)
                .add(look.scale(0.95D))
                .subtract(right.scale(0.55D));
    }

    // ---------- 死亡亡语拦截（不可打断 1 秒 snap） ----------

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDyingSnap()) {
            // 亡语响指 1 秒前摇期间完全不可被打断（仅 /kill 放行）
            return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource cause) {
        if (!level().isClientSide && !deathSnapCompleted
                && !cause.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.setHealth(1.0F);
            this.dead = false;
            this.deathTime = 0;
            this.pendingFatalSource = cause;
            this.dyingSnapTimer = DYING_SNAP_TICKS;
            this.entityData.set(DATA_DYING_SNAP, true);
            this.setPowerCharged(false);
            this.navigation.stop();
            this.setDeltaMovement(Vec3.ZERO);
            this.startAction(ACT_SNAP, DYING_SNAP_TICKS);
            return;
        }
        super.die(cause);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        // 严格遵守设定：死亡不掉落任何无限宝石
    }

    // ---------- 友伤与目标过滤 ----------

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) return false;
        if (target instanceof ThanosIllusionEntity) return false;
        if (target instanceof Player p && p.getUUID().equals(ownerUUID)) return false;
        if (isTamed() && getOwnerLiving() instanceof ServerPlayer owner
                && AllyCheck.isFriendly(owner, target)) return false;
        return true;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (isDyingSnap() || isOrderedToSit()) {
            super.setTarget(null);
            return;
        }
        if (target != null && !canAttack(target)) {
            super.setTarget(null);
            return;
        }
        super.setTarget(target);
        if (!level().isClientSide) {
            setRunningMode(target != null && target.isAlive());
        }
    }

    // ---------- 每 tick ----------

    @Override
    public void aiStep() {
        if (homePos == null && !level().isClientSide) {
            homePos = this.blockPosition();
        }
        if (isDyingSnap()) {
            this.navigation.stop();
            this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);
        }
        super.aiStep();
        if (!level().isClientSide) {
            if (isDyingSnap()) {
                if (level() instanceof ServerLevel sl && this.dyingSnapTimer % 2 == 0) {
                    Vec3 hand = getHandCastOrigin();
                    sl.sendParticles(ParticleTypes.FLAME, hand.x, hand.y, hand.z, 3, 0.25D, 0.25D, 0.25D, 0.03D);
                }
                if (--this.dyingSnapTimer <= 0) {
                    this.entityData.set(DATA_DYING_SNAP, false);
                    this.deathSnapCompleted = true;
                    executeDeathSnapExplosion();
                    this.setHealth(0.0F);
                    super.die(this.pendingFatalSource != null
                            ? this.pendingFatalSource
                            : this.damageSources().generic());
                }
                return;
            }

            if (actionTimer > 0 && --actionTimer == 0) {
                this.entityData.set(DATA_ACTION, ACT_NONE);
            }

            // 力量宝石增伤蓄力期：手部持续紫色粒子
            if (isPowerCharged() && this.tickCount % 2 == 0 && level() instanceof ServerLevel sl) {
                Vec3 hand = getHandCastOrigin();
                sl.sendParticles(PURPLE_POWER_DUST, hand.x, hand.y, hand.z, 3, 0.22D, 0.22D, 0.22D, 0.02D);
            }

            LivingEntity tgt = getTarget();
            if (tgt != null && (!tgt.isAlive() || this.distanceToSqr(tgt) > 48.0D * 48.0D)) {
                setTarget(null);
                tgt = null;
            }
            setRunningMode(tgt != null && tgt.isAlive() && !isOrderedToSit());
        }
    }

    // ---------- 右键交互：小浣熊的浮木驯服（30% 成功、失败不激怒） & 切换坐下/跟随 ----------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isDyingSnap()) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);

        // 未驯服：手持小浣熊的浮木右键驯服（30% 成功率，失败仅消耗物品不激怒）
        if (!isTamed()) {
            if (stack.getItem() != ThanosMod.RACCOON_DRIFTWOOD.get()) {
                return super.mobInteract(player, hand);
            }
            if (level().isClientSide) return InteractionResult.SUCCESS;

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (this.random.nextFloat() < 0.30F) {
                setTamedBy(player);
                this.navigation.stop();
                spawnInteractParticles(true);
                level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.2F, 0.9F);
                player.sendSystemMessage(Component.literal("§d灭霸接过了小浣熊的浮木，向你俯首效忠！（右键可切换坐下/跟随）"));
            } else {
                spawnInteractParticles(false);
                level().playSound(null, blockPosition(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.9F, 0.85F);
                player.displayClientMessage(Component.literal("§7灭霸端详了浮木片刻，但尚未被驯服..."), true);
            }
            return InteractionResult.CONSUME;
        }

        // 已驯服：主人右键切换坐下/守家与跟随
        if (player.getUUID().equals(ownerUUID) && hand == InteractionHand.MAIN_HAND) {
            if (level().isClientSide) return InteractionResult.SUCCESS;
            boolean nextSit = !isOrderedToSit();
            setOrderedToSit(nextSit);
            player.displayClientMessage(Component.literal(
                    nextSit ? "§e灭霸已进入守家（坐下）状态。" : "§a灭霸已进入跟随护主状态。"), true);
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    private void spawnInteractParticles(boolean heart) {
        if (!(level() instanceof ServerLevel sl)) return;
        sl.sendParticles(heart ? ParticleTypes.HEART : ParticleTypes.SMOKE,
                getX(), getY() + 2.5D, getZ(), 10, 0.7D, 0.5D, 0.7D, 0.04D);
    }

    // ---------- NBT ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) tag.putUUID("ThanosOwner", ownerUUID);
        tag.putBoolean("ThanosTamed", isTamed());
        tag.putBoolean("ThanosSitting", isOrderedToSit());
        tag.putBoolean("ThanosPowerCharged", isPowerCharged());
        if (homePos != null) {
            tag.putInt("HomeX", homePos.getX());
            tag.putInt("HomeY", homePos.getY());
            tag.putInt("HomeZ", homePos.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("ThanosOwner")) ownerUUID = tag.getUUID("ThanosOwner");
        this.entityData.set(DATA_TAMED, tag.getBoolean("ThanosTamed"));
        this.entityData.set(DATA_SITTING, tag.getBoolean("ThanosSitting"));
        this.setPowerCharged(tag.getBoolean("ThanosPowerCharged"));
        if (tag.contains("HomeX")) {
            homePos = new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
        }
    }

    // ---------- GeckoLib 动画控制器 ----------

    private boolean isMovingXZ() {
        double dx = getX() - xo;
        double dz = getZ() - zo;
        Vec3 v = getDeltaMovement();
        return (dx * dx + dz * dz > 0.0004D) || (v.x * v.x + v.z * v.z > 0.0009D);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        AnimationController<ThanosEntity> controller = new AnimationController<>(this, "main", 3, state -> {
            ThanosEntity e = state.getAnimatable();
            int seq = e.getActionSeq();
            if (seq != e.clientLastSeq) {
                e.clientLastSeq = seq;
                if (e.getAction() != ACT_NONE) {
                    state.getController().forceAnimationReset();
                }
            }
            if (e.isDyingSnap() || e.getAction() == ACT_SNAP) {
                return state.setAndContinue(ANIM_SNAP);
            }
            return switch (e.getAction()) {
                case ACT_BEAM   -> state.setAndContinue(ANIM_BEAM);
                case ACT_BLINK  -> state.setAndContinue(ANIM_BLINK);
                case ACT_ATTACK -> state.setAndContinue(ANIM_ATTACK);
                case ACT_JUMP   -> state.setAndContinue(ANIM_JUMP);
                default -> {
                    if (!e.onGround() && e.getDeltaMovement().y > 0.12D) {
                        yield state.setAndContinue(ANIM_JUMP);
                    }
                    if (!e.isOrderedToSit() && e.isMovingXZ()) {
                        yield e.isRunningMode() ? state.setAndContinue(ANIM_RUN) : state.setAndContinue(ANIM_WALK);
                    }
                    yield state.setAndContinue(ANIM_IDLE);
                }
            };
        });
        registrar.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object o) {
        return this.tickCount;
    }
}
