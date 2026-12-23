package pvp.ironman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.RepulsorBolt;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 蓝色激光弹体渲染器：按实体 yaw/pitch 旋转，使细长光束始终朝飞行方向。 */
public class RepulsorBoltRenderer extends GeoEntityRenderer<RepulsorBolt> {

    public RepulsorBoltRenderer(EntityRendererProvider.Context context) {
        super(context, new RepulsorBoltModel());
        this.withScale(1.0f);
    }

    @Override
    protected void applyRotations(RepulsorBolt entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTick) {
        // 模型沿 +Z 摆放：先局部俯仰（xRot 负值朝上），再绕 Y 偏航，与 syncRotation 一致
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
    }
}
