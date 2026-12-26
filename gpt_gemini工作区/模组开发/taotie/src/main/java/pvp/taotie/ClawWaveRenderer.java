package pvp.taotie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 炼狱爪 [X] 魔爪贯空剑气波自定义 3D 渲染器：
 * 无光影环境下采用「深渊紫黑实体基底 + 炽紫锋刃 + 立体交叉背鳍」三层结构，
 * 宽约 1.7m、高约 0.85m，无论背后第三人称还是侧面都能清晰辨识三道魔爪弧刃。
 */
public final class ClawWaveRenderer extends EntityRenderer<ClawWaveEntity> {
    private static final ResourceLocation TEX_VIOLET =
        new ResourceLocation(TaotieMod.MOD_ID, "effeks/textures/claw_4stripe_violet.png");

    public ClawWaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ClawWaveEntity entity) {
        return TEX_VIOLET;
    }

    @Override
    public void render(ClawWaveEntity entity, float entityYaw, float partialTick,
                       PoseStack pose, MultiBufferSource buffers, int packedLight) {
        Vec3 vel = entity.getDeltaMovement();
        if (vel.lengthSqr() < 1.0e-6) return;

        float age = entity.tickCount + partialTick;
        float alpha = Mth.clamp((14.0F - age) / 3.5F, 0.0F, 1.0F);
        if (alpha <= 0.01F) return;

        float yawDeg = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
        float horiz = (float) Math.hypot(vel.x, vel.z);
        float pitchDeg = (float) Math.toDegrees(Math.atan2(-vel.y, Math.max(horiz, 1.0e-4)));

        pose.pushPose();
        try {
            pose.translate(0.0, 0.42, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
            pose.mulPose(Axis.XP.rotationDegrees(pitchDeg));

            // 1) 主斜劈弧刃（Alpha 实色基底保证白天高对比，不发白）
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(26.0F));
            VertexConsumer vcBase = buffers.getBuffer(RenderType.entityTranslucent(TEX_VIOLET));
            Matrix4f matBase = pose.last().pose();
            Matrix3f normBase = pose.last().normal();
            drawCrescentBlade(vcBase, matBase, normBase, 1.18F, 1.05F, 0.0F, 0.24F, 1.00F, 0.96F, 1.00F, 0.96F * alpha);

            // 2) 炽紫荧光锋芯（全亮发光层，适度半透避免过曝）
            VertexConsumer vcGlow = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX_VIOLET));
            drawCrescentBlade(vcGlow, matBase, normBase, 1.12F, 0.72F, 0.04F, 0.20F, 0.92F, 0.48F, 1.00F, 0.85F * alpha);
            pose.popPose();

            // 3) 交叉立刃背鳍（-52 度大倾角，第三人称正后方视野高度饱满！）
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(-52.0F));
            Matrix4f matFin = pose.last().pose();
            Matrix3f normFin = pose.last().normal();
            drawCrescentBlade(vcBase, matFin, normFin, 1.02F, 0.88F, 0.0F, 0.22F, 0.92F, 0.85F, 1.00F, 0.88F * alpha);
            drawCrescentBlade(vcGlow, matFin, normFin, 0.96F, 0.56F, 0.02F, 0.16F, 0.84F, 0.34F, 1.00F, 0.72F * alpha);
            pose.popPose();
        } finally {
            pose.popPose();
        }
    }

    private static void drawCrescentBlade(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                          float radius, float depth, float yOff, float archH,
                                          float r, float g, float b, float a) {
        int segs = 12;
        float arc = (float) Math.toRadians(125.0);
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = (u0 - 0.5F) * arc;
            float a1 = (u1 - 0.5F) * arc;

            float t0 = Mth.sin(u0 * Mth.PI);
            float t1 = Mth.sin(u1 * Mth.PI);
            float zLead0 = Mth.cos(a0) * radius;
            float zLead1 = Mth.cos(a1) * radius;
            float zTail0 = zLead0 - depth * (0.24F + 0.76F * t0);
            float zTail1 = zLead1 - depth * (0.24F + 0.76F * t1);
            float x0 = Mth.sin(a0) * radius;
            float x1 = Mth.sin(a1) * radius;
            float y0 = yOff + archH * t0;
            float y1 = yOff + archH * t1;
            float yTail0 = yOff - archH * 0.35F * t0;
            float yTail1 = yOff - archH * 0.35F * t1;

            // 正面
            vtx(vc, mat, norm, x0, y0, zLead0, u0, 0.04F, r, g, b, a);
            vtx(vc, mat, norm, x1, y1, zLead1, u1, 0.04F, r, g, b, a);
            vtx(vc, mat, norm, x1 * 0.82F, yTail1, zTail1, u1, 0.96F, r, g, b, a * 0.45F);
            vtx(vc, mat, norm, x0 * 0.82F, yTail0, zTail0, u0, 0.96F, r, g, b, a * 0.45F);
            // 背面
            vtx(vc, mat, norm, x0 * 0.82F, yTail0, zTail0, u0, 0.96F, r, g, b, a * 0.45F);
            vtx(vc, mat, norm, x1 * 0.82F, yTail1, zTail1, u1, 0.96F, r, g, b, a * 0.45F);
            vtx(vc, mat, norm, x1, y1, zLead1, u1, 0.04F, r, g, b, a);
            vtx(vc, mat, norm, x0, y0, zLead0, u0, 0.04F, r, g, b, a);
        }
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                            float x, float y, float z, float u, float v,
                            float r, float g, float b, float a) {
        vc.vertex(mat, x, y, z)
            .color(r, g, b, a)
            .uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(LightTexture.FULL_BRIGHT)
            .normal(norm, 0.0F, 1.0F, 0.0F)
            .endVertex();
    }
}
