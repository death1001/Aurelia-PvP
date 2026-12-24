package pvp.ironman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.IronManMod;
import pvp.ironman.entity.MicroMissile;
import pvp.ironman.entity.RepulsorBolt;
import pvp.ironman.network.IronManVfxPacket;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.lang.Math.*;
import static pvp.ironman.client.IronManDraw.*;
import static pvp.ironman.network.IronManVfxPacket.*;

/**
 * 钢铁侠客户端特效总控：
 *  - 接收 IronManVfxPacket，管理瞬态爆发、旋转激光、双脚喷气尾焰与镜头微震；
 *  - 自动跟踪视野内 RepulsorBolt / MicroMissile 维护客户端丝带轨迹（含命中后残影淡出）；
 *  - 在 RenderLevelStageEvent.Stage.AFTER_PARTICLES 中 60/144Hz 插值合批绘制。
 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID, value = Dist.CLIENT)
public final class IronManVfxClient {

    private record Burst(UUID owner, int entityId, byte type, Vec3 a, Vec3 b, float param, long startTick, int duration) {}

    private static final class ActiveSpin {
        final UUID owner;
        final int entityId;
        final Vec3 fixedCenter;
        final double radius;
        final long startTick;
        final int duration;

        ActiveSpin(UUID owner, int entityId, Vec3 fixedCenter, double radius, long startTick, int duration) {
            this.owner = owner;
            this.entityId = entityId;
            this.fixedCenter = fixedCenter;
            this.radius = radius;
            this.startTick = startTick;
            this.duration = duration;
        }
    }

    private static final class ActiveJetpack {
        final UUID owner;
        final int entityId;
        boolean ascending;
        long lastUpdateTick;

        ActiveJetpack(UUID owner, int entityId, boolean ascending, long now) {
            this.owner = owner;
            this.entityId = entityId;
            this.ascending = ascending;
            this.lastUpdateTick = now;
        }
    }

    private static final class Trail {
        final boolean missile;
        final ArrayDeque<Vec3> pts = new ArrayDeque<>(16);
        int fadeTicks = 0;
        boolean aliveThisTick = true;

        Trail(boolean missile) {
            this.missile = missile;
        }
    }

    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final List<ActiveSpin> SPINS = new ArrayList<>();
    private static final Map<UUID, ActiveJetpack> JETPACKS = new HashMap<>();
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();

    private static ClientLevel trackedWorld;
    private static double shakeStart = -1000.0D;
    private static double shakeDuration = 6.0D;
    private static float shakeAmp = 0.0F;

    private IronManVfxClient() {}

    public static void clearAll() {
        BURSTS.clear();
        SPINS.clear();
        JETPACKS.clear();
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

    public static void receive(IronManVfxPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null) return;
        long now = trackedWorld.getGameTime();
        boolean isLocal = mc.player != null && mc.player.getUUID().equals(pkt.owner);

        switch (pkt.type) {
            case CLEAR_OWNER -> {
                SPINS.removeIf(s -> s.owner.equals(pkt.owner));
                JETPACKS.remove(pkt.owner);
                return;
            }
            case SPIN_STOP -> {
                SPINS.removeIf(s -> s.owner.equals(pkt.owner));
                return;
            }
            case SPIN_START -> {
                SPINS.removeIf(s -> s.owner.equals(pkt.owner) && s.entityId == pkt.entityId);
                double radius = pkt.b.x > 0.5D ? pkt.b.x : 10.0D;
                int dur = pkt.b.y > 5.0D ? (int) pkt.b.y : 100;
                SPINS.add(new ActiveSpin(pkt.owner, pkt.entityId, pkt.a, radius, now, dur));
                if (isLocal) triggerShake(now, 0.55F, 8.0D);
                return;
            }
            case JETPACK_STATE -> {
                if (pkt.param <= 0.1F) {
                    JETPACKS.remove(pkt.owner);
                } else {
                    boolean asc = pkt.param >= 1.5F;
                    ActiveJetpack jp = JETPACKS.get(pkt.owner);
                    if (jp == null) {
                        JETPACKS.put(pkt.owner, new ActiveJetpack(pkt.owner, pkt.entityId, asc, now));
                    } else {
                        jp.ascending = asc;
                        jp.lastUpdateTick = now;
                    }
                    // 起飞瞬间爆发气浪环
                    if (pkt.b.y > 0.5D) {
                        addBurst(new Burst(pkt.owner, pkt.entityId, JETPACK_STATE, pkt.a, pkt.b, pkt.param, now, 12));
                        if (isLocal) triggerShake(now, 0.42F, 6.0D);
                    }
                }
                return;
            }
            case TRANSFORM_ON -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, TRANSFORM_ON, pkt.a, pkt.b, pkt.param, now, 22));
                if (isLocal) triggerShake(now, 0.48F, 7.0D);
            }
            case TRANSFORM_OFF -> {
                SPINS.removeIf(s -> s.owner.equals(pkt.owner));
                JETPACKS.remove(pkt.owner);
                addBurst(new Burst(pkt.owner, pkt.entityId, TRANSFORM_OFF, pkt.a, pkt.b, pkt.param, now, 14));
            }
            case PALM_SHOT -> {
                int dur = pkt.param > 0.5F ? 6 : 9;
                addBurst(new Burst(pkt.owner, pkt.entityId, PALM_SHOT, pkt.a, pkt.b, pkt.param, now, dur));
                if (isLocal) triggerShake(now, pkt.param > 0.5F ? 0.16F : 0.34F, 4.0D);
            }
            case LASER_HIT -> addBurst(new Burst(pkt.owner, pkt.entityId, LASER_HIT, pkt.a, pkt.b, pkt.param, now, 10));
            case MISSILE_SALVO -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, MISSILE_SALVO, pkt.a, pkt.b, pkt.param, now, 12));
                if (isLocal) triggerShake(now, 0.62F, 8.0D);
            }
            case MISSILE_IMPACT -> {
                addBurst(new Burst(pkt.owner, pkt.entityId, MISSILE_IMPACT, pkt.a, pkt.b, pkt.param, now, 14));
                if (mc.player != null && mc.player.position().distanceToSqr(pkt.a) < 144.0D) {
                    triggerShake(now, 0.38F, 5.0D);
                }
            }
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
        evt.setRoll(evt.getRoll() + (float) (shakeAmp * sin(age * 2.7D) * env * scale));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null || mc.isPaused()) return;
        long now = trackedWorld.getGameTime();

        // 清理超时喷气状态（保底防丢包）
        JETPACKS.values().removeIf(jp -> {
            if (now - jp.lastUpdateTick > 110L) return true;
            Entity e = trackedWorld.getEntity(jp.entityId);
            return e != null && !e.isAlive();
        });

        // 更新视野内激光与导弹的客户端丝带轨迹
        for (Trail tr : TRAILS.values()) tr.aliveThisTick = false;

        for (Entity e : trackedWorld.entitiesForRendering()) {
            boolean isBolt = e instanceof RepulsorBolt;
            boolean isMissile = e instanceof MicroMissile;
            if (!isBolt && !isMissile) continue;
            if (!e.isAlive()) continue;
            Trail tr = TRAILS.computeIfAbsent(e.getId(), id -> new Trail(isMissile));
            tr.aliveThisTick = true;
            tr.fadeTicks = 0;
            Vec3 pos = e.position();
            int maxLen = isMissile ? 14 : 7;
            if (tr.pts.isEmpty() || tr.pts.peekLast().distanceToSqr(pos) > 0.0025D) {
                tr.pts.addLast(pos);
                while (tr.pts.size() > maxLen) tr.pts.removeFirst();
            }
        }

        // 已销毁弹体保留短瞬残影淡出，避免光轨生硬截断
        Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            Trail tr = it.next().getValue();
            if (!tr.aliveThisTick) {
                tr.fadeTicks++;
                if (!tr.pts.isEmpty() && tr.fadeTicks % 2 == 0) tr.pts.removeFirst();
                int maxFade = tr.missile ? 7 : 4;
                if (tr.fadeTicks > maxFade || tr.pts.size() < 2) it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent evt) {
        if (evt.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (trackedWorld == null || mc.player == null) return;
        if (BURSTS.isEmpty() && SPINS.isEmpty() && JETPACKS.isEmpty() && TRAILS.isEmpty()) return;

        float pt = evt.getPartialTick();
        double time = trackedWorld.getGameTime() + pt;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        BURSTS.removeIf(b -> time - b.startTick >= b.duration);
        SPINS.removeIf(s -> {
            if (time - s.startTick >= s.duration) return true;
            if (s.entityId >= 0) {
                Entity e = trackedWorld.getEntity(s.entityId);
                return e != null && !e.isAlive();
            }
            return false;
        });

        IronManDraw d = new IronManDraw(evt.getPoseStack(), evt.getCamera(), firstPerson);
        try {
            renderTrails(d, pt, time);
            renderJetpacks(d, mc, pt, time, firstPerson);
            renderSpins(d, mc, pt, time, firstPerson);
            renderBursts(d, mc, pt, time, firstPerson);
        } finally {
            d.finish();
        }
    }

    // ---------- 1. 投射物连续丝带拖尾（脉冲激光 & 微型导弹）----------
    private static void renderTrails(IronManDraw d, float pt, double time) {
        d.local = false;
        List<Vec3> buf = new ArrayList<>(16);
        for (Map.Entry<Integer, Trail> entry : TRAILS.entrySet()) {
            Trail tr = entry.getValue();
            if (tr.pts.isEmpty()) continue;
            buf.clear();
            buf.addAll(tr.pts);
            Entity e = trackedWorld.getEntity(entry.getKey());
            if (e != null && e.isAlive()) {
                Vec3 cur = e.getPosition(pt);
                if (buf.isEmpty() || buf.get(buf.size() - 1).distanceToSqr(cur) > 1e-5) {
                    buf.add(cur);
                }
            }
            if (buf.size() < 2) continue;
            Vec3 head = buf.get(buf.size() - 1);
            if (!d.near(head)) continue;

            if (tr.missile) {
                double fade = tr.aliveThisTick ? 1.0D : max(0.0D, 1.0D - tr.fadeTicks / 7.0D);
                // 导弹白烟曲线丝带 + 暖橙推进芯
                d.ribbonTrail(buf, 0.068D, FIRE_CORE, SMOKE_TINT, 0.72D * fade);
                if (tr.aliveThisTick && e != null) {
                    Vec3 vel = e.getDeltaMovement();
                    Vec3 back = vel.lengthSqr() > 1e-6 ? vel.normalize().scale(-1.0D) : new Vec3(0.0D, 0.0D, -1.0D);
                    double pulse = 0.85D + 0.15D * sin(time * 1.9D + entry.getKey());
                    d.thrusterPlume(head.add(back.scale(0.18D)), back, 0.62D * pulse, 0.12D,
                            FIRE_CORE, FIRE_ORANGE, 0.92D);
                    d.billboard(T_GLOW, head.add(back.scale(0.22D)), 0.24D * pulse, 0.0D, FIRE_ORANGE, 0.65D);
                    // 尾烟云朵点缀（沿轨迹挑 2~3 个节点）
                    if (d.detail(head)) {
                        int step = max(2, buf.size() / 3);
                        for (int i = 0; i < buf.size() - 1; i += step) {
                            double frac = (double) i / buf.size();
                            d.billboard(T_SMOKE, buf.get(i), 0.14D + (1.0D - frac) * 0.24D,
                                    time * 0.15D + i, SMOKE_TINT, 0.32D * frac * fade);
                        }
                    }
                }
            } else {
                double fade = tr.aliveThisTick ? 1.0D : max(0.0D, 1.0D - tr.fadeTicks / 4.0D);
                // 蓝色脉冲激光高能丝带（纯白芯 + 青蓝光晕）
                d.ribbonTrail(buf, 0.072D, WHITE, ARC_CYAN, 0.95D * fade);
                if (tr.aliveThisTick) {
                    d.billboard(T_GLOW, head, 0.34D, 0.0D, ARC_CYAN, 0.85D);
                    d.billboard(T_FLARE, head, 0.26D, time * 0.8D, WHITE, 0.75D);
                }
            }
        }
    }

    // ---------- 2. 喷气飞行双脚电弧推进尾焰 ----------
    private static void renderJetpacks(IronManDraw d, Minecraft mc, float pt, double time, boolean firstPerson) {
        for (ActiveJetpack jp : JETPACKS.values()) {
            Entity e = trackedWorld.getEntity(jp.entityId);
            if (!(e instanceof LivingEntity living) || !living.isAlive()) continue;
            Vec3 base = living.getPosition(pt);
            if (!d.near(base)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(jp.owner);

            float bodyYaw = Mth.lerp(pt, living.yBodyRotO, living.yBodyRot) * ((float) PI / 180.0F);
            Vec3 rightFoot = new Vec3(cos(bodyYaw), 0.0D, sin(bodyYaw)).scale(0.18D);
            Vec3 backTilt = new Vec3(sin(bodyYaw), 0.0D, -cos(bodyYaw)).scale(0.16D);
            Vec3 thrustDir = new Vec3(0.0D, -1.0D, 0.0D).add(backTilt).normalize();

            double flicker = 0.88D + 0.12D * sin(time * 2.4D);
            double len = (jp.ascending ? 1.48D : 0.86D) * flicker;
            double rad = jp.ascending ? 0.20D : 0.14D;
            int coreRgb = jp.ascending ? ARC_CORE : FIRE_CORE;
            int outerRgb = jp.ascending ? ARC_CYAN : GOLD;

            for (int side : new int[]{-1, 1}) {
                Vec3 nozzle = base.add(rightFoot.scale(side)).add(0.0D, 0.14D, 0.0D);
                d.thrusterPlume(nozzle, thrustDir, len, rad, coreRgb, outerRgb, 0.92D);
                d.billboard(T_GLOW, nozzle, jp.ascending ? 0.34D : 0.24D, 0.0D, outerRgb, 0.78D);
            }
            // 脚下电弧反冲小光环（上升时高频脉冲）
            double ringPhase = (time * (jp.ascending ? 0.24D : 0.14D)) % 1.0D;
            double ringAlpha = (1.0D - ringPhase) * (jp.ascending ? 0.58D : 0.34D) * (d.local ? 0.28D : 1.0D);
            d.floor(T_SHOCK, base, 0.05D - ringPhase * 0.45D, 0.38D + ringPhase * 0.75D,
                    time * 0.2D, outerRgb, ringAlpha);
        }
    }

    // ---------- 3. B 旋转激光（双层 3D 绯红圆柱光束 + 42° 扫射残影 + 10 格科技雷达地环）----------
    private static void renderSpins(IronManDraw d, Minecraft mc, float pt, double time, boolean firstPerson) {
        for (ActiveSpin sp : SPINS) {
            Vec3 center = sp.fixedCenter;
            if (sp.entityId >= 0) {
                Entity e = trackedWorld.getEntity(sp.entityId);
                if (e != null) center = e.getPosition(pt);
            }
            if (!d.near(center)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(sp.owner);

            double age = time - sp.startTick;
            double left = sp.duration - age;
            double open = min(1.0D, max(0.05D, age / 6.0D));
            double fade = min(1.0D, max(0.0D, left / 8.0D));
            double env = open * fade;
            double reach = sp.radius * open;
            double beamY = 1.05D;
            Vec3 hub = center.add(0.0D, beamY, 0.0D);
            double baseAng = (age * 0.42D) % TAU;

            // 1) 10 格旋转科技雷达预警地环 + 内部细红扫描环
            double pulse = 0.76D + 0.24D * sin(age * 0.45D);
            d.floor(T_RADAR, center, 0.06D, sp.radius * open, -age * 0.05D, LASER_RED, 0.82D * env * pulse);
            d.floor(T_DBL_RING, center, 0.04D, sp.radius * open * 0.99D, age * 0.08D, LASER_GLOW, 0.35D * env);

            // 2) 中心发射器旋转能量环（第一人称减淡防挡准星）
            double hubAlpha = (d.local ? 0.25D : 0.85D) * env;
            d.floor(T_DBL_RING, center, beamY, 0.95D * open, age * 0.35D, LASER_RED, hubAlpha);
            d.billboard(T_GLOW, hub, 0.85D * open, 0.0D, LASER_RED, hubAlpha * 0.75D);

            // 3) 两道对向高速旋转 3D 激光束 + 扫射扇面残影 + 末端切割火花
            for (int arm = 0; arm < 2; arm++) {
                double ang = baseAng + arm * PI;
                Vec3 dir = new Vec3(cos(ang), 0.0D, sin(ang));
                Vec3 start = hub.add(dir.scale(0.55D));
                Vec3 tip = hub.add(dir.scale(reach));

                // 三层 3D 圆柱光束：外晕 + 绯红主体 + 炽白高光芯
                d.beamCylinder(start, tip, 0.27D * open, LASER_GLOW, 0.34D * env);
                d.beamCylinder(start, tip, 0.15D * open, LASER_RED, 0.88D * env);
                d.beamCylinder(start, tip, 0.06D * open, LASER_CORE, 0.96D * env);

                // 高速扫射扇形残影（42° 渐变光扇）
                d.sweepFan(center, beamY, 0.6D, reach, ang, Math.toRadians(42.0D), LASER_RED, 0.46D * env);

                // 光束末端炽热闪光与飞溅火星
                d.billboard(T_FLARE, tip, 0.95D * env, age * 0.9D + arm, LASER_CORE, 0.92D * env);
                d.billboard(T_GLOW, tip, 1.35D * env, 0.0D, LASER_RED, 0.68D * env);
                if (d.detail(tip)) {
                    Vec3 tangent = new Vec3(-sin(ang), 0.0D, cos(ang));
                    for (int k = 0; k < 3; k++) {
                        double phase = (age * 0.35D + k * 0.33D + arm * 0.5D) % 1.0D;
                        Vec3 spPos = tip.add(tangent.scale(-phase * 1.4D))
                                .add(dir.scale((k - 1) * 0.25D * phase))
                                .add(0.0D, sin(phase * PI) * 0.55D - 0.15D, 0.0D);
                        d.billboard(T_SPARK, spPos, 0.28D * (1.0D - phase), ang,
                                k == 0 ? WHITE : GOLD, 0.85D * (1.0D - phase) * env);
                    }
                }
            }
        }
    }

    // ---------- 4. 瞬态技能爆发（变身 / 枪口闪光 / 激光命中 / 导弹齐射与爆炸 / 起飞气浪）----------
    private static void renderBursts(IronManDraw d, Minecraft mc, float pt, double time, boolean firstPerson) {
        for (Burst b : BURSTS) {
            Vec3 pos = b.a;
            if (b.entityId >= 0 && (b.type == TRANSFORM_ON || b.type == TRANSFORM_OFF)) {
                Entity e = trackedWorld.getEntity(b.entityId);
                if (e != null) pos = e.getPosition(pt);
            }
            if (!d.near(pos)) continue;
            d.local = firstPerson && mc.player != null && mc.player.getUUID().equals(b.owner);

            double age = time - b.startTick;
            double t = min(1.0D, max(0.0D, age / b.duration));
            double inv = 1.0D - t;

            switch (b.type) {
                case TRANSFORM_ON -> {
                    double easeOut = 1.0D - pow(inv, 3.0D);
                    // 脚底展开的方舟反应堆科技地阵
                    d.floor(T_REACTOR, pos, 0.05D, 2.35D * easeOut, age * 0.09D, ARC_CYAN, 0.92D * inv);
                    d.floor(T_SHOCK, pos, 0.07D, 0.6D + 3.2D * easeOut, 0.0D, GOLD, 0.72D * inv * inv);
                    // 3 层六边形纳米扫描光环自下而上扫过全身
                    for (int k = 0; k < 3; k++) {
                        double kt = min(1.0D, max(0.0D, (t - k * 0.12D) / 0.72D));
                        if (kt <= 0.0D || kt >= 1.0D) continue;
                        double y = kt * 2.15D;
                        double rad = 1.05D - 0.15D * sin(kt * PI);
                        int col = k == 1 ? GOLD : ARC_CYAN;
                        d.floor(T_HEX_RING, pos, y, rad, age * 0.18D * (k % 2 == 0 ? 1 : -1),
                                col, sin(kt * PI) * 0.92D * (d.local ? 0.35D : 1.0D));
                    }
                    // 上升纳米光斑
                    if (d.detail(pos)) {
                        for (int i = 0; i < 14; i++) {
                            double ang = i * 2.399D + age * 0.14D;
                            double r = 0.75D + (i % 4) * 0.22D;
                            Vec3 p = pos.add(cos(ang) * r, t * (1.8D + (i % 3) * 0.5D), sin(ang) * r);
                            d.billboard(i % 3 == 0 ? T_HEX : T_DOT, p, 0.16D * inv, age * 0.3D + i,
                                    i % 2 == 0 ? ARC_CYAN : GOLD, 0.88D * inv);
                        }
                    }
                }
                case TRANSFORM_OFF -> {
                    double shrink = inv * inv;
                    d.floor(T_REACTOR, pos, 0.05D, 1.9D * shrink, -age * 0.14D, ARC_DEEP, 0.78D * inv);
                    d.floor(T_HEX_RING, pos, 2.0D * inv, 1.0D * shrink + 0.25D, -age * 0.2D, ARC_CYAN, 0.75D * inv);
                }
                case JETPACK_STATE -> {
                    // 起飞瞬间水平气浪环 + 脚下爆闪
                    double expand = 1.0D - pow(inv, 2.5D);
                    d.floor(T_SHOCK, pos, 0.08D, 0.45D + 2.45D * expand, age * 0.12D, ARC_CYAN, 0.90D * inv);
                    d.floor(T_DBL_RING, pos, 0.12D, 0.35D + 1.55D * expand, -age * 0.2D, GOLD, 0.75D * inv);
                    d.billboard(T_GLOW, pos.add(0.0D, 0.25D, 0.0D), 1.1D * inv, 0.0D, ARC_CORE, 0.85D * inv);
                }
                case PALM_SHOT -> {
                    boolean rapid = b.param > 0.5F;
                    double scale = rapid ? 0.58D : 1.0D;
                    Vec3 dir = b.b.lengthSqr() > 1e-6 ? b.b.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
                    Vec3 muzzle = pos.add(dir.scale(0.18D));
                    // 垂直于发射方向的双层出膛加速环
                    d.disk(T_DBL_RING, muzzle.add(dir.scale(0.35D * t)), dir,
                            (0.28D + 0.62D * t) * scale, age * 0.5D, ARC_CYAN, 0.88D * inv);
                    // 枪口十字星芒 + 电弧核
                    d.billboard(T_FLARE, muzzle, (0.72D * inv + 0.18D) * scale, age * 0.6D, WHITE, 0.95D * inv);
                    d.billboard(T_GLOW, muzzle, 0.95D * scale * inv, 0.0D, ARC_CYAN, 0.72D * inv);
                }
                case LASER_HIT -> {
                    double expand = 1.0D - pow(inv, 2.2D);
                    d.billboard(T_ARC, pos, 0.42D + 0.88D * expand, age * 0.35D, ARC_CORE, 0.95D * inv);
                    d.billboard(T_SHOCK, pos, 0.25D + 1.15D * expand, 0.0D, ARC_CYAN, 0.85D * inv);
                    d.billboard(T_FLARE, pos, 0.75D * inv, -age * 0.5D, WHITE, 0.92D * inv);
                    if (d.detail(pos)) {
                        for (int i = 0; i < 3; i++) {
                            double a1 = i * 2.1D + b.startTick * 0.7D;
                            Vec3 end = pos.add(cos(a1) * 0.85D * expand, (i - 1) * 0.45D * expand, sin(a1) * 0.85D * expand);
                            d.lightningArc(pos, end, 0.16D, 0.018D, i == 0 ? WHITE : ARC_CYAN, 0.88D * inv, age + i);
                        }
                    }
                }
                case MISSILE_SALVO -> {
                    Vec3 look = b.b.lengthSqr() > 1e-6 ? b.b.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
                    Vec3 side = look.cross(UP);
                    side = side.lengthSqr() < 1e-6 ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
                    double expand = 1.0D - pow(inv, 2.0D);
                    for (int s : new int[]{-1, 1}) {
                        Vec3 pod = pos.add(side.scale(s * 0.52D)).add(0.0D, 0.18D, 0.0D);
                        d.billboard(T_FLARE, pod, 0.78D * inv, age * 0.4D * s, FIRE_CORE, 0.90D * inv);
                        d.billboard(T_SMOKE, pod.add(look.scale(-0.35D * expand)), 0.45D + 0.75D * expand,
                                age * 0.15D * s, SMOKE_TINT, 0.55D * inv);
                    }
                    d.disk(T_SHOCK, pos.add(look.scale(0.35D)), look, 0.55D + 1.55D * expand, 0.0D, GOLD, 0.65D * inv);
                }
                case MISSILE_IMPACT -> {
                    double expand = 1.0D - pow(inv, 2.6D);
                    // 白热核 -> 橙红等离子爆炸球
                    d.billboard(T_BLAST, pos, 0.45D + 1.45D * expand, age * 0.25D, FIRE_ORANGE, 0.92D * inv);
                    d.billboard(T_GLOW, pos, 0.85D * inv, 0.0D, FIRE_CORE, 0.95D * inv * inv);
                    // 双倾斜冲击波环
                    Vec3 tilt1 = new Vec3(0.35D, 1.0D, -0.25D).normalize();
                    Vec3 tilt2 = new Vec3(-0.4D, 0.85D, 0.45D).normalize();
                    d.disk(T_SHOCK, pos, tilt1, 0.35D + 2.35D * expand, age * 0.2D, GOLD, 0.88D * inv);
                    d.disk(T_SHOCK, pos, tilt2, 0.25D + 1.85D * expand, -age * 0.25D, FIRE_ORANGE, 0.68D * inv);
                    // 辐射飞溅火星 + 残烟
                    if (d.detail(pos)) {
                        for (int i = 0; i < 6; i++) {
                            double ang = i * (TAU / 6.0D) + (b.startTick % 7);
                            double elev = ((i % 3) - 1) * 0.45D;
                            Vec3 sp = pos.add(cos(ang) * 1.6D * expand, elev * 1.2D * expand, sin(ang) * 1.6D * expand);
                            d.billboard(T_SPARK, sp, 0.30D * inv, ang, i % 2 == 0 ? FIRE_CORE : FIRE_ORANGE, 0.90D * inv);
                        }
                        d.billboard(T_SMOKE, pos.add(0.0D, 0.35D * expand, 0.0D), 0.65D + 1.15D * expand,
                                age * 0.1D, SMOKE_TINT, 0.42D * inv);
                    }
                }
                default -> {}
            }
        }
    }
}
