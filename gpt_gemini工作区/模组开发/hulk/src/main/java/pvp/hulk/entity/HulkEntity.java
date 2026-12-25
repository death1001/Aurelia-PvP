package pvp.hulk.entity;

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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.hulk.AllyCheck;
import pvp.hulk.HulkMod;
import pvp.hulk.ability.SkillCooldowns;
import pvp.hulk.entity.goal.HulkCombatGoal;
import pvp.hulk.entity.goal.HulkFollowOwnerGoal;
import pvp.hulk.entity.goal.HulkOwnerAssistTargetGoal;
import pvp.hulk.network.HulkVfxPacket;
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
 * 野生成体浩克（实体高度 3 格）：
 *  - 无目标：循环 idle，随机漫步 walk（舒缓自然）
 *  - 锁敌追击：切换 run 高速靠近目标
 *  - 近战战斗：优先 attack 普攻，概率触发 smash（自身狂暴加速）与 roar（范围 20 伤害 + 强力击飞数十格）
 *  - 驯服：使用【自助餐炒饭】驯服与回血，驯服后跟随护主（不误伤主人与队友）
 */
public class HulkEntity extends PathfinderMob implements GeoEntity, OwnableEntity {

    public static final int ACT_NONE   = 0;
    public static final int ACT_ATTACK = 1;
    public static final int ACT_SMASH  = 2;
    public static final int ACT_ROAR   = 3;
    public static final int ACT_JUMP   = 4;

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(HulkEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_SEQ =
            SynchedEntityData.defineId(HulkEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RAGE_TICKS =
            SynchedEntityData.defineId(HulkEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RUNNING =
            SynchedEntityData.defineId(HulkEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TAMED =
            SynchedEntityData.defineId(HulkEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_IDLE   = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK   = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN    = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_SMASH  = RawAnimation.begin().thenPlay("smash");
    private static final RawAnimation ANIM_ROAR   = RawAnimation.begin().thenPlay("roar");
    private static final RawAnimation ANIM_JUMP   = RawAnimation.begin().thenPlay("jump");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID ownerUUID;
    private int actionTimer = 0;
    private int tameAttempts = 0;
    private int clientLastSeq = -1;

    public HulkEntity(EntityType<? extends HulkEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.25F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 140.0D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D)
                .add(Attributes.FOLLOW_RANGE, 36.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                .add(Attributes.ARMOR, 8.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HulkCombatGoal(this));
        this.goalSelector.addGoal(2, new HulkFollowOwnerGoal(this, 1.2D, 3.5F, 14.0F));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(0, new HulkOwnerAssistTargetGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, ACT_NONE);
        this.entityData.define(DATA_ACTION_SEQ, 0);
        this.entityData.define(DATA_RAGE_TICKS, 0);
        this.entityData.define(DATA_RUNNING, false);
        this.entityData.define(DATA_TAMED, false);
    }

    // ---------- 状态访问 ----------

    public int getAction() {
        return this.entityData.get(DATA_ACTION);
    }

    public int getActionSeq() {
        return this.entityData.get(DATA_ACTION_SEQ);
    }

    public boolean isEnraged() {
        return this.entityData.get(DATA_RAGE_TICKS) > 0;
    }

    public boolean isRunningMode() {
        return this.entityData.get(DATA_RUNNING);
    }

    public void setRunningMode(boolean running) {
        if (!level().isClientSide && this.entityData.get(DATA_RUNNING) != running) {
            this.entityData.set(DATA_RUNNING, running);
        }
    }

    public boolean isTamed() {
        return this.entityData.get(DATA_TAMED);
    }

    public void setTamedBy(Player player) {
        this.ownerUUID = player.getUUID();
        this.entityData.set(DATA_TAMED, true);
        this.setTarget(null);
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

    public void activateRage(int ticks) {
        if (level().isClientSide) return;
        this.entityData.set(DATA_RAGE_TICKS, Math.max(this.entityData.get(DATA_RAGE_TICKS), ticks));
        this.addEffect(new MobEffectInstance(HulkMod.RAGE_EFFECT.get(), ticks, 0, false, true, true));
        level().playSound(null, blockPosition(), HulkMod.SOUND_SMASH_RAGE.get(), SoundSource.HOSTILE, 1.3F, 0.92F);
        if (level() instanceof ServerLevel sl) {
            HulkVfxPacket.sendToTracking(sl, position(), HulkVfxPacket.TYPE_SMASH, 4.5F, getLookAngle());
        }
    }

    /** 野生浩克怒吼结算：半径 12 格范围内敌方造成 20 点伤害并强力击飞数十格（~30 格）。 */
    public void executeRoarBurst() {
        if (!(level() instanceof ServerLevel sl)) return;
        double radius = 12.0D;
        AABB box = this.getBoundingBox().inflate(radius, 6.0D, radius);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && canAttack(e) && e.distanceTo(this) <= radius);

        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
            if (horiz.lengthSqr() < 1.0e-4D) {
                horiz = this.getLookAngle().multiply(1.0D, 0.0D, 1.0D);
            }
            horiz = horiz.normalize();
            target.hurt(this.damageSources().mobAttack(this), 20.0F);
            // 物理标定：水平初速度 3.0 + 垂直 1.0 => 在空气阻力 0.91 下飞出约 30 格
            target.setDeltaMovement(horiz.x * 3.0D, 1.0D, horiz.z * 3.0D);
            target.hurtMarked = true;
            target.hasImpulse = true;
        }
        sl.playSound(null, blockPosition(), HulkMod.SOUND_ROAR.get(), SoundSource.HOSTILE, 1.6F, 0.88F);
        HulkVfxPacket.sendToTracking(sl, this.getEyePosition(), HulkVfxPacket.TYPE_ROAR, 12.0F, this.getLookAngle());
    }

    /** 野生浩克重击砸地震荡（给小范围敌人轻微冲击，并触发自身狂暴）。 */
    public void executeSmashImpact() {
        if (!(level() instanceof ServerLevel sl)) return;
        double radius = 4.5D;
        AABB box = this.getBoundingBox().inflate(radius, 3.0D, radius);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && canAttack(e) && e.distanceTo(this) <= radius);
        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(this.position()).multiply(1.0D, 0.0D, 1.0D);
            if (away.lengthSqr() < 1.0e-4D) away = new Vec3(1, 0, 0);
            away = away.normalize();
            target.hurt(this.damageSources().mobAttack(this), 12.0F);
            target.setDeltaMovement(away.x * 1.1D, 0.55D, away.z * 1.1D);
            target.hurtMarked = true;
        }
        activateRage(SkillCooldowns.RAGE_DURATION_TICKS);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) return false;
        if (target instanceof Player p && p.getUUID().equals(ownerUUID)) return false;
        if (isTamed() && getOwnerLiving() instanceof ServerPlayer owner
                && AllyCheck.isFriendly(owner, target)) return false;
        return true;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && !canAttack(target)) {
            super.setTarget(null);
            return;
        }
        super.setTarget(target);
        if (!level().isClientSide) {
            setRunningMode(target != null && target.isAlive());
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || !canAttack(living)) return false;
        return super.doHurtTarget(target);
    }

    // ---------- 每 tick ----------

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            if (actionTimer > 0 && --actionTimer == 0) {
                this.entityData.set(DATA_ACTION, ACT_NONE);
            }
            int rage = this.entityData.get(DATA_RAGE_TICKS);
            if (rage > 0) {
                this.entityData.set(DATA_RAGE_TICKS, rage - 1);
                if (this.tickCount % 4 == 0 && level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            getX(), getY() + 1.6D, getZ(), 2, 0.65D, 1.0D, 0.65D, 0.02D);
                }
            }
            LivingEntity tgt = getTarget();
            setRunningMode(tgt != null && tgt.isAlive());
        }
    }

    // ---------- 右键交互：自助餐炒饭驯服 / 回血 ----------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() != HulkMod.BUFFET_FRIED_RICE.get()) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!isTamed()) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            tameAttempts++;
            boolean success = tameAttempts >= 3 || this.random.nextInt(3) == 0;
            if (success) {
                setTamedBy(player);
                this.navigation.stop();
                this.heal(20.0F);
                spawnInteractionParticles(true);
                level().playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 0.85F);
                player.sendSystemMessage(Component.literal("§a浩克吃光了自助餐炒饭，心满意足地认你为主人！"));
            } else {
                spawnInteractionParticles(false);
                level().playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 1.0F);
                player.displayClientMessage(Component.literal("§e浩克大口吃下炒饭，看起来还想再吃一份..."), true);
            }
            return InteractionResult.CONSUME;
        }

        if (player.getUUID().equals(ownerUUID) && this.getHealth() < this.getMaxHealth()) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            this.heal(25.0F);
            spawnInteractionParticles(true);
            level().playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 0.9F);
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    private void spawnInteractionParticles(boolean heart) {
        if (!(level() instanceof ServerLevel sl)) return;
        var particle = heart ? ParticleTypes.HEART : ParticleTypes.SMOKE;
        sl.sendParticles(particle, getX(), getY() + 2.2D, getZ(), 10, 0.7D, 0.6D, 0.7D, 0.05D);
    }

    // ---------- NBT ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) tag.putUUID("HulkOwner", ownerUUID);
        tag.putBoolean("HulkTamed", isTamed());
        tag.putInt("HulkRage", this.entityData.get(DATA_RAGE_TICKS));
        tag.putInt("HulkTameAttempts", tameAttempts);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("HulkOwner")) ownerUUID = tag.getUUID("HulkOwner");
        this.entityData.set(DATA_TAMED, tag.getBoolean("HulkTamed"));
        this.entityData.set(DATA_RAGE_TICKS, tag.getInt("HulkRage"));
        tameAttempts = tag.getInt("HulkTameAttempts");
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
        AnimationController<HulkEntity> controller = new AnimationController<>(this, "main", 4, state -> {
            HulkEntity e = state.getAnimatable();
            int seq = e.getActionSeq();
            if (seq != e.clientLastSeq) {
                e.clientLastSeq = seq;
                if (e.getAction() != ACT_NONE) {
                    state.getController().forceAnimationReset();
                }
            }
            return switch (e.getAction()) {
                case ACT_SMASH  -> state.setAndContinue(ANIM_SMASH);
                case ACT_ROAR   -> state.setAndContinue(ANIM_ROAR);
                case ACT_JUMP   -> state.setAndContinue(ANIM_JUMP);
                case ACT_ATTACK -> state.setAndContinue(ANIM_ATTACK);
                default -> {
                    if (!e.onGround() && e.getDeltaMovement().y > 0.12D) {
                        yield state.setAndContinue(ANIM_JUMP);
                    }
                    if (e.isMovingXZ()) {
                        yield e.isRunningMode() ? state.setAndContinue(ANIM_RUN) : state.setAndContinue(ANIM_WALK);
                    }
                    yield state.setAndContinue(ANIM_IDLE);
                }
            };
        });

        // 狂暴增益：提升 idle、walk、run、attack 动作速率 50%（1.5x）
        controller.setAnimationSpeedHandler(animatable -> {
            if (!animatable.isEnraged()) return 1.0D;
            int act = animatable.getAction();
            return (act == ACT_NONE || act == ACT_ATTACK) ? 1.5D : 1.0D;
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
