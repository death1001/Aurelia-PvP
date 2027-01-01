package pvp.ironman.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.ironman.IronManMod;

import java.util.List;

import static java.lang.Math.*;

/**
 * 钢铁侠客户端合批特效绘制器（对标 witherstorm StormDraw + spiderman Silk）：
 *  - 使用 RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER + FULL_BRIGHT + COLOR_WRITE，
 *    原生兼容 Oculus 光影与 Embeddium，不写入深度缓冲、不遮挡后续透明体；
 *  - 支持 4x4 自发光图集（半像素防渗边）、3D 圆柱光束、扇形扫射残影、羽化丝带与折线电弧；
 *  - 内置面片预算上限、32 格距离 LOD 与第一人称近距防糊脸降透。
 */
final class IronManDraw {
    static final double TAU = 2.0D * PI;
    static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    // 钢铁侠专属科技色板
    static final int WHITE = 0xFFFFFF;
    static final int ARC_CORE = 0xD8FFFF;
    static final int ARC_CYAN = 0x2CE6FF;
    static final int ARC_DEEP = 0x1688FF;
    static final int GOLD = 0xFFCC44;
    static final int LASER_CORE = 0xFFF2F0;
    static final int LASER_RED = 0xFF1A2A;
    static final int LASER_GLOW = 0xFF4B2B;
    static final int FIRE_CORE = 0xFFF4B8;
    static final int FIRE_ORANGE = 0xFF7B1C;
    static final int SMOKE_TINT = 0xD8E2EC;

    // 4x4 图集格位索引（assets/ironman/textures/vfx/ironman_vfx.png）
    static final int T_GLOW = 0;
    static final int T_BEAM = 1;
    static final int T_RADAR = 2;
    static final int T_FLARE = 3;
    static final int T_PLUME = 4;
    static final int T_SMOKE = 5;
    static final int T_SHOCK = 6;
    static final int T_ARC = 7;
    static final int T_REACTOR = 8;
    static final int T_BLAST = 9;
    static final int T_SWEEP = 10;
    static final int T_SPARK = 11;
    static final int T_HEX_RING = 12;
    static final int T_HEX = 13;
    static final int T_DBL_RING = 14;
    static final int T_DOT = 15;

    private static final class Layers extends RenderType {
        private Layers() {
            super("ironman_vfx", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    256, false, false, () -> {}, () -> {});
        }

        static final RenderType ATLAS = create("ironman_vfx_atlas", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new TextureStateShard(
                                IronManMod.rl("textures/vfx/ironman_vfx.png"), true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(false));

        static final RenderType RIBBON = create("ironman_vfx_ribbon", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 131072, false, true, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));
    }

    private static final MultiBufferSource.BufferSource ATLAS_BUF =
            MultiBufferSource.immediate(new BufferBuilder(262144));
    private static final MultiBufferSource.BufferSource RIBBON_BUF =
            MultiBufferSource.immediate(new BufferBuilder(131072));

    private final Matrix4f matrix;
    private final VertexConsumer atlasOut;
    private final VertexConsumer ribbonOut;
    final Vec3 eye;
    final Vec3 right;
    final Vec3 up;
    final boolean firstPerson;
    boolean local;
    private int remaining = 6000;

    IronManDraw(PoseStack pose, Camera camera, boolean firstPerson) {
        this.matrix = pose.last().pose();
        this.eye = camera.getPosition();
        this.right = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation()));
        this.up = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation()));
        this.firstPerson = firstPerson;
        this.atlasOut = ATLAS_BUF.getBuffer(Layers.ATLAS);
        this.ribbonOut = RIBBON_BUF.getBuffer(Layers.RIBBON);
    }

    void finish() {
        ATLAS_BUF.endBatch(Layers.ATLAS);
        RIBBON_BUF.endBatch(Layers.RIBBON);
    }

    boolean near(Vec3 p) {
        return remaining > 0 && eye.distanceToSqr(p) < 96.0D * 96.0D;
    }

    boolean detail(Vec3 p) {
        return remaining > 256 && eye.distanceToSqr(p) < 34.0D * 34.0D;
    }

    double localFade(Vec3 p, double distSq) {
        if (!local) return 1.0D;
        double d2 = eye.distanceToSqr(p);
        return d2 < distSq ? 0.16D : 1.0D;
    }

    static Vec3 radial(double angle, double r) {
        return new Vec3(r * cos(angle), 0.0D, r * sin(angle));
    }

    private void atlasVertex(Vec3 p, float u, float v, int rgb, int alpha) {
        atlasOut.vertex(matrix, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                .color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    private void ribbonVertex(Vec3 p, int rgb, int alpha) {
        ribbonOut.vertex(matrix, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                .color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha)
                .endVertex();
    }

    // Flat emissive panel in the existing depth-tested ribbon batch, with the same quad budget.
    void panel(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,double opacity) {
        if(remaining<=0 || opacity<.005) return;
        remaining--;
        int al=(int)(255*min(1,opacity));
        ribbonVertex(a,rgb,al);ribbonVertex(b,rgb,al);ribbonVertex(c,rgb,al);ribbonVertex(d,rgb,al);
    }

    /** 4x4 图集四顶点绘制（半像素防渗边）。 */
    void quad(int tile, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double opacity) {
        if (remaining <= 0 || opacity < 0.004D) return;
        remaining--;
        float u = ((tile % 4) * 512.0F + 1.0F) / 2048.0F;
        float v = ((tile / 4) * 512.0F + 1.0F) / 2048.0F;
        float s = 510.0F / 2048.0F;
        int alpha = (int) (255.0D * min(1.0D, max(0.0D, opacity)));
        atlasVertex(a, u, v, rgb, alpha);
        atlasVertex(b, u + s, v, rgb, alpha);
        atlasVertex(c, u + s, v + s, rgb, alpha);
        atlasVertex(d, u, v + s, rgb, alpha);
    }

    void plane(int tile, Vec3 center, Vec3 axisX, Vec3 axisY, int rgb, double opacity) {
        quad(tile,
                center.subtract(axisX).add(axisY),
                center.add(axisX).add(axisY),
                center.add(axisX).subtract(axisY),
                center.subtract(axisX).subtract(axisY),
                rgb, opacity);
    }

    /** 水平贴地贴花（科技阵 / 预警雷达圈 / 扫描环）。 */
    void floor(int tile, Vec3 pos, double yOff, double radius, double angle, int rgb, double opacity) {
        if (opacity < 0.004D || radius < 0.02D) return;
        plane(tile, pos.add(0.0D, yOff, 0.0D),
                radial(angle, radius), radial(angle + PI * 0.5D, radius), rgb, opacity);
    }

    /** 面向相机的公告板贴片（支持旋转与扁率）。 */
    void billboard(int tile, Vec3 pos, double size, double roll, int rgb, double opacity) {
        double eff = opacity * localFade(pos, 2.2D);
        if (eff < 0.004D || size <= 0.005D) return;
        Vec3 x = right.scale(cos(roll) * size).add(up.scale(sin(roll) * size));
        Vec3 y = up.scale(cos(roll) * size).subtract(right.scale(sin(roll) * size));
        plane(tile, pos, x, y, rgb, eff);
    }

    /** 沿任意方向法线平面的圆环/星芒（用于出膛加速环或倾斜冲击波）。 */
    void disk(int tile, Vec3 center, Vec3 normal, double radius, double roll, int rgb, double opacity) {
        if (opacity < 0.004D || radius < 0.02D) return;
        Vec3 n = normal.lengthSqr() < 1e-8 ? UP : normal.normalize();
        Vec3 u = n.cross(abs(n.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        Vec3 v = n.cross(u);
        Vec3 x = u.scale(cos(roll) * radius).add(v.scale(sin(roll) * radius));
        Vec3 y = v.scale(cos(roll) * radius).subtract(u.scale(sin(roll) * radius));
        plane(tile, center, x, y, rgb, opacity);
    }

    /** 3D 圆柱激光束（使用 T_BEAM 横向高光纹理，支持距离 LOD）。 */
    void beamCylinder(Vec3 a, Vec3 b, double radius, int rgb, double opacity) {
        Vec3 diff = b.subtract(a);
        if (diff.lengthSqr() < 1e-6 || opacity < 0.004D) return;
        Vec3 axis = diff.normalize();
        Vec3 side = axis.cross(abs(axis.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        Vec3 perp = axis.cross(side);
        int sides = detail(a) ? 8 : 5;
        Vec3 prev = side.scale(radius);
        for (int i = 1; i <= sides; i++) {
            double theta = TAU * i / sides;
            Vec3 cur = side.scale(radius * cos(theta)).add(perp.scale(radius * sin(theta)));
            quad(T_BEAM, a.add(prev), a.add(cur), b.add(cur), b.add(prev), rgb, opacity);
            prev = cur;
        }
    }

    /** 旋转激光的水平扫射扇形残影（从 leadAngle - arcSpan 渐变高亮到 leadAngle）。 */
    void sweepFan(Vec3 center, double y, double innerR, double outerR,
                  double leadAngle, double arcSpan, int rgb, double opacity) {
        if (opacity < 0.004D) return;
        int segs = detail(center) ? 8 : 4;
        for (int i = 0; i < segs; i++) {
            double f0 = (double) i / segs;
            double f1 = (double) (i + 1) / segs;
            double a0 = leadAngle - arcSpan * (1.0D - f0);
            double a1 = leadAngle - arcSpan * (1.0D - f1);
            Vec3 in0 = center.add(cos(a0) * innerR, y, sin(a0) * innerR);
            Vec3 in1 = center.add(cos(a1) * innerR, y, sin(a1) * innerR);
            Vec3 out1 = center.add(cos(a1) * outerR, y, sin(a1) * outerR);
            Vec3 out0 = center.add(cos(a0) * outerR, y, sin(a0) * outerR);
            double segAlpha = opacity * (f1 * f1);
            quad(T_SWEEP, in0, in1, out1, out0, rgb, segAlpha);
        }
    }

    /** 双交叉锥形推进尾焰（任意视角均有立体感，用于喷气飞行与导弹喷口）。 */
    void thrusterPlume(Vec3 nozzle, Vec3 dir, double length, double radius,
                       int coreRgb, int outerRgb, double opacity) {
        if (opacity < 0.004D || length < 0.05D) return;
        Vec3 d = dir.lengthSqr() < 1e-8 ? new Vec3(0.0D, -1.0D, 0.0D) : dir.normalize();
        Vec3 u = d.cross(abs(d.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        Vec3 v = d.cross(u);
        Vec3 tip = nozzle.add(d.scale(length));
        double eff = opacity * localFade(nozzle, 1.5D);
        // 外层双交叉焰片
        quad(T_PLUME, nozzle.subtract(u.scale(radius)), nozzle.add(u.scale(radius)),
                tip.add(u.scale(radius)), tip.subtract(u.scale(radius)), outerRgb, eff);
        quad(T_PLUME, nozzle.subtract(v.scale(radius)), nozzle.add(v.scale(radius)),
                tip.add(v.scale(radius)), tip.subtract(v.scale(radius)), outerRgb, eff);
        // 内层高亮白芯（更窄更短）
        double cr = radius * 0.52D;
        Vec3 coreTip = nozzle.add(d.scale(length * 0.68D));
        quad(T_PLUME, nozzle.subtract(u.scale(cr)), nozzle.add(u.scale(cr)),
                coreTip.add(u.scale(cr)), coreTip.subtract(u.scale(cr)), coreRgb, min(1.0D, eff * 1.15D));
        quad(T_PLUME, nozzle.subtract(v.scale(cr)), nozzle.add(v.scale(cr)),
                coreTip.add(v.scale(cr)), coreTip.subtract(v.scale(cr)), coreRgb, min(1.0D, eff * 1.15D));
    }

    /** 面向相机的单段羽化丝带（核心高光 + 两侧 2.6x 宽度羽化边，无贴图依赖）。 */
    void ribbonSegment(Vec3 a, Vec3 b, double wA, double wB, int rgb, double alphaA, double alphaB) {
        if (remaining <= 2) return;
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-9) return;
        Vec3 normal = dir.cross(eye.subtract(a));
        if (normal.lengthSqr() < 1e-10) return;
        Vec3 side = normal.normalize();

        int aA = (int) (255.0D * min(1.0D, max(0.0D, alphaA)));
        int aB = (int) (255.0D * min(1.0D, max(0.0D, alphaB)));
        if (aA <= 1 && aB <= 1) return;

        Vec3 sA = side.scale(wA), sB = side.scale(wB);
        Vec3 aLo = a.subtract(sA), aHi = a.add(sA);
        Vec3 bLo = b.subtract(sB), bHi = b.add(sB);

        // 主体芯
        remaining--;
        ribbonVertex(aLo, rgb, aA);
        ribbonVertex(aHi, rgb, aA);
        ribbonVertex(bHi, rgb, aB);
        ribbonVertex(bLo, rgb, aB);

        // 两侧羽化外晕
        if (aA >= 35 || aB >= 35) {
            Vec3 fA = sA.scale(2.6D), fB = sB.scale(2.6D);
            int faA = aA / 2, faB = aB / 2;
            remaining -= 2;
            ribbonVertex(a.subtract(fA), rgb, 0);
            ribbonVertex(aLo, rgb, faA);
            ribbonVertex(bLo, rgb, faB);
            ribbonVertex(b.subtract(fB), rgb, 0);

            ribbonVertex(aHi, rgb, faA);
            ribbonVertex(a.add(fA), rgb, 0);
            ribbonVertex(b.add(fB), rgb, 0);
            ribbonVertex(bHi, rgb, faB);
        }
    }

    /** 连续羽化轨迹丝带（points 从旧到新排列，尾部尖细透明、头部粗亮）。 */
    void ribbonTrail(List<Vec3> points, double headWidth, int coreRgb, int outerRgb, double opacity) {
        int n = points.size();
        if (n < 2 || opacity < 0.01D) return;
        for (int i = 0; i < n - 1; i++) {
            double f0 = (double) i / (n - 1);
            double f1 = (double) (i + 1) / (n - 1);
            Vec3 p0 = points.get(i);
            Vec3 p1 = points.get(i + 1);
            double a0 = opacity * f0 * f0;
            double a1 = opacity * f1 * f1;
            // 外层彩色羽化带
            ribbonSegment(p0, p1, headWidth * (0.15D + 0.85D * f0), headWidth * (0.15D + 0.85D * f1),
                    outerRgb, a0 * 0.78D, a1 * 0.78D);
            // 内层高光白芯
            ribbonSegment(p0, p1, headWidth * 0.42D * f0, headWidth * 0.42D * f1,
                    coreRgb, min(1.0D, a0 * 1.15D), min(1.0D, a1 * 1.15D));
        }
    }

    /** 折线电弧（用于掌心炮命中与能量过载）。 */
    void lightningArc(Vec3 a, Vec3 b, double jitter, double width, int rgb, double opacity, double phase) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1e-6 || opacity < 0.01D) return;
        Vec3 side = axis.cross(eye.subtract(a));
        side = side.lengthSqr() < 1e-6 ? right : side.normalize();
        Vec3 tangent = side.cross(axis).normalize();
        int segs = 5;
        Vec3 prev = a;
        for (int i = 1; i <= segs; i++) {
            double t = (double) i / segs;
            double env = sin(PI * t);
            double th = phase + i * 2.73D;
            Vec3 next = a.add(axis.scale(t))
                    .add(side.scale(sin(th) * jitter * env))
                    .add(tangent.scale(cos(th * 1.9D) * jitter * 0.7D * env));
            ribbonSegment(prev, next, width, width, rgb, opacity, opacity);
            prev = next;
        }
    }
}
