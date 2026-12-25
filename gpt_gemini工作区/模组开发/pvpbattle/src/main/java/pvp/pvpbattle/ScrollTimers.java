package pvp.pvpbattle;

import java.util.*;

/** Monotonic overworld ticks, single server thread; never put combat state on an ItemStack. */
final class ScrollTimers {
    static final int COOLDOWN = 100, ROOT = 60, IMMUNITY = 40, CURSE = 200;
    enum Kind { TELEPORT, REVIVAL, BINDING, DEMON, SWAP }
    private final Map<UUID, EnumMap<Kind, Long>> cooldowns = new HashMap<>();
    boolean blocked(UUID owner, Kind kind, long now) {
        var kinds = cooldowns.get(owner);
        return kinds != null && now < kinds.getOrDefault(kind, Long.MIN_VALUE);
    }
    void success(UUID owner, Kind kind, long now) {
        success(owner, kind, now, COOLDOWN);
    }
    void success(UUID owner, Kind kind, long now, int durationTicks) {
        cooldowns.computeIfAbsent(owner, k -> new EnumMap<>(Kind.class)).put(kind, now + durationTicks);
    }
    void prune(long now) {
        cooldowns.values().removeIf(kinds -> {
            kinds.values().removeIf(until -> until <= now);
            return kinds.isEmpty();
        });
    }
    void clear() { cooldowns.clear(); }
}
