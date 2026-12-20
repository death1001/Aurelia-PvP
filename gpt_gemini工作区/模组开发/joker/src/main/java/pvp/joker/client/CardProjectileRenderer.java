package pvp.joker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import pvp.joker.entity.CardProjectile;

/**
 * 飞牌投射物的渲染器：模型渲染会造成卡顿，现改为纯白色粒子特效
 * （粒子由 {@link CardProjectile} 客户端 tick 生成），这里不绘制任何几何体，
 * 仅作为实体类型注册所需的占位渲染器。
 */
public class CardProjectileRenderer extends EntityRenderer<CardProjectile> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("joker", "textures/entity/joker.png");

    public CardProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(CardProjectile entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        // 不绘制模型：飞牌轨迹由白色粒子表现
    }

    @Override
    public ResourceLocation getTextureLocation(CardProjectile entity) {
        return TEXTURE;
    }
}
