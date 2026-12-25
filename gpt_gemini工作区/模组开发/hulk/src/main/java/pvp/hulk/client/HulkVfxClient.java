package pvp.hulk.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hulk.HulkMod;
import pvp.hulk.network.HulkVfxPacket;

/**
 * 客户端技能粒子、声波锥扩散与镜头震动反馈（无光影基准下清晰可读、低粒子预算）。
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID, value = Dist.CLIENT)
public final class HulkVfxClient {
    private static long shakeStartTick = -1000L;
    private static int shakeDuration = 0;
    private static float shakeStrength = 0.0F;

    private HulkVfxClient() {}

    public static void receive(HulkVfxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Vec3 center = new Vec3(msg.x(), msg.y(), msg.z());
        Vec3 dir = new Vec3(msg.dirX(), msg.dirY(), msg.dirZ());

        switch (msg.type()) {
            case HulkVfxPacket.TYPE_SUPER_JUMP -> spawnSuperJumpVfx(level, center);
            case HulkVfxPacket.TYPE_LAND_SLAM -> {
                spawnLandSlamVfx(level, center, msg.radius());
                triggerShakeIfNear(mc, center, 22.0D, 12, 1.35F);
            }
            case HulkVfxPacket.TYPE_SMASH -> {
                spawnSmashVfx(level, center, msg.radius());
                triggerShakeIfNear(mc, center, 16.0D, 8, 0.9F);
            }
            case HulkVfxPacket.TYPE_ROAR -> {
                spawnRoarConeVfx(level, center, dir, msg.radius());
                triggerShakeIfNear(mc, center, 28.0D, 14, 1.6F);
            }
            case HulkVfxPacket.TYPE_TRANSFORM -> spawnTransformVfx(level, center);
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
        float roll = (float) (shakeStrength * decay * Math.sin(age * 2.4D) * scale);
        event.setRoll(event.getRoll() + roll);
    }

    private static void spawnSuperJumpVfx(Level level, Vec3 c) {
        var dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
        for (int i = 0; i < 28; i++) {
            double ang = (Math.PI * 2.0D * i) / 28.0D;
            double sp = 0.25D + (i % 3) * 0.12D;
            level.addParticle(dirt, c.x, c.y + 0.2D, c.z, Math.cos(ang) * sp, 0.35D, Math.sin(ang) * sp);
            level.addParticle(ParticleTypes.CLOUD, c.x, c.y + 0.15D, c.z, Math.cos(ang) * sp * 0.7D, 0.12D, Math.sin(ang) * sp * 0.7D);
        }
    }

    private static void spawnLandSlamVfx(Level level, Vec3 c, float radius) {
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.3D, c.z, 0, 0, 0);
        int count = 48;
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0D * i) / count;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            double r = radius * 0.35D;
            level.addParticle(stone, c.x + cos * r, c.y + 0.25D, c.z + sin * r, cos * 0.55D, 0.45D, sin * 0.55D);
            level.addParticle(ParticleTypes.CLOUD, c.x + cos * 0.5D, c.y + 0.18D, c.z + sin * 0.5D, cos * 0.65D, 0.08D, sin * 0.65D);
            if (i % 2 == 0) {
                level.addParticle(ParticleTypes.HAPPY_VILLAGER, c.x + cos * radius * 0.7D, c.y + 0.5D, c.z + sin * radius * 0.7D, 0, 0.2D, 0);
            }
        }
    }

    private static void spawnSmashVfx(Level level, Vec3 c, float radius) {
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        for (int i = 0; i < 32; i++) {
            double ang = (Math.PI * 2.0D * i) / 32.0D;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            level.addParticle(stone, c.x + cos * 1.0D, c.y + 0.2D, c.z + sin * 1.0D, cos * 0.38D, 0.32D, sin * 0.38D);
            level.addParticle(ParticleTypes.HAPPY_VILLAGER, c.x + cos * 1.4D, c.y + 1.2D, c.z + sin * 1.4D, cos * 0.12D, 0.18D, sin * 0.12D);
        }
    }

    private static void spawnRoarConeVfx(Level level, Vec3 eye, Vec3 dir, float range) {
        Vec3 fwd = new Vec3(dir.x, 0.0D, dir.z);
        if (fwd.lengthSqr() < 1.0e-5D) fwd = new Vec3(0, 0, 1);
        else fwd = fwd.normalize();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);

        // 沿正前方 90° 扇形喷出三道声波气浪粒子弧（控制 SONIC_BOOM 数量，兼顾视觉辨识与多人性能）
        for (int wave = 1; wave <= 3; wave++) {
            double dist = 2.2D + wave * (range * 0.27D);
            int pts = 9 + wave * 2;
            for (int i = 0; i < pts; i++) {
                double frac = (double) i / (pts - 1) - 0.5D; // -0.5 .. +0.5 -> -45° .. +45°
                double angle = frac * (Math.PI / 2.0D);
                Vec3 ray = fwd.scale(Math.cos(angle)).add(right.scale(Math.sin(angle)));
                Vec3 p = eye.add(ray.scale(dist)).add(0.0D, -0.3D, 0.0D);
                if (i % 3 == 1) {
                    level.addParticle(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 0, 0, 0);
                }
                level.addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, ray.x * 0.6D, 0.05D, ray.z * 0.6D);
            }
        }
    }

    private static void spawnTransformVfx(Level level, Vec3 c) {
        for (int i = 0; i < 36; i++) {
            double ang = (Math.PI * 2.0D * i) / 36.0D;
            double h = (i % 6) * 0.5D;
            level.addParticle(ParticleTypes.HAPPY_VILLAGER,
                    c.x + Math.cos(ang) * 1.1D, c.y + h, c.z + Math.sin(ang) * 1.1D,
                    0, 0.12D, 0);
        }
    }
}
