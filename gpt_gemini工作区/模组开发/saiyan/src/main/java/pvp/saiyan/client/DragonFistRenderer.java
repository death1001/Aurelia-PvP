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

    // GeckoLib 默认会再次旋转实体。此处只保留发射向量对应的一次旋转。
    @Override
    protected void applyRotations(DragonFistEntity entity, PoseStack pose, float age, float yaw, float pt) {}

    @Override
    public void render(DragonFistEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        // 模型龙头位于 (0,25,-100)，将其对准碰撞中心。
        poseStack.mulPose(Axis.YP.rotationDegrees(180));
        // 龙身按已飞过的路程展开，尾部始终留在发射点前方。
        float travel = Math.max(0, entity.tickCount + partialTick - 1) * 1.45F;
        float extension = Mth.clamp(travel / (15.5F * scaleWidth), 0.045F, 1);
        poseStack.scale(1, 1, extension);
        poseStack.translate(0, -25 * scaleHeight / 16.0, 100 * scaleWidth / 16.0);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, 0xF000F0);
        poseStack.popPose();
    }
}
