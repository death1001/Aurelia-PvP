package pvp.ironman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.RepulsorBolt;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 蓝色激光弹体渲染器：按实体 yaw/pitch 旋转，使细长光束始终朝飞行方向。 */
public class RepulsorBoltRenderer extends GeoEntityRenderer<RepulsorBolt> {

    public RepulsorBoltRenderer(EntityRendererProvider.Context context) {
        super(context, new RepulsorBoltModel());
        this.withScale(1.0f);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void applyRotations(RepulsorBolt entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTick) {
        // 非 LivingEntity 的 rotationYaw 形参可能为 0，直接读实体插值后的 yaw/pitch
        poseStack.mulPose(Axis.YP.rotationDegrees(
                net.minecraft.util.Mth.lerp(partialTick, entity.yRotO, entity.getYRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(
                net.minecraft.util.Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
    }
}
