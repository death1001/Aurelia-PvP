package pvp.saiyan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.entity.DragonFistEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 独立神龙投射实体渲染器：读取 dragon.geo.json / dragon.png / dragon.animation.json（aurum_glide）。
 */
public final class DragonFistRenderer extends GeoEntityRenderer<DragonFistEntity> {
    private static final ResourceLocation GEO  = SaiyanMod.rl("geo/dragon.geo.json");
    private static final ResourceLocation TEX  = SaiyanMod.rl("textures/entity/dragon.png");
    private static final ResourceLocation ANIM = SaiyanMod.rl("animations/dragon.animation.json");

    public DragonFistRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(DragonFistEntity a) { return GEO; }
            @Override public ResourceLocation getTextureResource(DragonFistEntity a) { return TEX; }
            @Override public ResourceLocation getAnimationResource(DragonFistEntity a) { return ANIM; }
        });
        this.scaleWidth = 1.65F;
        this.scaleHeight = 1.65F;
    }

    @Override
    public void render(DragonFistEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, 0xF000F0);
        poseStack.popPose();
    }
}
