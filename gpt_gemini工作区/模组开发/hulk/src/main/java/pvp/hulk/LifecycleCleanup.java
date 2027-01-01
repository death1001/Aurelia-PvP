package pvp.hulk;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.hulk.item.HulkArmor;

import java.lang.reflect.Method;

/**
 * 生命周期清理：死亡、切维度、退出及 pvpbattle 对局结束时彻底解除浩克变身，防止状态或绑定战甲残留。
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID)
public final class LifecycleCleanup {
    private static boolean lastBattleRunning = false;
    private static Method isRunningMethod;
    private static boolean reflectResolved = false;

    private LifecycleCleanup() {}

    public static void cleanup(ServerPlayer player) {
        if (player == null) return;
        HulkArmor.stop(player);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e instanceof ServerPlayer sp) {
            // A later death listener may save this player; do not mutate inventory in the event.
            sp.server.tell(new net.minecraft.server.TickTask(sp.server.getTickCount(), () -> {
                if (!event.isCanceled() && sp.isDeadOrDying() && !sp.isRemoved()) cleanup(sp);
            }));
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) cleanup(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) cleanup(sp);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) return;

        boolean running = battleRunning(server);
        if (lastBattleRunning && !running) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) cleanup(sp);
        }
        lastBattleRunning = running;
    }

    private static boolean battleRunning(MinecraftServer server) {
        if (!ModList.get().isLoaded("pvpbattle")) return false;
        try {
            if (!reflectResolved) {
                Class<?> cls = Class.forName("pvp.pvpbattle.BattleManager");
                isRunningMethod = cls.getMethod("isRunning");
                reflectResolved = true;
            }
            return isRunningMethod != null && (boolean) isRunningMethod.invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return false;
        }
    }
}
