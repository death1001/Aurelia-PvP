package pvp.ironman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.MicroMissile;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 横置微型导弹渲染器：按实体 yaw/pitch 旋转，使弹头始终朝飞行与追踪方向。 */
public class MicroMissileRenderer extends GeoEntityRenderer<MicroMissile> {

    public MicroMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new MicroMissileModel());
        this.withScale(1.0f);
    }

    @Override
    protected void applyRotations(MicroMissile entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTick) {
        // 模型沿 +Z 横置：先局部俯仰，再绕 Y 偏航，与 syncRotation 一致
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
    }
}
