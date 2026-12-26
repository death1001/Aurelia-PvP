package pvp.saiyan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.entity.KiProjectileEntity;

/**
 * 气功波 / 连发气弹 / 大爆炸球 / 元气弹多层能量球渲染器：
 *  - 使用实体半透明着色球体：外层高对比暗边主色 + 中层能量辉光 + 中心亮白核心（无光影下层次分明、不泛纯白）
 */
public final class KiProjectileRenderer extends EntityRenderer<KiProjectileEntity> {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");

    public KiProjectileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(KiProjectileEntity entity) {
        return WHITE_TEX;
    }

    @Override
    public void render(KiProjectileEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float r = entity.getVisualRadius();
        int c1 = entity.getPrimaryColor();
        int c2 = entity.getSecondaryColor();

        float pulse = 1.0F + 0.06F * (float) Math.sin((entity.tickCount + partialTick) * 0.45D);
        poseStack.pushPose();
        poseStack.translate(0.0D, r * 0.25D, 0.0D);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
        // 外层主色光壳
        drawSphere(poseStack, vc, r * pulse, 12, 16,
                ((c1 >> 16) & 0xFF) / 255.0F, ((c1 >> 8) & 0xFF) / 255.0F, (c1 & 0xFF) / 255.0F, 0.52F);
        // 中层亮色光核
        drawSphere(poseStack, vc, r * 0.72F * pulse, 10, 14,
                ((c2 >> 16) & 0xFF) / 255.0F, ((c2 >> 8) & 0xFF) / 255.0F, (c2 & 0xFF) / 255.0F, 0.78F);
        // 内部高光芯
        drawSphere(poseStack, vc, r * 0.42F, 8, 12, 1.0F, 1.0F, 1.0F, 0.92F);

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    public static void drawSphere(PoseStack poseStack, VertexConsumer vc, float radius,
                                  int stacks, int slices, float r, float g, float b, float a) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        for (int i = 0; i < stacks; i++) {
            double phi0 = Math.PI * i / stacks;
            double phi1 = Math.PI * (i + 1) / stacks;
            float y0 = (float) Math.cos(phi0) * radius;
            float r0 = (float) Math.sin(phi0) * radius;
            float y1 = (float) Math.cos(phi1) * radius;
            float r1 = (float) Math.sin(phi1) * radius;

            for (int j = 0; j < slices; j++) {
                double th0 = 2.0D * Math.PI * j / slices;
                double th1 = 2.0D * Math.PI * (j + 1) / slices;
                float c0 = (float) Math.cos(th0), s0 = (float) Math.sin(th0);
                float c1 = (float) Math.cos(th1), s1 = (float) Math.sin(th1);

                putV(vc, pose, norm, r0 * c0, y0, r0 * s0, r, g, b, a);
                putV(vc, pose, norm, r1 * c0, y1, r1 * s0, r, g, b, a);
                putV(vc, pose, norm, r1 * c1, y1, r1 * s1, r, g, b, a);
                putV(vc, pose, norm, r0 * c1, y0, r0 * s1, r, g, b, a);
            }
        }
    }

    private static void putV(VertexConsumer vc, Matrix4f pose, Matrix3f norm,
                             float x, float y, float z, float r, float g, float b, float a) {
        vc.vertex(pose, x, y, z)
                .color(r, g, b, a)
                .uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(norm, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
