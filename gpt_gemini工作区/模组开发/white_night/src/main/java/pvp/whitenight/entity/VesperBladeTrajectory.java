package pvp.whitenight.entity;

import pvp.whitenight.entity.VesperAnimationState.SwordSkill;
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;

/**
 * 六柄独立悬剑世界空间轨迹插值器（1:1 移植自资源包 source/swords/trajectory_reference.py）。
 * 纯数学无 Minecraft 运行时依赖，同时供服务端命中/扫掠判定与客户端 6 槽渲染代理共享，保证所见即所打。
 *
 * 坐标系约定：
 * - 单位：世界格（blocks），+Y 向上；
 * - 独立剑模型 canonical 轴向：剑身/剑尖指向 +Y，roll 绕 Y 轴；
 * - 钉地姿态：根位置 = 地面落点 - 朝向向量 * tipOffsetBlocks（由 tip - 0.12 保证剑尖插入地面 0.12 格）。
 */
public final class VesperBladeTrajectory {
    private VesperBladeTrajectory() {}

    public record Vec3d(double x, double y, double z) {
        public static final Vec3d ZERO = new Vec3d(0.0, 0.0, 0.0);

        public Vec3d add(Vec3d o) { return new Vec3d(x + o.x, y + o.y, z + o.z); }
        public Vec3d add(double dx, double dy, double dz) { return new Vec3d(x + dx, y + dy, z + dz); }
        public Vec3d sub(Vec3d o) { return new Vec3d(x - o.x, y - o.y, z - o.z); }
        public Vec3d mul(double t) { return new Vec3d(x * t, y * t, z * t); }
        public double dot(Vec3d o) { return x * o.x + y * o.y + z * o.z; }
        public double lengthSq() { return x * x + y * y + z * z; }
        public double length() { return Math.sqrt(lengthSq()); }
        public Vec3d unit() {
            double len = Math.max(length(), 1.0e-12);
            return new Vec3d(x / len, y / len, z / len);
        }
        public static Vec3d mix(Vec3d a, Vec3d b, double t) {
            return new Vec3d(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t);
        }
    }

    /** 单位四元数 (w, x, y, z)。 */
    public record Quat(double w, double x, double y, double z) {
        public static final Quat IDENTITY = new Quat(1.0, 0.0, 0.0, 0.0);

        public double dot(Quat o) { return w * o.w + x * o.x + y * o.y + z * o.z; }

        public Quat normalized() {
            double len = Math.max(Math.sqrt(w * w + x * x + y * y + z * z), 1.0e-12);
            return new Quat(w / len, x / len, y / len, z / len);
        }

        public Quat mul(Quat o) {
            return new Quat(
                w * o.w - x * o.x - y * o.y - z * o.z,
                w * o.x + x * o.w + y * o.z - z * o.y,
                w * o.y - x * o.z + y * o.w + z * o.x,
                w * o.z + x * o.y - y * o.x + z * o.w
            ).normalized();
        }

        /** 将向量 (0, 1, 0) 经该四元数旋转后的世界方向（即剑尖朝向）。 */
        public Vec3d rotateUp() {
            // q * (0, 0, 1, 0) * q^-1
            double rx = 2.0 * (x * y - w * z);
            double ry = 1.0 - 2.0 * (x * x + z * z);
            double rz = 2.0 * (y * z + w * x);
            return new Vec3d(rx, ry, rz).unit();
        }

        /** 从 Y 轴旋转角（弧度）构造四元数。 */
        public static Quat fromAxisY(double rad) {
            double h = rad * 0.5;
            return new Quat(Math.cos(h), 0.0, Math.sin(h), 0.0);
        }

        /** 从 Z 轴旋转角（弧度）构造四元数。 */
        public static Quat fromAxisZ(double rad) {
            double h = rad * 0.5;
            return new Quat(Math.cos(h), 0.0, 0.0, Math.sin(h));
        }
    }

    public record Pose(Vec3d pos, Quat rot) {
        public Vec3d tipPosition(double tipOffsetBlocks) {
            return pos.add(rot.rotateUp().mul(tipOffsetBlocks));
        }
    }

    /**
     * 施法锚点快照（由服务端验证地面/目标后锁定下发）。
     * floorVertices[0..5] 按 SwordSlot.index (l1, l2, l3, r1, r2, r3) 排列。
     * huntStrikePoints[0..2] / huntRefreshPoints[0..2] 对应 HUNT_SLOTS (l1, r2, l3)。
     */
    public static final class Anchors {
        public final Vec3d origin;
        public final double headingRad;
        public final Vec3d[] floorVertices;
        public final Vec3d[] huntStrikePoints;
        public final Vec3d[] huntRefreshPoints;
        public final boolean[] huntHasRefresh;

        public Anchors(Vec3d origin, double headingRad, Vec3d[] floorVertices,
                       Vec3d[] huntStrikePoints, Vec3d[] huntRefreshPoints, boolean[] huntHasRefresh) {
            this.origin = origin;
            this.headingRad = headingRad;
            this.floorVertices = floorVertices;
            this.huntStrikePoints = huntStrikePoints;
            this.huntRefreshPoints = huntRefreshPoints;
            this.huntHasRefresh = huntHasRefresh;
        }

        public Vec3d frame(double x, double y, double z) {
            double c = Math.cos(headingRad);
            double s = Math.sin(headingRad);
            return origin.add(x * c - z * s, y, x * s + z * c);
        }
    }

    public static double ease(double t) {
        double clamped = Math.min(1.0, Math.max(0.0, t));
        return clamped * clamped * (3.0 - 2.0 * clamped);
    }

    /** 最短弧四元数：将规范剑轴 +Y 旋至向量 v（确定性对跖处理）。 */
    public static Quat aim(Vec3d v) {
        Vec3d u = v.unit();
        if (u.lengthSq() < 0.1) return Quat.IDENTITY;
        if (u.y < -0.9999999) return new Quat(0.0, 1.0, 0.0, 0.0);
        return new Quat(1.0 + u.y, u.z, 0.0, -u.x).normalized();
    }

    /** 最短弧球面线性插值（SLERP），防止倒置翻转。 */
    public static Quat slerp(Quat a, Quat b, double t) {
        double d = a.dot(b);
        Quat target = b;
        if (d < 0.0) {
            target = new Quat(-b.w, -b.x, -b.y, -b.z);
            d = -d;
        }
        if (d > 0.999) {
            return new Quat(
                a.w + (target.w - a.w) * t,
                a.x + (target.x - a.x) * t,
                a.y + (target.y - a.y) * t,
                a.z + (target.z - a.z) * t
            ).normalized();
        }
        d = Math.min(1.0, Math.max(-1.0, d));
        double angle = Math.acos(d);
        double sinA = Math.sin(angle);
        double w0 = Math.sin((1.0 - t) * angle) / sinA;
        double w1 = Math.sin(t * angle) / sinA;
        return new Quat(
            a.w * w0 + target.w * w1,
            a.x * w0 + target.x * w1,
            a.y * w0 + target.y * w1,
            a.z * w0 + target.z * w1
        ).normalized();
    }

    /**
     * 按实体世界坐标与身体朝向（MC yBodyRot 角度制）估算某槽位的静态绑定插槽世界姿态。
     * 与 GeoEntityRenderer 的 applyRotations(180 - bodyYaw) 严格一致：
     * 模型 -Z 为正前方，+Z 为背后剑翼，+X 为右侧（orbit_r*），-X 为左侧（orbit_l*）。
     */
    public static Pose estimateSocketPose(Vec3d entityPos, float bodyYawDeg, SwordSlot slot) {
        double phi = Math.toRadians(180.0 - bodyYawDeg);
        double c = Math.cos(phi);
        double s = Math.sin(phi);
        double lx = slot.bindPivotX;
        double ly = slot.bindPivotY;
        double lz = slot.bindPivotZ;
        Vec3d worldPos = new Vec3d(
            entityPos.x + lx * c + lz * s,
            entityPos.y + ly,
            entityPos.z - lx * s + lz * c
        );
        // Bedrock 原生旋转 Z 角取反对应右手坐标系 +Z 旋转，使左/右剑翼自然向外展开
        Quat rot = Quat.fromAxisY(phi).mul(Quat.fromAxisZ(Math.toRadians(-slot.nativeBladeZDeg)));
        return new Pose(worldPos, rot);
    }

    /**
     * 计算剑牢六边形 6 个顶点在 XZ 平面的水平坐标（未贴地前），按 SwordSlot.index (l1..r3) 输出。
     */
    public static Vec3d[] computePrisonHexVertices(Vec3d center, double headingRad, double radius) {
        Vec3d[] out = new Vec3d[6];
        // vertexOrder: l1, r1, l2, r2, l3, r3 均匀分布 60° 间隔
        for (int k = 0; k < 6; k++) {
            SwordSlot slot = SwordSlot.PRISON_VERTEX_ORDER[k];
            double ang = headingRad + Math.toRadians(k * 60.0 + 30.0);
            out[slot.index] = new Vec3d(
                center.x + Math.cos(ang) * radius,
                center.y,
                center.z + Math.sin(ang) * radius
            );
        }
        return out;
    }

    private record Key(double tick, Pose pose) {}

    /**
     * 采样独立飞剑在 [detachTick, dockTick] 内的世界姿态（pos, rot）。
     * 若槽位未参与、未激活或不在离体区间内，返回 null。
     */
    public static Pose sample(SwordSkill skill, SwordSlot slot, double t, int activeSlotsMask,
                              Anchors anchors, Pose releaseSocket, Pose liveSocket) {
        if (skill == SwordSkill.NONE || (activeSlotsMask & slot.bit) == 0) return null;
        int a = slot.detachTick(skill);
        int b = slot.dockTick(skill);
        if (a < 0 || t < a || t > b) return null;
        if (t >= b) return liveSocket;

        double tip = slot.tipOffsetBlocks;
        int i = slot.index;
        Quat down = aim(new Vec3d(0.0, -1.0, 0.0));
        Key[] keys;

        if (skill == SwordSkill.SWORD_PRISON) {
            Vec3d v = anchors.floorVertices[i];
            Vec3d radial = new Vec3d(v.x - anchors.origin.x, 0.0, v.z - anchors.origin.z).unit();
            Vec3d apex = v.add(radial.mul(0.35)).add(0.0, 2.7 + tip, 0.0);
            Vec3d planted = v.add(0.0, tip - 0.12, 0.0);
            int hold = 70 + 2 * (i % 3);
            Vec3d pullUp = planted.add(0.0, 1.1, 0.0);
            keys = new Key[] {
                new Key(a, releaseSocket),
                new Key(a + 10, new Pose(apex, down)),
                new Key(a + 16, new Pose(planted, down)),
                new Key(hold, new Pose(planted, down)),
                new Key(hold + 5, new Pose(pullUp, aim(liveSocket.pos.sub(planted)))),
                new Key(b, liveSocket)
            };
        } else if (skill == SwordSkill.SWORD_HUNT) {
            int hIdx = slot.huntOrderIndex();
            if (hIdx < 0 || anchors.huntStrikePoints[hIdx] == null) return null;
            Vec3d tgt = anchors.huntStrikePoints[hIdx];
            Vec3d tgt2 = (anchors.huntHasRefresh[hIdx] && anchors.huntRefreshPoints[hIdx] != null)
                ? anchors.huntRefreshPoints[hIdx] : tgt;
            Vec3d bend = new Vec3d(
                Math.cos(anchors.headingRad + 1.2 * i) * 0.8,
                0.0,
                Math.sin(anchors.headingRad + 1.2 * i) * 0.8
            );
            Vec3d apex = Vec3d.mix(releaseSocket.pos, tgt, 0.47).add(bend).add(0.0, 0.75, 0.0);
            Vec3d vec = tgt2.sub(apex).unit();
            Vec3d hit = tgt2.add(vec.mul(-tip));
            Vec3d overshoot = hit.add(vec.mul(0.28));
            Vec3d retMid = Vec3d.mix(overshoot, liveSocket.pos, 0.6).add(0.0, 0.9, 0.0);
            keys = new Key[] {
                new Key(a, releaseSocket),
                new Key(a + 8, new Pose(apex, aim(tgt.sub(apex)))),
                new Key(a + 16, new Pose(hit, aim(vec))),
                new Key(a + 18, new Pose(overshoot, aim(vec))),
                new Key(b - 6, new Pose(retMid, aim(liveSocket.pos.sub(overshoot)))),
                new Key(b, liveSocket)
            };
        } else {
            // SWORD_CONVERGENCE: 6 柄升空成冠 -> 编织竖直巨型十字 -> 悬停锁定 -> 集中下刺 -> 召回
            double deg = Math.toRadians(i * 60.0 + 8.0);
            Vec3d crown = anchors.frame(3.0 * Math.cos(deg), 6.3 + 0.2 * (i % 3), 2.1 * Math.sin(deg));
            double[][] arms = {
                {-1.65, 0.0, 0.0},
                {0.0, 1.72, 0.0},
                {0.0, 0.0, -1.10},
                {1.65, 0.0, 0.0},
                {0.0, -1.72, 0.0},
                {0.0, 0.0, 1.10}
            };
            Vec3d crossCenter = anchors.frame(0.0, 6.4, 0.0);
            Vec3d cross = anchors.frame(arms[i][0], 6.4 + arms[i][1], arms[i][2]);
            Vec3d cvec = crossCenter.sub(cross).unit();
            Vec3d contact = anchors.frame(0.5 * Math.cos(deg), 0.0, 0.5 * Math.sin(deg));
            Vec3d land = contact.add(0.0, tip - 0.12, 0.0);
            Vec3d apex = cross.add(0.0, 0.52, 0.0);
            int rec = 80 + 2 * (i % 3);
            Vec3d crownAim = anchors.frame(0.0, 7.0, 0.0).sub(crown);
            Vec3d liftOff = land.add(0.0, 1.5, 0.0);
            keys = new Key[] {
                new Key(a, releaseSocket),
                new Key(a + 12, new Pose(crown, aim(crownAim))),
                new Key(38, new Pose(crown, aim(cvec))),
                new Key(48, new Pose(cross, aim(cvec))),
                new Key(57, new Pose(cross, aim(cvec))),
                new Key(62, new Pose(apex, down)),
                new Key(69 + (i % 3), new Pose(land, down)),
                new Key(rec, new Pose(land, down)),
                new Key(rec + 6, new Pose(liftOff, aim(liveSocket.pos.sub(land)))),
                new Key(b, liveSocket)
            };
        }

        for (int k = 0; k < keys.length - 1; k++) {
            Key u = keys[k];
            Key v = keys[k + 1];
            if (t >= u.tick && t <= v.tick && v.tick > u.tick) {
                double w = ease((t - u.tick) / (v.tick - u.tick));
                return new Pose(Vec3d.mix(u.pose.pos, v.pose.pos, w), slerp(u.pose.rot, v.pose.rot, w));
            }
        }
        return keys[keys.length - 1].pose;
    }
}
