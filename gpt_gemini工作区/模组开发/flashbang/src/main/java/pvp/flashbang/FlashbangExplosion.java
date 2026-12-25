package pvp.flashbang;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

public final class FlashbangExplosion {
    private FlashbangExplosion() {}

    public static void detonate(FlashbangEntity grenade) {
        if (!(grenade.level() instanceof ServerLevel level)) {
            return;
        }

        Vec3 origin = grenade.position().add(0.0, 0.25, 0.0);
        double radius = FlashbangConfig.COMMON.radius.get();
        int baseDurationTicks = FlashbangConfig.COMMON.durationTicks.get();
        double holdRatio = FlashbangConfig.COMMON.holdRatio.get();
        boolean affectSelf = FlashbangConfig.COMMON.affectSelf.get();
        boolean affectTeammates = FlashbangConfig.COMMON.affectTeammates.get();
        Entity owner = grenade.getOwner();

        // Ambient detonation pop + bright particles visible to everyone nearby.
        level.playSound(
                null,
                origin.x, origin.y, origin.z,
                FlashbangSounds.DETONATE.get(),
                SoundSource.PLAYERS,
                1.4F,
                0.95F + level.random.nextFloat() * 0.15F
        );
        level.sendParticles(ParticleTypes.FLASH, origin.x, origin.y, origin.z, 2, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, 28, 0.25, 0.25, 0.25, 0.28);
        level.sendParticles(ParticleTypes.CLOUD, origin.x, origin.y, origin.z, 12, 0.3, 0.2, 0.3, 0.06);

        // One detonation picks ONE random (PNG + OGG) pair so everyone flashed sees/hears the same meme.
        int variantIndex = FlashbangVariants.pickRandomVariant(level.random);

        AABB searchBox = new AABB(origin, origin).inflate(radius);
        List<ServerPlayer> players = level.getEntitiesOfClass(
                ServerPlayer.class,
                searchBox,
                p -> p.isAlive() && !p.isSpectator()
        );

        for (ServerPlayer player : players) {
            if (!affectSelf && player == owner) {
                continue;
            }
            if (!affectTeammates && owner != null && player != owner && player.isAlliedTo(owner)) {
                continue;
            }

            Vec3 eyePos = player.getEyePosition();
            Vec3 toFlash = origin.subtract(eyePos);
            double distance = toFlash.length();
            if (distance > radius) {
                continue;
            }

            // Line-of-sight check: solid blocks shield the player, glass/bars/air do not.
            if (distance > 0.35 && isOccluded(level, eyePos, origin, grenade)) {
                continue;
            }

            double lookCosine = distance < 0.05
                    ? 1.0
                    : player.getLookAngle().normalize().dot(toFlash.normalize());

            double intensity = FlashbangMath.computeFlashIntensity(distance, radius, lookCosine);
            if (intensity <= 0.01) {
                continue;
            }

            int totalTicks = Math.max(15, (int) Math.round(baseDurationTicks * intensity));
            int holdTicks = Math.max(5, (int) Math.round(totalTicks * holdRatio));
            float maxAlpha = (float) Math.min(1.0, 0.45 + 0.55 * intensity);
            float soundVolume = (float) Math.min(1.0, 0.5 + 0.5 * intensity);

            FlashbangNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new FlashEffectS2CPacket(variantIndex, totalTicks, holdTicks, maxAlpha, soundVolume)
            );
        }
    }

    private static boolean isOccluded(ServerLevel level, Vec3 eyePos, Vec3 flashOrigin, Entity contextEntity) {
        ClipContext ctx = new ClipContext(
                eyePos,
                flashOrigin,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                contextEntity
        );
        HitResult hit = level.clip(ctx);
        return hit.getType() == HitResult.Type.BLOCK;
    }
}
