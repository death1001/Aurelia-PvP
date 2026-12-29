package pvp.thanos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.thanos.ThanosMod;
import pvp.thanos.network.ThanosVfxPacket;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 灭霸客户端技能特效渲染与反馈中心（无光影基准，高辨识低开销）：
 *  - AAA Particles (Effekseer 1.70e)：power_impact / space_blink / time_dodge / reality_clone / snap_burst
 *  - Java 动态几何：六宝石汇聚主射线（紫/蓝/黄/红/绿/橙六色螺旋汇聚 + 炽白核心）
 *  - 粒子与镜头震动反馈
 */
@Mod.EventBusSubscriber(modid = ThanosMod.MODID, value = Dist.CLIENT)
public final class ThanosVfxClient {

    /** 紫、蓝、黄、红、绿、橙六色宝石 RGB */
    private static final float[][] SIX_STONE_RGB = {
            {0.76F, 0.26F, 1.00F}, // 力量紫
            {0.22F, 0.64F, 1.00F}, // 空间蓝
            {1.00F, 0.88F, 0.24F}, // 心灵黄
            {0.98F, 0.24F, 0.32F}, // 现实红
            {0.24F, 0.94F, 0.46F}, // 时间绿
            {1.00F, 0.58F, 0.18F}, // 灵魂橙
    };

    private static final DustParticleOptions PURPLE_DUST =
            new DustParticleOptions(new Vector3f(0.76F, 0.26F, 1.00F), 1.35F);
    private static final DustParticleOptions BLUE_DUST =
            new DustParticleOptions(new Vector3f(0.24F, 0.66F, 1.00F), 1.35F);
    private static final DustParticleOptions GREEN_DUST =
            new DustParticleOptions(new Vector3f(0.24F, 0.95F, 0.48F), 1.35F);
    private static final DustParticleOptions RED_DUST =
            new DustParticleOptions(new Vector3f(0.98F, 0.24F, 0.32F), 1.35F);
    private static final DustParticleOptions ORANGE_DUST =
            new DustParticleOptions(new Vector3f(1.00F, 0.58F, 0.16F), 1.65F);

    private static final class ActiveBeam {
        final Vec3 start;
        final Vec3 end;
        final long startTick;
        final int duration;
        final boolean hitBlock;

        ActiveBeam(Vec3 start, Vec3 end, long startTick, int duration, boolean hitBlock) {
            this.start = start;
            this.end = end;
            this.startTick = startTick;
            this.duration = Math.max(2, duration);
            this.hitBlock = hitBlock;
        }
    }

    private static final List<ActiveBeam> ACTIVE_BEAMS = new ArrayList<>();
    private static long shakeStartTick = -1000L;
    private static int shakeDuration = 0;
    private static float shakeStrength = 0.0F;

    private ThanosVfxClient() {}

    public static void clear() {
        ACTIVE_BEAMS.clear();
        shakeDuration = 0;
    }

    public static void receive(ThanosVfxPacket msg) {
        int playerKind = msg.type() - ThanosVfxPacket.PLAYER_FX_BASE;
        if (playerKind >= 0 && playerKind <= 11) {
            PlayerGemArts.emit(playerKind, new Vec3(msg.x(), msg.y(), msg.z()), new Vec3(msg.x2(), msg.y2(), msg.z2()), msg.durationTicks(), msg.casterId());
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Vec3 p1 = new Vec3(msg.x(), msg.y(), msg.z());
        Vec3 p2 = new Vec3(msg.x2(), msg.y2(), msg.z2());

        switch (msg.type()) {
            case ThanosVfxPacket.TYPE_TRANSFORM -> {
                spawnTransformVfx(level, p1);
                AaaBridge.spawn(level, "power_impact", p1.add(0, 1.4, 0), p2, 1.0F);
                triggerShakeIfNear(mc, p1, 18.0D, 8, 0.85F);
            }
            case ThanosVfxPacket.TYPE_POWER_IMPACT -> {
                spawnPowerImpactVfx(level, p1);
                AaaBridge.spawn(level, "power_impact", p1, p2, 0.9F);
                triggerShakeIfNear(mc, p1, 18.0D, 8, 1.0F);
            }
            case ThanosVfxPacket.TYPE_BLINK_OUT -> {
                spawnBlinkParticles(level, p1, true);
                AaaBridge.spawn(level, "space_blink", p1, p2, 0.85F);
            }
            case ThanosVfxPacket.TYPE_BLINK_IN -> {
                spawnBlinkParticles(level, p1, false);
                AaaBridge.spawn(level, "space_blink", p1, p2, 0.95F);
            }
            case ThanosVfxPacket.TYPE_TIME_DODGE -> {
                spawnTimeDodgeVfx(level, p1);
                AaaBridge.spawn(level, "time_dodge", p1, p2, 0.95F);
            }
            case ThanosVfxPacket.TYPE_REALITY_CLONE -> {
                spawnRealityVfx(level, p1);
                AaaBridge.spawn(level, "reality_clone", p1, p2, 0.85F);
            }
            case ThanosVfxPacket.TYPE_SIX_BEAM -> {
                if (ACTIVE_BEAMS.size() >= 12) ACTIVE_BEAMS.remove(0);
                ACTIVE_BEAMS.add(new ActiveBeam(p1, p2, level.getGameTime(), msg.durationTicks(), msg.flag()));
                spawnBeamEndParticles(level, p1, p2, msg.flag());
            }
            case ThanosVfxPacket.TYPE_SNAP_BURST -> {
                spawnSnapBurstVfx(level, p1, msg.scale());
                AaaBridge.spawn(level, "snap_burst", p1, p2, 1.0F);
                triggerShakeIfNear(mc, p1, 28.0D, 16, 1.75F);
            }
            default -> {}
        }
    }

    private static void triggerShakeIfNear(Minecraft mc, Vec3 origin, double maxDist, int duration, float strength) {
        if (mc.player == null || mc.level == null) return;
        double dist = mc.player.position().distanceTo(origin);
        if (dist > maxDist) return;
        float falloff = (float) Mth.clamp(1.0D - dist / maxDist, 0.15D, 1.0D);
        shakeStartTick = mc.level.getGameTime();
        shakeDuration = duration;
        shakeStrength = strength * falloff;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || shakeDuration <= 0) return;
        double age = (mc.level.getGameTime() - shakeStartTick) + event.getPartialTick();
        if (age < 0.0D || age >= shakeDuration) return;
        double decay = 1.0D - age / shakeDuration;
        float scale = mc.options.screenEffectScale().get().floatValue();
        float roll = (float) (shakeStrength * decay * Math.sin(age * 2.5D) * scale);
        event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE_BEAMS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        Iterator<ActiveBeam> it = ACTIVE_BEAMS.iterator();
        while (it.hasNext()) {
            ActiveBeam b = it.next();
            if (now - b.startTick >= b.duration) {
                it.remove();
            }
        }
    }

    /** 在世界半透明阶段绘制六宝石汇聚主射线（6 色螺旋细光束 + 中央炽白主光柱）。 */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (ACTIVE_BEAMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        long now = mc.level.getGameTime();
        float pt = event.getPartialTick();

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (ActiveBeam b : ACTIVE_BEAMS) {
            float age = (now - b.startTick) + pt;
            float fade = Mth.clamp(1.0F - (age / (float) b.duration) * 0.65F, 0.2F, 1.0F);
            Vec3 delta = b.end.subtract(b.start);
            double len = delta.length();
            if (len < 0.2D) continue;
            Vec3 fwd = delta.scale(1.0D / len);
            Vec3 upRef = Math.abs(fwd.y) > 0.92D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = fwd.cross(upRef).normalize();
            Vec3 up = right.cross(fwd).normalize();

            // 1. 主光柱（双十字正交带）：外层暖金光晕 + 内层炽白核心
            addRibbon(buf, mat, b.start, b.end, right.scale(0.26D), 1.0F, 0.86F, 0.55F, 0.42F * fade);
            addRibbon(buf, mat, b.start, b.end, up.scale(0.26D),    1.0F, 0.86F, 0.55F, 0.42F * fade);
            addRibbon(buf, mat, b.start, b.end, right.scale(0.11D), 1.0F, 0.98F, 0.92F, 0.92F * fade);
            addRibbon(buf, mat, b.start, b.end, up.scale(0.11D),    1.0F, 0.98F, 0.92F, 0.92F * fade);

            // 2. 六色宝石螺旋激光（从手部周围 0.34 格快速汇聚并沿光束螺旋推进）
            int segs = Math.max(4, Math.min(16, (int) Math.ceil(len / 1.5D)));
            double spin = (now + pt) * 0.45D;
            for (int c = 0; c < 6; c++) {
                float[] rgb = SIX_STONE_RGB[c];
                double baseAng = spin + c * (Math.PI / 3.0D);
                Vec3 prev = null;
                for (int s = 0; s <= segs; s++) {
                    double frac = (double) s / segs;
                    double dist = frac * len;
                    // 手部起点张开 0.34 格，在 2.5 格内迅速收束至 0.14 格螺旋环绕主光柱
                    double rad = dist < 2.5D ? Mth.lerp(dist / 2.5D, 0.34D, 0.14D) : 0.14D;
                    double ang = baseAng + dist * 0.85D;
                    Vec3 offset = right.scale(Math.cos(ang) * rad).add(up.scale(Math.sin(ang) * rad));
                    Vec3 cur = b.start.add(fwd.scale(dist)).add(offset);
                    if (prev != null) {
                        Vec3 side = right.scale(0.055D);
                        addRibbon(buf, mat, prev, cur, side, rgb[0], rgb[1], rgb[2], 0.85F * fade);
                        addRibbon(buf, mat, prev, cur, up.scale(0.055D), rgb[0], rgb[1], rgb[2], 0.85F * fade);
                    }
                    prev = cur;
                }
            }
        }

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void addRibbon(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b, Vec3 halfW,
                                  float r, float g, float bl, float al) {
        buf.vertex(mat, (float) (a.x - halfW.x), (float) (a.y - halfW.y), (float) (a.z - halfW.z)).color(r, g, bl, al).endVertex();
        buf.vertex(mat, (float) (a.x + halfW.x), (float) (a.y + halfW.y), (float) (a.z + halfW.z)).color(r, g, bl, al).endVertex();
        buf.vertex(mat, (float) (b.x + halfW.x), (float) (b.y + halfW.y), (float) (b.z + halfW.z)).color(r, g, bl, al).endVertex();
        buf.vertex(mat, (float) (b.x - halfW.x), (float) (b.y - halfW.y), (float) (b.z - halfW.z)).color(r, g, bl, al).endVertex();
    }

    // ---------- 粒子细节 ----------

    private static void spawnTransformVfx(Level level, Vec3 c) {
        for (int i = 0; i < 36; i++) {
            float[] rgb = SIX_STONE_RGB[i % 6];
            DustParticleOptions dust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.4F);
            double ang = (Math.PI * 2.0D * i) / 36.0D;
            double h = (i % 6) * 0.48D;
            level.addParticle(dust, c.x + Math.cos(ang) * 1.1D, c.y + h, c.z + Math.sin(ang) * 1.1D, 0, 0.12D, 0);
        }
    }

    private static void spawnPowerImpactVfx(Level level, Vec3 c) {
        for (int i = 0; i < 28; i++) {
            double ang = (Math.PI * 2.0D * i) / 28.0D;
            double sp = 0.28D + (i % 3) * 0.12D;
            level.addParticle(PURPLE_DUST, c.x, c.y, c.z, Math.cos(ang) * sp, 0.12D, Math.sin(ang) * sp);
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.WITCH, c.x, c.y, c.z, Math.cos(ang) * sp * 0.6D, 0.15D, Math.sin(ang) * sp * 0.6D);
            }
        }
    }

    private static void spawnBlinkParticles(Level level, Vec3 c, boolean implode) {
        for (int i = 0; i < 24; i++) {
            double ang = (Math.PI * 2.0D * i) / 24.0D;
            double h = 0.3D + (i % 6) * 0.42D;
            double r = implode ? 1.5D : 0.25D;
            double vx = Math.cos(ang) * (implode ? -0.18D : 0.26D);
            double vz = Math.sin(ang) * (implode ? -0.18D : 0.26D);
            DustParticleOptions dust = (i % 2 == 0) ? PURPLE_DUST : BLUE_DUST;
            level.addParticle(dust, c.x + Math.cos(ang) * r, c.y + h, c.z + Math.sin(ang) * r, vx, 0.04D, vz);
            if (i % 4 == 0) {
                level.addParticle(ParticleTypes.PORTAL, c.x + Math.cos(ang) * 0.7D, c.y + h, c.z + Math.sin(ang) * 0.7D, vx, 0.08D, vz);
            }
        }
    }

    private static void spawnTimeDodgeVfx(Level level, Vec3 c) {
        for (int i = 0; i < 26; i++) {
            double ang = (Math.PI * 2.0D * i) / 26.0D;
            double h = 0.25D + (i % 5) * 0.55D;
            level.addParticle(GREEN_DUST, c.x + Math.cos(ang) * 1.15D, c.y + h, c.z + Math.sin(ang) * 1.15D,
                    Math.cos(ang) * 0.08D, 0.12D, Math.sin(ang) * 0.08D);
        }
    }

    private static void spawnRealityVfx(Level level, Vec3 c) {
        for (int i = 0; i < 22; i++) {
            double ang = (Math.PI * 2.0D * i) / 22.0D;
            double h = 0.25D + (i % 6) * 0.45D;
            level.addParticle(RED_DUST, c.x + Math.cos(ang) * 0.9D, c.y + h, c.z + Math.sin(ang) * 0.9D,
                    Math.cos(ang) * 0.14D, 0.08D, Math.sin(ang) * 0.14D);
        }
    }

    private static void spawnBeamEndParticles(Level level, Vec3 start, Vec3 end, boolean hitBlock) {
        // 起点六色汇聚火花
        for (int c = 0; c < 6; c++) {
            float[] rgb = SIX_STONE_RGB[c];
            DustParticleOptions dust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.1F);
            level.addParticle(dust, start.x, start.y, start.z, 0, 0.02D, 0);
        }
        // 遇方块表面消散粒子
        if (hitBlock) {
            for (int i = 0; i < 12; i++) {
                float[] rgb = SIX_STONE_RGB[i % 6];
                DustParticleOptions dust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.3F);
                double ang = (Math.PI * 2.0D * i) / 12.0D;
                level.addParticle(dust, end.x, end.y, end.z, Math.cos(ang) * 0.18D, 0.12D, Math.sin(ang) * 0.18D);
            }
            level.addParticle(ParticleTypes.SMOKE, end.x, end.y, end.z, 0, 0.05D, 0);
        }
    }

    private static void spawnSnapBurstVfx(Level level, Vec3 c, float radius) {
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 0, 0, 0);
        int count = 48;
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0D * i) / count;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            level.addParticle(ORANGE_DUST, c.x + cos * 0.8D, c.y, c.z + sin * 0.8D, cos * 0.65D, 0.16D, sin * 0.65D);
            if (i % 2 == 0) {
                level.addParticle(ParticleTypes.FLAME, c.x + cos * 1.2D, c.y - 0.3D, c.z + sin * 1.2D, cos * 0.45D, 0.22D, sin * 0.45D);
            }
            if (i % 4 == 0) {
                float[] rgb = SIX_STONE_RGB[(i / 4) % 6];
                DustParticleOptions gem = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.5F);
                level.addParticle(gem, c.x + cos * radius * 0.45D, c.y + 0.4D, c.z + sin * radius * 0.45D, cos * 0.22D, 0.25D, sin * 0.22D);
            }
        }
    }
}
