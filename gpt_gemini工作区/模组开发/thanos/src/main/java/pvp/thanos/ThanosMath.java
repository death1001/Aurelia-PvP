package pvp.thanos;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * 灭霸通用几何与伤害工具：
 *  - 响指伤害（20 点，无视护甲，可被抗性药水减免 + 向外推开 3~5 格）
 *  - 六宝石射线射线检测（遇方块中断，返回实际终点与沿途按距离排序的穿透目标）
 *  - 空间瞬移安全落点查找（禁止穿墙、禁止落入液体、无站立空间则沿射线向后回退）
 */
public final class ThanosMath {

    private ThanosMath() {}

    /**
     * 构造无视护甲但可被抗性药水减免的伤害源（Minecraft 原版 indirectMagic 具备 BYPASSES_ARMOR，
     * 不带 BYPASSES_EFFECTS，因此严格跳过护甲并保留抗性提升减免）。
     */
    public static DamageSource snapDamageSource(ServerLevel level, @Nullable Entity caster) {
        if (caster != null) {
            return level.damageSources().indirectMagic(caster, caster);
        }
        return level.damageSources().magic();
    }

    /** 将目标从 center 向外推开 3~5 格（经物理速度标定）。 */
    public static void pushAway3To5Blocks(Vec3 center, LivingEntity target) {
        Vec3 away = target.position().subtract(center);
        Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
        if (horiz.lengthSqr() < 1.0e-4D) {
            horiz = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            horiz = horiz.normalize();
        }
        // 水平初速度 1.15 + 轻微抬升 0.36 => 在地面摩擦与空气阻力下稳定推开约 3.5~4.8 格
        target.setDeltaMovement(horiz.x * 1.15D, Math.max(target.getDeltaMovement().y, 0.36D), horiz.z * 1.15D);
        target.hurtMarked = true;
        target.hasImpulse = true;
    }

    public record BeamTrace(Vec3 start, Vec3 end, boolean hitBlock, List<LivingEntity> targets) {}

    /**
     * 沿射线追踪最长 maxRange 格，遇固体方块即中断，并收集沿途符合 filter 的活体目标（按距离升序）。
     */
    public static BeamTrace traceBeam(ServerLevel level, Entity caster, Vec3 start, Vec3 dir,
                                      double maxRange, double hitRadius, int maxTargets,
                                      Predicate<LivingEntity> filter) {
        Vec3 norm = dir.lengthSqr() > 1.0e-6D ? dir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 maxEnd = start.add(norm.scale(maxRange));
        BlockHitResult blockHit = level.clip(new ClipContext(
                start, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));

        boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;
        Vec3 end = hitBlock ? blockHit.getLocation() : maxEnd;

        AABB searchBox = new AABB(start, end).inflate(hitRadius + 1.0D);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox, filter);
        List<HitEntry> hits = new ArrayList<>();

        Vec3 seg = end.subtract(start);
        double segLenSq = seg.lengthSqr();
        for (LivingEntity e : candidates) {
            AABB box = e.getBoundingBox().inflate(hitRadius);
            var opt = box.clip(start, end);
            if (opt.isPresent()) {
                hits.add(new HitEntry(e, start.distanceToSqr(opt.get())));
            } else if (segLenSq > 1.0e-5D) {
                Vec3 center = e.getBoundingBox().getCenter();
                double t = Math.max(0.0D, Math.min(1.0D, center.subtract(start).dot(seg) / segLenSq));
                Vec3 closest = start.add(seg.scale(t));
                if (box.contains(closest)) {
                    hits.add(new HitEntry(e, start.distanceToSqr(closest)));
                }
            }
        }

        hits.sort(Comparator.comparingDouble(HitEntry::distSq));
        List<LivingEntity> result = new ArrayList<>();
        for (HitEntry h : hits) {
            result.add(h.entity);
            if (maxTargets > 0 && result.size() >= maxTargets) break;
        }
        return new BeamTrace(start, end, hitBlock, result);
    }

    private record HitEntry(LivingEntity entity, double distSq) {}

    /**
     * 校验某脚底坐标是否有可站立空间：
     *  - 脚下有实心支撑方块（非液体、非空气）
     *  - 自身高度（3 格）碰撞箱不与方块或液体重叠
     */
    public static boolean isSafeStandSpot(ServerLevel level, Entity entity, Vec3 footPos, boolean allowFloatingCheck) {
        BlockPos feet = BlockPos.containing(footPos.x, footPos.y, footPos.z);
        BlockPos below = feet.below();
        BlockState belowState = level.getBlockState(below);
        if (!allowFloatingCheck && (belowState.isAir() || !belowState.getFluidState().isEmpty()
                || belowState.getCollisionShape(level, below).isEmpty())) {
            return false;
        }
        // 禁止落点处于液体中
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos check = feet.above(dy);
            if (!level.getFluidState(check).isEmpty()) return false;
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) return false;
        }
        AABB box = entity.getType().getDimensions().makeBoundingBox(footPos.x, footPos.y, footPos.z);
        return level.noCollision(entity, box) && !level.containsAnyLiquid(box);
    }

    /**
     * 玩家空间宝石（B 键）：视线射线最长 20 格，遇方块或液体即停；
     * 若落点无站立空间则沿射线向后逐步回退找最远有效格子，禁止穿墙与进入液体。
     */
    @Nullable
    public static Vec3 findPlayerBlinkSpot(ServerLevel level, LivingEntity player, double maxDist) {
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle().normalize();
        Vec3 maxEnd = eye.add(dir.scale(maxDist));

        BlockHitResult hit = level.clip(new ClipContext(
                eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));

        double hitDist = hit.getType() == HitResult.Type.MISS
                ? maxDist
                : Math.max(0.0D, hit.getLocation().distanceTo(eye) - 0.35D);

        // 从最远点向后按 0.5 格步长回退检索最远有效落点
        for (double d = hitDist; d >= 1.5D; d -= 0.5D) {
            Vec3 sample = eye.add(dir.scale(d));
            // 优先在采样点附近向下寻找 3 格内的实心地面
            if(!level.hasChunkAt(BlockPos.containing(sample)))continue;
            Vec3 grounded = snapToGround(level, player, sample, 3);
            if (grounded != null && grounded.distanceToSqr(player.position()) <= maxDist*maxDist
                    && grounded.distanceToSqr(player.position()) >= 1
                    && level.hasChunkAt(BlockPos.containing(grounded))
                    && level.getWorldBorder().isWithinBounds(BlockPos.containing(grounded))
                    && safeBlinkPath(level,player,grounded)) {
                return grounded;
            }
        }
        return null;
    }

    /**
     * 生物灭霸闪现：朝向目标方向固定 10 格，无站立方块则沿射线回退最多 5 次。
     */
    // Sweep the transformed body, not only a zero-width camera ray.
    private static boolean safeBlinkPath(ServerLevel level,LivingEntity player,Vec3 spot){
        boolean arena=level.dimension()==net.minecraft.world.level.Level.OVERWORLD
                && net.minecraftforge.fml.ModList.get().isLoaded("aureliabounds")
                && "Aurelia".equals(level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                        .toAbsolutePath().normalize().getFileName().toString());
        Vec3 delta=spot.subtract(player.position()); int steps=Math.max(1,(int)Math.ceil(delta.length()*4));
        for(int i=1;i<=steps;i++){
            AABB box=player.getBoundingBox().move(delta.scale((double)i/steps)).deflate(.005);
            if((arena && !ArenaBounds.contains(box)) || !level.getWorldBorder().isWithinBounds(box) || !level.noCollision(player,box) || level.containsAnyLiquid(box))return false;
        }
        return true;
    }

    // Optional add-on owns the irregular wall polygon. Never duplicate its coordinate table.
    private static final class ArenaBounds {
        static final java.lang.invoke.MethodHandle INSIDE=find();
        static java.lang.invoke.MethodHandle find(){
            try{return java.lang.invoke.MethodHandles.publicLookup().findStatic(Class.forName("pvp.bounds.Arena"),"inside",java.lang.invoke.MethodType.methodType(boolean.class,double.class,double.class,double.class));}
            catch(ReflectiveOperationException|LinkageError ex){return null;}
        }
        static boolean contains(AABB b){
            if(INSIDE==null)return false;
            try {
                for(double x:new double[]{b.minX,b.maxX}) for(double z:new double[]{b.minZ,b.maxZ})
                    if(!(boolean)INSIDE.invokeExact(x,b.minY,z) || !(boolean)INSIDE.invokeExact(x,b.maxY,z))return false;
                return true;
            }catch(Throwable ex){if(ex instanceof VirtualMachineError fatal)throw fatal;return false;}
        }
    }

    @Nullable
    public static Vec3 findMobBlinkSpot(ServerLevel level, LivingEntity mob, Vec3 dir, double distance, int maxTries) {
        Vec3 flat = new Vec3(dir.x, 0.0D, dir.z);
        if (flat.lengthSqr() < 1.0e-5D) flat = mob.getLookAngle().multiply(1.0D, 0.0D, 1.0D);
        if (flat.lengthSqr() < 1.0e-5D) flat = new Vec3(1.0D, 0.0D, 0.0D);
        flat = flat.normalize();

        Vec3 origin = mob.position();
        for (int attempt = 0; attempt < maxTries; attempt++) {
            double d = distance * (1.0D - attempt * 0.16D);
            if (d < 2.0D) break;
            Vec3 cand = origin.add(flat.scale(d));
            Vec3 grounded = snapToGround(level, mob, cand, 4);
            if (grounded != null) {
                return grounded;
            }
        }
        return null;
    }

    @Nullable
    private static Vec3 snapToGround(ServerLevel level, Entity entity, Vec3 probe, int verticalSpan) {
        int baseX = (int) Math.floor(probe.x);
        int baseY = (int) Math.floor(probe.y);
        int baseZ = (int) Math.floor(probe.z);
        double cx = baseX + 0.5D;
        double cz = baseZ + 0.5D;
        // 先检查 probe 同高度及向下，再检查略向上 1~2 格（处理台阶/小坡）
        for (int dy = 0; dy >= -verticalSpan; dy--) {
            Vec3 foot = new Vec3(cx, baseY + dy, cz);
            if (isSafeStandSpot(level, entity, foot, false)) return foot;
        }
        for (int dy = 1; dy <= 2; dy++) {
            Vec3 foot = new Vec3(cx, baseY + dy, cz);
            if (isSafeStandSpot(level, entity, foot, false)) return foot;
        }
        return null;
    }
}
