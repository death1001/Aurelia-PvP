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
 * 在无光影环境下以全亮紫晶三爪弯刃形态飞行，贴合碰撞宽度（约 1.6m），末段平滑淡出。
 */
public final class ClawWaveRenderer extends EntityRenderer<ClawWaveEntity> {
    private static final ResourceLocation TEX =
        new ResourceLocation(TaotieMod.MOD_ID, "effeks/textures/claw_4stripe.png");

    public ClawWaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ClawWaveEntity entity) {
        return TEX;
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
            pose.translate(0.0, 0.35, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
            pose.mulPose(Axis.XP.rotationDegrees(pitchDeg));
            // 轻微侧倾呼应「魔爪贯空」三束锐刃视觉
            pose.mulPose(Axis.ZP.rotationDegrees(18.0F));

            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
            Matrix4f mat = pose.last().pose();
            Matrix3f norm = pose.last().normal();

            // 外层深紫刃体 + 内层亮紫白金锋芯（双面绘制）
            drawCrescentBlade(vc, mat, norm, 0.92F, 0.72F, 0.0F, 0.56F, 0.14F, 0.88F, 0.85F * alpha);
            drawCrescentBlade(vc, mat, norm, 0.78F, 0.44F, 0.03F, 0.95F, 0.68F, 1.00F, 0.95F * alpha);
            // 交叉立刃提供立体厚度（第三人称侧面看同样饱满）
            pose.mulPose(Axis.ZP.rotationDegrees(-62.0F));
            mat = pose.last().pose();
            norm = pose.last().normal();
            drawCrescentBlade(vc, mat, norm, 0.68F, 0.46F, 0.0F, 0.78F, 0.34F, 0.98F, 0.65F * alpha);
        } finally {
            pose.popPose();
        }
    }

    private static void drawCrescentBlade(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                          float radius, float depth, float yOff,
                                          float r, float g, float b, float a) {
        int segs = 10;
        float arc = (float) Math.toRadians(115.0);
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = (u0 - 0.5F) * arc;
            float a1 = (u1 - 0.5F) * arc;

            float t0 = Mth.sin(u0 * Mth.PI);
            float t1 = Mth.sin(u1 * Mth.PI);
            float zLead0 = Mth.cos(a0) * radius;
            float zLead1 = Mth.cos(a1) * radius;
            float zTail0 = zLead0 - depth * (0.28F + 0.72F * t0);
            float zTail1 = zLead1 - depth * (0.28F + 0.72F * t1);
            float x0 = Mth.sin(a0) * radius;
            float x1 = Mth.sin(a1) * radius;
            float y0 = yOff + 0.08F * t0;
            float y1 = yOff + 0.08F * t1;

            // 正面
            vtx(vc, mat, norm, x0, y0, zLead0, u0, 0.0F, r, g, b, a);
            vtx(vc, mat, norm, x1, y1, zLead1, u1, 0.0F, r, g, b, a);
            vtx(vc, mat, norm, x1 * 0.84F, y1, zTail1, u1, 1.0F, r, g, b, a * 0.35F);
            vtx(vc, mat, norm, x0 * 0.84F, y0, zTail0, u0, 1.0F, r, g, b, a * 0.35F);
            // 背面
            vtx(vc, mat, norm, x0 * 0.84F, y0, zTail0, u0, 1.0F, r, g, b, a * 0.35F);
            vtx(vc, mat, norm, x1 * 0.84F, y1, zTail1, u1, 1.0F, r, g, b, a * 0.35F);
            vtx(vc, mat, norm, x1, y1, zLead1, u1, 0.0F, r, g, b, a);
            vtx(vc, mat, norm, x0, y0, zLead0, u0, 0.0F, r, g, b, a);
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
