package pvp.hulk.client;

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
import pvp.hulk.HulkMod;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

/**
 * 玩家变身浩克的全骨骼替换渲染器：
 *  - 拦截 RenderPlayerEvent.Pre，隐藏原版玩家与原版护甲模型，直接渲染完整 27 骨骼 等身模型；
 *  - 覆写 preRender 去除 GeoObjectRenderer 默认的 (0.5, 0.51, 0.5) 方块偏移，保证双脚严丝合缝落地；
 *  - 保留玩家受击红闪（OverlayTexture）。
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID, value = Dist.CLIENT)
public final class HulkPlayerRenderer extends GeoObjectRenderer<HulkPlayerAnimatable> {

    private static final HulkPlayerRenderer INSTANCE = new HulkPlayerRenderer();

    private HulkPlayerRenderer() {
        super(new HulkPlayerModel());
        this.withScale(0.58F, 0.56F);
    }

    @Override
    public void preRender(PoseStack poseStack, HulkPlayerAnimatable animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model,
                isReRender, partialTick, packedLight, packedOverlay);
        // 刻意不加 GeoObjectRenderer 默认的 translate(0.5, 0.51, 0.5)，直接以玩家脚底原点为基准
    }

    @Override
    public int getPackedOverlay(HulkPlayerAnimatable animatable, float u) {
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

        ClientHulkState.Entry entry = ClientHulkState.get(player.getUUID());
        if (entry == null || !entry.transformed) return;

        // Delegate equipped poses to the original player and Epic Fight layers.
        if (player.isPassenger() || player.isSwimming() || player.isFallFlying() || player.isSleeping()
                || (!player.getMainHandItem().isEmpty() && !(player.getMainHandItem().getItem() instanceof pvp.hulk.item.HulkMorpherItem))
                || !player.getOffhandItem().isEmpty()) return;
        event.setCanceled(true);

        float partialTick = event.getPartialTick();
        entry.animatable.bind(player, entry, partialTick);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);

        poseStack.pushPose();
        if (player.isCrouching()) {
            poseStack.scale(1, 1.5F / 1.8F, 1);
        }
        // Bedrock -Z 正面约定：绕 Y 轴旋转 (180 - bodyYaw) 使正面严格对齐玩家朝向
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        long remaining=entry.actionEndTick-player.level().getGameTime();
        if(remaining>0 && entry.action>=21 && entry.action<=24){
            float phase=Mth.sin(Mth.PI*Mth.clamp((remaining-partialTick)/(entry.action==24?11f:7f),0,1));
            if(entry.action==21)poseStack.scale(-1,1,1);
            if(entry.action==22)poseStack.mulPose(Axis.YP.rotationDegrees(-31*phase));
            if(entry.action==23)poseStack.mulPose(Axis.XP.rotationDegrees(-14*phase));
            if(entry.action==24)poseStack.scale(1,1-.13f*phase,1);
        }
        RenderType renderType = RenderType.entityCutoutNoCull(INSTANCE.getTextureLocation(entry.animatable));
        VertexConsumer consumer = buffers.getBuffer(renderType);
        INSTANCE.render(poseStack, entry.animatable, buffers, renderType, consumer, light);

        poseStack.popPose();
    }
}
