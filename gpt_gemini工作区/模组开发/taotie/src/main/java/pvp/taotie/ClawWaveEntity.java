package pvp.taotie;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 炼狱爪 X 技能「魔爪贯空」的穿透剑气波实体。
 * - 射程约 18 格（14 tick × 1.35 格/tick），穿透敌方，不伤队友。
 * - 同一波 3 道剑气对同一目标最多生效 2 次，防止贴脸 3 道瞬秒。
 * - TODO [GPT ART/VFX]: 可在 TaotieClient 中替换本实体的渲染器为 3D 魔爪弧光模型或 Effekseer 拖尾。
 */
public final class ClawWaveEntity extends Projectile {
    private static final int MAX_AGE = 14;
    private static final float BASE_DAMAGE = 8.0F;

    // 防止同一次施法的 3 道剑气贴脸打满 3 次（限制单目标最多吃 2 道）
    private static final Map<String, Integer> CAST_HIT_COUNT = new HashMap<>();

    private long castId = 0L;
    private final Set<UUID> hitTargets = new HashSet<>();

    public ClawWaveEntity(EntityType<? extends ClawWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setCastId(long castId) {
        this.castId = castId;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("CastId", castId);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.castId = tag.getLong("CastId");
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);

        if (this.level().isClientSide) {
            // 占位粒子拖尾（后续 GPT 可直接升级为自定义着色器/Effekseer）
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(), this.getZ(), 0, 0.02, 0);
            this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 0, 0.01, 0);
            return;
        }

        if (this.tickCount >= MAX_AGE) {
            this.discard();
            return;
        }

        Entity owner = this.getOwner();
        if (!(owner instanceof ServerPlayer sp) || !sp.isAlive()) {
            this.discard();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        AABB hitBox = this.getBoundingBox().inflate(0.65D);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, hitBox, e -> e != sp && e.isAlive())) {
            if (PvpCombatUtil.areAllies(sp, target)) continue;
            if (!hitTargets.add(target.getUUID())) continue;

            String hitKey = sp.getUUID() + ":" + castId + ":" + target.getUUID();
            int count = CAST_HIT_COUNT.getOrDefault(hitKey, 0);
            if (count >= 2) continue;
            CAST_HIT_COUNT.put(hitKey, count + 1);
            if (CAST_HIT_COUNT.size() > 512) {
                CAST_HIT_COUNT.clear();
            }

            target.invulnerableTime = 0;
            target.setSecondsOnFire(3);
            TaotieManager.dealTaotieDamage(sp, target, true, BASE_DAMAGE);
            TaotieVfx.emit(sp, TaotieVfx.CLAW_X_HIT, target.position().add(0, target.getBbHeight() * 0.5, 0), vel.normalize(), 0);
        }
    }
}
