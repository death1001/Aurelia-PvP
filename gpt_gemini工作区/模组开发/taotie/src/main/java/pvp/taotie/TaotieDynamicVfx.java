package pvp.taotie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 魔武饕餮客户端动态几何特效：
 * 1. R「天饥·夺势」跨实体抛物线抽离光带（19: SKILL_R_SIPHON）——暗紫猩红双层绸带 + 亮金脉冲球首
 * 2. R「天饥·夺势」6 秒势能持续态双环绕猩红赤金能量绸带 + 余焰（第一人称自动避让）
 * 3. 炼狱爪高频普攻命中红金单道爪痕闪片（4: CLAW_BASIC_HIT）
 */
@Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID, value = Dist.CLIENT)
public final class TaotieDynamicVfx {
    private static final ResourceLocation TEX_SLASH =
        new ResourceLocation(TaotieMod.MOD_ID, "effeks/textures/claw_4stripe.png");
    private static final ResourceLocation TEX_VIOLET =
        new ResourceLocation(TaotieMod.MOD_ID, "effeks/textures/claw_4stripe_violet.png");
    private static final ResourceLocation TEX_SPARK =
        new ResourceLocation(TaotieMod.MOD_ID, "effeks/textures/spark_shard.png");
    private static final DustParticleOptions HARVEST_CRIMSON =
        new DustParticleOptions(new Vector3f(0.86F, 0.10F, 0.24F), 1.05F);
    private static final DustParticleOptions HARVEST_GOLD =
        new DustParticleOptions(new Vector3f(1.00F, 0.72F, 0.20F), 1.10F);

    private record SiphonArc(Vec3 start, Vec3 travel, long born) {}
    private record BasicSlash(Vec3 pos, float yaw, float roll, long born) {}
    private record AuraState(int power, long endTick) {}

    private static final List<SiphonArc> SIPHONS = new ArrayList<>();
    private static final List<BasicSlash> SLASHES = new ArrayList<>();
    private static final Map<Integer, AuraState> AURAS = new HashMap<>();
    private static ClientLevel currentLevel;

    private TaotieDynamicVfx() {}

    private static void syncWorld(ClientLevel next) {
        if (next != currentLevel) {
            SIPHONS.clear();
            SLASHES.clear();
            AURAS.clear();
            currentLevel = next;
        }
    }

    static void spawnSiphon(Vec3 start, Vec3 travel) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;
        if (SIPHONS.size() >= 24) SIPHONS.remove(0);
        SIPHONS.add(new SiphonArc(start, travel, currentLevel.getGameTime()));
    }

    static void spawnBasicSlash(Vec3 pos, Vec3 dir) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;
        if (SLASHES.size() >= 24) SLASHES.remove(0);
        float yaw = dir.lengthSqr() > 1.0e-5 ? (float) Math.toDegrees(Math.atan2(dir.x, dir.z)) : 0.0F;
        float roll = ((currentLevel.getGameTime() & 1L) == 0L ? 32.0F : -32.0F)
            + (currentLevel.random.nextFloat() - 0.5F) * 16.0F;
        SLASHES.add(new BasicSlash(pos, yaw, roll, currentLevel.getGameTime()));
    }

    static void onHarvestAura(TaotieNet.HarvestAuraS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;
        if (msg.power() <= 0 || msg.durationTicks() <= 0) {
            AURAS.remove(msg.entityId());
            return;
        }
        AURAS.put(msg.entityId(), new AuraState(
            Math.min(HungerRules.MAX_POWER, msg.power()),
            currentLevel.getGameTime() + msg.durationTicks()
        ));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;
        long now = currentLevel.getGameTime();

        SIPHONS.removeIf(s -> now - s.born() >= 11L);
        SLASHES.removeIf(s -> now - s.born() >= 5L);

        if (!AURAS.isEmpty()) {
            Iterator<Map.Entry<Integer, AuraState>> it = AURAS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, AuraState> en = it.next();
                AuraState st = en.getValue();
                Entity target = currentLevel.getEntity(en.getKey());
                if (now >= st.endTick() || target == null || !target.isAlive()) {
                    it.remove();
                    continue;
                }
                // 48 格内每 2 tick 撒出肩/腰部环绕红金余焰（第一人称自身不刷脸）
                boolean selfFirstPerson = target == mc.player && mc.options.getCameraType().isFirstPerson();
                if (!selfFirstPerson && (now % 2L == 0L) && mc.player != null
                    && target.distanceToSqr(mc.player) <= 48.0 * 48.0) {
                    double ang = (now * 0.42) + (st.power() * 0.7);
                    double r = 0.72;
                    double px = target.getX() + Math.cos(ang) * r;
                    double py = target.getY() + 0.95 + Math.sin(ang * 1.4) * 0.35;
                    double pz = target.getZ() + Math.sin(ang) * r;
                    currentLevel.addParticle((now % 4L == 0L && st.power() >= 3) ? HARVEST_GOLD : HARVEST_CRIMSON,
                        px, py, pz, 0.0, 0.03, 0.0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null || (SIPHONS.isEmpty() && SLASHES.isEmpty() && AURAS.isEmpty())) return;

        MultiBufferSource.BufferSource batch = mc.renderBuffers().bufferSource();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        long now = currentLevel.getGameTime();
        float pt = e.getPartialTick();

        if (!SIPHONS.isEmpty()) {
            // 暗紫实色粗丝带打底，白天不发白
            RenderType rtBase = RenderType.entityTranslucent(TEX_VIOLET);
            VertexConsumer vcBase = batch.getBuffer(rtBase);
            for (SiphonArc arc : SIPHONS) {
                renderSiphon(pose, vcBase, cam, arc, (now - arc.born()) + pt, false);
            }
            batch.endBatch(rtBase);

            // 猩红亮金高光核心 + 飞行脉冲首端
            RenderType rtGlow = RenderType.entityTranslucentEmissive(TEX_SPARK);
            VertexConsumer vcGlow = batch.getBuffer(rtGlow);
            for (SiphonArc arc : SIPHONS) {
                renderSiphon(pose, vcGlow, cam, arc, (now - arc.born()) + pt, true);
            }
            batch.endBatch(rtGlow);
        }

        if (!SLASHES.isEmpty()) {
            RenderType rt = RenderType.entityTranslucent(TEX_SLASH);
            VertexConsumer vc = batch.getBuffer(rt);
            for (BasicSlash s : SLASHES) {
                renderBasicSlash(pose, vc, cam, s, (now - s.born()) + pt);
            }
            batch.endBatch(rt);
        }

        if (!AURAS.isEmpty()) {
            RenderType rtBase = RenderType.entityTranslucent(TEX_SLASH);
            VertexConsumer vcBase = batch.getBuffer(rtBase);
            for (Map.Entry<Integer, AuraState> en : AURAS.entrySet()) {
                Entity target = currentLevel.getEntity(en.getKey());
                if (target == null || !target.isAlive()) continue;
                if (target == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                if (target.position().distanceToSqr(cam) > 48.0 * 48.0) continue;
                AuraState st = en.getValue();
                float remain = (st.endTick() - now) - pt;
                if (remain <= 0.0F) continue;
                renderHarvestAura(pose, vcBase, cam, target, st.power(), remain, now + pt, pt, false);
            }
            batch.endBatch(rtBase);

            RenderType rtGlow = RenderType.entityTranslucentEmissive(TEX_SLASH);
            VertexConsumer vcGlow = batch.getBuffer(rtGlow);
            for (Map.Entry<Integer, AuraState> en : AURAS.entrySet()) {
                Entity target = currentLevel.getEntity(en.getKey());
                if (target == null || !target.isAlive()) continue;
                if (target == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                if (target.position().distanceToSqr(cam) > 48.0 * 48.0) continue;
                AuraState st = en.getValue();
                float remain = (st.endTick() - now) - pt;
                if (remain <= 0.0F) continue;
                renderHarvestAura(pose, vcGlow, cam, target, st.power(), remain, now + pt, pt, true);
            }
            batch.endBatch(rtGlow);
        }
    }

    private static void renderSiphon(PoseStack pose, VertexConsumer vc, Vec3 cam, SiphonArc arc, float age, boolean glowPass) {
        float tHead = Mth.clamp(age / 7.5F, 0.0F, 1.0F);
        float alpha = Mth.clamp((11.0F - age) / 3.2F, 0.0F, 1.0F);
        if (alpha <= 0.02F) return;

        int segs = 14;
        pose.pushPose();
        try {
            Matrix4f mat = pose.last().pose();
            Matrix3f norm = pose.last().normal();
            for (int i = 0; i < segs; i++) {
                float u0 = (i / (float) segs) * tHead;
                float u1 = ((i + 1) / (float) segs) * tHead;
                if (u1 <= u0 + 1.0e-4F) continue;
                Vec3 p0 = evalArc(arc, u0).subtract(cam);
                Vec3 p1 = evalArc(arc, u1).subtract(cam);
                Vec3 dir = p1.subtract(p0);
                Vec3 side = dir.cross(p0.normalize());
                if (side.lengthSqr() < 1.0e-6) side = new Vec3(0, 1, 0);
                side = side.normalize();

                float wScale = glowPass ? 0.14F : 0.24F;
                float w0 = (0.05F + wScale * Mth.sin(u0 * Mth.PI));
                float w1 = (0.05F + wScale * Mth.sin(u1 * Mth.PI));
                float a0 = alpha * (glowPass ? 0.78F : 0.92F) * (0.30F + 0.70F * u0);
                float a1 = alpha * (glowPass ? 0.78F : 0.92F) * (0.30F + 0.70F * u1);
                float r = glowPass ? Mth.lerp(u1, 0.95F, 1.00F) : 1.00F;
                float g = glowPass ? Mth.lerp(u1, 0.18F, 0.70F) : 0.88F;
                float b = glowPass ? Mth.lerp(u1, 0.52F, 0.24F) : 1.00F;

                Vec3 l0 = p0.add(side.scale(w0));
                Vec3 r0 = p0.subtract(side.scale(w0));
                Vec3 l1 = p1.add(side.scale(w1));
                Vec3 r1 = p1.subtract(side.scale(w1));
                quadDouble(vc, mat, norm, l0, r0, r1, l1, u0, u1, r, g, b, a0, a1);
            }

            // 飞行脉冲首端亮金血红光球（双交叉面）
            if (glowPass && tHead > 0.05F) {
                Vec3 head = evalArc(arc, tHead).subtract(cam);
                Vec3 toCam = head.normalize();
                Vec3 right = toCam.cross(new Vec3(0, 1, 0));
                if (right.lengthSqr() < 1.0e-5) right = new Vec3(1, 0, 0);
                right = right.normalize();
                Vec3 up = right.cross(toCam).normalize();
                float sz = 0.34F;
                quadDouble(vc, mat, norm,
                    head.add(right.scale(-sz)).add(up.scale(-sz)),
                    head.add(right.scale(-sz)).add(up.scale(sz)),
                    head.add(right.scale(sz)).add(up.scale(sz)),
                    head.add(right.scale(sz)).add(up.scale(-sz)),
                    0.0F, 1.0F, 1.00F, 0.74F, 0.24F, alpha * 0.95F, alpha * 0.95F);
            }
        } finally {
            pose.popPose();
        }
    }

    private static Vec3 evalArc(SiphonArc arc, float u) {
        double lift = 0.78 * Math.sin(Math.PI * u);
        return arc.start().add(arc.travel().scale(u)).add(0.0, lift, 0.0);
    }

    private static void renderBasicSlash(PoseStack pose, VertexConsumer vc, Vec3 cam, BasicSlash s, float age) {
        float alpha = Mth.clamp((5.0F - age) / 2.2F, 0.0F, 1.0F);
        if (alpha <= 0.02F) return;
        float scale = 0.75F + 0.35F * Math.min(1.0F, age / 2.0F);
        Vec3 rel = s.pos().subtract(cam);

        pose.pushPose();
        try {
            pose.translate(rel.x, rel.y, rel.z);
            pose.mulPose(Axis.YP.rotationDegrees(s.yaw()));
            pose.mulPose(Axis.ZP.rotationDegrees(s.roll()));
            pose.scale(scale, scale, scale);
            Matrix4f mat = pose.last().pose();
            Matrix3f norm = pose.last().normal();
            quadDouble(vc, mat, norm,
                new Vec3(-0.62, -0.26, 0.0), new Vec3(-0.62, 0.26, 0.0),
                new Vec3(0.62, 0.26, 0.0), new Vec3(0.62, -0.26, 0.0),
                0.0F, 1.0F, 1.00F, 0.92F, 0.85F, alpha, alpha);
        } finally {
            pose.popPose();
        }
    }

    private static void renderHarvestAura(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                          Entity target, int power, float remain, float time, float pt, boolean glowPass) {
        float fade = Mth.clamp(remain / 10.0F, 0.0F, 1.0F);
        double tx = Mth.lerp(pt, target.xo, target.getX()) - cam.x;
        double ty = Mth.lerp(pt, target.yo, target.getY()) - cam.y + 1.02;
        double tz = Mth.lerp(pt, target.zo, target.getZ()) - cam.z;
        // 至少 2 道反旋能量缎带，高势能 (>=4) 追加第 3 道金色高环
        int bands = power >= 4 ? 3 : 2;

        pose.pushPose();
        try {
            pose.translate(tx, ty, tz);
            for (int b = 0; b < bands; b++) {
                pose.pushPose();
                float spin = time * (b == 0 ? 11.5F : (b == 1 ? -14.5F : 17.0F)) + b * 115.0F;
                float tiltX = b == 0 ? 22.0F : (b == 1 ? -26.0F : 10.0F);
                float tiltZ = b == 2 ? 18.0F : 0.0F;
                pose.mulPose(Axis.YP.rotationDegrees(spin));
                pose.mulPose(Axis.XP.rotationDegrees(tiltX));
                if (tiltZ != 0.0F) pose.mulPose(Axis.ZP.rotationDegrees(tiltZ));

                Matrix4f mat = pose.last().pose();
                Matrix3f norm = pose.last().normal();

                float r = glowPass ? (b == 2 ? 1.00F : 0.96F) : (b == 2 ? 1.00F : 0.96F);
                float g = glowPass ? (b == 2 ? 0.72F : 0.22F) : (b == 2 ? 0.82F : 0.76F);
                float bl = glowPass ? (b == 2 ? 0.22F : 0.36F) : (b == 2 ? 0.55F : 0.82F);
                float rad = 0.74F + b * 0.11F;
                float yOff = b == 2 ? 0.28F : (b == 1 ? -0.14F : 0.04F);
                int segs = 16;
                float arc = (float) Math.toRadians(225.0);
                for (int i = 0; i < segs; i++) {
                    float u0 = i / (float) segs;
                    float u1 = (i + 1) / (float) segs;
                    float a0 = u0 * arc;
                    float a1 = u1 * arc;
                    float halfH = (glowPass ? 0.13F : 0.18F) + 0.018F * power;
                    Vec3 p0t = new Vec3(Mth.cos(a0) * rad, yOff + halfH, Mth.sin(a0) * rad);
                    Vec3 p0b = new Vec3(Mth.cos(a0) * rad, yOff - halfH, Mth.sin(a0) * rad);
                    Vec3 p1t = new Vec3(Mth.cos(a1) * rad, yOff + halfH, Mth.sin(a1) * rad);
                    Vec3 p1b = new Vec3(Mth.cos(a1) * rad, yOff - halfH, Mth.sin(a1) * rad);
                    float env = Mth.sin(((u0 + u1) * 0.5F) * Mth.PI);
                    float al = (glowPass ? 0.62F : 0.90F) * fade * (0.25F + 0.75F * env);
                    quadDouble(vc, mat, norm, p0t, p0b, p1b, p1t, u0, u1, r, g, bl, al, al);
                }
                pose.popPose();
            }
        } finally {
            pose.popPose();
        }
    }

    private static void quadDouble(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                   Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                   float u0, float u1,
                                   float r, float g, float bl, float al0, float al1) {
        vtx(vc, mat, norm, a, u0, 0.0F, r, g, bl, al0);
        vtx(vc, mat, norm, b, u0, 1.0F, r, g, bl, al0);
        vtx(vc, mat, norm, c, u1, 1.0F, r, g, bl, al1);
        vtx(vc, mat, norm, d, u1, 0.0F, r, g, bl, al1);

        vtx(vc, mat, norm, d, u1, 0.0F, r, g, bl, al1);
        vtx(vc, mat, norm, c, u1, 1.0F, r, g, bl, al1);
        vtx(vc, mat, norm, b, u0, 1.0F, r, g, bl, al0);
        vtx(vc, mat, norm, a, u0, 0.0F, r, g, bl, al0);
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
