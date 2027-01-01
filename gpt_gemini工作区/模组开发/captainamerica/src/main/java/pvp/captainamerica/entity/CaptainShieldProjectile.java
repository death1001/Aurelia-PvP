package pvp.captainamerica.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.captainamerica.AllyCheck;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.ability.CaptainAmericaAbilities;
import pvp.captainamerica.ability.CaptainAmericaFx;
import pvp.captainamerica.item.CaptainAmericaArmor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 振金盾牌投射物：
 *  - MODE_NPC(0)：生物远距投掷，直线飞出、撞墙/命中消失，不回手；
 *  - MODE_THROW(1)：玩家 Z 回旋飞盾，最远 8 格穿透最多 2 敌，撞墙/到上限折返追踪玩家回手；
 *  - MODE_BOUNCE(2)：玩家 C 振金弹跳，在 3~4 个敌人间链式跳弹后回手。
 * 友伤过滤覆盖玩家与 NPC 发射者，伤害始终绑定发射者归属，不产生无主伤害。
 */
public class CaptainShieldProjectile extends Projectile implements GeoEntity {

    public static final int MODE_NPC = 0;
    public static final int MODE_THROW = 1;
    public static final int MODE_BOUNCE = 2;
    public static final float DAMAGE = 7.5F;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> hitIds = new HashSet<>();
    private int mode = MODE_NPC;
    private int bouncesLeft = 0;
    private int travelled = 0;
    private int maxRange = 16;
    private int life = 120;
    private boolean returning = false;
    private boolean chargePending=false;
    private double flightLength=0;
    public void setCharged(boolean v){chargePending=v;}
    public double flightLength(){return flightLength;}
    /** 上一次发射/命中位置，用于 C 振金弹跳渲染链式折线光轨。 */
    private Vec3 lastBounceFrom = null;
    /** 投掷时从玩家主手取下的原绑定盾牌（含 BOUND/TOKEN/Unbreakable），回手/掉落时原样归还，杜绝刷盾。 */
    private ItemStack carriedStack = ItemStack.EMPTY;

    public void setCarriedStack(ItemStack stack) {
        this.carriedStack = stack.copy();
    }

    public CaptainShieldProjectile(EntityType<? extends CaptainShieldProjectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public CaptainShieldProjectile(Level level, Vec3 from, Vec3 velocity,
                                   @Nullable Entity shooter, int mode) {
        this(CaptainAmericaMod.SHIELD_PROJECTILE.get(), level);
        setPos(from.x, from.y, from.z);
        setDeltaMovement(velocity);
        if (shooter != null) setOwner(shooter);
        this.mode = mode;
        this.bouncesLeft = mode == MODE_BOUNCE ? 4 : 0;
        this.maxRange = mode == MODE_THROW ? 16 : (mode == MODE_NPC ? 16 : 24);
        this.life = mode == MODE_NPC ? 60 : 140;
        this.lastBounceFrom = from;
        syncRotation();
    }

    private void syncRotation() {
        Vec3 v = getDeltaMovement();
        setYRot((float) (Math.atan2(v.x, v.z) * 180.0D / Math.PI));
    }

    @Override
    protected void defineSynchedData() { }

    private boolean hostile(@Nullable Entity shooter, LivingEntity candidate) {
        if (candidate == shooter || !candidate.isAlive() || candidate.isSpectator()) return false;
        if (hitIds.contains(candidate.getUUID())) return false;
        if (shooter instanceof ServerPlayer sp) return !AllyCheck.isFriendly(sp, candidate);
        if (shooter instanceof CaptainAmericaEntity mob) return mob.canAttack(candidate);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            // 仅对齐飞行方向，高速平旋由 CaptainShieldRenderer 单轴插值完成（修复双轴乱翻滚）
            syncRotation();
            return;
        }
        if (--life <= 0 || position().y < -64.0D) {
            dropOrDiscard();
            return;
        }
        Entity shooter = getOwner();
        if(mode!=MODE_NPC && (!(shooter instanceof ServerPlayer sp) || !sp.isAlive() || !matchesSession(sp,carriedStack))){discard();return;}
        if (returning) {
            if (!(shooter instanceof Player p) || !p.isAlive()) {
                dropOrDiscard();
                return;
            }
            Vec3 to = p.position().add(0, p.getEyeHeight() * 0.5D, 0).subtract(position());
            double dist = to.length();
            if (dist < 1.2D) {
                returnToHand(p);
                return;
            }
            Vec3 dir = to.normalize();
            setDeltaMovement(dir.scale(Math.min(dist,1.55D)));
            setPos(position().add(getDeltaMovement())); // 原版 Projectile.tick 不会自动位移，必须显式推进回航位置
            if (level() instanceof ServerLevel sl) {
                CaptainAmericaFx.tickShieldTrail(sl, position(), tickCount);
            }
            syncRotation();
            return;
        }

        // 链式跳弹：自动转向最近未命中的敌方
        if (mode == MODE_BOUNCE && shooter != null) {
            LivingEntity next = findNearest(shooter, hitIds.isEmpty()?16.0D:9.0D);
            if (next != null && bouncesLeft > 0) {
                Vec3 aim = next.getEyePosition().subtract(position()).normalize();
                setDeltaMovement(aim.scale(1.15D));
                syncRotation();
            } else {
                returning = true;
                return;
            }
        }

        Vec3 start = position();
        Vec3 end = start.add(getDeltaMovement());
        if(mode==MODE_THROW && flightLength+start.distanceTo(end)>maxRange)end=start.add(getDeltaMovement().normalize().scale(Math.max(0,maxRange-flightLength)));
        var wall = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        Vec3 nearest = wall.getLocation();
        Vec3 limit=nearest;
        double bestT=Double.POSITIVE_INFINITY;
        LivingEntity target = null;
        AABB path = getBoundingBox().expandTowards(nearest.subtract(start)).inflate(0.4D);
        for (LivingEntity candidate : level().getEntitiesOfClass(LivingEntity.class, path)) {
            if (!hostile(shooter, candidate)) continue;
            AABB hull=candidate.getBoundingBox().inflate(.24D);
            var cut=hull.contains(start)?java.util.Optional.of(start):hull.clip(start,limit);
            if(cut.isPresent() && start.distanceToSqr(cut.get())<bestT && level().clip(new ClipContext(start,candidate.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS){
                bestT=start.distanceToSqr(cut.get()); nearest=cut.get();target=candidate;
            }
        }
        flightLength+=nearest.distanceTo(start);
        setPos(nearest);
        if (level() instanceof ServerLevel sl) {
            CaptainAmericaFx.tickShieldTrail(sl, nearest, tickCount);
        }
        travelled++;

        if (target != null) {
            hitIds.add(target.getUUID());
            if(mode==MODE_NPC)target.invulnerableTime = 0;
            float before=target.getHealth()+target.getAbsorptionAmount();
            float hit= mode==MODE_NPC ? DAMAGE : (mode==MODE_BOUNCE? 15F:16F)+(chargePending?8F:0F);
            boolean hurt=target.hurt(target.damageSources().thrown(this, shooter), hit);
            if (hurt && target.getHealth()+target.getAbsorptionAmount()<before && level() instanceof ServerLevel sl) {
                CaptainAmericaFx.playShieldHit(sl, nearest, lastBounceFrom, mode == MODE_BOUNCE);
                if(chargePending){CaptainAmericaFx.overload(sl,nearest,getDeltaMovement());chargePending=false;}
            }
            lastBounceFrom = nearest;
            if (mode == MODE_BOUNCE) {
                bouncesLeft--;
                if (bouncesLeft <= 0) returning = true;
            } else if (mode == MODE_THROW) {
                if (hitIds.size() >= 2) returning = true;
            } else {
                discard();
                return;
            }
        }
        if (target==null && wall.getType() != HitResult.Type.MISS) {
            returning = mode != MODE_NPC;
            if (!returning) { discard(); return; }
        }
        if ((mode==MODE_NPC && travelled>=maxRange)||(mode==MODE_THROW && flightLength>=maxRange-.001)) {
            returning = mode == MODE_THROW;
            if (!returning) discard();
        }
    }

    @Nullable
    private LivingEntity findNearest(@Nullable Entity shooter, double radius) {
        LivingEntity best = null;
        double bestD = radius * radius;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(radius))) {
            if (!hostile(shooter, e)) continue;
            double d = distanceToSqr(e);
            if (d < bestD && level().clip(new ClipContext(position(),e.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS) { bestD = d; best = e; }
        }
        return best;
    }

    private static boolean matchesSession(ServerPlayer sp, ItemStack stack) {
        if (!CaptainAmericaAbilities.isTransformed(sp)) return false;
        UUID token = CaptainAmericaAbilities.getSessionToken(sp);
        return token != null && stack.hasTag()
                && stack.getTag().hasUUID(CaptainAmericaArmor.TOKEN)
                && token.equals(stack.getTag().getUUID(CaptainAmericaArmor.TOKEN));
    }

    private void returnToHand(Player p) {
        if ((mode == MODE_THROW || mode == MODE_BOUNCE) && !carriedStack.isEmpty()) {
            ItemStack stack = carriedStack.copy();
            boolean bound = CaptainAmericaArmor.locked(stack);
            if (bound) {
                // 绑定盾牌仅归还给仍处于同一变身会话的玩家，绝不掉地上被 onEntityJoin 吞掉
                if (!(p instanceof ServerPlayer sp) || !matchesSession(sp, stack)) {
                    discard();
                    return;
                }
                var inv = sp.getInventory();
                if (inv.getItem(inv.selected).isEmpty()) {
                    inv.setItem(inv.selected, stack);
                } else if (!inv.add(stack)) {
                    if (inv.offhand.get(0).isEmpty()) {
                        inv.setItem(40, stack);
                    } else {
                        // 背包与副手全满：腾出当前主手（或任一非锁定格）的普通物品，安全归还绑定盾
                        int targetSlot = !CaptainAmericaArmor.locked(inv.getItem(inv.selected)) ? inv.selected : -1;
                        if (targetSlot < 0) {
                            for (int i = 0; i < inv.items.size(); i++) {
                                if (!CaptainAmericaArmor.locked(inv.items.get(i))) {
                                    targetSlot = i;
                                    break;
                                }
                            }
                        }
                        if (targetSlot >= 0) {
                            ItemStack displaced = inv.getItem(targetSlot);
                            if (!displaced.isEmpty()) sp.drop(displaced, false);
                            inv.setItem(targetSlot, stack);
                        }
                    }
                }
                sp.inventoryMenu.broadcastChanges();
                CaptainAmericaFx.playShieldCatch(sp);
            } else {
                var inv = p.getInventory();
                if (inv.getItem(inv.selected).isEmpty()) {
                    inv.setItem(inv.selected, stack);
                } else if (!inv.add(stack)) {
                    level().addFreshEntity(new ItemEntity(level(), p.getX(), p.getY(), p.getZ(), stack));
                }
                if (p instanceof ServerPlayer sp) sp.inventoryMenu.broadcastChanges();
            }
        }
        discard();
    }

    private void dropOrDiscard() {
        // 绑定盾牌绝不在地面生成 ItemEntity（会被 onEntityJoin 拦截吞掉）；主人仍在变身则直接安全回手，否则直接销毁
        if ((mode == MODE_THROW || mode == MODE_BOUNCE) && !carriedStack.isEmpty()) {
            if (CaptainAmericaArmor.locked(carriedStack)) {
                if (getOwner() instanceof ServerPlayer sp && sp.isAlive() && matchesSession(sp, carriedStack)) {
                    returnToHand(sp);
                    return;
                }
                discard();
                return;
            }
            level().addFreshEntity(new ItemEntity(level(), getX(), Math.max(getY(), level().getMinBuildHeight() + 2),
                    getZ(), carriedStack.copy()));
        }
        discard();
    }

    @Override
    public boolean isPushedByFluid() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("VanguardCharge",chargePending);tag.putDouble("FlightLength",flightLength);tag.putInt("Reach",maxRange);
        var hits=new net.minecraft.nbt.ListTag();for(UUID id:hitIds)hits.add(net.minecraft.nbt.NbtUtils.createUUID(id));tag.put("Hits",hits);
        tag.putInt("Mode", mode);
        tag.putInt("Bounces", bouncesLeft);
        tag.putInt("Travelled", travelled);
        tag.putInt("Life", life);
        tag.putBoolean("Returning", returning);
        if (!carriedStack.isEmpty()) tag.put("Carried", carriedStack.save(new CompoundTag()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        mode = tag.getInt("Mode");chargePending=tag.getBoolean("VanguardCharge");flightLength=tag.getDouble("FlightLength");maxRange=tag.contains("Reach")?tag.getInt("Reach"):16;
        hitIds.clear();for(var id:tag.getList("Hits",11))hitIds.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        bouncesLeft = tag.getInt("Bounces");
        travelled = tag.getInt("Travelled");
        life = tag.getInt("Life");
        returning = tag.getBoolean("Returning");
        carriedStack = tag.contains("Carried") ? ItemStack.of(tag.getCompound("Carried")) : ItemStack.EMPTY;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "spin", 0, state -> PlayState.CONTINUE));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
