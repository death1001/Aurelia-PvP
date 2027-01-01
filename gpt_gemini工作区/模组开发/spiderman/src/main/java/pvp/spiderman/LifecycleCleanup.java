package pvp.spiderman;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.spiderman.ability.SpiderAbilities;
import pvp.spiderman.domain.DomainManager;
import pvp.spiderman.entity.SpiderManEntity;

import java.lang.reflect.Method;
import java.util.List;

/**
 * 生命周期清理：影子实体 / 变身状态在玩家死亡、切维度、退出、以及对局重置时清理，
 * 避免残留。对 pvpbattle 的对局状态用反射检测（可选依赖，不硬编码类名到字节码常量池之外）。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID)
public final class LifecycleCleanup {

    private static boolean lastBattleRunning = false;
    private static Method isRunningMethod;
    private static boolean reflectResolved = false;

    private LifecycleCleanup() {}

    /** 清除某玩家的变身状态与所有影子实体。 */
    public static void cleanup(ServerPlayer player) {
        if (player == null) return;
        SpiderAbilities.setTransformed(player, false);
        DomainManager.remove(player.getUUID());
        List<SpiderManEntity> shadows = player.level().getEntitiesOfClass(
                SpiderManEntity.class, player.getBoundingBox().inflate(64.0),
                e -> e.isPlayerControlled() && player.getUUID().equals(e.getOwnerUUID()));
        for (SpiderManEntity e : shadows) e.discard();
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

    /** 检测 pvpbattle 对局从进行中 -> 结束的瞬间，清理全局所有变身/影子。 */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        net.minecraft.server.MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) return;

        boolean running = battleRunning(server);
        if (lastBattleRunning && !running) {
            DomainManager.clearAll();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) cleanup(sp);
        }
        lastBattleRunning = running;
    }

    /** 反射读取 pvpbattle.BattleManager.isRunning()，缺失/异常时返回 false。 */
    private static boolean battleRunning(net.minecraft.server.MinecraftServer server) {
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
