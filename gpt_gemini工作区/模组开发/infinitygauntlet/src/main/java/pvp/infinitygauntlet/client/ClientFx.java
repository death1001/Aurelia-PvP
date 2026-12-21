package pvp.infinitygauntlet.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pvp.infinitygauntlet.FxNet;
import pvp.infinitygauntlet.Stone;
import static java.lang.Math.*;
import static net.minecraft.core.particles.ParticleTypes.*;

/** 客户端本地生成无限手套技能几何粒子，与原服务端公式完全一致。 */
public final class ClientFx {
    private static final double TAU = 2 * PI;
    private static final double CONE_COS = 0.72;
    private static final Vec3 UP = new Vec3(0, 1, 0), X = new Vec3(1, 0, 0);

    private static Vector3f rgb(int c) {
        return new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
    }

    private static ParticleOptions fade(int from, int to, float size) {
        return new DustColorTransitionOptions(rgb(from), rgb(to), size);
    }

    private static final ParticleOptions PURPLE = fade(0xfffaff, Stone.POWER.rgb, 1.45f),
            WAVE = fade(Stone.POWER.rgb, 0xff43ce, 1.85f),
            BLUE = fade(0x86ffff, Stone.SPACE.rgb, 1.3f),
            RED = fade(Stone.REALITY.rgb, 0xffbadc, 1.15f),
            GOLD = fade(0xfff9b0, Stone.SOUL.rgb, 1.2f),
            GREEN = fade(Stone.TIME.rgb, 0xcaffff, 1.15f),
            YELLOW = fade(0xffffff, Stone.MIND.rgb, 1.1f);

    private static void burst(ClientLevel w, Vec3 p, ParticleOptions type, int n, double spread, double speed) {
        RandomSource r = w.random;
        for (int i = 0; i < n; i++) {
            w.addParticle(type,
                    p.x + r.nextGaussian() * spread,
                    p.y + r.nextGaussian() * spread,
                    p.z + r.nextGaussian() * spread,
                    r.nextGaussian() * speed,
                    r.nextGaussian() * speed,
                    r.nextGaussian() * speed);
        }
    }

    private static void dot(ClientLevel w, Vec3 p, ParticleOptions type) {
        w.addParticle(type, p.x, p.y, p.z, 0, 0, 0);
    }

    private static void jet(ClientLevel w, Vec3 p, ParticleOptions type, Vec3 v) {
        w.addParticle(type, p.x, p.y, p.z, v.x, v.y, v.z);
    }

    private static Vec3 orbit(Vec3 p, double a, double r) {
        return p.add(r * cos(a), 0, r * sin(a));
    }

    private static void ring(ClientLevel w, Vec3 p, ParticleOptions type, double r, int n, double phase) {
        for (int i = 0; i < n; i++) dot(w, orbit(p, phase + i * TAU / n, r), type);
    }

    private static void trail(ClientLevel w, Vec3 a, Vec3 b, boolean soul) {
        int steps = min(26, 4 + (int) (a.distanceTo(b) * 2));
        for (int i = 0; i <= steps; i++) {
            double f = (double) i / steps;
            Vec3 p = a.lerp(b, f).add(0, soul ? sin(PI * f) : 0, 0);
            dot(w, p, soul ? GOLD : GREEN);
            if (i % 4 == 0) jet(w, p, soul || i % 8 == 0 ? END_ROD : SCRAPE, b.subtract(a).normalize().scale(.1));
        }
    }

    public static void play(FxNet.Packet m) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel w = mc.level;
        if (w == null) return;
        Vec3 v1 = new Vec3(m.x1(), m.y1(), m.z1());
        Vec3 v2 = new Vec3(m.x2(), m.y2(), m.z2());
        switch (m.kind()) {
            case FxNet.SNAP -> {
                RandomSource r = w.random;
                for (int i = 0; i < 18; i++) {
                    w.addParticle(END_ROD,
                            v1.x + r.nextGaussian() * .4,
                            v1.y + r.nextGaussian() * .7,
                            v1.z + r.nextGaussian() * .4,
                            r.nextGaussian() * .065, r.nextGaussian() * .065, r.nextGaussian() * .065);
                }
            }
            case FxNet.POWER -> {
                Vec3 side = v2.cross(UP).normalize();
                if (side.lengthSqr() < .01) side = X;
                double range = m.p1(), angle = acos(CONE_COS);
                int left = m.i1();
                boolean impact = left == 0;
                for (int i = -8; i <= 8; i++) {
                    double a = i * angle / 8;
                    Vec3 ray = v2.scale(cos(a)).add(side.scale(sin(a)));
                    if (impact) {
                        for (int k = 1; k <= 3; k++) dot(w, v1.add(ray.scale(range * k / 3)), WAVE);
                        if (i % 3 == 0) jet(w, v1.add(ray), END_ROD, ray.scale(.28));
                    } else if (abs(i) == 8) {
                        for (int k = 1; k <= 6; k++) dot(w, v1.add(ray.scale(range * k / 6)), PURPLE);
                    } else if (i % 2 == 0) dot(w, v1.add(ray.scale(range)), WAVE);
                }
                Vec3 core = v1.add(v2.scale(1.25));
                if (impact) {
                    dot(w, core, SONIC_BOOM);
                    burst(w, core, DRAGON_BREATH, 10, .25, .1);
                } else {
                    double delay = max(1.0, m.p2());
                    double r = .1 + .54 * left / delay;
                    ring(w, core, PURPLE, r, 5, left * .4);
                    for (int i = 0; i < 3; i++) {
                        Vec3 p = orbit(core, left + i * TAU / 3, r);
                        jet(w, p, DRAGON_BREATH, core.subtract(p).scale(.24));
                    }
                }
            }
            case FxNet.HIT -> {
                boolean shield = m.flag();
                burst(w, v1, PURPLE, shield ? 9 : 4, .25, .03);
                burst(w, v1, shield ? CRIT : ENCHANTED_HIT, shield ? 12 : 5, .24, .13);
                burst(w, v1, ELECTRIC_SPARK, shield ? 8 : 3, .19, .09);
            }
            case FxNet.GATE -> {
                Vec3 side = v2.cross(UP).normalize();
                if (side.lengthSqr() < .01) side = X;
                int left = m.i1();
                boolean opening = m.flag();
                double t = left * .22, scale = left > 20 ? 1 : .55 + .45 * left / 20;
                Vec3 center = v1.add(0, 1.1, 0);
                for (int i = 0; i < 10; i++) {
                    double a = t + i * TAU / 10;
                    Vec3 offset = side.scale(.7 * cos(a)).add(0, 1.1 * sin(a), 0);
                    dot(w, center.add(offset.scale(scale)), left <= 20 && left % 2 == 0 ? END_ROD : BLUE);
                    if (opening) jet(w, center, END_ROD, offset.scale(.17));
                    if (i % 3 == 0) {
                        Vec3 v = side.scale(.43 * cos(-a)).add(0, .78 * sin(-a), 0);
                        jet(w, center.add(v), REVERSE_PORTAL, v.scale(-.25));
                    }
                }
                ring(w, v1.add(0, .07, 0), BLUE, .95, 6, -t);
                if (left <= 3 && !opening) burst(w, center, PORTAL, 8, .25, .15);
            }
            case FxNet.TRANSIT -> {
                for (int i = 0; i < 10; i++) dot(w, v1.add(0, .2 * i, 0), i % 3 == 0 ? END_ROD : BLUE);
                burst(w, v1.add(0, 1, 0), REVERSE_PORTAL, 14, .36, .14);
            }
            case FxNet.BLOCK -> {
                Vec3 side = m.flag() ? X : new Vec3(0, 0, 1);
                for (int i = 0; i < 14; i++) {
                    double a = i * TAU / 14;
                    Vec3 v = side.scale(cos(a)).add(0, sin(a), 0);
                    dot(w, v1.add(v.scale(.4)), RED);
                    if (i % 2 == 0) jet(w, v1, ELECTRIC_SPARK, v.scale(.13));
                }
            }
            case FxNet.BIND -> {
                if (!m.flag()) trail(w, v1.add(0, 1, 0), v2.add(0, 1, 0), true);
                else for (int i = 0; i < 18; i++) dot(w, orbit(v2.add(0, i * .075, 0), i * .65, .56), GOLD);
                ring(w, v2.add(0, .08, 0), GOLD, .75, 14, 0);
            }
            case FxNet.WARD -> {
                int left = m.i1();
                for (int i = 0; i < 6; i++) {
                    double a = i * TAU / 6 + left * .12;
                    Vec3 q = orbit(v1.add(0, .86 + .34 * sin(2 * a), 0), a, .59);
                    dot(w, q, left <= 12 ? END_ROD : GOLD);
                    if (i % 3 == 0) dot(w, q, WAX_ON);
                }
            }
            case FxNet.RESCUE -> {
                Vec3 center = v1.add(0, .9, 0);
                for (int i = 0; i < 28; i++) {
                    double y = (i + .5) / 14 - 1;
                    Vec3 v = orbit(new Vec3(0, y, 0), i * 2.4, sqrt(1 - y * y));
                    dot(w, center.add(v), GOLD);
                    if (i % 3 == 0) jet(w, center, END_ROD, v.scale(.2));
                }
                burst(w, center, TOTEM_OF_UNDYING, 24, .38, .21);
                burst(w, center, FLAME, 9, .32, .08);
                ring(w, center, GOLD, 1.38, 12, 0);
            }
            case FxNet.CLOCK -> {
                Vec3 base = v1.add(0, .09, 0);
                int left = m.i1();
                double phase = left * .12;
                double timeTicks = max(1.0, m.p1());
                int ticks = (int) ceil(12.0 * left / timeTicks);
                for (int i = 0; i < ticks; i++) dot(w, orbit(base, phase + i * TAU / 12, .85), GREEN);
                ring(w, base, GREEN, .45, 5, -phase);
                for (int i = 0; i < 5; i++) jet(w, v1.add(0, .38 * i, 0), i % 2 == 0 ? GLOW : END_ROD, new Vec3(0, .035, 0));
            }
            case FxNet.RECALL -> {
                trail(w, v1.add(0, .9, 0), v2.add(0, .9, 0), false);
                burst(w, v1.add(0, 1, 0), REVERSE_PORTAL, 14, .4, .12);
                ring(w, v2.add(0, .25, 0), GREEN, 1, 16, 0);
                burst(w, v2.add(0, .9, 0), SCRAPE, 10, .32, .08);
            }
            case FxNet.MIND -> {
                // v1 = targetPos, v2 = casterEye, p1 = bbHeight, i1 = left, flag = lock
                Vec3 head = v1.add(0, m.p1() + .65, 0);
                int left = m.i1();
                if (m.flag()) {
                    Vec3 end = v1.add(0, m.p1() * .5, 0);
                    for (int i = 1; i <= 20; i++) dot(w, v2.lerp(end, i / 20.), i % 4 == 0 ? ELECTRIC_SPARK : YELLOW);
                    Vec3 viewerPos = mc.player != null ? mc.player.position() : v2;
                    Vec3 side = head.subtract(viewerPos).cross(UP).normalize();
                    if (side.lengthSqr() < .01) side = X;
                    for (int i = -3; i <= 3; i++) {
                        for (int sign : new int[]{-1, 1}) {
                            dot(w, head.add(side.scale(i * .1)).add(0, sign * (3 - abs(i)) * .1, 0), YELLOW);
                        }
                    }
                }
                for (int i = 0; i < 7; i++) dot(w, orbit(head, i * TAU / 7 + left * .1, .32 + .09 * sin(left * .35)), i == 0 ? GLOW : YELLOW);
                if (left % 10 == 0) for (int i = 0; i < 8; i++) dot(w, orbit(v1.add(0, .08, 0), i * TAU / 8, .7), YELLOW);
            }
        }
    }

    private ClientFx() {}
}
