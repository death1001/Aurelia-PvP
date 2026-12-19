package pvp.geminiitems;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraftforge.fml.ModList;

/** Zero-dependency reflection bridge to optional pvpbattle match epoch for round-reset cleanup. */
final class BattleResetBridge {
    private static final boolean PRESENT = ModList.get().isLoaded("pvpbattle");
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static final Hook HOOK = bind();

    record Snapshot(boolean available, boolean running, long round) {}

    private record Hook(Method isRunning, Method scrollRound) {}

    private BattleResetBridge() {}

    private static Hook bind() {
        if (!PRESENT) return null;
        try {
            Class<?> cls = Class.forName("pvp.pvpbattle.BattleManager");
            Method running = cls.getMethod("isRunning");
            Method round = cls.getDeclaredMethod("scrollRound");
            round.setAccessible(true);
            return new Hook(running, round);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            warnOnce(e);
            return null;
        }
    }

    private static void warnOnce(Throwable e) {
        if (WARNED.compareAndSet(false, true)) {
            LogUtils.getLogger().warn("[geminiitems] Optional pvpbattle BattleManager bridge unavailable; falling back to death-only pill reset.", e);
        }
    }

    static Snapshot snapshot() {
        if (HOOK == null) {
            return new Snapshot(false, false, 0L);
        }
        try {
            boolean running = (boolean) HOOK.isRunning.invoke(null);
            long round = (long) HOOK.scrollRound.invoke(null);
            return new Snapshot(true, running, round);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            warnOnce(e);
            return new Snapshot(false, false, 0L);
        }
    }
}
