package pvp.thanos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import pvp.thanos.ThanosMod;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

/**
 * 玩家变身灭霸的全骨骼替换渲染器：
 *  - scale = 0.70F 将头顶 68.5px (4.28b) 精确映射为 3.0 格实体高度
 *  - 时间宝石预知（R 键）期间额外叠加一层轻微偏移的翠绿半透明残影
 */
@Mod.EventBusSubscriber(modid = ThanosMod.MODID, value = Dist.CLIENT)
public final class ThanosPlayerRenderer extends GeoObjectRenderer<ThanosPlayerAnimatable> {

    public static final float THANOS_SCALE = 0.70F;
    private static final ThanosPlayerRenderer INSTANCE = new ThanosPlayerRenderer();

    private float tintR = 1.0F;
    private float tintG = 1.0F;
    private float tintB = 1.0F;
    private float tintA = 1.0F;

    private ThanosPlayerRenderer() {
        super(new ThanosPlayerModel());
        this.withScale(THANOS_SCALE, THANOS_SCALE);
    }

    @Override
    public void preRender(PoseStack poseStack, ThanosPlayerAnimatable animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model,
                isReRender, partialTick, packedLight, packedOverlay);
    }

    @Override
    public void actuallyRender(PoseStack poseStack, ThanosPlayerAnimatable animatable, BakedGeoModel model,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay,
                red * tintR, green * tintG, blue * tintB, alpha * tintA);
    }

    @Override
    public int getPackedOverlay(ThanosPlayerAnimatable animatable, float u) {
        AbstractClientPlayer p = animatable.getBoundPlayer();
        if (p != null) {
            return LivingEntityRenderer.getOverlayCoords(p, 0.0F);
        }
        return OverlayTexture.NO_OVERLAY;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        if (player.isSpectator() || player.isInvisible()) return;

        ClientThanosState.Entry entry = ClientThanosState.get(player.getUUID());
        if (entry == null || !entry.transformed) return;

        event.setCanceled(true);

        float partialTick = event.getPartialTick();
        entry.animatable.bind(player, entry, partialTick);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);

        poseStack.pushPose();
        if (player.isCrouching()) {
            poseStack.translate(0.0D, -0.18D, 0.0D);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        // 1. 本体渲染
        INSTANCE.tintR = 1.0F;
        INSTANCE.tintG = 1.0F;
        INSTANCE.tintB = 1.0F;
        INSTANCE.tintA = 1.0F;
        RenderType rt = RenderType.entityCutoutNoCull(INSTANCE.getTextureLocation(entry.animatable));
        INSTANCE.render(poseStack, entry.animatable, buffers, rt, buffers.getBuffer(rt), light);

        // 2. 时间宝石（R 键）预知期间：叠加翠绿半透明残影
        if (entry.isTimeForesightActive(player.level().getGameTime())) {
            double phase = (player.tickCount + partialTick) * 0.28D;
            double ox = Math.cos(phase) * 0.24D;
            double oz = Math.sin(phase) * 0.24D;
            poseStack.pushPose();
            poseStack.translate(ox, 0.04D, oz);
            INSTANCE.tintR = 0.45F;
            INSTANCE.tintG = 1.0F;
            INSTANCE.tintB = 0.58F;
            INSTANCE.tintA = 0.42F;
            RenderType ghostRt = RenderType.entityTranslucent(INSTANCE.getTextureLocation(entry.animatable));
            INSTANCE.render(poseStack, entry.animatable, buffers, ghostRt, buffers.getBuffer(ghostRt), 0xF000F0);
            poseStack.popPose();
            INSTANCE.tintR = INSTANCE.tintG = INSTANCE.tintB = INSTANCE.tintA = 1.0F;
        }

        poseStack.popPose();
    }
}
