package pvp.saiyan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.network.SaiyanVfxPacket;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 赛亚人世界空间 3D 能量特效渲染器（光束柱 / 径向爆发波 / 进阶上升光环 / 瞬移星芒 / 爆炸冲击波 / 蓝光连柱）：
 *  - 光束起点严格前移至施法者前方，绝不吞没第三人称机位或遮挡人物主体
 *  - 采用 24 边高对比芯+彩色外鞘结构与端面羽化，无离屏 FBO，在高品质与极佳画质下均清晰通透
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID, value = Dist.CLIENT)
public final class SaiyanVfxRenderer {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final List<ActiveCue> CUES = new CopyOnWriteArrayList<>();

    private static final class ActiveCue {
        final int type;
        final UUID casterId;
        final Vec3 origin;
        final Vec3 dirOrEnd;
        final long castStart;
        final float radius;
        final float length;
        final int duration;
        final int c1, c2;
        int age = 0;

        ActiveCue(SaiyanVfxPacket p) {
            this.type = p.vfxType;
            this.casterId = p.casterId;
            var current = casterId == null ? null : ClientSaiyanState.get(casterId);
            castStart = current == null ? -1L : current.startTick;
            this.origin = new Vec3(p.x, p.y, p.z);
            this.dirOrEnd = new Vec3(p.dx, p.dy, p.dz);
            this.radius = p.radius;
            this.length = p.length;
            this.duration = Math.max(4, p.durationTicks);
            this.c1 = p.primaryColor;
            this.c2 = p.secondaryColor;
        }
    }

    private SaiyanVfxRenderer() {}

    public static void addCue(SaiyanVfxPacket pkt) {
        if (CUES.size() > 64) CUES.remove(0);
        CUES.add(new ActiveCue(pkt));
    }

    public static void clear() {
        CUES.clear();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        Iterator<ActiveCue> it = CUES.iterator();
        while (it.hasNext()) {
            ActiveCue c = it.next();
            c.age++;
            var owner = c.casterId == null ? null : ClientSaiyanState.get(c.casterId);
            if (c.age >= c.duration || (c.type == SaiyanVfxPacket.VFX_BEAM && c.castStart >= 0
                    && (owner == null || owner.startTick != c.castStart || !owner.isTransformed()))) {
                CUES.remove(c);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (CUES.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = event.getCamera().getPosition();
        float pt = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));

        for (ActiveCue cue : CUES) {
            float progress = Mth.clamp((cue.age + pt) / (float) cue.duration, 0.0F, 1.0F);
            float fade = progress < 0.12F ? (progress / 0.12F) : (progress > 0.78F ? (1.0F - progress) / 0.22F : 1.0F);
            fade = Mth.clamp(fade, 0.0F, 1.0F);

            // Damaging pulses are visible on their first frame (a multi-second beam must not fade in for many ticks).
            if (cue.type == SaiyanVfxPacket.VFX_BEAM || cue.type == SaiyanVfxPacket.VFX_AZURE_BOLT
                    || cue.type == SaiyanVfxPacket.VFX_RADIAL_BURST || cue.type == SaiyanVfxPacket.VFX_IMPACT_BURST) {
                fade = progress < 0.78F ? 1.0F : Mth.clamp((1-progress)/0.22F,0,1);
            }

            float r1 = ((cue.c1 >> 16) & 0xFF) / 255.0F;
            float g1 = ((cue.c1 >> 8) & 0xFF) / 255.0F;
            float b1 = (cue.c1 & 0xFF) / 255.0F;
            float r2 = ((cue.c2 >> 16) & 0xFF) / 255.0F;
            float g2 = ((cue.c2 >> 8) & 0xFF) / 255.0F;
            float b2 = (cue.c2 & 0xFF) / 255.0F;

            switch (cue.type) {
                case SaiyanVfxPacket.VFX_BEAM, SaiyanVfxPacket.VFX_AZURE_BOLT -> {
                    Vec3 start = cue.origin;
                    double length = cue.length;
                    boolean localView = false;
                    Vec3 dir = cue.dirOrEnd.normalize();
                    if (cue.type == SaiyanVfxPacket.VFX_BEAM && cue.casterId != null) {
                        Player caster = mc.level.getPlayerByUUID(cue.casterId);
                        if (caster != null) {
                            dir = caster.getViewVector(pt).normalize();
                            start = caster.getEyePosition(pt);
                            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(start,
                                    start.add(dir.scale(length)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                    net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
                            length = start.distanceTo(hit.getLocation());
                            localView = caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
                            double offset = Math.min(length, localView ? 2.8D : Mth.clamp(cue.radius * 0.4D, 0.93D, 1.45D));
                            start = start.add(dir.scale(offset));
                            length -= offset;
                        }
                    }
                    // 视觉半径收束为锐利能量束比例（保留 1x/Super/10x/100x 清晰分级，避免巨型多边形雾管）
                    float visR = cue.type == SaiyanVfxPacket.VFX_AZURE_BOLT
                            ? 0.24F
                            : Mth.clamp(cue.radius * 0.34F, 0.36F, 1.22F);
                    if (length < 0.01D) continue;
                    if (localView || (cue.type == SaiyanVfxPacket.VFX_AZURE_BOLT
                            && mc.player != null && mc.player == mc.getCameraEntity() && mc.player.getUUID().equals(cue.casterId)
                            && mc.options.getCameraType().isFirstPerson())) fade *= 0.12F;
                    renderBeam(poseStack, vc, cam, start, dir, visR, (float) length, fade,
                            r1, g1, b1, r2, g2, b2, cue.age + pt);
                }
                case SaiyanVfxPacket.VFX_RADIAL_BURST -> {
                    float ease = 1.0F - (1.0F - progress) * (1.0F - progress);
                    float curR = cue.radius * (0.20F + 0.82F * ease);
                    // A thin flash marks the actual AoE boundary at hit time; the travelling inner ring is aftermath.
                    if (cue.age < 4) renderHorizontalRing(poseStack, vc, cam, cue.origin.add(0,-0.84D,0), cue.radius, 0.30F,
                            (1-(cue.age+pt)/4.0F)*0.70F,r2,g2,b2);
                    // 贴地冲击波环 + 轻盈半透明能量穹顶（绝不泛黄雾遮挡人物）
                    renderHorizontalRing(poseStack, vc, cam, cue.origin.add(0, -0.85D, 0), curR, 0.65F, fade * 0.72F, r1, g1, b1);
                    renderHorizontalRing(poseStack, vc, cam, cue.origin.add(0, -0.82D, 0), curR * 0.82F, 0.35F, fade * 0.65F, r2, g2, b2);
                    renderDome(poseStack, vc, cam, cue.origin.add(0, -0.85D, 0), curR * 0.78F, fade * 0.18F, r1, g1, b1);
                }
                case SaiyanVfxPacket.VFX_IMPACT_BURST -> {
                    float curR = cue.radius * (0.25F + 0.78F * progress);
                    poseStack.pushPose();
                    poseStack.translate(cue.origin.x - cam.x, cue.origin.y - cam.y, cue.origin.z - cam.z);
                    KiProjectileRenderer.drawSphere(poseStack, vc, curR, 12, 18, r1, g1, b1, fade * 0.32F);
                    KiProjectileRenderer.drawSphere(poseStack, vc, curR * 0.58F, 10, 14, r2, g2, b2, fade * 0.52F);
                    poseStack.popPose();
                }
                case SaiyanVfxPacket.VFX_ASCEND_BURST -> {
                    // 改为双层贴地扩散光环 + 上升能量环 + 轻盈气柱，让人物模型始终清晰锐利
                    float ringR = 0.95F + progress * 1.85F;
                    renderHorizontalRing(poseStack, vc, cam, cue.origin, ringR, 0.28F, fade * 0.65F, r1, g1, b1);
                    renderHorizontalRing(poseStack, vc, cam, cue.origin.add(0, progress * 3.2D, 0), 1.15F, 0.18F, fade * 0.55F, r2, g2, b2);
                    renderVerticalPillar(poseStack, vc, cam, cue.origin, 1.12F, cue.length * 0.85F, fade * 0.16F, r1, g1, b1);
                }
                case SaiyanVfxPacket.VFX_TELEPORT -> {
                    renderTeleportFlash(poseStack, vc, cam, cue.origin, cue.radius * (1.0F - progress * 0.4F), fade);
                    renderTeleportFlash(poseStack, vc, cam, cue.dirOrEnd, cue.radius * (0.6F + progress * 0.5F), fade);
                }
                case SaiyanVfxPacket.VFX_GRAVITY_PULL -> {
                    float curR = cue.radius * (1.05F - 0.85F * progress);
                    renderHorizontalRing(poseStack, vc, cam, cue.origin.add(0, -0.85D, 0), curR, 0.25F, fade * 0.55F, r1, g1, b1);
                }
                default -> {}
            }
        }

        buffers.endBatch(RenderType.entityTranslucent(WHITE_TEX));
    }

    private static void renderBeam(PoseStack poseStack, VertexConsumer vc, Vec3 cam,
                                   Vec3 start, Vec3 dir, float radius, float length, float fade,
                                   float r1, float g1, float b1, float r2, float g2, float b2, float time) {
        float pulse = 1.0F + 0.06F * (float) Math.sin(time * 1.1D);
        float yaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
        float pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(-dir.y, -1.0D, 1.0D)));

        poseStack.pushPose();
        poseStack.translate(start.x - cam.x, start.y - cam.y, start.z - cam.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

        // 掌前聚能核心球（紧凑锐利）
        KiProjectileRenderer.drawSphere(poseStack, vc, radius * 1.05F * pulse, 10, 16, r2, g2, b2, fade * 0.65F);
        KiProjectileRenderer.drawSphere(poseStack, vc, radius * 0.60F, 8, 12, 1.0F, 1.0F, 1.0F, fade * 0.88F);

        // 24 边高对比多层能量柱（外层暗饱和色鞘 -> 中层亮彩辉光 -> 中心白炽核）
        drawCylinderZ(poseStack, vc, radius * pulse, length, 24, r1, g1, b1, fade * 0.44F);
        drawCylinderZ(poseStack, vc, radius * 0.66F * pulse, length, 20, r2, g2, b2, fade * 0.68F);
        drawCylinderZ(poseStack, vc, radius * 0.34F, length, 16, 1.0F, 1.0F, 1.0F, fade * 0.90F);

        // 沿光束流动的能量激波环（增加速度感与层次）
        for (int k = 0; k < 3; k++) {
            float zPos = ((time * 1.8F + k * (length / 3.0F)) % length);
            if (zPos > 0.5F && zPos < length - 0.5F) {
                drawBeamRingZ(poseStack, vc, radius * 1.32F, radius * 1.05F, zPos, 20, r2, g2, b2, fade * 0.52F);
            }
        }

        poseStack.popPose();
    }

    private static void drawCylinderZ(PoseStack poseStack, VertexConsumer vc, float radius, float length,
                                      int sides, float r, float g, float b, float a) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0D * Math.PI * i / sides;
            double a1 = 2.0D * Math.PI * (i + 1) / sides;
            float x0 = (float) Math.cos(a0) * radius, y0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, y1 = (float) Math.sin(a1) * radius;

            putV(vc, pose, norm, x0, y0, 0.1F, r, g, b, a);
            putV(vc, pose, norm, x1, y1, 0.1F, r, g, b, a);
            putV(vc, pose, norm, x1, y1, length, r, g, b, a * 0.18F);
            putV(vc, pose, norm, x0, y0, length, r, g, b, a * 0.18F);
        }
    }

    private static void drawBeamRingZ(PoseStack poseStack, VertexConsumer vc, float rOut, float rIn, float z,
                                      int sides, float r, float g, float b, float a) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0D * Math.PI * i / sides;
            double a1 = 2.0D * Math.PI * (i + 1) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            putV(vc, pose, norm, rIn * c0, rIn * s0, z - 0.12F, r, g, b, a);
            putV(vc, pose, norm, rOut * c0, rOut * s0, z + 0.12F, r, g, b, a * 0.25F);
            putV(vc, pose, norm, rOut * c1, rOut * s1, z + 0.12F, r, g, b, a * 0.25F);
            putV(vc, pose, norm, rIn * c1, rIn * s1, z - 0.12F, r, g, b, a);
        }
    }

    private static void renderVerticalPillar(PoseStack poseStack, VertexConsumer vc, Vec3 cam,
                                             Vec3 base, float radius, float height, float a, float r, float g, float b) {
        poseStack.pushPose();
        poseStack.translate(base.x - cam.x, base.y - cam.y, base.z - cam.z);
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        int sides = 24;
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0D * Math.PI * i / sides;
            double a1 = 2.0D * Math.PI * (i + 1) / sides;
            float x0 = (float) Math.cos(a0) * radius, z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, z1 = (float) Math.sin(a1) * radius;
            putV(vc, pose, norm, x0, 0.05F, z0, r, g, b, a);
            putV(vc, pose, norm, x1, 0.05F, z1, r, g, b, a);
            putV(vc, pose, norm, x1 * 1.15F, height, z1 * 1.15F, r, g, b, 0.0F);
            putV(vc, pose, norm, x0 * 1.15F, height, z0 * 1.15F, r, g, b, 0.0F);
        }
        poseStack.popPose();
    }

    private static void renderDome(PoseStack poseStack, VertexConsumer vc, Vec3 cam,
                                   Vec3 center, float radius, float a, float r, float g, float b) {
        poseStack.pushPose();
        poseStack.translate(center.x - cam.x, center.y - cam.y, center.z - cam.z);
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        int stacks = 8, slices = 24;
        for (int i = 0; i < stacks; i++) {
            double p0 = (Math.PI * 0.5D) * i / stacks;
            double p1 = (Math.PI * 0.5D) * (i + 1) / stacks;
            float y0 = (float) Math.cos(p0) * radius, r0 = (float) Math.sin(p0) * radius;
            float y1 = (float) Math.cos(p1) * radius, r1 = (float) Math.sin(p1) * radius;
            for (int j = 0; j < slices; j++) {
                double t0 = 2.0D * Math.PI * j / slices;
                double t1 = 2.0D * Math.PI * (j + 1) / slices;
                putV(vc, pose, norm, (float) (r0 * Math.cos(t0)), y0, (float) (r0 * Math.sin(t0)), r, g, b, a);
                putV(vc, pose, norm, (float) (r1 * Math.cos(t0)), y1, (float) (r1 * Math.sin(t0)), r, g, b, a);
                putV(vc, pose, norm, (float) (r1 * Math.cos(t1)), y1, (float) (r1 * Math.sin(t1)), r, g, b, a);
                putV(vc, pose, norm, (float) (r0 * Math.cos(t1)), y0, (float) (r0 * Math.sin(t1)), r, g, b, a);
            }
        }
        poseStack.popPose();
    }

    private static void renderHorizontalRing(PoseStack poseStack, VertexConsumer vc, Vec3 cam,
                                             Vec3 center, float radius, float thickness, float a, float r, float g, float b) {
        poseStack.pushPose();
        poseStack.translate(center.x - cam.x, center.y - cam.y, center.z - cam.z);
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        int seg = 28;
        float rIn = Math.max(0.1F, radius - thickness);
        for (int i = 0; i < seg; i++) {
            double t0 = 2.0D * Math.PI * i / seg;
            double t1 = 2.0D * Math.PI * (i + 1) / seg;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0);
            float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            putV(vc, pose, norm, rIn * c0, 0.04F, rIn * s0, r, g, b, a);
            putV(vc, pose, norm, radius * c0, 0.04F, radius * s0, r, g, b, a * 0.20F);
            putV(vc, pose, norm, radius * c1, 0.04F, radius * s1, r, g, b, a * 0.20F);
            putV(vc, pose, norm, rIn * c1, 0.04F, rIn * s1, r, g, b, a);
        }
        poseStack.popPose();
    }

    private static void renderTeleportFlash(PoseStack poseStack, VertexConsumer vc, Vec3 cam,
                                            Vec3 pos, float radius, float fade) {
        poseStack.pushPose();
        poseStack.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        KiProjectileRenderer.drawSphere(poseStack, vc, radius * 0.45F, 8, 12, 0.85F, 0.96F, 1.0F, fade * 0.65F);
        poseStack.popPose();
    }

    private static void putV(VertexConsumer vc, Matrix4f pose, Matrix3f norm,
                             float x, float y, float z, float r, float g, float b, float a) {
        vc.vertex(pose, x, y, z)
                .color(r, g, b, a)
                .uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(norm, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
