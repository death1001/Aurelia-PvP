package pvp.pvpbattle;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntUnaryOperator;

/** Pure server rules. No Minecraft client, packet or item tag can supply the state in a View. */
final class ScrollRules {
    private ScrollRules() {}
    record View(UUID id, String team, boolean enrolled, boolean live, boolean spectator,
                boolean playable, boolean eliminated, boolean naturalPending, long death) {
        boolean actor() { return enrolled && live && playable && !spectator && !eliminated && !naturalPending; }
    }
    static boolean opponent(View user, View target, boolean sameWorld, boolean allied) {
        return sameWorld && !allied && user.actor() && target.actor() && !user.id.equals(target.id)
            && !user.team.equals(target.team);
    }
    static boolean revivable(View user, View target, boolean sameWorld, boolean naturalOpen) {
        return sameWorld && !naturalOpen && user.actor() && target.enrolled && target.live
            && target.spectator && target.eliminated && !target.naturalPending && target.death > 0
            && !user.id.equals(target.id) && user.team.equals(target.team);
    }
    static <T> List<T> shuffled(Collection<T> source, IntUnaryOperator boundedRandom) {
        var out = new ArrayList<>(source);
        for (int i = out.size() - 1; i > 0; i--) Collections.swap(out, i, boundedRandom.applyAsInt(i + 1));
        return out;
    }
    record Cell(int x, int y, int z) {}
    interface Column { boolean safe(int x, int y, int z); }
    private static final List<Cell> RING;
    static {
        var offsets = new ArrayList<Cell>();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            int r = x*x + z*z;
            if (r >= 4 && r <= 16) offsets.add(new Cell(x,0,z));
        }
        RING = List.copyOf(offsets);
    }
    static Cell nearby(int x, int y, int z, IntUnaryOperator rng, Column check) {
        var ring = shuffled(RING,rng);
        for (int dy : new int[]{0,1,-1,2,-2,3,-3}) for (Cell d : ring) {
            if (check.safe(x+d.x,y+dy,z+d.z)) return new Cell(x+d.x,y+dy,z+d.z);
        }
        return null;
    }
    /** Both corners and edges must fit a conservative circumscribed circle for standing width. */
    static boolean inCircle(double x,double z,double cx,double cz,double radius,double clearance) {
        return radius > clearance && Math.hypot(x-cx,z-cz) <= radius-clearance;
    }
    record Ticket(UUID nonce, long round, long expires, Map<UUID,Long> offered) {
        Ticket { offered = Map.copyOf(offered); }
        boolean matches(UUID supplied, long epoch, long now, UUID target, long death) {
            return nonce.equals(supplied) && epoch == round && now < expires && death > 0
                && Objects.equals(offered.get(target), death);
        }
    }
    interface Pending { Ticket ticket(); }
    static final class Book<M extends Pending> {
        private final Map<UUID,M> entries = new HashMap<>();
        void reset() { entries.clear(); }
        void remove(UUID owner) { entries.remove(owner); }
        void put(UUID owner,M value) { entries.put(owner,value); }
        M take(UUID owner,UUID nonce) {
            M v=entries.get(owner);
            if (v==null || !v.ticket().nonce().equals(nonce)) return null;
            entries.remove(owner);
            return v;
        }
        void invalidate(UUID id) {
            entries.entrySet().removeIf(e -> e.getKey().equals(id) || e.getValue().ticket().offered().containsKey(id));
        }
        void prune(java.util.function.BiPredicate<UUID,M> invalid) {
            entries.entrySet().removeIf(e -> invalid.test(e.getKey(),e.getValue()));
        }
    }
    /** Main server thread serializes selection and consumption. No charge if the operation declines. */
    static boolean commit(BooleanSupplier effect, Runnable consumeOne) {
        if (!effect.getAsBoolean()) return false;
        consumeOne.run();
        return true;
    }
}
