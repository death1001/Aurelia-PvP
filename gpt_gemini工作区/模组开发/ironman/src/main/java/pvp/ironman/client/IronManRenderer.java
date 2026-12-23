package pvp.ironman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import pvp.ironman.entity.IronManEntity;
import pvp.ironman.entity.IronManModel;

public class IronManRenderer extends GeoEntityRenderer<IronManEntity> {
    public IronManRenderer(EntityRendererProvider.Context context) {
        super(context, new IronManModel());
        // Geckolib 会把 geo.json 的像素坐标自动 /16（16 像素 = 1 格），
        // 所以这里只能给「相对倍数」，不能再用 1/16 量级的缩放，否则会双重缩小。
        // 模型 baked 后约 1.44 格宽 × 2.0 格高，碰撞箱为 1.2 宽 × 1.9 高：
        // 垂直 0.95 精确贴合碰撞箱，水平保持 1.0 略宽于碰撞箱以体现胖体型。
        this.withScale(1.0f, 0.95f);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    /**
     * 修复“脸反了”：Geckolib 的 applyRotations 会把模型按 (180° - 实体朝向) 旋转，
     * 这要求模型正面朝 -Z（Bedrock 约定）。但导出的 geo.json 面部（z=5 的眼睛层）
     * 在 +Z，导致渲染时后脑勺朝前。整体绕 Y 轴再转 180° 即可，不影响动画内部前后关系。
     */
    @Override
    public void render(IronManEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180f));
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
