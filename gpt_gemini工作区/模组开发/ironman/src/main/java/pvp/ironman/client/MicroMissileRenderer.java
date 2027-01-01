package pvp.ironman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.MicroMissile;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 横置微型导弹渲染器：按实体 yaw/pitch 旋转，并挂载尾喷口/导引头自发光层。 */
public class MicroMissileRenderer extends GeoEntityRenderer<MicroMissile> {

    public MicroMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new MicroMissileModel());
        this.withScale(1.0f);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public boolean shouldRender(MicroMissile entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cx, double cy, double cz) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() && entity.distanceToSqr(cx,cy,cz) < 3.24D) return false;
        return super.shouldRender(entity,frustum,cx,cy,cz);
    }

    @Override
    protected void applyRotations(MicroMissile entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTick) {
        // 非 LivingEntity 的 rotationYaw 形参可能为 0，直接读实体插值后的 yaw/pitch
        poseStack.mulPose(Axis.YP.rotationDegrees(
                net.minecraft.util.Mth.lerp(partialTick, entity.yRotO, entity.getYRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(
                net.minecraft.util.Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
    }
}
