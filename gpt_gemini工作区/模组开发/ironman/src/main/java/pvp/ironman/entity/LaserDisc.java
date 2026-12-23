package pvp.ironman.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

/** Narrow phase, bounded by the first block or nearer entity. */
public final class LaserDisc {
    private LaserDisc() {}
    public static Optional<Vec3> contact(Vec3 start, Vec3 limit, AABB target) {
        if (start.distanceToSqr(limit)<1e-12) return Optional.empty();
        AABB box = target.inflate(.25);
        return box.contains(start) ? Optional.of(start) : box.clip(start,limit);
    }
}
