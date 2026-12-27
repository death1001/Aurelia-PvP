package pvp.pvpbattle;

import java.util.*;
import java.util.function.Predicate;

/** Immutable participants, independent of the current circle and mutable scoreboards. */
record RaidRound(UUID token, UUID king, Map<UUID,String> original) {
    enum Result { LIVE, KING, HUNTERS, DRAW }
    RaidRound {
        original=Map.copyOf(original);
        if (!original.containsKey(king) || original.size()<2) throw new IllegalArgumentException("Invalid raid");
    }
    int side(UUID id) { return id==null || !original.containsKey(id) ? 0 : king.equals(id)?1:2; }
    int relation(UUID a,UUID b) {
        int x=side(a), y=side(b);
        return x==0 || y==0 ? 0 : x==y ? 1 : -1;
    }
    Result result(Predicate<UUID> alive) {
        boolean monarch=alive.test(king);
        boolean hunters=original.keySet().stream().anyMatch(id->!king.equals(id) && alive.test(id));
        return monarch ? (hunters?Result.LIVE:Result.KING) : (hunters?Result.HUNTERS:Result.DRAW);
    }
    static boolean expired(long now,long since,int graceSeconds) {
        return now-since>=20L*Math.max(0,graceSeconds);
    }
}
