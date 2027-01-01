package pvp.spiderman.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pvp.spiderman.ability.WebCombat;
import pvp.spiderman.ability.SpiderAbilities;
import pvp.spiderman.network.FxPacket;
import java.util.UUID;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import pvp.spiderman.SpidermanMod;

import javax.annotation.Nullable;

/** Flight and hit logic. Client geometry uses synchronized shooter and mode. */
public class WebProjectile extends Projectile {

    private static final EntityDataAccessor<Boolean> DATA_STUCK =
            SynchedEntityData.defineId(WebProjectile.class, EntityDataSerializers.BOOLEAN);

    /** 0 = 缓慢蛛丝 (V / 原版蛛丝)，1 = 拉取蛛丝 (B)。 */
    public static final int MODE_SLOW = 0;
    public static final int MODE_PULL = 1;

    private static final DustParticleOptions CORE =
            new DustParticleOptions(new Vector3f(1.0f, 1.0f, 1.0f), 1.0f);   // 纯白主线
    private static final DustParticleOptions SPARK =
            new DustParticleOptions(new Vector3f(0.92f, 0.95f, 1.0f), 0.6f); // 淡白碎点

    @Nullable private UUID session;
    private static final EntityDataAccessor<Integer> SOURCE =
            SynchedEntityData.defineId(WebProjectile.class, EntityDataSerializers.INT);
    public int source() { return Math.abs(entityData.get(SOURCE)); }
    public boolean pulling() { return entityData.get(SOURCE)<0; }
    public boolean stuck() { return entityData.get(DATA_STUCK); }

    private int life = 100;
    private int mode = MODE_SLOW;
    /** 客户端上一次铺粒子时的位置，用于把一 tick 的位移连成不断裂的白线。 */
    @Nullable private Vec3 lastTrail;

    public WebProjectile(EntityType<? extends WebProjectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public WebProjectile(Level level, double x, double y, double z,
                         Vec3 velocity, @Nullable Entity shooter) {
        this(level, new Vec3(x, y, z), velocity, shooter, MODE_SLOW);
    }

    public WebProjectile(Level level, Vec3 from, Vec3 velocity,
                         @Nullable Entity shooter, int mode) {
        this(SpidermanMod.WEB.get(), level);
        this.setPos(from.x, from.y, from.z);
        this.setDeltaMovement(velocity);
        this.session = shooter instanceof ServerPlayer p ? SpiderAbilities.getSessionToken(p) : null;
        this.setOwner(shooter);
        this.mode = mode;
        if (shooter != null) entityData.set(SOURCE, mode == MODE_PULL ? -shooter.getId() : shooter.getId());
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STUCK, false);
        entityData.define(SOURCE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            spawnWhiteTrail();
            return;
        }

        Entity owner = getOwner();
        if (owner == null || !owner.isAlive() || owner.level()!=level()
                || owner instanceof ServerPlayer player && (!WebCombat.active(player) || session==null || !Objects.equals(session,SpiderAbilities.getSessionToken(player)))) { discard(); return; }
        if (!stuck()) {
            Vec3 from=position(), v=getDeltaMovement();
            if(v.lengthSqr()<1e-6 || tickCount>(owner instanceof ServerPlayer?8:50)){discard();return;}
            Vec3 end=from.add(v);
            var solid=level().clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
            boolean blocked=solid.getType()!=HitResult.Type.MISS;
            if(blocked)end=solid.getLocation();
            LivingEntity nearest=null; Vec3 hitAt=end; double best=from.distanceToSqr(end)+1.0e-7;
            for (LivingEntity t:level().getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(.6))) {
                if(t==owner || !t.isAlive() || t.isSpectator())continue;
                if(owner instanceof ServerPlayer p && !WebCombat.enemy(p,t))continue;
                if(!(owner instanceof ServerPlayer) && (!(owner instanceof pvp.spiderman.entity.SpiderManEntity npc) || npc.getTarget()!=t))continue;
                var box=t.getBoundingBox().inflate(.12);
                Vec3 at=box.contains(from)?from:box.clip(from,end).orElse(null);
                if(at==null)continue;
                double sq=from.distanceToSqr(at);
                if(sq<best){best=sq;nearest=t;hitAt=at;}
            }
            if(nearest!=null) {
                this.setPos(hitAt.x,hitAt.y,hitAt.z);
                if(owner instanceof ServerPlayer p) WebCombat.hit(p,nearest,mode==MODE_PULL,this);
                else {
                    nearest.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,60,1),owner);
                    FxPacket.send(nearest,FxPacket.SLOW,owner.getId());
                }
                stick();return;
            }
            setPos(end.x,end.y,end.z);
            if(blocked){stick();return;}
            if(!(owner instanceof ServerPlayer))setDeltaMovement(v.x*.99,v.y-.02,v.z*.99);
        }
        if (--life <= 0) this.discard();
    }

    /** 客户端：沿上一帧到当前位置铺白色粒子蛛丝；粘住后散落少量白点。 */
    private void spawnWhiteTrail() {
        Vec3 cur = position();
        if (this.entityData.get(DATA_STUCK)) {
            for (int i = 0; i < 2; i++) {
                level().addParticle(SPARK,
                        cur.x + (random.nextDouble() - 0.5D) * 0.35D,
                        cur.y + (random.nextDouble() - 0.5D) * 0.35D,
                        cur.z + (random.nextDouble() - 0.5D) * 0.35D,
                        0.0D, 0.015D, 0.0D);
            }
            lastTrail = null;
            return;
        }

        Vec3 prev = lastTrail;
        if (prev == null || prev.distanceToSqr(cur) > 25.0D) {
            prev = cur;
        }
        lastTrail = cur;

        double dx = cur.x - prev.x;
        double dy = cur.y - prev.y;
        double dz = cur.z - prev.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(3, (int) Math.ceil(dist / 0.12D));
        steps = Math.min(24, steps);
        for (int i = 0; i < steps; i++) {
            double t = i / (double) steps;
            double jx = (random.nextDouble() - 0.5D) * 0.07D;
            double jy = (random.nextDouble() - 0.5D) * 0.07D;
            double jz = (random.nextDouble() - 0.5D) * 0.07D;
            level().addParticle(i % 3 == 0 ? CORE : SPARK,
                    prev.x + dx * t + jx,
                    prev.y + dy * t + jy,
                    prev.z + dz * t + jz,
                    0.0D, 0.0D, 0.0D);
        }
    }

    private void stick() {
        this.entityData.set(DATA_STUCK, true);
        this.setDeltaMovement(Vec3.ZERO);
        life = 5;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life); tag.putInt("WebMode", mode);
        tag.putBoolean("Stuck", this.entityData.get(DATA_STUCK));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Life")) life = tag.getInt("Life"); mode=tag.getInt("WebMode")==MODE_PULL?MODE_PULL:MODE_SLOW;
        this.entityData.set(DATA_STUCK, tag.getBoolean("Stuck"));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
