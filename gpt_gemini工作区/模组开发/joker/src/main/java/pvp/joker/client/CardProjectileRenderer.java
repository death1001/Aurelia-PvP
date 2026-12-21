package pvp.joker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.joker.entity.CardProjectile;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 飞牌渲染器：Geckolib 立体扑克牌模型 + 自转动画。 */
public class CardProjectileRenderer extends GeoEntityRenderer<CardProjectile> {

    public CardProjectileRenderer(EntityRendererProvider.Context context) {
        super(context, new CardProjectileModel());
        this.withScale(1.0f);
    }

    /** 卡牌平躺时正面朝上，绕 X 转 90° 让它立起来面向玩家更清晰。 */
    @Override
    public void render(CardProjectile entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(90f));
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
        poseStack.popPose();
        if(!entity.stuck()) {
            var eye=entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partialTick));
            new Carnival(buffer.getBuffer(ShowLayer.TYPE),poseStack.last().pose(),eye)
                    .flight(entity.getDeltaMovement(),entity.suit(),entity.tickCount+partialTick);
        }
    }
}
