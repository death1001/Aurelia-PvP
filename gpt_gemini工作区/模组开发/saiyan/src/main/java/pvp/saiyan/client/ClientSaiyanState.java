package pvp.saiyan.client;

import net.minecraft.client.Minecraft;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanMath;
import pvp.saiyan.network.SaiyanStatePacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端同步的赛亚人状态表（按 UUID 维护每个玩家的权威快照与 GeckoLib 动画器）。
 */
public final class ClientSaiyanState {
    public static final class Entry {
        public SaiyanForm form = SaiyanForm.NORMAL;
        public SaiyanForm renderForm = SaiyanForm.NORMAL;
        public SaiyanAction action = SaiyanAction.IDLE;
        public String animClip = SaiyanAction.CLIP_IDLE;
        public int seq = -1;
        public long startTick = 0L;
        public long endTick = 0L;
        public int windupTicks, activeTicks;
        public int rageHalf = 0;
        public int flags = 0;
        public int lockedSlot = -1;
        public int fxLayer = SaiyanAction.FX_NONE;
        public int flyRemainTicks = 0;
        public long[] extraCdEnd = new long[3];
        public int[] extraCdTotal = new int[] { 20, 20, 20 };

        // 本地 HUD 动态反馈状态
        public float displayedRage = 0.0F;
        public long hitShakeUntilMs = 0L;
        public long gainFlashUntilMs = 0L;
        public long fullBannerUntilMs = 0L;
        public boolean wasFullRage = false;
        public long transformEnteredMs = 0L;

        public final SaiyanPlayerAnimatable animatable = new SaiyanPlayerAnimatable();
        public final SaiyanFxAnimatable fxAnimatable = new SaiyanFxAnimatable();

        public double sampleClip(long now,float partial) {
            if (action != SaiyanAction.COMBO && action != SaiyanAction.CHARGE && action != SaiyanAction.COMPOSITE && action != SaiyanAction.RELEASE) return -1;
            return pvp.saiyan.SaiyanPoseClock.at(animClip, now-startTick+partial, windupTicks,activeTicks,endTick-startTick);
        }

        public boolean isTransformed() { return form.isTransformed(); }
        public boolean isLocked() { return isTransformed() || action == SaiyanAction.TRANSFORM || action == SaiyanAction.UNTRANSFORM; }
        public boolean isKaioken() { return (flags & SaiyanStatePacket.FLAG_KAIOKEN) != 0; }
        public boolean isSsj3Boost() { return (flags & SaiyanStatePacket.FLAG_SSJ3_BOOST) != 0; }
        public boolean isSsj4Limit() { return (flags & SaiyanStatePacket.FLAG_SSJ4_LIMIT) != 0; }
        public boolean isFlying() { return (flags & SaiyanStatePacket.FLAG_FLYING) != 0; }
        public boolean isSsj4LimitUsed() { return (flags & SaiyanStatePacket.FLAG_SSJ4_LIMIT_USED) != 0; }
    }

    private static final Map<UUID, Entry> ENTRIES = new ConcurrentHashMap<>();

    private ClientSaiyanState() {}

    public static void clear() {
        ENTRIES.clear();
    }

    public static Entry get(UUID id) {
        return id == null ? null : ENTRIES.get(id);
    }

    public static Entry local() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? ENTRIES.get(mc.player.getUUID()) : null;
    }

    public static boolean isTransformed(UUID id) {
        Entry e = get(id);
        return e != null && e.isTransformed();
    }

    public static boolean isLocked(UUID id) {
        Entry e = get(id);
        return e != null && e.isLocked();
    }

    public static int getLockedSlot(UUID id) {
        Entry e = get(id);
        return e != null ? e.lockedSlot : -1;
    }

    public static void apply(SaiyanStatePacket pkt) {
        Entry e = ENTRIES.computeIfAbsent(pkt.playerId, k -> new Entry());
        // 丢弃迟到/过期包（退回 NORMAL 或重连重置除外）
        if (pkt.formLevel != 0 && pkt.actionId != SaiyanAction.IDLE.id && pkt.seq < e.seq && e.seq - pkt.seq < 1000) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        boolean wasTrans = e.isTransformed();
        int prevRage = e.rageHalf;

        e.form = SaiyanForm.byLevel(pkt.formLevel);
        e.renderForm = SaiyanForm.byLevel(pkt.renderFormLevel);
        e.action = SaiyanAction.byId(pkt.actionId);
        e.animClip = pkt.animClip.isEmpty() ? SaiyanAction.CLIP_IDLE : pkt.animClip;
        e.seq = pkt.seq;
        e.startTick = pkt.startTick;
        e.endTick = pkt.endTick;
        e.windupTicks = pkt.windupTicks;
        e.activeTicks = pkt.activeTicks;
        e.rageHalf = pkt.rageHalf;
        e.flags = pkt.flags;
        e.lockedSlot = pkt.lockedSlot;
        e.fxLayer = pkt.fxLayer;
        e.flyRemainTicks = pkt.flyRemainTicks;
        System.arraycopy(pkt.extraCdEnd, 0, e.extraCdEnd, 0, 3);
        System.arraycopy(pkt.extraCdTotal, 0, e.extraCdTotal, 0, 3);

        if (!wasTrans && e.isTransformed()) {
            e.transformEnteredMs = nowMs;
            e.displayedRage = pkt.rageHalf / 2.0F;
        }
        if (pkt.rageHalf > prevRage) {
            e.gainFlashUntilMs = nowMs + 180L;
        }
        if ((pkt.flags & SaiyanStatePacket.FLAG_RAGE_HIT_FLASH) != 0) {
            e.hitShakeUntilMs = nowMs + 220L;
        }
        boolean nowFull = pkt.rageHalf >= SaiyanMath.RAGE_MAX_HALF && e.isTransformed();
        if (nowFull && !e.wasFullRage) {
            e.fullBannerUntilMs = nowMs + 2200L;
        }
        e.wasFullRage = nowFull;
    }
}
