package pvp.spiderman.ability;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 三个技能的冷却（单位 tick，20 tick = 1 秒）：V 5s / B 10s / R 5min。 */
public final class SkillCooldowns {
    public static final int SLOW_TICKS = 5 * 20;        // V：5 秒
    public static final int PULL_TICKS = 10 * 20;       // B：10 秒
    public static final int DOMAIN_TICKS = 5 * 60 * 20; // R：5 分钟 = 6000 tick

    private static String key(String action) { return "spiderman_cd_" + action; }

    private SkillCooldowns() {}

    public static int ticksFor(String action) {
        return switch (action) {
            case "slow" -> SLOW_TICKS;
            case "pull" -> PULL_TICKS;
            case "domain" -> DOMAIN_TICKS;
            default -> 0;
        };
    }

    /** 返回剩余冷却 tick；0 表示可用。 */
    public static long remaining(ServerPlayer p, String action, long now) {
        return Math.max(0L, p.getPersistentData().getLong(key(action)) - now);
    }

    public static void use(ServerPlayer p, String action, long now) {
        p.getPersistentData().putLong(key(action), now + ticksFor(action));
    }

    public static void clearAll() { /* Persistent cooldowns belong to each player, not the server process. */ }

    public static void clear(ServerPlayer p) {
        for (String action : new String[]{"slow", "pull", "domain"}) p.getPersistentData().remove(key(action));
    }
}
