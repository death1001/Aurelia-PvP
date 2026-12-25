package pvp.thanos.client;

import net.minecraft.client.Minecraft;
import pvp.thanos.network.ThanosStatePacket;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 客户端缓存所有灭霸变身玩家的同步状态、锁定槽位、动作序列与 Z/X/C 冷却。 */
public final class ClientThanosState {

    public static final class Entry {
        public boolean transformed;
        public boolean untransforming;
        public int lockedSlot = -1;
        public long timeBuffEndTick;
        public long realityCdEndTick;
        public long beamCdEndTick;
        public long snapCdEndTick;
        public boolean beamActive;
        public boolean snapWindup;
        public int action = ThanosStatePacket.ACTION_NONE;
        public long actionEndTick;
        public int actionSeq = -1;
        public final ThanosPlayerAnimatable animatable = new ThanosPlayerAnimatable();

        public boolean isTimeForesightActive(long now) {
            return transformed && now < timeBuffEndTick;
        }
    }

    private static final Map<UUID, Entry> STATES = new HashMap<>();

    private ClientThanosState() {}

    public static void apply(ThanosStatePacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;

        if (!pkt.transformed() && !pkt.untransforming()) {
            STATES.remove(pkt.playerId());
            refreshPlayerSize(pkt.playerId());
            return;
        }

        Entry e = STATES.computeIfAbsent(pkt.playerId(), k -> new Entry());
        boolean changedTransform = e.transformed != pkt.transformed();
        e.transformed = pkt.transformed();
        e.untransforming = pkt.untransforming();
        e.lockedSlot = pkt.lockedSlot();
        e.timeBuffEndTick = pkt.timeBuffRemain() > 0 ? now + pkt.timeBuffRemain() : 0L;
        e.realityCdEndTick = pkt.realityCdRemain() > 0 ? now + pkt.realityCdRemain() : 0L;
        e.beamCdEndTick = pkt.beamCdRemain() > 0 ? now + pkt.beamCdRemain() : 0L;
        e.snapCdEndTick = pkt.snapCdRemain() > 0 ? now + pkt.snapCdRemain() : 0L;
        e.beamActive = pkt.beamActive();
        e.snapWindup = pkt.snapWindup();

        if (pkt.action() != ThanosStatePacket.ACTION_NONE && pkt.actionSeq() != e.actionSeq) {
            e.action = pkt.action();
            e.actionEndTick = now + Math.max(1, pkt.actionDuration());
            e.actionSeq = pkt.actionSeq();
        } else if (!pkt.beamActive() && !pkt.snapWindup() && e.action == ThanosStatePacket.ACTION_BEAM) {
            e.action = ThanosStatePacket.ACTION_NONE;
            e.actionEndTick = 0L;
        }

        if (changedTransform) {
            refreshPlayerSize(pkt.playerId());
        }
    }

    private static void refreshPlayerSize(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var p = mc.level.getPlayerByUUID(id);
        if (p != null) {
            p.refreshDimensions();
        }
    }

    @Nullable
    public static Entry get(UUID id) {
        return STATES.get(id);
    }

    @Nullable
    public static Entry local() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        return STATES.get(mc.player.getUUID());
    }

    public static boolean isTransformed(UUID id) {
        Entry e = STATES.get(id);
        return e != null && e.transformed;
    }

    public static boolean isWeaponLocked(UUID id) {
        Entry e = STATES.get(id);
        return e != null && (e.transformed || e.untransforming);
    }

    public static int getLockedSlot(UUID id) {
        Entry e = STATES.get(id);
        return e != null ? e.lockedSlot : -1;
    }

    public static void clear() {
        STATES.clear();
    }
}
