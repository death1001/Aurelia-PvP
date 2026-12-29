package pvp.saiyan.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import pvp.saiyan.AllyCheck;
import pvp.saiyan.SaiyanMath;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.network.SaiyanVfxPacket;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 赛亚人统一气功投射实体：
 *  - KIND_KI_BLAST  (0)：基础 V 单发青白光球（射程 25，单伤 8）
 *  - KIND_BARRAGE   (1)：连发气功波 / 超一连续蓝波（射程 20，单伤 4，共享单目标总伤上限）
 *  - KIND_BIG_BANG  (2)：大爆炸攻击（射程 32，半径 5，中心 18 → 边缘 6 衰减爆炸）
 *  - KIND_GENKI_DAMA(3)：元气弹（直径 10 巨型蓝球，射程 40，沿途限期引力硬控，半径 14，中心 30 → 边缘 8，不破坏方块）
 */
public final class KiProjectileEntity extends Projectile {
    public static final int KIND_KI_BLAST   = 0;
    public static final int KIND_BARRAGE    = 1;
    public static final int KIND_BIG_BANG   = 2;
    public static final int KIND_GENKI_DAMA = 3;

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_VISUAL_RADIUS =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_PRIMARY_COLOR =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SECONDARY_COLOR =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);

    private Vec3 startPos = Vec3.ZERO;
    private double maxRange = 25.0D;
    private double centerDamage = 8.0D;
    private double edgeDamage = 4.0D;
    private double explosionRadius = 0.0D;
    private double targetRawCap = 999.0D;
    private double totalDamageMult = 1.0D;
    private Map<UUID, Double> sharedRawTracker = null;
    private final Set<UUID> draggedOnce = new HashSet<>();
    private final Map<UUID, Integer> dragTicksByTarget = new HashMap<>();

    public KiProjectileEntity(EntityType<? extends KiProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static KiProjectileEntity create(ServerPlayer owner, int kind, Vec3 origin, Vec3 dir,
                                            double speed, double maxRange, double centerDmg, double edgeDmg,
                                            double explosionRadius, float visualRadius,
                                            int primaryColor, int secondaryColor,
                                            double totalDamageMult, double targetRawCap,
                                            Map<UUID, Double> sharedRawTracker) {
        KiProjectileEntity e = new KiProjectileEntity(SaiyanMod.KI_PROJECTILE.get(), owner.level());
        e.setOwner(owner);
        e.setPos(origin.x, origin.y, origin.z);
        e.startPos = origin;
        e.setDeltaMovement(dir.normalize().scale(speed));
        e.maxRange = maxRange;
        e.centerDamage = centerDmg;
        e.edgeDamage = edgeDmg;
        e.explosionRadius = explosionRadius;
        e.totalDamageMult = totalDamageMult;
        e.targetRawCap = targetRawCap;
        e.sharedRawTracker = sharedRawTracker;
        e.entityData.set(DATA_KIND, kind);
        e.entityData.set(DATA_VISUAL_RADIUS, visualRadius);
        e.entityData.set(DATA_PRIMARY_COLOR, primaryColor);
        e.entityData.set(DATA_SECONDARY_COLOR, secondaryColor);
        return e;
    }

    public int getKind() { return this.entityData.get(DATA_KIND); }
    public float getVisualRadius() { return this.entityData.get(DATA_VISUAL_RADIUS); }
    public int getPrimaryColor() { return this.entityData.get(DATA_PRIMARY_COLOR); }
    public int getSecondaryColor() { return this.entityData.get(DATA_SECONDARY_COLOR); }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, KIND_KI_BLAST);
        this.entityData.define(DATA_VISUAL_RADIUS, 0.35F);
        this.entityData.define(DATA_PRIMARY_COLOR, 0xFF45C8FF);
        this.entityData.define(DATA_SECONDARY_COLOR, 0xFFE6FCFF);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 cur = this.position();
        Vec3 vel = this.getDeltaMovement();
        Vec3 next = cur.add(vel);

        if (!this.level().isClientSide) {
            if (this.tickCount > 240 || startPos.distanceToSqr(cur) >= maxRange * maxRange) {
                detonate(cur);
                return;
            }

            // 碰撞实心方块检测（不可穿墙）
            BlockHitResult blockHit = this.level().clip(new ClipContext(
                    cur, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                detonate(blockHit.getLocation());
                return;
            }

            ServerPlayer caster = getOwner() instanceof ServerPlayer sp ? sp : null;
            int kind = getKind();

            // 元气弹沿途引力拖动（限期硬控，最大拖动 30 tick 且给予免疫恢复窗口，不穿墙）
            if (kind == KIND_GENKI_DAMA && caster != null) {
                double pullR = 5.5D;
                AABB pullBox = new AABB(cur.x - pullR, cur.y - pullR, cur.z - pullR,
                        cur.x + pullR, cur.y + pullR, cur.z + pullR);
                List<LivingEntity> victims = this.level().getEntitiesOfClass(LivingEntity.class, pullBox,
                        le -> !AllyCheck.isFriendly(caster, le));
                for (LivingEntity victim : victims) {
                    int dragged = dragTicksByTarget.getOrDefault(victim.getUUID(), 0);
                    if (dragged < 30) {
                        dragTicksByTarget.put(victim.getUUID(), dragged + 1);
                        Vec3 toCenter = cur.subtract(victim.position());
                        Vec3 pullVec = toCenter.scale(0.18D).add(vel.scale(0.65D));
                        victim.setDeltaMovement(pullVec.x, Math.max(-0.25D, Math.min(0.35D, pullVec.y)), pullVec.z);
                        victim.hurtMarked = true;
                        victim.hasImpulse = true;
                        if (draggedOnce.add(victim.getUUID())) {
                            // 仅首次进入元气弹中心接触判定一次轻压迫
                            victim.fallDistance = 0.0F;
                        }
                    }
                }
            }

            // 实体命中检测
            double hitR = Math.max(0.45D, getVisualRadius() * (kind == KIND_GENKI_DAMA ? 0.55D : 0.95D));
            AABB sweep = new AABB(cur, next).inflate(hitR);
            List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, sweep,
                    le -> caster == null || !AllyCheck.isFriendly(caster, le));
            if (!hits.isEmpty()) {
                LivingEntity hit = hits.get(0);
                if (explosionRadius <= 0.1D) {
                    applySingleTargetHit(caster, hit);
                    spawnImpactVfx(hit.getEyePosition(), Math.max(1.2F, getVisualRadius() * 2.5F));
                    this.discard();
                    return;
                } else {
                    detonate(hit.position().add(0.0D, hit.getBbHeight() * 0.5D, 0.0D));
                    return;
                }
            }
        }

        this.setPos(next.x, next.y, next.z);
    }

    private void applySingleTargetHit(ServerPlayer caster, LivingEntity target) {
        double allowedRaw = centerDamage;
        if (sharedRawTracker != null) {
            double dealt = sharedRawTracker.getOrDefault(target.getUUID(), 0.0D);
            allowedRaw = SaiyanMath.clampRawAccumulatedDamage(dealt, centerDamage, targetRawCap);
            if (allowedRaw <= 0.001D) return;
            sharedRawTracker.put(target.getUUID(), dealt + allowedRaw);
        }
        float dmg = (float) (allowedRaw * totalDamageMult);
        if (caster != null) {
            SaiyanManager.dealSkillDamage(caster, target, dmg);
        } else {
            target.hurt(this.damageSources().thrown(this, getOwner()), SaiyanMath.outgoing(dmg));
        }
    }

    private void detonate(Vec3 pos) {
        ServerPlayer caster = getOwner() instanceof ServerPlayer sp ? sp : null;
        if (explosionRadius > 0.1D && this.level() instanceof ServerLevel sl) {
            AABB box = new AABB(pos.x - explosionRadius, pos.y - explosionRadius, pos.z - explosionRadius,
                    pos.x + explosionRadius, pos.y + explosionRadius, pos.z + explosionRadius);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                    le -> caster == null || !AllyCheck.isFriendly(caster, le));
            for (LivingEntity victim : victims) {
                double dist = victim.position().add(0, victim.getBbHeight() * 0.5D, 0).distanceTo(pos);
                if (dist > explosionRadius) continue;
                double raw = SaiyanMath.radialFalloffDamage(dist, explosionRadius, centerDamage, edgeDamage);
                if (sharedRawTracker != null) {
                    double dealt = sharedRawTracker.getOrDefault(victim.getUUID(), 0.0D);
                    raw = SaiyanMath.clampRawAccumulatedDamage(dealt, raw, targetRawCap);
                    if (raw <= 0.001D) continue;
                    sharedRawTracker.put(victim.getUUID(), dealt + raw);
                }
                float dmg = (float) (raw * totalDamageMult);
                if (caster != null) {
                    SaiyanManager.dealSkillDamage(caster, victim, dmg);
                } else {
                    victim.hurt(this.damageSources().thrown(this, getOwner()), SaiyanMath.outgoing(dmg));
                }
                Vec3 away = victim.position().subtract(pos);
                if (away.lengthSqr() > 1.0e-4D) {
                    away = away.normalize();
                    double kb = getKind() == KIND_GENKI_DAMA ? 1.45D : 0.95D;
                    victim.setDeltaMovement(away.x * kb, 0.45D, away.z * kb);
                    victim.hurtMarked = true;
                }
            }
            sl.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
                    getKind() == KIND_GENKI_DAMA ? 2.2F : 1.4F, getKind() == KIND_GENKI_DAMA ? 0.65F : 0.9F);
            spawnImpactVfx(pos, (float) explosionRadius);
        } else {
            spawnImpactVfx(pos, Math.max(1.0F, getVisualRadius() * 2.2F));
        }
        this.discard();
    }

    private void spawnImpactVfx(Vec3 pos, float radius) {
        if (this.level() instanceof ServerLevel sl) {
            SaiyanVfxPacket.sendToNearby(sl, pos, new SaiyanVfxPacket(
                    SaiyanVfxPacket.VFX_IMPACT_BURST,
                    getOwner() != null ? getOwner().getUUID() : null,
                    pos.x, pos.y, pos.z,
                    0, 0, 0,
                    radius, 0.0F,
                    getKind() == KIND_GENKI_DAMA ? 26 : 14,
                    getPrimaryColor(), getSecondaryColor()));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kind", getKind());
        tag.putDouble("MaxRange", maxRange);
        tag.putDouble("CenterDmg", centerDamage);
        tag.putDouble("EdgeDmg", edgeDamage);
        tag.putDouble("ExpRadius", explosionRadius);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_KIND, tag.getInt("Kind"));
        this.maxRange = tag.getDouble("MaxRange");
        this.centerDamage = tag.getDouble("CenterDmg");
        this.edgeDamage = tag.getDouble("EdgeDmg");
        this.explosionRadius = tag.getDouble("ExpRadius");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 16384.0D; // 128 格内可见
    }
}
