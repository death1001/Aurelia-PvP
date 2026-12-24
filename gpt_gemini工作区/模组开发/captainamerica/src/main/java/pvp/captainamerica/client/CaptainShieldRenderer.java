package pvp.captainamerica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 振金盾牌投射物渲染：entityCutoutNoCull 裁出圆形轮廓，按飞行方向旋转。 */
public final class CaptainShieldRenderer extends GeoEntityRenderer<CaptainShieldProjectile> {
    public CaptainShieldRenderer(EntityRendererProvider.Context context) {
        super(context, new CaptainShieldModel());
        this.withScale(1.0f);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(CaptainShieldProjectile animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected void applyRotations(CaptainShieldProjectile entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTick) {
        // 先对齐飞行方向，再放平为略前倾 8° 的水平飞盘姿态，仅绕盾面法线 Z 轴单轴高速平旋
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(82.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(ageInTicks * 38.0F));
    }
}
