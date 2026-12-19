package pvp.spiderman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import pvp.spiderman.entity.WebProjectile;

/**
 * 蛛丝投射物的渲染器：模型渲染会造成卡顿，现改为纯白色粒子特效
 * （粒子由 {@link WebProjectile} 客户端 tick 生成），这里不绘制任何几何体，
 * 仅作为实体类型注册所需的占位渲染器。
 */
public class WebProjectileRenderer extends EntityRenderer<WebProjectile> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("spiderman", "textures/entity/spiderman.png");

    public WebProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(WebProjectile entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        // 不绘制模型：蛛丝轨迹由白色粒子表现
    }

    @Override
    public ResourceLocation getTextureLocation(WebProjectile entity) {
        return TEXTURE;
    }
}
