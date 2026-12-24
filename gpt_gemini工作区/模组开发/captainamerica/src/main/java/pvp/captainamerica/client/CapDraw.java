package pvp.captainamerica.client;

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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.captainamerica.CaptainAmericaMod;

import java.util.List;

import static java.lang.Math.*;

/**
 * 美国队长客户端合批特效绘制器（Oculus/Embeddium 兼容）：
 *  - 4x4 自发光图集（五角星盾徽、振金涟漪、六边形护盾球壳网格、破风锥、防反光盾、战意光柱）；
 *  - 半球能量穹顶构建器 + 三色羽化流光丝带 + 振金折线电弧。
 */
final class CapDraw {
    static final double TAU = 2.0D * PI;
    static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    // 美队振金/星条科技色板
    static final int WHITE = 0xFFFFFF;
    static final int CAP_BLUE = 0x2692FF;
    static final int CAP_RED = 0xFF263B;
    static final int VIBRANIUM_CYAN = 0x5CE1FF;
    static final int VIBRANIUM_ICE = 0xC8F7FF;
    static final int RALLY_GOLD = 0xFFD44D;
    static final int RALLY_WARM = 0xFFF2B5;
    static final int DUST_TINT = 0xDCE6F2;

    // 4x4 图集格位索引（assets/captainamerica/textures/vfx/cap_vfx.png）
    static final int T_EMBLEM = 0;
    static final int T_RIPPLE = 1;
    static final int T_HEX_MESH = 2;
    static final int T_FLARE = 3;
    static final int T_CONE = 4;
    static final int T_BAND = 5;
    static final int T_SHOCK = 6;
    static final int T_ARC = 7;
    static final int T_PILLAR = 8;
    static final int T_AEGIS = 9;
    static final int T_DUST = 10;
    static final int T_SPARK = 11;
    static final int T_DBL_RING = 12;
    static final int T_STAR = 13;
    static final int T_GLOW = 14;
    static final int T_MERIDIAN = 15;

    private static final class Layers extends RenderType {
        private Layers() {
            super("captainamerica_vfx", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    256, false, false, () -> {}, () -> {});
        }

        static final RenderType ATLAS = create("captainamerica_vfx_atlas", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new TextureStateShard(
                                CaptainAmericaMod.rl("textures/vfx/cap_vfx.png"), true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(false));

        static final RenderType RIBBON = create("captainamerica_vfx_ribbon", DefaultVertexFormat.POSITION_COLOR,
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
    private int remaining = 6400;

    CapDraw(PoseStack pose, Camera camera, boolean firstPerson) {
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
        return remaining > 256 && eye.distanceToSqr(p) < 36.0D * 36.0D;
    }

    double localFade(Vec3 p, double distSq) {
        if (!local) return 1.0D;
        return eye.distanceToSqr(p) < distSq ? 0.22D : 1.0D;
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

    /** 支持底部/顶部独立透明度的四顶点贴片（用于半球穹顶菲涅尔渐变）。 */
    void quadFade(int tile, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alphaAB, double alphaCD) {
        if (remaining <= 0 || (alphaAB < 0.004D && alphaCD < 0.004D)) return;
        remaining--;
        float u = ((tile % 4) * 512.0F + 1.0F) / 2048.0F;
        float v = ((tile / 4) * 512.0F + 1.0F) / 2048.0F;
        float s = 510.0F / 2048.0F;
        int a1 = (int) (255.0D * min(1.0D, max(0.0D, alphaAB)));
        int a2 = (int) (255.0D * min(1.0D, max(0.0D, alphaCD)));
        atlasVertex(a, u, v, rgb, a1);
        atlasVertex(b, u + s, v, rgb, a1);
        atlasVertex(c, u + s, v + s, rgb, a2);
        atlasVertex(d, u, v + s, rgb, a2);
    }

    void plane(int tile, Vec3 center, Vec3 axisX, Vec3 axisY, int rgb, double opacity) {
        quad(tile,
                center.subtract(axisX).add(axisY),
                center.add(axisX).add(axisY),
                center.add(axisX).subtract(axisY),
                center.subtract(axisX).subtract(axisY),
                rgb, opacity);
    }

    void floor(int tile, Vec3 pos, double yOff, double radius, double angle, int rgb, double opacity) {
        if (opacity < 0.004D || radius < 0.02D) return;
        plane(tile, pos.add(0.0D, yOff, 0.0D),
                radial(angle, radius), radial(angle + PI * 0.5D, radius), rgb, opacity);
    }

    void billboard(int tile, Vec3 pos, double size, double roll, int rgb, double opacity) {
        double eff = opacity * localFade(pos, 2.0D);
        if (eff < 0.004D || size <= 0.005D) return;
        Vec3 x = right.scale(cos(roll) * size).add(up.scale(sin(roll) * size));
        Vec3 y = up.scale(cos(roll) * size).subtract(right.scale(sin(roll) * size));
        plane(tile, pos, x, y, rgb, eff);
    }

    void disk(int tile, Vec3 center, Vec3 normal, double radius, double roll, int rgb, double opacity) {
        if (opacity < 0.004D || radius < 0.02D) return;
        Vec3 n = normal.lengthSqr() < 1e-8 ? UP : normal.normalize();
        Vec3 u = n.cross(abs(n.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        Vec3 v = n.cross(u);
        Vec3 x = u.scale(cos(roll) * radius).add(v.scale(sin(roll) * radius));
        Vec3 y = v.scale(cos(roll) * radius).subtract(u.scale(sin(roll) * radius));
        plane(tile, center, x, y, rgb, opacity);
    }

    /** 竖直战意光柱（双交叉面片，底部亮向上羽化）。 */
    void pillar(Vec3 base, double radius, double height, int rgb, double opacity) {
        if (opacity < 0.004D || height < 0.1D) return;
        Vec3 top = base.add(0.0D, height, 0.0D);
        Vec3 rx = new Vec3(radius, 0.0D, 0.0D);
        Vec3 rz = new Vec3(0.0D, 0.0D, radius);
        quad(T_PILLAR, top.subtract(rx), top.add(rx), base.add(rx), base.subtract(rx), rgb, opacity);
        quad(T_PILLAR, top.subtract(rz), top.add(rz), base.add(rz), base.subtract(rz), rgb, opacity);
    }

    /** 半透明六边形振金能量半球穹顶（底亮顶柔 + 旋转经线流光拱弧）。 */
    void energyDome(Vec3 center, double radius, double heightScale, double rotAngle,
                    int shellRgb, int rimRgb, double opacity) {
        if (opacity < 0.004D || radius < 0.2D) return;
        int lonSteps = detail(center) ? 16 : 10;
        int latSteps = detail(center) ? 5 : 3;

        // 1) 六边形能量网格球壳（靠近地面与轮廓缘偏亮，穹顶正上方柔和通透）
        for (int lat = 0; lat < latSteps; lat++) {
            double p0 = (PI * 0.48D * lat) / latSteps;
            double p1 = (PI * 0.48D * (lat + 1)) / latSteps;
            double r0 = cos(p0) * radius;
            double r1 = cos(p1) * radius;
            double y0 = sin(p0) * radius * heightScale;
            double y1 = sin(p1) * radius * heightScale;
            // 底部较清晰，顶部淡雅通透
            double a0 = opacity * (0.44D - 0.24D * (lat / (double) latSteps));
            double a1 = opacity * (0.44D - 0.24D * ((lat + 1) / (double) latSteps));

            for (int lon = 0; lon < lonSteps; lon++) {
                double th0 = rotAngle * 0.25D + TAU * lon / lonSteps;
                double th1 = rotAngle * 0.25D + TAU * (lon + 1) / lonSteps;
                Vec3 v00 = center.add(cos(th0) * r0, y0, sin(th0) * r0);
                Vec3 v10 = center.add(cos(th1) * r0, y0, sin(th1) * r0);
                Vec3 v11 = center.add(cos(th1) * r1, y1, sin(th1) * r1);
                Vec3 v01 = center.add(cos(th0) * r1, y1, sin(th0) * r1);
                quadFade(T_HEX_MESH, v01, v11, v10, v00, shellRgb, a1, a0);
            }
        }

        // 2) 两条交叉旋转的振金流光拱弧（强化 3D 穹顶体积感）
        int arcSegs = detail(center) ? 14 : 8;
        for (int arc = 0; arc < 2; arc++) {
            double yaw = rotAngle + arc * (PI * 0.5D);
            double cy = cos(yaw), sy = sin(yaw);
            Vec3 prev = null;
            for (int k = 0; k <= arcSegs; k++) {
                double elev = (PI * k) / arcSegs;
                double h = sin(elev) * radius * heightScale;
                double horiz = cos(elev) * radius * 1.006D;
                Vec3 cur = center.add(cy * horiz, h, sy * horiz);
                if (prev != null) {
                    ribbonSegment(prev, cur, 0.048D, 0.048D, rimRgb, opacity * 0.85D, opacity * 0.85D);
                }
                prev = cur;
            }
        }
    }

    /** 破风锥形气浪（用于 V 奔袭擒抱：tip 在前端，base 在尾端展开）。 */
    void sonicCone(Vec3 tip, Vec3 dir, double length, double radius, int rgb, double opacity) {
        if (opacity < 0.004D || length < 0.1D) return;
        Vec3 d = dir.lengthSqr() < 1e-8 ? new Vec3(0.0D, 0.0D, 1.0D) : dir.normalize();
        Vec3 u = d.cross(abs(d.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        Vec3 v = d.cross(u);
        Vec3 tail = tip.subtract(d.scale(length));
        int sides = 6;
        Vec3 prevDir = u;
        for (int i = 1; i <= sides; i++) {
            double th = TAU * i / sides;
            Vec3 curDir = u.scale(cos(th)).add(v.scale(sin(th)));
            Vec3 t0 = tip.add(prevDir.scale(radius * 0.16D));
            Vec3 t1 = tip.add(curDir.scale(radius * 0.16D));
            Vec3 b1 = tail.add(curDir.scale(radius));
            Vec3 b0 = tail.add(prevDir.scale(radius));
            quad(T_CONE, t0, t1, b1, b0, rgb, opacity);
            prevDir = curDir;
        }
    }

    /** 单段面向相机的羽化丝带（芯亮 + 两侧 2.5x 羽化）。 */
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

        remaining--;
        ribbonVertex(aLo, rgb, aA);
        ribbonVertex(aHi, rgb, aA);
        ribbonVertex(bHi, rgb, aB);
        ribbonVertex(bLo, rgb, aB);

        if (aA >= 30 || aB >= 30) {
            Vec3 fA = sA.scale(2.5D), fB = sB.scale(2.5D);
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

    /** 振金盾牌三色流光丝带（中心炽白、左右并行红/蓝双边，电影级回旋飞盾拖尾）。 */
    void tricolorTrail(List<Vec3> points, double opacity) {
        int n = points.size();
        if (n < 2 || opacity < 0.01D) return;
        for (int i = 0; i < n - 1; i++) {
            double f0 = (double) i / (n - 1);
            double f1 = (double) (i + 1) / (n - 1);
            Vec3 p0 = points.get(i);
            Vec3 p1 = points.get(i + 1);
            Vec3 seg = p1.subtract(p0);
            if (seg.lengthSqr() < 1e-6) continue;
            // 计算水平翼展方向（与速度垂直），将红/白/蓝三色带横向展开成飞盘尾流
            Vec3 wing = seg.cross(UP);
            if (wing.lengthSqr() < 1e-6) wing = new Vec3(1.0D, 0.0D, 0.0D);
            else wing = wing.normalize();

            double a0 = opacity * f0 * f0;
            double a1 = opacity * f1 * f1;
            double spread0 = 0.16D * (0.25D + 0.75D * f0);
            double spread1 = 0.16D * (0.25D + 0.75D * f1);

            // 中央白芯
            ribbonSegment(p0, p1, 0.045D * f0, 0.052D * f1, WHITE, a0, a1);
            // 左侧星条红
            ribbonSegment(p0.add(wing.scale(spread0)), p1.add(wing.scale(spread1)),
                    0.036D * f0, 0.044D * f1, CAP_RED, a0 * 0.90D, a1 * 0.90D);
            // 右侧星盾蓝
            ribbonSegment(p0.subtract(wing.scale(spread0)), p1.subtract(wing.scale(spread1)),
                    0.036D * f0, 0.044D * f1, CAP_BLUE, a0 * 0.90D, a1 * 0.90D);
        }
    }

    /** 振金折线电弧（用于弹跳连线与防反震荡）。 */
    void kineticArc(Vec3 a, Vec3 b, double jitter, double width, int rgb, double opacity, double phase) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1e-6 || opacity < 0.01D) return;
        Vec3 side = axis.cross(eye.subtract(a));
        side = side.lengthSqr() < 1e-6 ? right : side.normalize();
        Vec3 tangent = side.cross(axis).normalize();
        int segs = 6;
        Vec3 prev = a;
        for (int i = 1; i <= segs; i++) {
            double t = (double) i / segs;
            double env = sin(PI * t);
            double th = phase + i * 2.57D;
            Vec3 next = a.add(axis.scale(t))
                    .add(side.scale(sin(th) * jitter * env))
                    .add(tangent.scale(cos(th * 1.8D) * jitter * 0.65D * env));
            ribbonSegment(prev, next, width, width, rgb, opacity, opacity);
            prev = next;
        }
    }
}
