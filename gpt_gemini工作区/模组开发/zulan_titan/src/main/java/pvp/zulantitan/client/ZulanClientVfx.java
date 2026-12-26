package pvp.zulantitan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.entity.ZulanAnimationState;
import pvp.zulantitan.entity.ZulanAnimationState.BodyClip;
import pvp.zulantitan.entity.ZulanTitanEntity;
import pvp.zulantitan.network.ZulanNetwork;

import java.util.ArrayList;
import java.util.List;

/**
 * 祖蓝泰坦客户端渲染注册、动态高饱和 3D 体积光束/引力锁链特效，以及重型攻击屏幕振动系统。
 *
 * 视觉原则：
 * - 高饱和、实芯不虚化：使用 entityTranslucent + 烘焙暗边亮芯高饱和贴图与双层体积棱柱，白天无光影依然鲜明夺目；
 * - 每次重击/冲锋/扫光/引力重击/过载爆发均触发距离衰减的多频屏幕振动。
 */
public final class ZulanClientVfx {
    private static final ResourceLocation TEX_BEAM_BLUE =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "effeks/textures/mech_beam_ribbon.png");
    private static final ResourceLocation TEX_BEAM_RED =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "effeks/textures/mech_beam_ribbon_red.png");
    private static final ResourceLocation TEX_SHOCK_BLUE =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "effeks/textures/mech_shock_ring.png");
    private static final ResourceLocation TEX_SHOCK_RED =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "effeks/textures/mech_shock_ring_red.png");
    private static final ResourceLocation TEX_GRAV_SIGIL =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "effeks/textures/mech_gravity_sigil.png");

    private record BeamLink(int kind, Vec3 start, Vec3 end, boolean overloaded, long bornTick, int duration) {}
    private static final class ShakeImpulse {
        final float maxIntensity;
        final int totalTicks;
        int remainingTicks;
        final float phaseA;
        final float phaseB;

        ShakeImpulse(float intensity, int durationTicks, float pA, float pB) {
            this.maxIntensity = intensity;
            this.totalTicks = Math.max(1, durationTicks);
            this.remainingTicks = this.totalTicks;
            this.phaseA = pA;
            this.phaseB = pB;
        }
    }

    private static final List<BeamLink> BEAM_LINKS = new ArrayList<>();
    private static final List<ShakeImpulse> SHAKES = new ArrayList<>();
    private static ClientLevel currentLevel;
    private static long shakeSeed = 1L;

    private ZulanClientVfx() {}

    private static void syncWorld(ClientLevel level) {
        if (level != currentLevel) {
            BEAM_LINKS.clear();
            SHAKES.clear();
            currentLevel = level;
        }
    }

    public static void handleBurst(ZulanNetwork.VfxBurstS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;

        Vec3 pos = new Vec3(msg.x(), msg.y(), msg.z());
        Vec3 fwd = new Vec3(msg.fx(), msg.fy(), msg.fz());
        boolean spawned = ZulanAaaBridge.spawn(currentLevel, msg.effectName(), pos, fwd, 0.0F, msg.scale());
        if (!spawned) {
            spawnFallbackDust(currentLevel, msg.effectName(), pos);
        }
        if (msg.shakeIntensity() > 0.01F && msg.shakeTicks() > 0) {
            triggerShake(pos, msg.shakeIntensity(), msg.shakeTicks(), ZulanConfig.CAMERA_SHAKE_RADIUS.get().floatValue());
        }
    }

    public static void handleBeamLink(ZulanNetwork.BeamLinkS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;
        if (BEAM_LINKS.size() >= 48) BEAM_LINKS.remove(0);
        BEAM_LINKS.add(new BeamLink(
            msg.kind(),
            new Vec3(msg.sx(), msg.sy(), msg.sz()),
            new Vec3(msg.ex(), msg.ey(), msg.ez()),
            msg.overloaded(),
            currentLevel.getGameTime(),
            Math.max(2, msg.durationTicks())
        ));
    }

    public static void triggerShake(Vec3 origin, float intensity, int durationTicks, float radius) {
        if (!ZulanConfig.CAMERA_SHAKE_ENABLED.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        double dist = mc.player.position().distanceTo(origin);
        float maxR = Math.max(4.0F, radius);
        if (dist >= maxR) return;
        float atten = (float) Math.pow(1.0 - (dist / maxR), 1.35);
        float eff = intensity * atten * ZulanConfig.CAMERA_SHAKE_INTENSITY.get().floatValue();
        if (eff <= 0.02F) return;
        if (SHAKES.size() >= 12) SHAKES.remove(0);
        shakeSeed = shakeSeed * 6364136223846793005L + 1442695040888963407L;
        float pA = (float) ((shakeSeed & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        float pB = (float) (((shakeSeed >>> 16) & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        SHAKES.add(new ShakeImpulse(Math.min(2.6F, eff), durationTicks, pA, pB));
    }

    private static void spawnFallbackDust(ClientLevel level, String fxName, Vec3 pos) {
        boolean red = fxName.contains("overload") || fxName.contains("red");
        DustParticleOptions dust = new DustParticleOptions(
            red ? new Vector3f(1.0F, 0.14F, 0.14F) : new Vector3f(0.05F, 0.72F, 1.0F),
            2.2F
        );
        for (int i = 0; i < 24; i++) {
            double a = (i / 24.0) * Math.PI * 2.0;
            level.addParticle(dust, pos.x + Math.cos(a) * 2.2, pos.y + 0.4, pos.z + Math.sin(a) * 2.2, 0, 0.12, 0);
        }
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ZulanTitanMod.ZULAN_TITAN.get(), ZulanTitanRenderer::new);
            event.registerEntityRenderer(ZulanTitanMod.ZULAN_SATELLITE.get(), ZulanSatelliteRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            syncWorld(mc.level);
            if (currentLevel == null) return;
            long now = currentLevel.getGameTime();
            BEAM_LINKS.removeIf(b -> now - b.bornTick() >= b.duration());
            SHAKES.removeIf(s -> --s.remainingTicks <= 0);
        }

        @SubscribeEvent
        public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
            if (SHAKES.isEmpty() || !ZulanConfig.CAMERA_SHAKE_ENABLED.get()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            float pt = (float) event.getPartialTick();
            float time = mc.level.getGameTime() + pt;

            float yawOff = 0.0F;
            float pitchOff = 0.0F;
            float rollOff = 0.0F;

            for (ShakeImpulse s : SHAKES) {
                float rem = Math.max(0.0F, s.remainingTicks - pt);
                float env = (rem / s.totalTicks);
                env = env * env; // 爆发强、收尾干净利落
                float amp = s.maxIntensity * env;
                yawOff += amp * 2.4F * Mth.sin(time * 2.95F + s.phaseA);
                pitchOff += amp * 2.1F * Mth.cos(time * 3.45F + s.phaseB);
                rollOff += amp * 2.6F * Mth.sin(time * 2.35F + s.phaseA * 0.7F);
            }
            event.setYaw(event.getYaw() + Mth.clamp(yawOff, -8.0F, 8.0F));
            event.setPitch(event.getPitch() + Mth.clamp(pitchOff, -7.0F, 7.0F));
            event.setRoll(event.getRoll() + Mth.clamp(rollOff, -8.5F, 8.5F));
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
            Minecraft mc = Minecraft.getInstance();
            syncWorld(mc.level);
            if (currentLevel == null) return;

            Vec3 cam = event.getCamera().getPosition();
            PoseStack pose = event.getPoseStack();
            float pt = event.getPartialTick();
            long now = currentLevel.getGameTime();
            MultiBufferSource.BufferSource batch = mc.renderBuffers().bufferSource();

            // 1. 绘制所有处于光束扫荡（LIGHT_SWEEP）的祖蓝泰坦胸核高饱和 3D 体积激光
            for (Entity e : currentLevel.entitiesForRendering()) {
                if (!(e instanceof ZulanTitanEntity titan) || !titan.isAlive()) continue;
                if (titan.getBodyClip() == BodyClip.LIGHT_SWEEP) {
                    renderTitanLightSweep(pose, batch, cam, titan, pt, now + pt);
                }
            }

            // 2. 绘制浮游单元高饱和激光束 & 引力牵引掌心能量锁链
            if (!BEAM_LINKS.isEmpty()) {
                renderBeamLinks(pose, batch, cam, now, pt);
            }
        }
    }

    private static void renderTitanLightSweep(PoseStack pose, MultiBufferSource.BufferSource batch,
                                              Vec3 cam, ZulanTitanEntity titan, float pt, float animTime) {
        float t = titan.getBodyElapsed() + pt;
        if (t < 6.0F || t >= 62.0F) return;

        boolean red = titan.getFormPhase().isOverloadedCombat();
        double arc = ZulanConfig.LIGHT_SWEEP_ARC_DEGREES.get();
        double range = ZulanConfig.LIGHT_SWEEP_RANGE.get();
        float baseYaw = titan.getBeamBaseYaw();

        // 插值实体位置并计算胸舱核心镜头位置
        double ex = Mth.lerp(pt, titan.xo, titan.getX());
        double ey = Mth.lerp(pt, titan.yo, titan.getY());
        double ez = Mth.lerp(pt, titan.zo, titan.getZ());
        double baseRad = Math.toRadians(baseYaw);
        Vec3 fwdBase = new Vec3(-Math.sin(baseRad), 0.0, Math.cos(baseRad));
        Vec3 origin = new Vec3(ex, ey + 3.85, ez).add(fwdBase.scale(1.18));

        ResourceLocation beamTex = red ? TEX_BEAM_RED : TEX_BEAM_BLUE;
        ResourceLocation ringTex = red ? TEX_SHOCK_RED : TEX_SHOCK_BLUE;

        if (t < 22.0F) {
            // 蓄能预警段 [6, 22)：高对比瞄准激光细线 + 胸核聚焦环
            float prog = (t - 6.0F) / 16.0F;
            double startYawRad = Math.toRadians(baseYaw - arc * 0.5);
            Vec3 dir = new Vec3(-Math.sin(startYawRad), -0.14, Math.cos(startYawRad)).normalize();
            Vec3 end = clipBeam(titan, origin, origin.add(dir.scale(range)));
            RenderType rt = RenderType.entityTranslucent(beamTex);
            VertexConsumer vc = batch.getBuffer(rt);
            drawVolumetricBeam(pose, vc, cam, origin, end, 0.14F + 0.10F * prog, 0.94F, animTime * 0.35F, red, false);
            batch.endBatch(rt);
            return;
        }

        // 横扫核心段 [22, 53) & 余辉段 [53, 62)
        float sweepProg = ZulanAnimationState.lightSweepProgress(Math.min(t, 53.0F));
        double sweepYawRad = Math.toRadians(baseYaw + (sweepProg - 0.5) * arc);
        Vec3 dir = new Vec3(-Math.sin(sweepYawRad), -0.14, Math.cos(sweepYawRad)).normalize();
        Vec3 end = clipBeam(titan, origin, origin.add(dir.scale(range)));

        float alpha = t < 53.0F ? 0.98F : Mth.clamp((62.0F - t) / 9.0F, 0.0F, 1.0F);
        float radius = t < 53.0F ? (0.58F + 0.06F * Mth.sin(animTime * 2.4F)) : (0.58F * alpha);

        // 主实芯体积棱柱（AlphaBlend 高饱和不发白！）
        RenderType rtMain = RenderType.entityTranslucent(beamTex);
        VertexConsumer vcMain = batch.getBuffer(rtMain);
        drawVolumetricBeam(pose, vcMain, cam, origin, end, radius, alpha, -animTime * 0.48F, red, true);
        batch.endBatch(rtMain);

        // 命中点立体冲击环 + 胸口发射光环
        RenderType rtRing = RenderType.entityTranslucent(ringTex);
        VertexConsumer vcRing = batch.getBuffer(rtRing);
        drawBillboardRing(pose, vcRing, cam, origin.add(dir.scale(0.35)), dir, 1.35F * alpha, alpha, animTime * 9.0F);
        drawBillboardRing(pose, vcRing, cam, end.subtract(dir.scale(0.25)), dir, 1.95F * alpha, alpha, -animTime * 11.0F);
        batch.endBatch(rtRing);
    }

    private static void renderBeamLinks(PoseStack pose, MultiBufferSource.BufferSource batch,
                                        Vec3 cam, long now, float pt) {
        RenderType rtBlue = RenderType.entityTranslucent(TEX_BEAM_BLUE);
        RenderType rtRed = RenderType.entityTranslucent(TEX_BEAM_RED);
        RenderType rtGrav = RenderType.entityTranslucent(TEX_GRAV_SIGIL);

        VertexConsumer vcBlue = batch.getBuffer(rtBlue);
        for (BeamLink b : BEAM_LINKS) {
            if (b.overloaded()) continue;
            float age = (now - b.bornTick()) + pt;
            float fade = Mth.clamp((b.duration() - age) / Math.max(1.5F, b.duration() * 0.45F), 0.0F, 1.0F);
            float rad = b.kind() == 1 ? 0.28F : 0.22F;
            drawVolumetricBeam(pose, vcBlue, cam, b.start(), b.end(), rad * (0.65F + 0.35F * fade), 0.96F * fade, -age * 0.45F, false, false);
        }
        batch.endBatch(rtBlue);

        VertexConsumer vcRed = batch.getBuffer(rtRed);
        for (BeamLink b : BEAM_LINKS) {
            if (!b.overloaded()) continue;
            float age = (now - b.bornTick()) + pt;
            float fade = Mth.clamp((b.duration() - age) / Math.max(1.5F, b.duration() * 0.45F), 0.0F, 1.0F);
            float rad = b.kind() == 1 ? 0.30F : 0.24F;
            drawVolumetricBeam(pose, vcRed, cam, b.start(), b.end(), rad * (0.65F + 0.35F * fade), 0.96F * fade, -age * 0.45F, true, false);
        }
        batch.endBatch(rtRed);

        // 引力牵引目标端点锁定六角环
        VertexConsumer vcGrav = batch.getBuffer(rtGrav);
        for (BeamLink b : BEAM_LINKS) {
            if (b.kind() != 1) continue;
            float age = (now - b.bornTick()) + pt;
            float fade = Mth.clamp((b.duration() - age) / 2.5F, 0.0F, 1.0F);
            Vec3 dir = b.end().subtract(b.start());
            if (dir.lengthSqr() > 1e-4) {
                drawBillboardRing(pose, vcGrav, cam, b.end(), dir.normalize(), 1.15F, 0.92F * fade, age * 14.0F);
            }
        }
        batch.endBatch(rtGrav);
    }

    private static Vec3 clipBeam(Entity source, Vec3 start, Vec3 end) {
        if (currentLevel == null) return end;
        HitResult hit = currentLevel.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
        return hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;
    }

    /**
     * 绘制高饱和 3D 体积光束：实芯八棱柱 + 十字能量宽翼（任意视角立体饱满、零虚化发白）。
     */
    private static void drawVolumetricBeam(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                           Vec3 start, Vec3 end, float radius, float alpha,
                                           float uScroll, boolean red, boolean heavyFins) {
        Vec3 delta = end.subtract(start);
        double len = delta.length();
        if (len < 0.05 || alpha <= 0.02F) return;
        Vec3 dir = delta.scale(1.0 / len);
        Vec3 upRef = Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(upRef).normalize();
        Vec3 up = right.cross(dir).normalize();

        Vec3 sRel = start.subtract(cam);
        Vec3 eRel = end.subtract(cam);
        float u0 = uScroll;
        float u1 = uScroll + (float) (len * 0.45);

        pose.pushPose();
        try {
            Matrix4f mat = pose.last().pose();
            Matrix3f norm = pose.last().normal();

            // 1. 实芯 6 面棱柱（极高饱和度，alpha=0.96）
            int sides = 6;
            float coreR = radius * 0.58F;
            for (int i = 0; i < sides; i++) {
                double a0 = (i / (double) sides) * Math.PI * 2.0;
                double a1 = ((i + 1) / (double) sides) * Math.PI * 2.0;
                Vec3 o0 = right.scale(Math.cos(a0) * coreR).add(up.scale(Math.sin(a0) * coreR));
                Vec3 o1 = right.scale(Math.cos(a1) * coreR).add(up.scale(Math.sin(a1) * coreR));
                quadDouble(vc, mat, norm,
                    sRel.add(o0), sRel.add(o1), eRel.add(o1), eRel.add(o0),
                    u0, u1, 1.0F, 1.0F, 1.0F, alpha);
            }

            // 2. 十字交叉外能量宽翼（确保远距离与侧面视觉张力爆棚）
            float finW = radius * (heavyFins ? 1.85F : 1.30F);
            Vec3 rFin = right.scale(finW);
            Vec3 uFin = up.scale(finW);
            quadDouble(vc, mat, norm, sRel.subtract(rFin), sRel.add(rFin), eRel.add(rFin), eRel.subtract(rFin),
                u0, u1, 1.0F, 1.0F, 1.0F, alpha * 0.92F);
            quadDouble(vc, mat, norm, sRel.subtract(uFin), sRel.add(uFin), eRel.add(uFin), eRel.subtract(uFin),
                u0, u1, 1.0F, 1.0F, 1.0F, alpha * 0.92F);
        } finally {
            pose.popPose();
        }
    }

    private static void drawBillboardRing(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                          Vec3 worldPos, Vec3 normalDir, float radius, float alpha, float rotDeg) {
        if (alpha <= 0.02F || radius <= 0.05F) return;
        Vec3 n = normalDir.normalize();
        Vec3 ref = Math.abs(n.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 uAxis = n.cross(ref).normalize();
        Vec3 vAxis = uAxis.cross(n).normalize();

        double rad = Math.toRadians(rotDeg);
        double cs = Math.cos(rad), sn = Math.sin(rad);
        Vec3 rx = uAxis.scale(cs * radius).add(vAxis.scale(sn * radius));
        Vec3 ry = uAxis.scale(-sn * radius).add(vAxis.scale(cs * radius));

        Vec3 c = worldPos.subtract(cam);
        pose.pushPose();
        try {
            Matrix4f mat = pose.last().pose();
            Matrix3f norm = pose.last().normal();
            quadDouble(vc, mat, norm,
                c.subtract(rx).subtract(ry),
                c.subtract(rx).add(ry),
                c.add(rx).add(ry),
                c.add(rx).subtract(ry),
                0.0F, 1.0F, 1.0F, 1.0F, 1.0F, alpha);
        } finally {
            pose.popPose();
        }
    }

    private static void quadDouble(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                   Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                   float u0, float u1, float r, float g, float bl, float al) {
        vtx(vc, mat, norm, a, u0, 0.0F, r, g, bl, al);
        vtx(vc, mat, norm, b, u0, 1.0F, r, g, bl, al);
        vtx(vc, mat, norm, c, u1, 1.0F, r, g, bl, al);
        vtx(vc, mat, norm, d, u1, 0.0F, r, g, bl, al);

        vtx(vc, mat, norm, d, u1, 0.0F, r, g, bl, al);
        vtx(vc, mat, norm, c, u1, 1.0F, r, g, bl, al);
        vtx(vc, mat, norm, b, u0, 1.0F, r, g, bl, al);
        vtx(vc, mat, norm, a, u0, 0.0F, r, g, bl, al);
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                            Vec3 p, float u, float v, float r, float g, float b, float a) {
        vc.vertex(mat, (float) p.x, (float) p.y, (float) p.z)
            .color(r, g, b, a)
            .uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(LightTexture.FULL_BRIGHT)
            .normal(norm, 0.0F, 1.0F, 0.0F)
            .endVertex();
    }
}
