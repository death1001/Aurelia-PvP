package pvp.captainamerica.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import pvp.captainamerica.AllyCheck;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.entity.goal.FleeOwnerGoal;
import pvp.captainamerica.entity.goal.FollowOwnerGoal;
import pvp.captainamerica.entity.goal.FunnyEmoteGoal;
import pvp.captainamerica.entity.goal.NudgePlayerGoal;
import pvp.captainamerica.entity.goal.OwnerAssistTargetGoal;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.animation.AnimationController.AnimationStateHandler;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 美国队长生物 NPC：平时近战，目标太远（4.5~20 格）投掷振金盾牌；
 * 中立、可招募护主、低血逃跑，伤害归属与友伤过滤严格遵循项目审查规范。
 */
public class CaptainAmericaEntity extends PathfinderMob implements GeoEntity, OwnableEntity {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(CaptainAmericaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PLAYER_CONTROLLED =
            SynchedEntityData.defineId(CaptainAmericaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TAMED =
            SynchedEntityData.defineId(CaptainAmericaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLEEING =
            SynchedEntityData.defineId(CaptainAmericaEntity.class, EntityDataSerializers.BOOLEAN);

    /** 近战 1.0s、远距投盾 3.0s；初始值错开避免生成即放技能。 */
    private int meleeTimer = 10;
    private int throwTimer = 40;
    private int stateTimer = 0;
    @Nullable private UUID ownerUUID;

    public CaptainAmericaEntity(EntityType<? extends CaptainAmericaEntity> type, Level level) {
        super(type, level);
    }

    /** 近战/护主必须注册 ATTACK_DAMAGE，否则 doHurtTarget 会抛异常崩溃。 */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FleeOwnerGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true)); // 平时近战
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.15D, 2.5F, 12.0F));
        this.goalSelector.addGoal(4, new NudgePlayerGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(8, new FunnyEmoteGoal(this));
        this.targetSelector.addGoal(0, new OwnerAssistTargetGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) return false;
        if (isPlayerControlled()) return false;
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
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, 0);
        this.entityData.define(DATA_PLAYER_CONTROLLED, false);
        this.entityData.define(DATA_TAMED, false);
        this.entityData.define(DATA_FLEEING, false);
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation THROW_SHIELD = RawAnimation.begin().thenPlay("repulsor");
    private static final RawAnimation TAUNT = RawAnimation.begin().thenPlay("taunt");
    private static final RawAnimation VICTORY = RawAnimation.begin().thenPlay("victory");
    private static final RawAnimation ANGRY = RawAnimation.begin().thenPlay("angry");
    private static final RawAnimation CONFUSED = RawAnimation.begin().thenPlay("confused");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        AnimationStateHandler<CaptainAmericaEntity> handler = state -> {
            int s = state.getAnimatable().getEntityData().get(DATA_STATE);
            switch (s) {
                case 2:  return state.setAndContinue(ATTACK);
                case 3:  return state.setAndContinue(HURT);
                case 5:  return state.setAndContinue(THROW_SHIELD);
                default: return state.getAnimatable().isMovingXZ()
                        ? state.setAndContinue(WALK) : state.setAndContinue(IDLE);
            }
        };
        registrar.add(new AnimationController<>(this, "main", 5, handler));
        registrar.add(new AnimationController<>(this, "emotes", 0, state -> PlayState.CONTINUE)
                .triggerableAnim("taunt", TAUNT)
                .triggerableAnim("victory", VICTORY)
                .triggerableAnim("angry", ANGRY)
                .triggerableAnim("confused", CONFUSED)
                .triggerableAnim("throw", THROW_SHIELD));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public double getTick(Object o) { return this.tickCount; }

    private boolean isMovingXZ() {
        var v = getDeltaMovement();
        return v.x * v.x + v.z * v.z > 0.0004;
    }

    /** 远距投掷振金盾牌（仅服务端、有战斗目标、非影子实体时调用）。 */
    public void throwShield(LivingEntity target) {
        if (level().isClientSide) return;
        entityData.set(DATA_STATE, 5);
        stateTimer = 24;
        Vec3 look = target.getEyePosition().subtract(getEyePosition()).normalize();
        Vec3 from = getEyePosition().add(look.scale(0.7D));
        Vec3 vel = look.scale(0.75D);
        level().addFreshEntity(new CaptainShieldProjectile(
                level(), from, vel, this, CaptainShieldProjectile.MODE_NPC));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (stateTimer > 0 && --stateTimer == 0 && !level().isClientSide) {
            entityData.set(DATA_STATE, isMovingXZ() ? 1 : 0);
        }
        if (!level().isClientSide) {
            LivingEntity tgt = getTarget();
            if (tgt != null && !isPlayerControlled()) {
                double dist = distanceTo(tgt);
                // 平时近战由 MeleeAttackGoal 负责；目标太远（>4.5 格）时发射盾牌
                if (--throwTimer <= 0 && dist > 4.5D && dist < 20.0D) {
                    throwTimer = 60; // 3 秒冷却
                    throwShield(tgt);
                }
                if (--meleeTimer < 0) meleeTimer = 0;
            }
        }
        // 低血检测：血量低于 20% 脱离并逃跑（仅服务端、已招募时触发一次）
        if (!level().isClientSide && isTamed() && !isFleeing() && getHealth() > 0
                && getHealth() < getMaxHealth() * 0.20F) {
            LivingEntity owner = getOwnerLiving();
            entityData.set(DATA_TAMED, false);
            entityData.set(DATA_FLEEING, true);
            if (owner instanceof Player p) {
                p.sendSystemMessage(Component.literal("§c美国队长受伤太重，挣脱了并逃走了！"));
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isPlayerControlled()) {
            entityData.set(DATA_STATE, 3);
            stateTimer = 12;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || !canAttack(living)) return false;
        boolean hit = super.doHurtTarget(target); // 归属自动绑定本实体，含 ATTACK_DAMAGE
        if (hit && !level().isClientSide && !isPlayerControlled()) {
            entityData.set(DATA_STATE, 2);
            stateTimer = 16;
            meleeTimer = 20;
        }
        return hit;
    }

    @Override
    protected void doPush(Entity entity) { /* 不挤开，避免影子实体推玩家 */ }

    /** 纯动画，不发射任何实弹。 */
    public void emote(String name) {
        this.triggerAnim("emotes", name);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() != CaptainAmericaMod.RATION.get()) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (isPlayerControlled() || isFleeing()) return InteractionResult.PASS;
        if (!isTamed()) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            this.setTamedBy(player);
            entityData.set(DATA_FLEEING, false);
            player.sendSystemMessage(Component.literal("§a招募成功！美国队长会像狗一样跟随你。§r低血时会逃跑脱离。"));
            this.emote("victory");
            return InteractionResult.CONSUME;
        }
        if (player.getUUID().equals(ownerUUID)) {
            if (getHealth() >= getMaxHealth()) {
                player.sendSystemMessage(Component.literal("§e美国队长血量已满。"));
                return InteractionResult.PASS;
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            this.heal(12.0F);
            player.sendSystemMessage(Component.literal("§a喂给美国队长能量棒，恢复了 12 点血量！"));
            this.emote("taunt");
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    public void setOwner(Player player) {
        this.ownerUUID = player.getUUID();
        entityData.set(DATA_PLAYER_CONTROLLED, true);
    }
    public boolean isPlayerControlled() { return entityData.get(DATA_PLAYER_CONTROLLED); }
    @Nullable public UUID getOwnerUUID() { return ownerUUID; }
    public boolean isTamed() { return entityData.get(DATA_TAMED); }
    public boolean isFleeing() { return entityData.get(DATA_FLEEING); }
    public void setFleeing(boolean v) { entityData.set(DATA_FLEEING, v); }
    public void setTamedBy(Player player) {
        this.ownerUUID = player.getUUID();
        entityData.set(DATA_TAMED, true);
        entityData.set(DATA_PLAYER_CONTROLLED, false);
    }
    @Nullable
    public LivingEntity getOwnerLiving() {
        if (ownerUUID == null || level().isClientSide) return null;
        return ((ServerLevel) level()).getServer().getPlayerList().getPlayer(ownerUUID);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) tag.putUUID("Owner", ownerUUID);
        tag.putBoolean("Controlled", isPlayerControlled());
        tag.putBoolean("Tamed", isTamed());
        tag.putBoolean("Fleeing", isFleeing());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) ownerUUID = tag.getUUID("Owner");
        entityData.set(DATA_PLAYER_CONTROLLED, tag.getBoolean("Controlled"));
        entityData.set(DATA_TAMED, tag.getBoolean("Tamed"));
        entityData.set(DATA_FLEEING, tag.getBoolean("Fleeing"));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData data,
                                        @Nullable CompoundTag tag) {
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }
}
