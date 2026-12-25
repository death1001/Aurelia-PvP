package pvp.thanos.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import pvp.thanos.AllyCheck;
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
 * 现实宝石（Z 键）制造的灭霸虚影：
 *  - 血量 10 点，不索敌、不造成伤害、不可驯服
 *  - 可被玩家与怪物攻击，周期性吸引周围敌对生物仇恨
 *  - 存活满 10 秒（200 tick）或被击杀时强制消失并爆散现实红光
 */
public class ThanosIllusionEntity extends PathfinderMob implements GeoEntity, OwnableEntity {

    public static final int MAX_LIFE_TICKS = 200; // 10 秒

    private static final DustParticleOptions REALITY_RED =
            new DustParticleOptions(new Vector3f(0.95F, 0.22F, 0.30F), 1.15F);
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID ownerUUID;
    private int lifeTicks = MAX_LIFE_TICKS;

    public ThanosIllusionEntity(EntityType<? extends ThanosIllusionEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        // 仅威慑注视，不主动索敌或攻击
        this.goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 16.0F));
    }

    public void setOwnerUUID(@Nullable UUID owner) {
        this.ownerUUID = owner;
    }

    @Nullable
    @Override
    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel sl) {
            // 每 20 tick 吸引周围 14 格敌对生物仇恨
            if (this.tickCount % 20 == 1) {
                ServerPlayer owner = ownerUUID != null
                        ? sl.getServer().getPlayerList().getPlayer(ownerUUID) : null;
                List<Mob> mobs = sl.getEntitiesOfClass(Mob.class,
                        this.getBoundingBox().inflate(14.0D, 6.0D, 14.0D),
                        m -> m != this && m.isAlive() && !(m instanceof ThanosIllusionEntity)
                                && (owner == null || !AllyCheck.isFriendly(owner, m)));
                for (Mob mob : mobs) {
                    if (mob.getTarget() == null || (owner != null && mob.getTarget() == owner)) {
                        mob.setTarget(this);
                    }
                }
            }
            if (this.tickCount % 5 == 0) {
                sl.sendParticles(REALITY_RED, getX(), getY() + 1.5D, getZ(), 2, 0.55D, 0.9D, 0.55D, 0.01D);
            }
            if (--this.lifeTicks <= 0) {
                vanish();
            }
        }
    }

    private void vanish() {
        if (level() instanceof ServerLevel sl) {
            ThanosVfxPacket.sendToTracking(sl, position(), ThanosVfxPacket.TYPE_REALITY_CLONE, 1.8F, getLookAngle());
        }
        this.discard();
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (level() instanceof ServerLevel sl) {
            ThanosVfxPacket.sendToTracking(sl, position(), ThanosVfxPacket.TYPE_REALITY_CLONE, 1.8F, getLookAngle());
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // 不可驯服
        return InteractionResult.PASS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) tag.putUUID("IllusionOwner", ownerUUID);
        tag.putInt("IllusionLife", lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("IllusionOwner")) ownerUUID = tag.getUUID("IllusionOwner");
        if (tag.contains("IllusionLife")) lifeTicks = tag.getInt("IllusionLife");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(ANIM_IDLE)));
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
