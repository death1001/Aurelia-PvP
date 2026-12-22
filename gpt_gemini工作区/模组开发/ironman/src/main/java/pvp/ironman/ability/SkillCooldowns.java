package pvp.ironman.ability;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 三个技能的冷却（单位 tick，20 tick = 1 秒）：Z 转圈舞 30s / X 卡牌 3s / C 领域 5min。 */
public final class SkillCooldowns {
    public static final int DANCE_TICKS = 30 * 20;      // Z：30 秒（免伤 10 秒）
    public static final int CARD_TICKS = 3 * 20;        // X：3 秒
    public static final int DOMAIN_TICKS = 5 * 60 * 20; // C：5 分钟 = 6000 tick

    private static final Map<UUID, Map<String, Long>> READY_AT = new HashMap<>();

    private SkillCooldowns() {}

    public static int ticksFor(String action) {
        return switch (action) {
            case "dance" -> DANCE_TICKS;
            case "card" -> CARD_TICKS;
            case "domain" -> DOMAIN_TICKS;
            default -> 0;
        };
    }

    /** 返回剩余冷却 tick；0 表示可用。 */
    public static long remaining(ServerPlayer p, String action, long now) {
        Map<String, Long> m = READY_AT.get(p.getUUID());
        if (m == null) return 0L;
        return Math.max(0L, m.getOrDefault(action, 0L) - now);
    }

    public static void use(ServerPlayer p, String action, long now) {
        READY_AT.computeIfAbsent(p.getUUID(), k -> new HashMap<>())
                .put(action, now + ticksFor(action));
    }

    public static void clear(ServerPlayer p) {
        READY_AT.remove(p.getUUID());
    }
}
