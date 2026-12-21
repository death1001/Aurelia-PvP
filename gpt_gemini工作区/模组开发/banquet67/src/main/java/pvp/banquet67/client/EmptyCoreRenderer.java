package pvp.banquet67.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.BanquetCoreEntity;

/**
 * 宴席核心本体不渲染生物模型，由 ClientDomainHandler 在世界空间渲染旋转规则光环与竖直光柱。
 */
public class EmptyCoreRenderer extends EntityRenderer<BanquetCoreEntity> {
    private static final ResourceLocation DUMMY = new ResourceLocation(Banquet67Mod.MODID, "textures/item/arctic_shell.png");

    public EmptyCoreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(BanquetCoreEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        // 视觉锚点由 ClientDomainHandler 统一绘制
    }

    @Override
    public ResourceLocation getTextureLocation(BanquetCoreEntity entity) {
        return DUMMY;
    }
}
