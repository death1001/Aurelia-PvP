package pvp.captainamerica.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import pvp.captainamerica.network.CapVfxPacket;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.lang.Math.*;
import static pvp.captainamerica.client.CapDraw.*;
import static pvp.captainamerica.network.CapVfxPacket.*;

/**
 * 美国队长客户端特效总控：
 *  - X 壁垒护盾：半透明六边形振金能量半球穹顶 + 五角星盾徽地阵 + 格挡切面涟漪；
 *  - B 格斗卸力：1.2 秒窗口内实时贴身防反光盾 + 反制成功金色震荡波；
 *  - V 奔袭擒抱：破风马赫锥气浪 + 红白蓝三色冲锋残影 + 终点撞击环与扬尘；
 *  - R 集结号令：高速扩张金色径向冲击波 + 五角星盾徽地阵 + 战意光柱 + 队友五角星升腾光粒；
 *  - Z/C 振金飞盾：客户端自动维护三色流光丝带拖尾 + 链式弹跳折线光轨 + 振金声波环。
 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID, value = Dist.CLIENT)
public final class CapVfxClient {

    private record Burst(UUID owner, int entityId, byte type, Vec3 a, Vec3 b, float param, long startTick, int duration) {}

    private static final class ActiveWall {
        final UUID owner;
        final Vec3 center;
        final double radius;
        final long startTick;
        final int duration;

        ActiveWall(UUID owner, Vec3 center, double radius, long startTick, int duration) {
            this.owner = owner;
            this.center = center;
            this.radius = radius;
            this.startTick = startTick;
            this.duration = duration;
        }
    }

    private static final class ActiveParry {
        final UUID owner;
        final int entityId;
        final long startTick;
        final int duration;

        ActiveParry(UUID owner, int entityId, long startTick, int duration) {
            this.owner = owner;
            this.entityId = entityId;
            this.startTick = startTick;
            this.duration = duration;
        }
    }

    private static final class ShieldTrail {
        final ArrayDeque<Vec3> pts = new ArrayDeque<>(14);
        int fadeTicks = 0;
        boolean aliveThisTick = true;
    }

    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final List<ActiveWall> WALLS = new ArrayList<>();
    private static final Map<UUID, ActiveParry> PARRIES = new HashMap<>();
    private static final Map<Integer, ShieldTrail> TRAILS = new HashMap<>();

    private static ClientLevel trackedWorld;
    private static double shakeStart = -1000.0D;
    private static double shakeDuration = 6.0D;
    private static float shakeAmp = 0.0F;

    private CapVfxClient() {}

    public static void clearAll() {
        BURSTS.clear();
        WALLS.clear();
        PARRIES.clear();
        TRAILS.clear();
        shakeAmp = 0.0F;
        trackedWorld = null;
    }

    private static void syncWorld(ClientLevel level) {
        if (trackedWorld != level) {
            clearAll();
            trackedWorld = level;
        }
    }

    private static void triggerShake(long now, float amp, double dur) {
        if (amp >= shakeAmp || now - shakeStart >= shakeDuration) {
            shakeStart = now;
            shakeAmp = amp;
            shakeDuration = dur;
        }
    }

    public static void receive(CapVfxPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null) return;
        long now = trackedWorld.getGameTime();
        boolean isLocal = mc.player != null && mc.player.getUUID().equals(pkt.owner);

        switch (pkt.type) {
            case RESONANCE, OVERLOAD -> { addBurst(new Burst(pkt.owner,pkt.entityId,pkt.type,pkt.a,pkt.b,pkt.param,now,pkt.type==RESONANCE?16:11)); }
            case CLEAR_OWNER -> {
                WALLS.removeIf(w -> w.owner.equals(pkt.owner));
                PARRIES.remove(pkt.owner);
                return;
            }
            case WALL_STOP -> {
                WALLS.removeIf(w -> w.owner.equals(pkt.owner));
                return;
            }
            case WALL_START -> {
                WALLS.removeIf(w -> w.owner.equals(pkt.owner));
                double r = pkt.b.x > 0.5D ? pkt.b.x : 6.0D;
                int dur = pkt.b.y > 5.0D ? (int) pkt.b.y : 40;
                WALLS.add(new ActiveWall(pkt.owner, pkt.a, r, now, dur));
                if (isLocal) triggerShake(now, 0.42F, 6.0D);
                return;
            }
            case PARRY_START -> {
                int dur = pkt.param > 2.0F ? (int) pkt.param : 24;
                PARRIES.put(pkt.owner, new ActiveParry(pkt.owner, pkt.entityId, now, dur));
                return;
            }
            case PARRY_END -> {
                PARRIES.remove(pkt.owner);
                return;
            }
            case PARRY_COUNTER -> {
                PARRIES.remove(pkt.owner);
                addBurst(new Burst(pkt.owner, pkt.entityId, PARRY_COUNTER, pkt.a, pkt.b, pkt.param, now, 15));
                if (isLocal || (mc.player != null && mc.player.position().distanceToSqr(pkt.a) < 64.0D)) {
                    triggerShake(now, 0.65F, 7.0D);
                }
            }
            case TRANSFORM_ON -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, TRANSFORM_ON, pkt.a, pkt.b, pkt.param, now, 22));
                if (isLocal) triggerShake(now, 0.45F, 6.0D);
            }
            case TRANSFORM_OFF -> {
                WALLS.removeIf(w -> w.owner.equals(pkt.owner));
                PARRIES.remove(pkt.owner);
                addBurst(new Burst(pkt.owner, pkt.entityId, TRANSFORM_OFF, pkt.a, pkt.b, pkt.param, now, 14));
            }
            case RUSH -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, RUSH, pkt.a, pkt.b, pkt.param, now, 13));
                if (isLocal) triggerShake(now, 0.50F, 6.0D);
            }
            case RALLY -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, RALLY, pkt.a, pkt.b, pkt.param, now, 26));
                if (isLocal || (mc.player != null && mc.player.position().distanceToSqr(pkt.a) < 100.0D)) {
                    triggerShake(now, 0.52F, 8.0D);
                }
            }
            case RALLY_BUFF -> addBurst(new Burst(pkt.owner, pkt.entityId, RALLY_BUFF, pkt.a, pkt.b, pkt.param, now, 24));
            case WALL_BLOCK -> addBurst(new Burst(pkt.owner, pkt.entityId, WALL_BLOCK, pkt.a, pkt.b, pkt.param, now, 12));
            case SHIELD_HIT -> {
                int dur = pkt.param > 0.5F ? 14 : 11;
                addBurst(new Burst(pkt.owner, pkt.entityId, SHIELD_HIT, pkt.a, pkt.b, pkt.param, now, dur));
                if (mc.player != null && mc.player.position().distanceToSqr(pkt.a) < 81.0D) {
                    triggerShake(now, 0.28F, 4.0D);
                }
            }
            case SHIELD_CATCH -> addBurst(new Burst(pkt.owner, pkt.entityId, SHIELD_CATCH, pkt.a, pkt.b, pkt.param, now, 9));
            default -> {}
        }
    }

    private static void addBurst(Burst b) {
        if (BURSTS.size() >= 192) BURSTS.remove(0);
        BURSTS.add(b);
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload evt) {
        if (evt.getLevel().isClientSide()) clearAll();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut evt) {
        clearAll();
    }

    @SubscribeEvent
    public static void onCameraShake(ViewportEvent.ComputeCameraAngles evt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused() || shakeAmp <= 0.001F) return;
        double age = (mc.level.getGameTime() + evt.getPartialTick()) - shakeStart;
        if (age < 0.0D || age >= shakeDuration) {
            shakeAmp = 0.0F;
            return;
        }
        double env = 1.0D - age / shakeDuration;
        float scale = mc.options.screenEffectScale().get().floatValue();
        evt.setRoll(evt.getRoll() + (float) (shakeAmp * sin(age * 2.6D) * env * scale));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null || mc.isPaused()) return;

        for (ShieldTrail tr : TRAILS.values()) tr.aliveThisTick = false;

        for (Entity e : trackedWorld.entitiesForRendering()) {
            if (!(e instanceof CaptainShieldProjectile) || !e.isAlive()) continue;
            ShieldTrail tr = TRAILS.computeIfAbsent(e.getId(), id -> new ShieldTrail());
            tr.aliveThisTick = true;
            tr.fadeTicks = 0;
            Vec3 pos = e.position().add(0.0D, 0.12D, 0.0D);
            if (tr.pts.isEmpty() || tr.pts.peekLast().distanceToSqr(pos) > 0.0025D) {
                tr.pts.addLast(pos);
                while (tr.pts.size() > 12) tr.pts.removeFirst();
            }
        }

        Iterator<Map.Entry<Integer, ShieldTrail>> it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            ShieldTrail tr = it.next().getValue();
            if (!tr.aliveThisTick) {
                tr.fadeTicks++;
                if (!tr.pts.isEmpty() && tr.fadeTicks % 2 == 0) tr.pts.removeFirst();
                if (tr.fadeTicks > 6 || tr.pts.size() < 2) it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent evt) {
        if (evt.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null || mc.player == null) return;
        if (BURSTS.isEmpty() && WALLS.isEmpty() && PARRIES.isEmpty() && TRAILS.isEmpty()) return;

        float pt = evt.getPartialTick();
        double time = trackedWorld.getGameTime() + pt;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        BURSTS.removeIf(b -> time - b.startTick >= b.duration);
        WALLS.removeIf(w -> time - w.startTick >= w.duration);
        PARRIES.values().removeIf(p -> {
            if (time - p.startTick >= p.duration) return true;
            Entity e = trackedWorld.getEntity(p.entityId);
            return e != null && !e.isAlive();
        });

        CapDraw d = new CapDraw(evt.getPoseStack(), evt.getCamera(), firstPerson);
        try {
            renderShieldTrails(d, pt, time);
            renderWalls(d, mc, time, firstPerson);
            renderParries(d, mc, pt, time, firstPerson);
            renderBursts(d, mc, pt, time, firstPerson);
        } finally {
            d.finish();
        }
    }

    // ---------- 1. 振金飞盾红-白-蓝三色丝带拖尾 ----------
    private static void renderShieldTrails(CapDraw d, float pt, double time) {
        d.local = false;
        List<Vec3> buf = new ArrayList<>(14);
        for (Map.Entry<Integer, ShieldTrail> entry : TRAILS.entrySet()) {
            ShieldTrail tr = entry.getValue();
            if (tr.pts.isEmpty()) continue;
            buf.clear();
            buf.addAll(tr.pts);
            Entity e = trackedWorld.getEntity(entry.getKey());
            if (e != null && e.isAlive()) {
                Vec3 cur = e.getPosition(pt).add(0.0D, 0.12D, 0.0D);
                if (buf.isEmpty() || buf.get(buf.size() - 1).distanceToSqr(cur) > 1e-5) {
                    buf.add(cur);
                }
            }
            if (buf.size() < 2) continue;
            Vec3 head = buf.get(buf.size() - 1);
            if (!d.near(head)) continue;

            double fade = tr.aliveThisTick ? 1.0D : max(0.0D, 1.0D - tr.fadeTicks / 6.0D);
            d.tricolorTrail(buf, 0.92D * fade);
            if (tr.aliveThisTick) {
                // 飞盾旋转外缘气旋微光环
                d.floor(T_RIPPLE, head, 0.0D, 0.56D, time * 0.65D, VIBRANIUM_CYAN, 0.52D);
            }
        }
    }

    // ---------- 2. X 壁垒护盾（六边形振金半球穹顶 + 五角星盾徽底阵 + 交叉流光弧）----------
    private static void renderWalls(CapDraw d, Minecraft mc, double time, boolean firstPerson) {
        for (ActiveWall w : WALLS) {
            if (!d.near(w.center)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(w.owner);

            double age = time - w.startTick;
            double left = w.duration - age;
            double open = min(1.0D, max(0.05D, age / 5.0D));
            double fade = min(1.0D, max(0.0D, left / 7.0D));
            double env = open * fade;
            double r = w.radius * (0.35D + 0.65D * open);
            double pulse = 0.88D + 0.12D * sin(age * 0.42D);

            // 1) 六边形能量半球球壳 + 交叉流光拱弧
            d.energyDome(w.center, r, 1.0D, age * 0.06D, VIBRANIUM_CYAN, VIBRANIUM_ICE, (d.local ? .30D : .65D) * env * pulse);

            // 2) 地面五角星盾徽地阵 + 战术双层底环
            d.floor(T_EMBLEM, w.center, 0.05D, r * 0.58D, age * 0.03D, CAP_BLUE, 0.34D * env);
            d.floor(T_DBL_RING, w.center, 0.07D, r, -age * 0.05D, VIBRANIUM_CYAN, 0.85D * env * pulse);
            d.floor(T_SHOCK, w.center, 0.09D, r * 1.02D, age * 0.08D, WHITE, 0.42D * env);
        }
    }

    // ---------- 3. B 格斗卸力（1.2 秒窗口实时贴身金蓝防反光盾）----------
    private static void renderParries(CapDraw d, Minecraft mc, float pt, double time, boolean firstPerson) {
        for (ActiveParry p : PARRIES.values()) {
            Entity e = trackedWorld.getEntity(p.entityId);
            if (e == null || !e.isAlive()) continue;
            Vec3 pos = e.getPosition(pt);
            if (!d.near(pos)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(p.owner);

            double age = time - p.startTick;
            double left = p.duration - age;
            double env = min(1.0D, age / 3.0D) * min(1.0D, left / 4.0D);
            Vec3 look = e.getViewVector(pt);
            Vec3 horLook = new Vec3(look.x, 0.0D, look.z);
            horLook = horLook.lengthSqr() < 1e-6 ? new Vec3(0.0D, 0.0D, 1.0D) : horLook.normalize();

            // 身前悬浮半透明金蓝五角星防反光盾（第一人称压低透明度不遮挡视野）
            Vec3 shieldCenter = pos.add(0.0D, e.getBbHeight() * 0.58D, 0.0D).add(horLook.scale(0.88D));
            double shieldAlpha = (d.local ? 0.10D : 0.88D) * env;
            double pulse = 1.0D + 0.06D * sin(age * 0.65D);
            d.disk(T_AEGIS, shieldCenter, horLook, 0.82D * pulse, age * 0.08D, RALLY_GOLD, shieldAlpha);
            d.disk(T_RIPPLE, shieldCenter.add(horLook.scale(0.06D)), horLook, 0.94D * pulse,
                    -age * 0.14D, VIBRANIUM_CYAN, shieldAlpha * 0.72D);
            // 脚下防反立姿警示小圈
            d.floor(T_DBL_RING, pos, 0.06D, 1.15D, age * 0.18D, RALLY_GOLD, (d.local ? 0.30D : 0.75D) * env);
        }
    }

    // ---------- 4. 瞬态技能爆发 ----------
    private static void renderBursts(CapDraw d, Minecraft mc, float pt, double time, boolean firstPerson) {
        for (Burst b : BURSTS) {
            Vec3 pos = b.a;
            if (b.entityId >= 0 && (b.type == TRANSFORM_ON || b.type == TRANSFORM_OFF
                    || b.type == RALLY_BUFF || b.type == SHIELD_CATCH)) {
                Entity e = trackedWorld.getEntity(b.entityId);
                if (e != null) pos = e.getPosition(pt);
            }
            if (!d.near(pos)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(b.owner);

            double age = time - b.startTick;
            double t = min(1.0D, max(0.0D, age / b.duration));
            double inv = 1.0D - t;

            switch (b.type) {
                case RESONANCE -> {
                    Vec3 hub=pos.add(0,.10,0);
                    for(int i=0;i<5;i++){
                        double a=i*TAU/5+t*.78;
                        Vec3 v=new Vec3(cos(a),0,sin(a));
                        Vec3 base=hub.add(v.scale(1.15+.32*inv));
                        Vec3 tip=hub.add(v.scale(.77+.18*inv)).add(0,.25+.55*sin(t*PI),0);
                        d.ribbonSegment(base,tip,.10,.018,RALLY_GOLD,.72*inv,.91*inv);
                    }
                    d.floor(T_EMBLEM,hub,.02,1.12,-t*.4,CAP_BLUE,.65*inv);
                }
                case OVERLOAD -> {
                    Vec3 n=b.b.lengthSqr()<.01?UP:b.b.normalize(),right=n.cross(UP);
                    if(right.lengthSqr()<.01)right=new Vec3(1,0,0);else right=right.normalize();
                    Vec3 up=n.cross(right).normalize();
                    double radial=.35+2.4*(1-inv*inv);
                    for(int i=0;i<10;i++){
                        double a=i*TAU/10;
                        Vec3 ray=right.scale(cos(a)).add(up.scale(sin(a)));
                        d.ribbonSegment(pos.add(ray.scale(radial*.49)), pos.add(ray.scale(radial*(i%2==0?1:.75))),.078*inv,.016,RALLY_GOLD,.91*inv,.56*inv);
                    }
                    d.disk(T_EMBLEM,pos,n,.45+1.0*t,t*.30,WHITE,.83*inv);
                    d.disk(T_SHOCK,pos,n,radial,t*.42,CAP_RED,.86*inv);
                }
                case TRANSFORM_ON -> {
                    double easeOut = 1.0D - pow(inv, 3.0D);
                    // 五角星盾徽地阵 + 三色战术环自下而上扫升
                    d.floor(T_EMBLEM, pos, 0.05D, 2.35D * easeOut, age * 0.08D, CAP_BLUE, 0.92D * inv);
                    d.floor(T_SHOCK, pos, 0.07D, 0.5D + 3.2D * easeOut, 0.0D, CAP_RED, 0.75D * inv * inv);
                    int[] cols = {CAP_BLUE, WHITE, CAP_RED};
                    for (int k = 0; k < 3; k++) {
                        double kt = min(1.0D, max(0.0D, (t - k * 0.12D) / 0.72D));
                        if (kt <= 0.0D || kt >= 1.0D) continue;
                        d.floor(T_DBL_RING, pos, kt * 2.15D, 1.08D, age * 0.2D * (k % 2 == 0 ? 1 : -1),
                                cols[k], sin(kt * PI) * 0.90D * (d.local ? 0.32D : 1.0D));
                    }
                    if (d.detail(pos)) {
                        for (int i = 0; i < 12; i++) {
                            double ang = i * (TAU / 12.0D) + age * 0.14D;
                            Vec3 sp = pos.add(cos(ang) * 0.95D, t * (1.7D + (i % 3) * 0.45D), sin(ang) * 0.95D);
                            d.billboard(T_STAR, sp, 0.18D * inv, age * 0.25D + i, cols[i % 3], 0.92D * inv);
                        }
                    }
                }
                case TRANSFORM_OFF -> {
                    double shrink = inv * inv;
                    d.floor(T_EMBLEM, pos, 0.05D, 1.9D * shrink, -age * 0.12D, CAP_BLUE, 0.78D * inv);
                    d.floor(T_DBL_RING, pos, 2.0D * inv, 0.95D * shrink + 0.25D, -age * 0.2D, WHITE, 0.72D * inv);
                }
                case RUSH -> {
                    // V 奔袭擒抱：破风马赫锥气浪 + 三色冲锋流光残影 + 终点冲击环与扬尘
                    Vec3 start = b.a.add(0.0D, 0.95D, 0.0D);
                    Vec3 end = b.b.add(0.0D, 0.95D, 0.0D);
                    Vec3 diff = end.subtract(start);
                    double len = max(0.5D, diff.length());
                    Vec3 dir = diff.normalize();
                    Vec3 wing = dir.cross(UP);
                    wing = wing.lengthSqr() < 1e-6 ? new Vec3(1.0D, 0.0D, 0.0D) : wing.normalize();
                    double expand = 1.0D - pow(inv, 2.4D);

                    // 1) 前端高速破风气浪锥
                    Vec3 coneTip = end.add(dir.scale(0.35D));
                    d.sonicCone(coneTip, dir, min(len * 0.85D, 2.4D), 0.72D + 0.25D * expand, VIBRANIUM_ICE, 0.78D * inv);
                    // 2) 路径红白蓝三色冲锋光带
                    d.ribbonSegment(start, end, 0.12D * inv, 0.20D * inv, WHITE, 0.45D * inv, 0.92D * inv);
                    d.ribbonSegment(start.add(wing.scale(0.36D)), end.add(wing.scale(0.36D)),
                            0.08D * inv, 0.14D * inv, CAP_RED, 0.35D * inv, 0.82D * inv);
                    d.ribbonSegment(start.subtract(wing.scale(0.36D)), end.subtract(wing.scale(0.36D)),
                            0.08D * inv, 0.14D * inv, CAP_BLUE, 0.35D * inv, 0.82D * inv);
                    // 3) 终点盾撞冲击波环 + 扬尘
                    d.disk(T_SHOCK, end, dir, 0.45D + 1.55D * expand, age * 0.2D, VIBRANIUM_CYAN, 0.88D * inv);
                    d.floor(T_SHOCK, b.b, 0.08D, 0.55D + 2.15D * expand, 0.0D, WHITE, 0.72D * inv);
                    if (d.detail(b.b)) {
                        for (int i = 0; i < 6; i++) {
                            double ang = i * (TAU / 6.0D) + b.startTick;
                            Vec3 dp = b.b.add(cos(ang) * (0.4D + 1.25D * expand), 0.25D + 0.35D * t, sin(ang) * (0.4D + 1.25D * expand));
                            d.billboard(T_DUST, dp, 0.35D + 0.45D * t, age * 0.12D + i, DUST_TINT, 0.46D * inv);
                        }
                    }
                }
                case PARRY_COUNTER -> {
                    // B 格斗卸力反制成功：金色径向振金震荡波 + 十字星芒 + 动能电弧
                    Vec3 c = b.a.add(0.0D, 1.05D, 0.0D);
                    double expand = 1.0D - pow(inv, 2.5D);
                    Vec3 toward = b.b.subtract(b.a);
                    Vec3 normal = toward.lengthSqr() > 1e-4 ? toward.normalize() : UP;

                    d.disk(T_SHOCK, c.add(normal.scale(0.45D)), normal, 0.55D + 2.45D * expand, age * 0.2D, RALLY_GOLD, 0.95D * inv);
                    d.floor(T_RIPPLE, b.a, 0.08D, 0.65D + 3.1D * expand, age * 0.15D, VIBRANIUM_CYAN, 0.86D * inv);
                    d.billboard(T_FLARE, c.add(normal.scale(0.4D)), 1.45D * inv, age * 0.5D, RALLY_WARM, 0.96D * inv);
                    d.billboard(T_ARC, c.add(normal.scale(0.35D)), 0.75D + 1.15D * expand, -age * 0.3D, VIBRANIUM_ICE, 0.88D * inv);
                    if (toward.lengthSqr() > 0.1D && d.detail(c)) {
                        Vec3 tgtMid = b.b.add(0.0D, 1.0D, 0.0D);
                        d.kineticArc(c, tgtMid, 0.22D, 0.032D, RALLY_GOLD, 0.92D * inv, age * 1.4D);
                        d.kineticArc(c, tgtMid, 0.18D, 0.022D, WHITE, 0.85D * inv, age * 1.4D + 2.1D);
                    }
                }
                case RALLY -> {
                    // R 集结号令：0->9 格双层金色冲击波环 + 五角星盾徽地阵 + 战意光柱
                    double radius = b.param > 1.0F ? b.param : 9.0D;
                    double expand = 1.0D - pow(inv, 2.8D);
                    double earlyFade = min(1.0D, inv * 1.35D);

                    d.floor(T_SHOCK, pos, 0.08D, 0.6D + radius * expand, age * 0.06D, RALLY_GOLD, 0.92D * inv);
                    d.floor(T_RIPPLE, pos, 0.10D, 0.4D + radius * 0.76D * expand, -age * 0.08D, CAP_BLUE, 0.82D * inv);
                    d.floor(T_EMBLEM, pos, 0.05D, 3.2D * min(1.0D, age / 6.0D), age * 0.05D, RALLY_GOLD, 0.76D * earlyFade);

                    // 中心战吼光柱 + 环周 6 道升腾战意光柱
                    d.pillar(pos, (d.local?.25D:.65D) * (0.6D + 0.4D * expand), 4.8D * (0.4D + 0.6D * expand), RALLY_WARM, 0.58D * inv);
                    if (d.detail(pos)) {
                        for (int i = 0; i < 6; i++) {
                            double ang = i * (TAU / 6.0D) + age * 0.04D;
                            Vec3 pBase = pos.add(cos(ang) * (radius * 0.48D * expand + 1.0D), 0.0D,
                                    sin(ang) * (radius * 0.48D * expand + 1.0D));
                            d.pillar(pBase, 0.34D, 2.8D * inv + 0.8D, i % 2 == 0 ? RALLY_GOLD : CAP_BLUE, 0.48D * inv);
                        }
                    }
                }
                case RALLY_BUFF -> {
                    // 队友战意增益：上升金色双环 + 璀璨五角星光粒（替代原版村民绿星）
                    double yRing = t * 2.1D;
                    d.floor(T_DBL_RING, pos, yRing, 0.85D, age * 0.22D, RALLY_GOLD, sin(t * PI) * 0.88D);
                    d.pillar(pos, 0.52D, 2.2D, RALLY_WARM, sin(t * PI) * 0.30D);
                    if (d.detail(pos)) {
                        for (int i = 0; i < 6; i++) {
                            double ang = i * (TAU / 6.0D) + age * 0.16D;
                            double r = 0.55D + (i % 2) * 0.2D;
                            double py = ((t + i * 0.17D) % 1.0D) * 2.2D;
                            d.billboard(T_STAR, pos.add(cos(ang) * r, py, sin(ang) * r),
                                    0.19D * inv, age * 0.25D + i, i % 2 == 0 ? RALLY_GOLD : RALLY_WARM, 0.92D * inv);
                        }
                    }
                }
                case WALL_BLOCK -> {
                    // 壁垒挡下弹幕：在半球表面切平面炸开亮白冰蓝振金涟漪环 + 火星
                    double expand = 1.0D - pow(inv, 2.4D);
                    Vec3 dir = b.a.subtract(b.b);
                    Vec3 normal = dir.lengthSqr() > 0.04D ? dir.normalize() : UP;
                    Vec3 hitOnShell = dir.lengthSqr() > 0.04D
                            ? b.b.add(normal.scale(min(6.05D, max(1.2D, dir.length())))).add(0.0D, 1.0D, 0.0D)
                            : b.a.add(0.0D, 1.0D, 0.0D);

                    d.disk(T_RIPPLE, hitOnShell, normal, 0.35D + 1.75D * expand, age * 0.25D, VIBRANIUM_ICE, 0.95D * inv);
                    d.disk(T_SHOCK, hitOnShell, normal, 0.25D + 1.25D * expand, -age * 0.2D, VIBRANIUM_CYAN, 0.78D * inv);
                    d.billboard(T_FLARE, hitOnShell, 0.92D * inv, age * 0.6D, WHITE, 0.94D * inv);
                }
                case SHIELD_HIT -> {
                    // 振金飞盾命中：双层振金声波扩散环 + 金属星芒；链式弹跳额外渲染上一目标到本目标的折线光轨
                    double expand = 1.0D - pow(inv, 2.4D);
                    boolean bounce = b.param > 0.5F;
                    Vec3 hit = b.a.add(0.0D, 0.25D, 0.0D);

                    d.billboard(T_RIPPLE, hit, 0.35D + 1.45D * expand, age * 0.2D,
                            bounce ? VIBRANIUM_CYAN : CAP_BLUE, 0.94D * inv);
                    d.billboard(T_FLARE, hit, 0.95D * inv, age * 0.65D, WHITE, 0.95D * inv);
                    d.billboard(T_ARC, hit, 0.45D + 0.75D * expand, -age * 0.35D, VIBRANIUM_ICE, 0.80D * inv);

                    // C 链式弹跳折线光轨（从上一跳点到本次命中点）
                    if (bounce && b.b.distanceToSqr(b.a) > 0.25D) {
                        Vec3 from = b.b.add(0.0D, 0.25D, 0.0D);
                        d.ribbonSegment(from, hit, 0.055D * inv, 0.075D * inv, VIBRANIUM_CYAN, 0.82D * inv, 0.92D * inv);
                        d.ribbonSegment(from, hit, 0.025D * inv, 0.035D * inv, WHITE, 0.95D * inv, 0.98D * inv);
                        d.kineticArc(from, hit, 0.16D, 0.020D * inv, VIBRANIUM_ICE, 0.85D * inv, age * 1.2D);
                    }
                    if (d.detail(hit)) {
                        for (int i = 0; i < 5; i++) {
                            double ang = i * (TAU / 5.0D) + b.startTick;
                            Vec3 sp = hit.add(cos(ang) * 1.15D * expand, ((i % 3) - 1) * 0.45D * expand, sin(ang) * 1.15D * expand);
                            d.billboard(T_SPARK, sp, 0.26D * inv, ang, i % 2 == 0 ? WHITE : RALLY_GOLD, 0.90D * inv);
                        }
                    }
                }
                case SHIELD_CATCH -> {
                    double expand = 1.0D - pow(inv, 2.2D);
                    Vec3 c = pos.add(0.0D, 1.15D, 0.0D);
                    d.billboard(T_RIPPLE, c, 0.28D + 0.85D * expand, age * 0.35D, VIBRANIUM_CYAN, 0.85D * inv);
                    d.billboard(T_GLOW, c, 0.55D * inv, 0.0D, WHITE, 0.78D * inv);
                }
                default -> {}
            }
        }
    }
}
