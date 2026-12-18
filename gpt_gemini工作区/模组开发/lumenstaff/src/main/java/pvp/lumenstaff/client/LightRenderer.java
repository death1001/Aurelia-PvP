package pvp.lumenstaff.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.lumenstaff.FxPacket;

import java.util.LinkedHashMap;
import java.util.List;

@Mod.EventBusSubscriber(modid = "lumenstaff", value = Dist.CLIENT)
public final class LightRenderer {
    private static final int MAX_EFFECTS = 128;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final RenderType BEAM = layer("beam");
    private static final RenderType ORB = layer("orb");
    private static final RenderType RUNE = layer("rune");
    private static final RenderType WING = layer("wing");
    private static final MultiBufferSource.BufferSource BATCH =
        MultiBufferSource.immediate(new BufferBuilder(16384));
    private static final LinkedHashMap<Integer, Effect> effects = new LinkedHashMap<>();
    private static ClientLevel level;
    private static long tick;

    private static final int PEARL = 0xf2ffff, CYAN = 0x83edff, BLUE = 0x4a9eff,
        VIOLET = 0xb879ff, GOLD = 0xffce6b, CREAM = 0xfff4c4;

    private record Effect(int kind, List<Vec3> previous, List<Vec3> points,
                          long created, long updated, long expires) {
        Vec3 position(int i, double time) {
            return previous.get(i).lerp(points.get(i), clamp((time - updated) * .5, 0, 1));
        }
    }

    private LightRenderer() {}

    private static RenderType layer(String name) {
        return RenderType.entityTranslucent(new ResourceLocation("lumenstaff", "textures/effect/" + name + ".png"));
    }

    private static void syncLevel() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level) {
            effects.clear();
            level = current;
            tick = 0;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        effects.clear();
        level = null;
        tick = 0;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        syncLevel();
        if (level != null && !Minecraft.getInstance().isPaused()) {
            tick++;
            effects.values().removeIf(e -> e.expires <= tick);
        }
    }

    public static void receive(FxPacket packet) {
        syncLevel();
        if (level == null) return;
        int kind = packet.kind(), id = packet.id();
        if (kind == 7) {
            effects.remove(id);
            return;
        }
        if (kind < 1 || kind > 6 || packet.life() <= 0) return;
        List<Vec3> raw = packet.points();
        int n = raw.size();
        if (n < 1 || n > 16 || ((kind == 1 || kind >= 4) && n < 2)) return;
        for (Vec3 v : raw) {
            if (!Double.isFinite(v.x) || !Double.isFinite(v.y) || !Double.isFinite(v.z)) return;
        }
        List<Vec3> points = List.copyOf(raw);
        Effect old = effects.get(id);
        boolean continuing = old != null && old.kind == kind && old.points.size() == n && old.expires > tick;
        List<Vec3> previous = points;
        if (continuing && (kind == 2 || kind == 6)) {
            java.util.ArrayList<Vec3> sampled = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) sampled.add(old.position(i, tick));
            previous = List.copyOf(sampled);
        }
        if (old == null && effects.size() >= MAX_EFFECTS)
            effects.remove(effects.keySet().iterator().next());
        effects.put(id, new Effect(kind, previous, points, continuing ? old.created : tick, tick,
                                   tick + Math.min(packet.life(), 240)));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        syncLevel();
        if (effects.isEmpty()) return;
        double t = tick + event.getPartialTick();
        PoseStack stack = event.getPoseStack();
        Vec3 eye = event.getCamera().getPosition();
        // Submit camera-relative vertices to preserve precision far from world origin.
        PoseStack.Pose pose = stack.last();
        for (RenderType type : List.of(BEAM, ORB, RUNE, WING)) {
            Draw d = new Draw(pose, BATCH.getBuffer(type), eye);
            for (Effect e : effects.values()) {
                if (e.expires <= t) continue;
                Vec3 origin = e.points.get(0);
                boolean column = e.kind == 4 || e.kind == 5;
                double dx = origin.x - eye.x, dz = origin.z - eye.z;
                if ((column ? dx*dx + dz*dz : origin.distanceToSqr(eye)) > 256 * 256) continue;
                Vec3 p = e.position(0, t);
                double age = t - e.created;
                double fadeTicks = e.kind == 1 || e.kind == 2 || e.kind == 6 ? 2 : 3;
                float fade = (float)clamp((e.expires - t) / fadeTicks, 0, 1);
                if (type == BEAM) {
                    switch (e.kind) {
                        case 1 -> laser(d, p, e.points.get(1), t, fade);
                        case 5 -> lightning(d, p, radius(e, 2), t, fade);
                        case 6 -> dragon(d, e, t, fade, false);
                        default -> {}
                    }
                } else if (type == ORB && e.kind == 2) {
                    d.billboard(p, .64 + .09 * Math.sin(t * .45), GOLD, .85f * fade, t * .08);
                    d.billboard(p, .29, CREAM, fade, -t * .13);
                    for (int i = 0; i < 5; i++) {
                        double a = t * .21 + i * Math.PI * .4;
                        Vec3 q = p.add(.71 * Math.cos(a), .26 * Math.sin(a * 2), .71 * Math.sin(a));
                        d.billboard(q, .11, i % 2 == 0 ? GOLD : PEARL, fade, a);
                    }
                } else if (type == ORB && e.kind == 3) {
                    double r = radius(e, 2.5);
                    double progress = clamp(age / Math.max(1, e.expires - e.created), 0, 1);
                    d.billboard(p, r * (.35 + progress), CREAM, (float)(1 - progress) * fade, t * .04);
                    for (int i = 0; i < 20; i++) {
                        double y = (i + .5) / 10 - 1, a = i * 2.399963;
                        double horizontal = Math.sqrt(1 - y*y);
                        Vec3 q = p.add(new Vec3(horizontal * Math.cos(a), y, horizontal * Math.sin(a))
                                .scale(r * (.18 + .82 * Math.sqrt(progress))));
                        d.billboard(q, .16 + .1 * (1 - progress), i % 3 == 0 ? CYAN : GOLD, fade, a);
                    }
                } else if (type == RUNE && (e.kind == 4 || e.kind == 5)) {
                    double r = radius(e, e.kind == 4 ? 3 : 2);
                    int color = e.kind == 4 ? CYAN : VIOLET;
                    d.floor(p.add(0, .035, 0), r, t * .025, color, fade);
                    d.floor(p.add(0, .048, 0), r * .72, -t * .037, PEARL, fade * .56f);
                    // The seal hits by X/Z. Echo its footprint at the viewer's altitude
                    // so a floor between the viewer and the ground seal cannot hide the warning.
                    double echoY = event.getCamera().getEntity().getY() + .035;
                    if (Math.abs(echoY - p.y) > 1.25) {
                        Vec3 echo = new Vec3(p.x, echoY, p.z);
                        d.floor(echo, r, t * .025, color, fade * .64f);
                    }
                } else if (type == WING && e.kind == 6) {
                    dragon(d, e, t, fade, true);
                }
            }
            BATCH.endBatch(type);
        }
    }

    private static double radius(Effect e, double fallback) {
        return e.points.size() > 1 ? clamp(Math.abs(e.points.get(1).x), .25, 16) : fallback;
    }

    private static void laser(Draw d, Vec3 start, Vec3 end, double t, float f) {
        d.cross(start, end, .31 + .035 * Math.sin(t), .26, BLUE, f * .48f);
        d.cross(start, end, .17, .14, CYAN, f * .74f);
        d.cross(start, end, .085, .065, PEARL, f);
        Vec3 forward = end.subtract(start);
        Vec3 side = axis(forward.normalize());
        for (int i = 0; i < 3; i++) {
            double k = .1 + .79 * ((t * .14 + i * .33) % 1);
            Vec3 a = start.add(forward.scale(k)).add(side.scale((i % 2 == 0 ? 1 : -1) * .28));
            d.cross(a, a.add(forward.scale(.075)), .053, .015, PEARL, f * .84f);
        }
    }

    private static void lightning(Draw d, Vec3 center, double r, double t, float f) {
        // Render a locally visible slice of the unbounded damage column even when its
        // actual rune is well above or below the camera. Never draw a screen-space flash.
        center = new Vec3(center.x, d.eye.y - 18, center.z);
        double height = 36;
        Vec3 summit = center.add(0, height, 0);
        d.cross(center, summit, .39, .34, VIOLET, f * .42f);
        d.cross(center, summit, .15, .11, PEARL, f);
        for (int strand = 0; strand < 4; strand++) {
            Vec3 a = center;
            for (int j = 1; j <= 8; j++) {
                double phi = j * 2.61 + Math.floor(t * 1.45) * .89 + strand * 1.571;
                double offset = Math.sin(j * Math.PI / 8) * (.64 + .11 * r);
                Vec3 b = center.add(Math.cos(phi)*offset, height*j/8, Math.sin(phi)*offset);
                d.cross(a,b,.09,.05,strand == 0 ? PEARL : VIOLET, f * .91f);
                a = b;
            }
        }
    }

    private static void dragon(Draw d, Effect e, double time, float f, boolean wings) {
        Vec3 head = e.position(0,time), neck = e.position(1,time);
        Vec3 forward = head.subtract(neck).normalize();
        if (forward.lengthSqr() < .01) forward = new Vec3(0,0,1);
        Vec3 right = axis(forward);
        Vec3 up = right.cross(forward).normalize();
        Vec3 chest = e.position(Math.min(2,e.points.size()-1),time);
        {
            double flap = .48 + .6 * Math.sin(time * .39);
            for (int sign : new int[]{-1,1}) {
                Vec3 side = right.scale(sign);
                Vec3 root = chest.add(up.scale(.17));
                Vec3 elbow = root.add(side.scale(1.6)).add(up.scale(.67 + flap)).add(forward.scale(.44));
                Vec3 tip = root.add(side.scale(3.9)).add(up.scale(.34 + flap*2.4)).subtract(forward.scale(.38));
                // Solid leading edge joins the chest even when the membrane is edge-on.
                if (!wings) {
                    d.tube(chest, elbow, .125, .085, GOLD, f);
                    d.tube(elbow, tip, .085, .018, PEARL, f);
                    continue;
                }
                // The painted shoulder is at (0.03, 0.67), the tip at (0.88, 0.07).
                Vec3 chord = forward.scale(2.95).add(up.scale(.72));
                Vec3 leading = chest.add(chord.scale(.67)).subtract(side.scale(.13));
                Vec3 end = tip.add(chord.scale(.07)).add(side.scale(.48));
                d.quad(leading, end, end.subtract(chord), leading.subtract(chord),
                       0,0,1,0,1,1,0,1, PEARL, .96f*f);
            }
            if (wings) return;
        }
        for (int i = 0; i < e.points.size()-1; i++) {
            Vec3 a = e.position(i,time), b = e.position(i+1,time);
            double r = .51 * Math.pow(1 - (double)i/(e.points.size()-1), .67) + .035;
            d.tube(a,b,r, i == e.points.size()-2 ? .015 : r*.87,CYAN,f*.95f);
            d.cross(a.add(up.scale(r*.73)), b.add(up.scale(r*.67)), .08,.045,PEARL,f);
            if (i > 0) d.cross(a.add(up.scale(r*.62)), a.add(up.scale(r+.23)).subtract(forward.scale(.25)),
                               r*.27,.014,BLUE,f);
        }
        Vec3 snout = head.add(forward.scale(.7)).subtract(up.scale(.12));
        d.tube(neck.lerp(head,.68), head.add(forward.scale(.34)), .51,.36, CYAN, f);
        d.tube(head, snout, .37,.22, PEARL, f);
        d.cross(head.subtract(up.scale(.27)), snout.subtract(up.scale(.16)), .15,.07,BLUE,f);
        for (int sign : new int[]{-1,1}) {
            Vec3 side = right.scale(sign);
            Vec3 base = head.add(side.scale(.3)).add(up.scale(.26));
            Vec3 mid = base.add(side.scale(.19)).add(up.scale(.37)).subtract(forward.scale(.32));
            Vec3 tip = mid.add(up.scale(.31)).subtract(forward.scale(.46));
            d.tube(base, mid,.119,.071,GOLD,f);
            d.tube(mid, tip,.071,.008,CREAM,f);
            Vec3 eye = head.add(side.scale(.365)).add(up.scale(.12)).add(forward.scale(.22));
            d.cross(eye, eye.add(forward.scale(.26)).subtract(up.scale(.055)),.093,.041,GOLD,f);
        }
    }

    private static Vec3 axis(Vec3 v) {
        Vec3 a = v.cross(UP);
        return a.lengthSqr() < .001 ? EAST : a.normalize();
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max,value));
    }

    private record Draw(PoseStack.Pose pose, VertexConsumer out, Vec3 eye) {
        void vertex(Vec3 a,float u,float v,int c,float opacity) {
            Vec3 p = a.subtract(eye);
            out.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z)
                .color(c >> 16 & 255,c >> 8 & 255,c & 255, Math.round(opacity*255))
                .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(),0,1,0).endVertex();
        }

        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,float u0,float v0,float u1,float v1,
                  float u2,float v2,float u3,float v3,int color,float f) {
            vertex(a,u0,v0,color,f); vertex(b,u1,v1,color,f);
            vertex(c,u2,v2,color,f); vertex(d,u3,v3,color,f);
        }

        void sprite(Vec3 p,Vec3 r,Vec3 u,int color,float f) {
            quad(p.subtract(r).subtract(u),p.add(r).subtract(u),p.add(r).add(u),p.subtract(r).add(u),
                 0,1,1,1,1,0,0,0,color,f);
        }

        void billboard(Vec3 p,double size,int color,float f,double angle) {
            Vec3 direction = eye.subtract(p).normalize();
            if (direction.lengthSqr() < .01) direction = new Vec3(0,0,1);
            Vec3 x = axis(direction), y = x.cross(direction).normalize();
            double c = Math.cos(angle)*size, s = Math.sin(angle)*size;
            sprite(p,x.scale(c).add(y.scale(s)),y.scale(c).subtract(x.scale(s)),color,f);
        }

        void floor(Vec3 p,double r,double angle,int color,float f) {
            double c = Math.cos(angle)*r,s = Math.sin(angle)*r;
            sprite(p,new Vec3(c,0,s),new Vec3(-s,0,c),color,f);
        }

        void strip(Vec3 a,Vec3 b,Vec3 oa,Vec3 ob,float u,int c,float f) {
            quad(a.subtract(oa),b.subtract(ob),b.add(ob),a.add(oa),0,0,u,0,u,1,0,1,c,f);
        }

        void cross(Vec3 a,Vec3 b,double ra,double rb,int c,float f) {
            Vec3 direction = b.subtract(a).normalize();
            if (direction.lengthSqr() < .01) return;
            Vec3 side = axis(direction), other = side.cross(direction);
            float u = (float)Math.max(.2,a.distanceTo(b)*.56);
            strip(a,b,side.scale(ra),side.scale(rb),u,c,f);
            strip(a,b,other.scale(ra),other.scale(rb),u,c,f);
        }

        void tube(Vec3 a,Vec3 b,double r0,double r1,int color,float f) {
            Vec3 forward = b.subtract(a).normalize();
            if (forward.lengthSqr() < .01) return;
            Vec3 x = axis(forward), y = x.cross(forward);
            float u = (float)Math.max(.25,a.distanceTo(b)*.56);
            for (int i = 0; i < 8; i++) {
                double phi = i*Math.PI/4, psi = phi+Math.PI/4;
                Vec3 k = x.scale(Math.cos(phi)).add(y.scale(Math.sin(phi)));
                Vec3 l = x.scale(Math.cos(psi)).add(y.scale(Math.sin(psi)));
                quad(a.add(k.scale(r0)), b.add(k.scale(r1)), b.add(l.scale(r1)), a.add(l.scale(r0)),
                     0,.35f,u,.35f,u,.65f,0,.65f,color,f);
            }
        }
    }
}
