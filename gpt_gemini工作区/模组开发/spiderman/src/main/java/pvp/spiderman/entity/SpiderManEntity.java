package pvp.spiderman.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.animation.AnimationController.AnimationStateHandler;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import pvp.spiderman.AllyCheck;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.entity.goal.FleeOwnerGoal;
import pvp.spiderman.entity.goal.OwnerAssistTargetGoal;
import pvp.spiderman.entity.goal.FollowOwnerGoal;
import pvp.spiderman.entity.goal.FunnyEmoteGoal;
import pvp.spiderman.entity.goal.NudgePlayerGoal;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 方块胖蜘蛛侠：搞笑 NPC，可参与战斗；玩家可通过变身道具生成“影子实体”来扮演。
 */
public class SpiderManEntity extends PathfinderMob implements GeoEntity, OwnableEntity {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // 动画状态同步：0=idle 1=walk 2=attack 3=hurt；emote 用 triggerAnim 走触发式
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(SpiderManEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PLAYER_CONTROLLED =
            SynchedEntityData.defineId(SpiderManEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TAMED =
            SynchedEntityData.defineId(SpiderManEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLEEING =
            SynchedEntityData.defineId(SpiderManEntity.class, EntityDataSerializers.BOOLEAN);

    private int stateTimer = 0;
    @Nullable private UUID ownerUUID;   // 影子实体绑定的玩家 / 招募它的主人

    public SpiderManEntity(EntityType<? extends SpiderManEntity> type, Level level) {
        super(type, level);
    }

    /** 50 颗心 = 100 点血量；中立生物，不携带攻击属性/AI。 */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4D);
    }

    @Override
    protected void registerGoals() {
        // 中立生物：不注册 NearestAttackableTargetGoal，平时不主动攻击任何生物。
        // 已招募的蜘蛛侠按"狗的逻辑"护主：主人打谁它打谁、谁打主人它打谁（OwnerAssistTargetGoal）；
        // 自己被攻击时也会由 HurtByTargetGoal 记住攻击者反击。
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FleeOwnerGoal(this));      // 低血逃跑（最高优先级）
        // 近战优先于跟随：战斗时不会因为主人走远而被跟随 AI 拉走（与原版狼顺序一致）
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.1D, 2.5F, 12.0F)); // 像狗一样跟随
        this.goalSelector.addGoal(4, new NudgePlayerGoal(this));    // 手持辣条时顶玩家讨食
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(8, new FunnyEmoteGoal(this));     // 闲时滑稽动作
        this.targetSelector.addGoal(0, new OwnerAssistTargetGoal(this)); // 狗的护主逻辑（已招募时）
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));      // 被打后锁定攻击者
    }

    /** 中立：可被激怒反击，但不主动树敌；影子实体与已招募蜘蛛侠不打主人和主人的队友。 */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) return false;
        if (isPlayerControlled()) return false;                 // 影子实体只跟随玩家，不反击
        if (target instanceof Player p && p.getUUID().equals(ownerUUID)) return false; // 不打主人
        if (isTamed() && getOwnerLiving() instanceof ServerPlayer owner
                && AllyCheck.isFriendly(owner, target)) return false; // 不打主人的队友/友方
        return true;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        // HurtByTargetGoal 直接 setTarget，这里兜底过滤主人/友方，避免反手打自己人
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

    // ---------- 动画 ----------
    private static final RawAnimation IDLE   = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK   = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation HURT   = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation TAUNT  = RawAnimation.begin().thenPlay("taunt");
    private static final RawAnimation VICTORY= RawAnimation.begin().thenPlay("victory");
    private static final RawAnimation ANGRY   = RawAnimation.begin().thenPlay("angry");
    private static final RawAnimation CONFUSED= RawAnimation.begin().thenPlay("confused");
    private static final RawAnimation WEBSHOOT= RawAnimation.begin().thenPlay("webshoot");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        // 主控制器：根据状态切换 idle/walk/attack/hurt
        AnimationStateHandler<SpiderManEntity> handler = state -> {
            int s = state.getAnimatable().getEntityData().get(DATA_STATE);
            switch (s) {
                case 2:  return state.setAndContinue(ATTACK);
                case 3:  return state.setAndContinue(HURT);
                default: return SpiderManEntity.this.isMovingXZ()
                        ? state.setAndContinue(WALK)
                        : state.setAndContinue(IDLE);
            }
        };
        // 独立 emotes 控制器：注册可触发动画，供 /spiderman taunt|victory 调用
        registrar.add(new AnimationController<>(this, "main", 5, handler));
        registrar.add(new AnimationController<>(this, "emotes", 0,
                state -> PlayState.CONTINUE)
                .triggerableAnim("taunt", TAUNT)
                .triggerableAnim("victory", VICTORY)
                .triggerableAnim("angry", ANGRY)
                .triggerableAnim("confused", CONFUSED)
                .triggerableAnim("webshoot", WEBSHOOT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object o) {
        return this.tickCount;
    }

    private boolean isMovingXZ() {
        var v = getDeltaMovement();
        return v.x * v.x + v.z * v.z > 0.0004;
    }

    // ---------- 每 tick ----------
    @Override
    public void aiStep() {
        super.aiStep();
        // 影子实体：跟随玩家位置与朝向
        if (isPlayerControlled() && ownerUUID != null && !level().isClientSide) {
            Player p = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(ownerUUID);
            if (p != null) {
                this.setPos(p.getX(), p.getY(), p.getZ());
                this.setYRot(p.getYRot());
                this.setXRot(p.getXRot());
            }
        }
        if (stateTimer > 0 && --stateTimer == 0 && !level().isClientSide) {
            entityData.set(DATA_STATE, isMovingXZ() ? 1 : 0);
        }

        // 低血检测：血量低于 20% 时脱离玩家并逃跑（仅服务端、已招募时触发一次）
        if (!level().isClientSide && isTamed() && !isFleeing() && getHealth() > 0
                && getHealth() < getMaxHealth() * 0.20F) {
            LivingEntity owner = getOwnerLiving();
            entityData.set(DATA_TAMED, false);  // 脱离玩家
            entityData.set(DATA_FLEEING, true);
            if (owner instanceof Player p) {
                p.sendSystemMessage(Component.literal("§c蜘蛛侠受伤太重，挣脱了并逃走了！"));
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

    // 命中时播放攻击动画；先做友方过滤，避免误伤主人/队友
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || !canAttack(living)) return false;
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide && !isPlayerControlled()) {
            entityData.set(DATA_STATE, 2);
            stateTimer = 16;
        }
        return hit;
    }

    @Override
    protected void doPush(Entity entity) { /* 不挤开，避免影子实体推玩家 */ }

    // ---------- 触发式滑稽动作 ----------
    public void emote(String name) {
        // taunt / victory / dance 等在 animation.json 中定义为触发动画
        this.triggerAnim("emotes", name);
        // webshoot：朝面向方向发射一枚蛛丝投射物
        if ("webshoot".equals(name) && !level().isClientSide) {
            Vec3 look = this.getViewVector(1.0F);
            Vec3 from = this.getEyePosition();
            Vec3 vel = look.scale(1.3D).add(0, 0.15D, 0);
            WebProjectile web = new WebProjectile(level(), from.x, from.y, from.z, vel, this);
            level().addFreshEntity(web);
        }
    }

    // ---------- 右键交互：招募 / 回血 ----------
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() != SpidermanMod.LATIAO.get()) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (isPlayerControlled() || isFleeing()) return InteractionResult.PASS;

        // 未招募：消耗 1 个辣条招募
        if (!isTamed()) {
            if (player.getAbilities().instabuild) {
                stack.shrink(0);
            } else {
                stack.shrink(1);
            }
            this.setTamedBy(player);
            entityData.set(DATA_FLEEING, false);
            player.sendSystemMessage(Component.literal("§a招募成功！蜘蛛侠会像狗一样跟随你。§r低血时会逃跑脱离。"));
            this.emote("victory");
            return InteractionResult.CONSUME;
        }

        // 已招募且是自己的：消耗 1 个回血
        if (player.getUUID().equals(ownerUUID)) {
            if (getHealth() >= getMaxHealth()) {
                player.sendSystemMessage(Component.literal("§e蜘蛛侠血量已满。"));
                return InteractionResult.PASS;
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            this.heal(12.0F);
            player.sendSystemMessage(Component.literal("§a喂给蜘蛛侠滚木辣条，恢复了 12 点血量！"));
            this.emote("taunt");
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    // ---------- 影子实体归属 ----------
    public void setOwner(Player player) {
        this.ownerUUID = player.getUUID();
        entityData.set(DATA_PLAYER_CONTROLLED, true);
    }
    public boolean isPlayerControlled() {
        return entityData.get(DATA_PLAYER_CONTROLLED);
    }
    @Nullable
    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    // ---------- 招募 / 逃跑状态 ----------
    public boolean isTamed() {
        return entityData.get(DATA_TAMED);
    }
    public boolean isFleeing() {
        return entityData.get(DATA_FLEEING);
    }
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

    // ---------- 存档 ----------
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
