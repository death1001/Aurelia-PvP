package pvp.geminiitems;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Resets pill max-health modifiers cleanly on death, respawn, and pvpbattle round transitions. */
public final class PillEvents {
    private static int pollTicks = 0;
    private static boolean initialized = false;
    private static boolean lastRunning = false;
    private static long lastRound = 0L;

    private PillEvents() {}

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PillEffects.clearPillModifier(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player) {
            PillEffects.clearPillModifier(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PillEffects.clearPillModifier(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PillEffects.clearIfStaleRound(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++pollTicks < 10) return;
        pollTicks = 0;

        BattleResetBridge.Snapshot snap = BattleResetBridge.snapshot();
        if (!snap.available()) return;

        if (!initialized) {
            initialized = true;
            lastRunning = snap.running();
            lastRound = snap.round();
            return;
        }

        boolean roundChanged = snap.round() != lastRound;
        boolean ended = lastRunning && !snap.running();
        lastRunning = snap.running();
        lastRound = snap.round();

        if (roundChanged || ended) {
            MinecraftServer server = event.getServer();
            if (server != null) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    PillEffects.clearPillModifier(player);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        pollTicks = 0;
        initialized = false;
        lastRunning = false;
        lastRound = 0L;
    }
}
