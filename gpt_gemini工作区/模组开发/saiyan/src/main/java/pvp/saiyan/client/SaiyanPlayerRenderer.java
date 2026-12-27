package pvp.saiyan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanConfig;
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanMod;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

import java.util.Random;

/**
 * 赛亚人五形态玩家全骨骼替换渲染器：
 *  - HIGHEST 优先级拦截 RenderPlayerEvent.Pre，在普通模式与 Epic Fight 战斗模式下均正确替换为对应档位 GeckoLib 骨骼
 *  - 同步渲染附加 FX 层（fx_palm_sun / fx_ssj2_radial_burst / fx_azure_volley），受距离 LOD 控制且绝不在超二重复叠播
 *  - 客户端本地生成五档差异化常驻气焰与界王拳/超四 X 红焰粒子（带距离降采样）
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID, value = Dist.CLIENT)
public final class SaiyanPlayerRenderer extends GeoObjectRenderer<SaiyanPlayerAnimatable> {
    private static final SaiyanPlayerRenderer INSTANCE = new SaiyanPlayerRenderer();
    private static final Random RNG = new Random();

    private static final DustParticleOptions DUST_GOLD   = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.22F), 1.15F);
    private static final DustParticleOptions DUST_ELEC   = new DustParticleOptions(new Vector3f(0.55F, 0.90F, 1.00F), 0.95F);
    private static final DustParticleOptions DUST_RED    = new DustParticleOptions(new Vector3f(0.95F, 0.14F, 0.20F), 1.35F);
    private static final DustParticleOptions DUST_SSJ4   = new DustParticleOptions(new Vector3f(0.96F, 0.30F, 0.34F), 1.15F);

    private SaiyanPlayerRenderer() {
        super(new SaiyanPlayerModel());
    }

    @Override
    public void preRender(PoseStack poseStack, SaiyanPlayerAnimatable animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model,
                isReRender, partialTick, packedLight, packedOverlay);
    }

    @Override
    public int getPackedOverlay(SaiyanPlayerAnimatable animatable, float u) {
        AbstractClientPlayer p = animatable.getBoundPlayer();
        return p != null ? LivingEntityRenderer.getOverlayCoords(p, 0.0F) : OverlayTexture.NO_OVERLAY;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        if (player.isSpectator() || player.isInvisible()) return;

        ClientSaiyanState.Entry entry = ClientSaiyanState.get(player.getUUID());
        if (entry == null || (!entry.isTransformed() && entry.action != SaiyanAction.TRANSFORM)) return;

        event.setCanceled(true);

        float partialTick = event.getPartialTick();
        entry.animatable.bind(player, entry, partialTick);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);

        boolean aiming = entry.animatable.isPlayingSkillOrCombo() && switch (entry.action) {
            case CHARGE, COMPOSITE, RELEASE, COMBO -> true;
            default -> false;
        };
        if (aiming) bodyYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        poseStack.pushPose();
        if (player.isCrouching()) {
            poseStack.translate(0.0D, -0.14D, 0.0D);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        if (aiming && entry.action != SaiyanAction.COMBO && isDirectional(entry.animClip)) {
            double pivot = player.getEyeHeight();
            poseStack.translate(0, pivot, 0);
            poseStack.mulPose(Axis.XP.rotationDegrees(-player.getViewXRot(partialTick)));
            poseStack.translate(0, -pivot, 0);
        }
        RenderType renderType = RenderType.entityCutoutNoCull(INSTANCE.getTextureLocation(entry.animatable));
        VertexConsumer consumer = buffers.getBuffer(renderType);
        INSTANCE.render(poseStack, entry.animatable, buffers, renderType, consumer, light);

        // 附加 FX 骨骼层：仅在允许距离内且动作有效期内渲染，动作结束立即消失
        long now = player.level().getGameTime();
        if (entry.fxLayer != SaiyanAction.FX_NONE && now < entry.endTick) {
            Minecraft mc = Minecraft.getInstance();
            double cutoff = SaiyanConfig.lodFxCutoffDistance();
            boolean withinLod = mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(player.position()) <= cutoff * cutoff;
            if (withinLod) {
                entry.fxAnimatable.bind(player, entry.fxLayer, entry.seq, partialTick);
                SaiyanFxRenderer.INSTANCE.renderAttached(poseStack, entry.fxAnimatable, buffers, light);
            }
        }

        poseStack.popPose();
    }

    private static boolean isDirectional(String clip) {
        return switch (clip) {
            case SaiyanAction.CLIP_KI_BLAST, SaiyanAction.CLIP_KI_BARRAGE, SaiyanAction.CLIP_KAMEHAMEHA,
                    SaiyanAction.CLIP_SUPER_KAMEHAMEHA, SaiyanAction.CLIP_AZURE_VOLLEY,
                    SaiyanAction.CLIP_DRAGON_FIST, SaiyanAction.CLIP_PALM_SUN -> true;
            default -> false;
        };
    }

    /** 客户端本地常驻气焰粒子（区分五档外观、界王拳红焰与超四 X 冲天红焰，按相机距离 LOD 降频）。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        var camPos = mc.gameRenderer.getMainCamera().getPosition();
        double fullDistSq = SaiyanConfig.lodFullDistance() * SaiyanConfig.lodFullDistance();
        double cutDistSq = SaiyanConfig.lodFxCutoffDistance() * SaiyanConfig.lodFxCutoffDistance();

        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isSpectator() || p.isInvisible()) continue;
            ClientSaiyanState.Entry e = ClientSaiyanState.get(p.getUUID());
            if (e == null || !e.isTransformed()) continue;

            double distSq = camPos.distanceToSqr(p.position());
            if (distSq > cutDistSq) continue;
            int stride = distSq <= fullDistSq ? 2 : 5;
            if ((p.tickCount + p.getId()) % stride != 0) continue;

            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            spawnFormAura(p, e);
        }
    }

    private static void spawnFormAura(AbstractClientPlayer p, ClientSaiyanState.Entry e) {
        SaiyanForm f = e.form;
        // 基础形态无常驻气焰，仅界王拳时有红焰
        if (f.level >= SaiyanForm.SSJ1.level) {
            int count = f == SaiyanForm.SSJ1 ? 2 : (f == SaiyanForm.SSJ2 ? 3 : 4);
            DustParticleOptions mainDust = f == SaiyanForm.SSJ4 ? DUST_SSJ4 : DUST_GOLD;
            for (int i = 0; i < count; i++) {
                double ang = RNG.nextDouble() * Math.PI * 2.0D;
                double rad = 0.45D + RNG.nextDouble() * 0.45D;
                double yOff = RNG.nextDouble() * 1.95D;
                p.level().addParticle(mainDust,
                        p.getX() + Math.cos(ang) * rad, p.getY() + yOff, p.getZ() + Math.sin(ang) * rad,
                        0.0D, 0.08D + RNG.nextDouble() * 0.06D, 0.0D);
            }
            // 超二 / 超三额外电光火花
            if (f == SaiyanForm.SSJ2 || f == SaiyanForm.SSJ3 || e.isSsj3Boost()) {
                double ang = RNG.nextDouble() * Math.PI * 2.0D;
                double rad = 0.55D + RNG.nextDouble() * 0.55D;
                p.level().addParticle(DUST_ELEC,
                        p.getX() + Math.cos(ang) * rad, p.getY() + 0.3D + RNG.nextDouble() * 1.6D, p.getZ() + Math.sin(ang) * rad,
                        0.0D, 0.04D, 0.0D);
                if (RNG.nextInt(3) == 0) {
                    p.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                            p.getX() + Math.cos(ang) * rad, p.getY() + 0.5D + RNG.nextDouble() * 1.4D, p.getZ() + Math.sin(ang) * rad,
                            0.0D, 0.05D, 0.0D);
                }
            }
        }

        // 界王拳红焰 / 超四 X 冲天巨幅红焰（高度 2~3 倍于角色）
        if (e.isKaioken() || e.isSsj4Limit()) {
            int count = e.isSsj4Limit() ? 6 : 3;
            double maxH = e.isSsj4Limit() ? 4.8D : 2.3D;
            double spread = e.isSsj4Limit() ? 0.95D : 0.65D;
            for (int i = 0; i < count; i++) {
                double ang = RNG.nextDouble() * Math.PI * 2.0D;
                double rad = 0.35D + RNG.nextDouble() * spread;
                double yOff = RNG.nextDouble() * maxH;
                p.level().addParticle(DUST_RED,
                        p.getX() + Math.cos(ang) * rad, p.getY() + yOff, p.getZ() + Math.sin(ang) * rad,
                        0.0D, e.isSsj4Limit() ? 0.16D : 0.10D, 0.0D);
            }
        }
    }
}
