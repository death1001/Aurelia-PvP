package pvp.thanos.entity.goal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import pvp.thanos.entity.ThanosEntity;

import javax.annotation.Nullable;

/** 无锁敌时围绕生成点半径 16 格缓慢漫游（坐下或亡语期间不移动）。 */
public final class ThanosHomeStrollGoal extends WaterAvoidingRandomStrollGoal {
    private final ThanosEntity thanos;
    private final int homeRadius;

    public ThanosHomeStrollGoal(ThanosEntity thanos, double speedModifier, int homeRadius) {
        super(thanos, speedModifier);
        this.thanos = thanos;
        this.homeRadius = homeRadius;
    }

    @Override
    public boolean canUse() {
        if (thanos.isOrderedToSit() || thanos.isDyingSnap()) return false;
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (thanos.isOrderedToSit() || thanos.isDyingSnap()) return false;
        return super.canContinueToUse();
    }

    @Nullable
    @Override
    protected Vec3 getPosition() {
        BlockPos home = thanos.getHomePos();
        if (thanos.blockPosition().distSqr(home) > (double) homeRadius * homeRadius) {
            return DefaultRandomPos.getPosTowards(thanos, 12, 6, Vec3.atBottomCenterOf(home), Math.PI / 2.0D);
        }
        Vec3 pos = super.getPosition();
        if (pos != null && pos.distanceToSqr(Vec3.atBottomCenterOf(home)) > (double) homeRadius * homeRadius) {
            return DefaultRandomPos.getPosTowards(thanos, 10, 5, Vec3.atBottomCenterOf(home), Math.PI / 2.0D);
        }
        return pos;
    }
}
