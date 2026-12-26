package pvp.whitenight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;
import pvp.whitenight.entity.VesperBladeTrajectory.Pose;
import pvp.whitenight.entity.VesperBladeTrajectory.Quat;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;
import pvp.whitenight.entity.VesperCantorEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;

/**
 * 白夜·圣骸骑士主渲染器：
 * - 严格保持 V4.1 原生 1.0x 三格比例（绝不额外缩放）；
 * - 使用带透明混合的 entityTranslucentEmissive 渲染一/二阶段独立 glowmask（杜绝硬阈值泛白）；
 * - 死亡保留定姿倒下，禁用原版 90° 侧翻；
 * - 原子隐藏离体剑槽的本体立方体，同时实时捕获未缩放的插槽世界变换供独立飞剑无缝交接与归背。
 */
public final class VesperCantorRenderer extends GeoEntityRenderer<VesperCantorEntity> {
    private int currentFrameDetachedMask = 0;
    private boolean currentFrameIsGlowPass = false;
    private float currentFramePartialTick = 0.0F;

    public VesperCantorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new VesperCantorModel());
        this.shadowRadius = 0.85F;
        this.addRenderLayer(new VesperGlowLayer(this));
    }

    @Override
    protected float getDeathMaxRotation(VesperCantorEntity entity) {
        return 0.0F;
    }

    @Override
    public RenderType getRenderType(VesperCantorEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void preRender(PoseStack poseStack, VesperCantorEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.currentFramePartialTick = partialTick;
        this.currentFrameIsGlowPass = isReRender;
        this.currentFrameDetachedMask = WhiteNightClientVfx.resolveAtomicDetachedMask(animatable, partialTick);
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
            partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(PoseStack poseStack, VesperCantorEntity animatable, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        SwordSlot slot = SwordSlot.byBoneName(bone.getName());
        if (slot != null) {
            if (!isReRender) {
                captureLiveSocketTransform(animatable, bone, slot, partialTick);
            }
            // 同渲染帧原子隐藏已离体悬剑，确保不与独立代理双显
            if ((currentFrameDetachedMask & slot.bit) != 0) {
                return;
            }
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
            isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /**
     * 捕获 orbit_l1..r3 忽略动画缩放（防止 scale=0 奇异矩阵）后的实时世界插槽姿态。
     * 即使该剑当前处于离体状态，Boss 奔跑/转向时仍持续更新最新插槽位姿，确保归背平滑精准衔接。
     */
    private void captureLiveSocketTransform(VesperCantorEntity entity, GeoBone bone, SwordSlot slot, float partialTick) {
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);

        PoseStack tmp = new PoseStack();
        tmp.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F - bodyYaw));

        // 累加父骨链（root -> orbit -> orbit_s），主动跳过 scale 归零
        GeoBone parent = bone.getParent();
        if (parent != null) {
            applyUnscaledBone(tmp, parent);
        }
        applyUnscaledBone(tmp, bone);

        Matrix4f m = tmp.last().pose();
        Vector4f localOrigin = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F).mul(m);
        Vec3d worldPos = new Vec3d(ex + localOrigin.x(), ey + localOrigin.y(), ez + localOrigin.z());

        Quaternionf qf = new Quaternionf();
        m.getUnnormalizedRotation(qf);
        qf.normalize();
        // 校正原始模型剑身相对规范 +Y 的 Z 倾角
        Quaternionf nativeCorrection = com.mojang.math.Axis.ZP.rotationDegrees((float) (-slot.nativeBladeZDeg));
        qf.mul(nativeCorrection);
        qf.normalize();

        Pose livePose = new Pose(worldPos, new Quat(qf.w, qf.x, qf.y, qf.z));
        WhiteNightClientVfx.recordLiveSocket(entity.getId(), slot, livePose);
    }

    private static void applyUnscaledBone(PoseStack stack, GeoBone bone) {
        RenderUtils.translateMatrixToBone(stack, bone);
        RenderUtils.translateToPivotPoint(stack, bone);
        RenderUtils.rotateMatrixAroundBone(stack, bone);
        // 故意不调用 RenderUtils.scaleMatrixForBone(stack, bone)，避免剑牢/归一期间 scale=0 污染旋转矩阵
    }

    private static final class VesperGlowLayer extends GeoRenderLayer<VesperCantorEntity> {
        VesperGlowLayer(GeoRenderer<VesperCantorEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, VesperCantorEntity entity, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            if (entity.isDeadOrDying() && entity.getBodyElapsed() >= 38) {
                return;
            }
            ResourceLocation glowTex = VesperCantorModel.getGlowTexture(entity, partialTick);
            // 按 phase_guide.md 规范使用带平滑 alpha 混合的全亮透明层，保留低亮紫金饰边层次，杜绝泛白
            RenderType glowType = RenderType.entityTranslucentEmissive(glowTex);
            getRenderer().reRender(
                bakedModel,
                poseStack,
                bufferSource,
                entity,
                glowType,
                bufferSource.getBuffer(glowType),
                partialTick,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, 1.0F
            );
        }
    }
}
