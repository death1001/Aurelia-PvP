package pvp.saiyan.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import pvp.saiyan.AllyCheck;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanMath;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.network.SaiyanVfxPacket;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 龙拳爆发独立神龙投射实体：
 *  - 使用交接包独立 dragon.geo.json / dragon.png / dragon.animation.json（唯一循环动作 animation.saiyan.aurum_glide）
 *  - 运动与贯穿伤害完全由服务端驱动，每名目标仅命中一次
 */
public final class DragonFistEntity extends Projectile implements GeoEntity {
    private static final RawAnimation ANIM_GLIDE = RawAnimation.begin().thenLoop(SaiyanAction.CLIP_AURUM_GLIDE);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private Vec3 startPos = Vec3.ZERO;
    private double maxRange = 30.0D;
    private double rawDamage = 18.0D;
    private double totalDamageMult = 1.0D;
    private double targetRawCap = 999.0D;
    private Map<UUID, Double> sharedRawTracker = null;
    private final Set<UUID> hitTargets = new HashSet<>();

    public DragonFistEntity(EntityType<? extends DragonFistEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static DragonFistEntity create(ServerPlayer owner, Vec3 origin, Vec3 dir,
                                          double rawDamage, double totalDamageMult,
                                          double targetRawCap, Map<UUID, Double> sharedRawTracker) {
        DragonFistEntity e = new DragonFistEntity(SaiyanMod.DRAGON_FIST.get(), owner.level());
        e.setOwner(owner);
        e.setPos(origin.x, origin.y, origin.z);
        e.startPos = origin;
        Vec3 norm = dir.normalize();
        e.setDeltaMovement(norm.scale(1.45D));
        float yaw = (float) (Mth.atan2(norm.x, norm.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(norm.y, Math.hypot(norm.x, norm.z)) * Mth.RAD_TO_DEG);
        e.setYRot(yaw);
        e.setXRot(pitch);
        e.yRotO = yaw;
        e.xRotO = pitch;
        e.rawDamage = rawDamage;
        e.totalDamageMult = totalDamageMult;
        e.targetRawCap = targetRawCap;
        e.sharedRawTracker = sharedRawTracker;
        return e;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        Vec3 cur = this.position();
        Vec3 vel = this.getDeltaMovement();
        Vec3 next = cur.add(vel);

        if (!this.level().isClientSide) {
            if (this.tickCount > 45 || startPos.distanceToSqr(cur) >= maxRange * maxRange) {
                if (this.level() instanceof ServerLevel sl) {
                    SaiyanVfxPacket.sendToNearby(sl, cur, new SaiyanVfxPacket(
                            SaiyanVfxPacket.VFX_IMPACT_BURST,
                            getOwner() != null ? getOwner().getUUID() : null,
                            cur.x, cur.y, cur.z, 0, 0, 0,
                            4.5F, 0.0F, 18, 0xFFFFC933, 0xFFFFF6B3));
                }
                this.discard();
                return;
            }

            ServerPlayer caster = getOwner() instanceof ServerPlayer sp ? sp : null;
            AABB sweep = new AABB(cur, next).inflate(2.2D);
            List<LivingEntity> victims = this.level().getEntitiesOfClass(LivingEntity.class, sweep,
                    le -> !hitTargets.contains(le.getUUID()) && (caster == null || !AllyCheck.isFriendly(caster, le)));
            for (LivingEntity victim : victims) {
                hitTargets.add(victim.getUUID());
                double raw = rawDamage;
                if (sharedRawTracker != null) {
                    double dealt = sharedRawTracker.getOrDefault(victim.getUUID(), 0.0D);
                    raw = SaiyanMath.clampRawAccumulatedDamage(dealt, rawDamage, targetRawCap);
                    if (raw <= 0.001D) continue;
                    sharedRawTracker.put(victim.getUUID(), dealt + raw);
                }
                float dmg = (float) (raw * totalDamageMult);
                if (caster != null) {
                    SaiyanManager.dealSkillDamage(caster, victim, dmg);
                } else {
                    victim.hurt(this.damageSources().thrown(this, getOwner()), SaiyanMath.outgoing(dmg));
                }
                Vec3 push = vel.normalize();
                victim.setDeltaMovement(push.x * 1.35D, 0.65D, push.z * 1.35D);
                victim.hurtMarked = true;
                this.level().playSound(null, victim.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL,
                        SoundSource.PLAYERS, 1.2F, 1.35F);
            }
        }

        this.setPos(next.x, next.y, next.z);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("RawDmg", rawDamage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.rawDamage = tag.getDouble("RawDmg");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "glide", 0, state -> state.setAndContinue(ANIM_GLIDE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 16384.0D;
    }
}
