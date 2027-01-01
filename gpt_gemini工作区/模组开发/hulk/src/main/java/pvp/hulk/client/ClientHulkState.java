package pvp.hulk.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hulk.HulkMod;
import pvp.hulk.network.HulkActionSyncPacket;
import pvp.hulk.network.HulkStatePacket;
import pvp.hulk.network.ModPackets;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 客户端同步的浩克变身状态表（支持多人同屏多名浩克玩家），并为每个变身玩家维护独立的 GeckoLib 动画代理实例。
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID, value = Dist.CLIENT)
public final class ClientHulkState {

    public static final class Entry {
        public boolean transformed;
        public long rageEndTick;
        public int action;
        public long actionEndTick;
        public int actionSeq;
        public final HulkPlayerAnimatable animatable = new HulkPlayerAnimatable();

        public boolean isEnraged(long now) {
            return transformed && rageEndTick > now;
        }
    }

    private static final Map<UUID, Entry> STATES = new HashMap<>();
    private static boolean holding,previousV;
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void input(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || !isTransformed(mc.player.getUUID())){holding=previousV=false;return;}
        var v=pvp.classskills.ClassSkillsClient.KEY_SLOT_1;
        var b=pvp.classskills.ClassSkillsClient.KEY_SLOT_2;
        boolean active=mc.screen==null && mc.isWindowActive() && !mc.isPaused();
        boolean dive=active && !mc.player.onGround() && v.isDown() && !previousV;
        previousV=v.isDown();
        if(dive)
            ModPackets.CHANNEL.sendToServer(new HulkActionSyncPacket(HulkActionSyncPacket.DIVE));
        boolean down=active && b.isDown();
        if(down || holding) ModPackets.CHANNEL.sendToServer(new HulkActionSyncPacket(
            !active?HulkActionSyncPacket.CANCEL:down?HulkActionSyncPacket.HOLD:HulkActionSyncPacket.RELEASE));
        holding=down;
    }
    private static boolean lastLocalSwinging = false;

    private ClientHulkState() {}

    public static boolean isTransformed(UUID id) {
        Entry e = STATES.get(id);
        return e != null && e.transformed;
    }

    public static Entry get(UUID id) {
        return STATES.get(id);
    }

    public static void applyPacket(HulkStatePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;

        if (!msg.transformed()) {
            STATES.remove(msg.playerId());
            if(mc.player!=null && mc.player.getUUID().equals(msg.playerId())) HulkVfxClient.resetFury();
            refreshPlayerDimensions(mc, msg.playerId());
            return;
        }

        Entry e = STATES.computeIfAbsent(msg.playerId(), k -> new Entry());
        boolean wasTransformed = e.transformed;
        e.transformed = true;
        e.rageEndTick = msg.rageRemainingTicks() > 0 ? now + msg.rageRemainingTicks() : 0L;
        if (msg.action() != HulkStatePacket.ACTION_NONE && msg.actionDurationTicks() > 0) {
            e.action = msg.action();
            e.actionEndTick = now + msg.actionDurationTicks();
            e.actionSeq = msg.actionSeq();
        }
        if (msg.action()==HulkStatePacket.ACTION_NONE && msg.actionSeq()!=e.actionSeq) {
            e.action=HulkStatePacket.ACTION_NONE; e.actionEndTick=now; e.actionSeq=msg.actionSeq();
        }
        if (!wasTransformed) {
            refreshPlayerDimensions(mc, msg.playerId());
        }
    }

    private static void refreshPlayerDimensions(Minecraft mc, UUID playerId) {
        if (mc.level == null) return;
        Player p = mc.level.getPlayerByUUID(playerId);
        if (p != null) {
            p.refreshDimensions();
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        // 本地玩家变身状态下左键挥拳（含空挥）立即同步 attack 动画到服务端
        boolean swinging = mc.player.swinging && mc.player.swingTime <= 1;
        if (isTransformed(mc.player.getUUID()) && swinging && !lastLocalSwinging) {
            ModPackets.CHANNEL.sendToServer(new HulkActionSyncPacket(HulkStatePacket.ACTION_ATTACK));
        }
        lastLocalSwinging = mc.player.swinging;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        STATES.clear();
        lastLocalSwinging = false;
    }
}
