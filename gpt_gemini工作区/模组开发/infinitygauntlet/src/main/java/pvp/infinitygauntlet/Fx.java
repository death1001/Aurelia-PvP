package pvp.infinitygauntlet;

import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.sounds.SoundEvents.*;

final class Fx {
    static void sound(ServerLevel w, Vec3 p, SoundEvent e, float pitch) {
        w.playSound(null, p.x, p.y, p.z, e, SoundSource.PLAYERS, .7f, pitch);
    }

    private static void accent(ServerLevel w, Vec3 p, SoundEvent e, float pitch) {
        w.playSound(null, p.x, p.y, p.z, e, SoundSource.PLAYERS, .33f, pitch);
    }

    static void snap(ServerPlayer t) {
        var w = t.serverLevel();
        var at = t.position().add(0, 1, 0);
        FxNet.near(w, at, new FxNet.Packet(FxNet.SNAP,
                (float) at.x, (float) at.y, (float) at.z,
                0, 0, 0, 0, 0, 0, false));
        sound(w, at, RESPAWN_ANCHOR_DEPLETE.value(), .8f);
    }

    static void power(ServerLevel w, Vec3 origin, Vec3 aim, long left) {
        FxNet.near(w, origin, new FxNet.Packet(FxNet.POWER,
                (float) origin.x, (float) origin.y, (float) origin.z,
                (float) aim.x, (float) aim.y, (float) aim.z,
                Settings.POWER_RANGE.get().floatValue(),
                Settings.POWER_DELAY.get().floatValue(),
                (int) left, false));
    }

    static void hit(ServerLevel w, Vec3 p, boolean shield) {
        FxNet.near(w, p, new FxNet.Packet(FxNet.HIT,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0, 0, 0, 0, shield));
        if (shield) sound(w, p, SHIELD_BREAK, 1.25f);
    }

    static void gate(ServerLevel w, Vec3 p, Vec3 axis, long left, boolean opening) {
        FxNet.near(w, p, new FxNet.Packet(FxNet.GATE,
                (float) p.x, (float) p.y, (float) p.z,
                (float) axis.x, (float) axis.y, (float) axis.z,
                0, 0, (int) left, opening));
        if (opening) {
            sound(w, p, BEACON_ACTIVATE, 1.45f);
            accent(w, p, ENDERMAN_TELEPORT, 1.5f);
        }
    }

    static void transit(ServerLevel w, Vec3 p) {
        FxNet.near(w, p, new FxNet.Packet(FxNet.TRANSIT,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0, 0, 0, 0, false));
        sound(w, p, ENDERMAN_TELEPORT, 1.3f);
        accent(w, p, AMETHYST_BLOCK_CHIME, 1.85f);
    }

    static void block(ServerLevel w, RealityWall wall, Vec3 p) {
        FxNet.near(w, p, new FxNet.Packet(FxNet.BLOCK,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0, 0, 0, 0, wall.alongX()));
        accent(w, p, AMETHYST_BLOCK_HIT, 1.7f);
        accent(w, p, SHIELD_BLOCK, 1.25f);
    }

    static void bind(ServerPlayer caster, ServerPlayer target) {
        var w = caster.serverLevel();
        Vec3 c = caster.position(), p = target.position();
        FxNet.near(w, p, new FxNet.Packet(FxNet.BIND,
                (float) c.x, (float) c.y, (float) c.z,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0, caster == target));
        sound(w, p, SOUL_ESCAPE, 1.25f);
        accent(w, p, BEACON_POWER_SELECT, 1.5f);
    }

    static void ward(ServerPlayer target, long left) {
        var w = target.serverLevel();
        Vec3 p = target.position();
        FxNet.near(w, p, new FxNet.Packet(FxNet.WARD,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0, 0, 0, (int) left, false));
    }

    static void rescue(ServerPlayer p) {
        var w = p.serverLevel();
        Vec3 pos = p.position();
        FxNet.near(w, pos, new FxNet.Packet(FxNet.RESCUE,
                (float) pos.x, (float) pos.y, (float) pos.z,
                0, 0, 0, 0, 0, 0, false));
        Vec3 center = pos.add(0, .9, 0);
        sound(w, center, TOTEM_USE, 1.2f);
        accent(w, center, GLASS_BREAK, .8f);
    }

    static void clock(ServerLevel w, Vec3 p, long left) {
        FxNet.near(w, p, new FxNet.Packet(FxNet.CLOCK,
                (float) p.x, (float) p.y, (float) p.z,
                0, 0, 0,
                Settings.TIME_TICKS.get().floatValue(), 0,
                (int) left, false));
    }

    static void recall(ServerLevel w, Vec3 from, Vec3 to) {
        FxNet.near(w, to, new FxNet.Packet(FxNet.RECALL,
                (float) from.x, (float) from.y, (float) from.z,
                (float) to.x, (float) to.y, (float) to.z,
                0, 0, 0, false));
        accent(w, from, ENDERMAN_TELEPORT, 1.8f);
    }

    // Never use the public helpers above for mind effects.
    static void mind(ServerPlayer caster, LivingEntity target, long left, boolean lock) {
        Vec3 pos = target.position();
        Vec3 eye = caster.getEyePosition();
        FxNet.Packet pkt = new FxNet.Packet(FxNet.MIND,
                (float) pos.x, (float) pos.y, (float) pos.z,
                (float) eye.x, (float) eye.y, (float) eye.z,
                target.getBbHeight(), 0, (int) left, lock);
        for (var v : caster.serverLevel().players()) {
            if (!Teams.ally(caster, v)) continue;
            if (lock) {
                v.playNotifySound(AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .6f, 1.75f);
                v.playNotifySound(BEACON_POWER_SELECT, SoundSource.PLAYERS, .23f, 1.8f);
            }
            FxNet.to(v, pkt);
        }
    }

    private Fx() {}
}
