package pvp.captainamerica.ability;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import pvp.captainamerica.network.CapVfxPacket;

import javax.annotation.Nullable;

import static pvp.captainamerica.network.CapVfxPacket.*;

/**
 * 美国队长技能视觉特效与音效调度层：
 *  - 视觉主体已全面升级为客户端 S2C 事件包（CapVfxPacket -> CapVfxClient 60/144Hz 合批自发光渲染）；
 *  - 彻底废除服务端逐 tick 广播红石粉点阵与村民绿星，联机流畅且 Oculus 光影兼容。
 */
public final class CaptainAmericaFx {

    private CaptainAmericaFx() {}
    public static void signal(ServerPlayer p,byte type){
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.7f,1.7f);
        sendNear(p.serverLevel(),p.position(),new CapVfxPacket(p.getUUID(),p.getId(),type,p.position(),p.getLookAngle(),1));
    }
    public static void overload(ServerLevel l, Vec3 at,Vec3 dir){
        l.playSound(null,net.minecraft.core.BlockPos.containing(at),SoundEvents.TRIDENT_THUNDER,SoundSource.PLAYERS,.29f,1.7f);
        sendNear(l,at,new CapVfxPacket(EMPTY_UUID,-1,OVERLOAD,at,dir.normalize(),1));
    }

    public static void playTransform(ServerPlayer p, boolean on) {
        ServerLevel sl = p.serverLevel();
        if (on) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_DIAMOND, SoundSource.PLAYERS, 1.0F, 1.12F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.28F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.55F, 1.35F);
            sendNear(sl, p.position(), new CapVfxPacket(
                    p.getUUID(), p.getId(), TRANSFORM_ON, p.position(), Vec3.ZERO, 1.0F));
        } else {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8F, 0.88F);
            sendNear(sl, p.position(), new CapVfxPacket(
                    p.getUUID(), p.getId(), TRANSFORM_OFF, p.position(), Vec3.ZERO, 0.0F));
        }
    }

    public static void clearOwner(ServerPlayer p) {
        sendNear(p.serverLevel(), p.position(), new CapVfxPacket(
                p.getUUID(), p.getId(), CLEAR_OWNER, p.position(), Vec3.ZERO, 0.0F));
    }

    public static void playRush(ServerLevel sl, Vec3 start, Vec3 end) {
        playRush(sl, null, start, end);
    }

    public static void playRush(ServerLevel sl, @Nullable ServerPlayer p, Vec3 start, Vec3 end) {
        sl.playSound(null, end.x, end.y, end.z,
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.95F, 1.08F);
        sl.playSound(null, end.x, end.y, end.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.78F, 1.15F);
        sendNear(sl, end, new CapVfxPacket(
                p != null ? p.getUUID() : EMPTY_UUID,
                p != null ? p.getId() : -1,
                RUSH, start, end, 1.0F));
    }

    public static void playParryStart(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.38F);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.45F);
        sendNear(sl, p.position(), new CapVfxPacket(
                p.getUUID(), p.getId(), PARRY_START, p.position(), Vec3.ZERO, BodySkills.PARRY_WINDOW_TICKS));
    }

    public static void playParryEnd(ServerPlayer p) {
        sendNear(p.serverLevel(), p.position(), new CapVfxPacket(
                p.getUUID(), p.getId(), PARRY_END, p.position(), Vec3.ZERO, 0.0F));
    }

    public static void playParryCounter(ServerLevel sl, Vec3 at) {
        playParryCounter(sl, null, at, at);
    }

    public static void playParryCounter(ServerLevel sl, @Nullable ServerPlayer defender, Vec3 at, Vec3 attackerPos) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.58F, 1.72F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.25F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.55F, 1.45F);
        sendNear(sl, at, new CapVfxPacket(
                defender != null ? defender.getUUID() : EMPTY_UUID,
                defender != null ? defender.getId() : -1,
                PARRY_COUNTER, at, attackerPos, 1.0F));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0D, at.z, 4, 0.3D, 0.3D, 0.3D, 0.14D);
    }

    public static void playRally(ServerLevel sl, Vec3 center, double radius) {
        playRally(sl, null, center, radius);
    }

    public static void playRally(ServerLevel sl, @Nullable ServerPlayer p, Vec3 center, double radius) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.95F, 1.22F);
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.72F, 1.35F);
        sendNear(sl, center, new CapVfxPacket(
                p != null ? p.getUUID() : EMPTY_UUID,
                p != null ? p.getId() : -1,
                RALLY, center, Vec3.ZERO, (float) radius));
    }

    public static void playRallyBuffTarget(ServerLevel sl, Vec3 at) {
        sendNear(sl, at, new CapVfxPacket(EMPTY_UUID, -1, RALLY_BUFF, at, Vec3.ZERO, 1.0F));
    }

    public static void playRallyBuffTarget(ServerLevel sl, LivingEntity target) {
        sendNear(sl, target.position(), new CapVfxPacket(
                target.getUUID(), target.getId(), RALLY_BUFF, target.position(), Vec3.ZERO, 1.0F));
    }

    public static void playWallStart(ServerLevel sl, Vec3 center) {
        playWallStart(sl, null, center, CaptainAmericaAbilities.WALL_RADIUS, ShieldSkills.WALL_TICKS);
    }

    public static void playWallStart(ServerLevel sl, @Nullable ServerPlayer p, Vec3 center, double radius, int ticks) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.35F);
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.95F, 1.12F);
        sendNear(sl, center, new CapVfxPacket(
                p != null ? p.getUUID() : EMPTY_UUID,
                p != null ? p.getId() : -1,
                WALL_START, center, new Vec3(radius, ticks, 0.0D), 1.0F));
    }

    public static void playWallStop(ServerPlayer p) {
        sendNear(p.serverLevel(), p.position(), new CapVfxPacket(
                p.getUUID(), p.getId(), WALL_STOP, p.position(), Vec3.ZERO, 0.0F));
    }

    /** 6 格能量半球穹顶由客户端 CapVfxClient 平滑合批渲染，服务端仅维持微弱屏障嗡鸣。 */
    public static void tickWallBarrier(ServerLevel sl, Vec3 center, double radius, long now) {
        if (now % 15 == 0) {
            sl.playSound(null, center.x, center.y, center.z,
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.30F, 1.55F);
        }
    }

    public static void playWallBlock(ServerLevel sl, Vec3 at) {
        playWallBlock(sl, at, at);
    }

    public static void playWallBlock(ServerLevel sl, Vec3 hitPos, Vec3 wallCenter) {
        sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.92F, 1.48F);
        sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.75F);
        sendNear(sl, hitPos, new CapVfxPacket(EMPTY_UUID, -1, WALL_BLOCK, hitPos, wallCenter, 1.0F));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, hitPos.x, hitPos.y + 1.0D, hitPos.z, 3, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    public static void playShieldThrow(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.95F, 1.28F);
    }

    /** 飞盾红白蓝三色流光丝带拖尾已迁移至客户端渲染。 */
    public static void tickShieldTrail(ServerLevel sl, Vec3 at, int tick) {
        // no-op: rendered smoothly at 60/144Hz on client
    }

    public static void playShieldHit(ServerLevel sl, Vec3 at) {
        playShieldHit(sl, at, null, false);
    }

    public static void playShieldHit(ServerLevel sl, Vec3 at, @Nullable Vec3 prevFrom, boolean bounce) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.48F, bounce ? 1.95F : 1.78F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, bounce ? 1.85F : 1.55F);
        sendNear(sl, at, new CapVfxPacket(EMPTY_UUID, -1, SHIELD_HIT,
                at, prevFrom != null ? prevFrom : at, bounce ? 1.0F : 0.0F));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.16D, 0.16D, 0.16D, 0.08D);
    }

    public static void playShieldCatch(ServerPlayer p) {
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.6F, 1.52F);
        sendNear(p.serverLevel(), p.position(), new CapVfxPacket(
                p.getUUID(), p.getId(), SHIELD_CATCH, p.position(), Vec3.ZERO, 1.0F));
    }
}
