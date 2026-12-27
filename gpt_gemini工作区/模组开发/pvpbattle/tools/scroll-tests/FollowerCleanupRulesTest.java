package pvp.pvpbattle;

import java.util.UUID;

public final class FollowerCleanupRulesTest {
    private static final UUID P1 = new UUID(10, 1);
    private static final UUID P2 = new UUID(10, 2);
    private static int checks = 0;

    private static void ok(String label, boolean cond) {
        checks++;
        if (!cond) {
            throw new AssertionError("FAILED: " + label);
        }
        System.out.println("PASS " + label);
    }

    private static FollowerCleanupRules.Snapshot owned(UUID owner, long tagMatch, UUID tagOwner, int tagGen) {
        return new FollowerCleanupRules.Snapshot(true, owner != null, owner, false, tagMatch, tagOwner, tagGen);
    }

    private static FollowerCleanupRules.Snapshot hero(UUID owner, long tagMatch, UUID tagOwner, int tagGen) {
        return new FollowerCleanupRules.Snapshot(true, owner != null, owner, true, tagMatch, tagOwner, tagGen);
    }

    public static void main(String[] args) {
        // 1. Untamed hero whitelist vs fixed bosses
        ok("all 6 hero mob types + illusion recognized",
            FollowerCleanupRules.isUntamedMatchHeroType("captainamerica:captain_america")
                && FollowerCleanupRules.isUntamedMatchHeroType("hulk:hulk")
                && FollowerCleanupRules.isUntamedMatchHeroType("ironman:ironman")
                && FollowerCleanupRules.isUntamedMatchHeroType("joker:joker")
                && FollowerCleanupRules.isUntamedMatchHeroType("spiderman:spiderman")
                && FollowerCleanupRules.isUntamedMatchHeroType("thanos:thanos")
                && FollowerCleanupRules.isUntamedMatchHeroType("thanos:thanos_illusion"));
        ok("arena bosses are NOT in untamed hero whitelist",
            !FollowerCleanupRules.isUntamedMatchHeroType("zulan_titan:zulan_titan")
                && !FollowerCleanupRules.isUntamedMatchHeroType("zulan_titan:zulan_satellite")
                && !FollowerCleanupRules.isUntamedMatchHeroType("white_night:vesper_cantor"));

        var state = new FollowerCleanupRules.State();

        // 2. Outside match: untagged followers and wild heroes are never touched
        ok("idle ignores untagged owned follower",
            state.evaluate(owned(P1, 0, null, -1), true, false).action() == FollowerCleanupRules.Action.IGNORE);
        ok("idle ignores untagged wild hero",
            state.evaluate(hero(null, 0, null, -1), true, false).action() == FollowerCleanupRules.Action.IGNORE);
        ok("idle discards stale stamped follower from unloaded chunk",
            state.evaluate(owned(P1, 5, P1, 0), false, false).action() == FollowerCleanupRules.Action.DISCARD);
        ok("idle discards stale stamped untamed hero from unloaded chunk",
            state.evaluate(hero(null, 5, null, -1), false, false).action() == FollowerCleanupRules.Action.DISCARD);

        // 3. Match 1 starts
        state.startMatch(1L);

        // Freshly spawned untamed hero during match gets stamped
        var d1 = state.evaluate(hero(null, 0, null, -1), true, true);
        ok("fresh untamed hero in match is stamped with matchId",
            d1.action() == FollowerCleanupRules.Action.STAMP && d1.stampMatchId() == 1L && d1.stampOwner() == null && d1.stampOwnerGen() == -1);

        // Pre-existing untagged wild hero already in world/disk before match is NOT touched
        ok("pre-existing untagged wild hero is ignored on sweep/disk load",
            state.evaluate(hero(null, 0, null, -1), false, true).action() == FollowerCleanupRules.Action.IGNORE);

        // Once tamed by P1 during match, hero gets owner + gen 0 stamped
        var d2 = state.evaluate(hero(P1, 1L, null, -1), false, true);
        ok("tamed hero upgrades stamp with owner and gen 0",
            d2.action() == FollowerCleanupRules.Action.STAMP && d2.stampMatchId() == 1L && P1.equals(d2.stampOwner()) && d2.stampOwnerGen() == 0);

        // Already stamped follower stays alive while P1 is alive (including during respawn-allowed death)
        ok("stamped active follower kept while owner not eliminated",
            state.evaluate(hero(P1, 1L, P1, 0), false, true).action() == FollowerCleanupRules.Action.KEEP);

        // Mini Zulan Titan / Satellite / Vanilla Wolf newly summoned with owner gets stamped immediately
        var dMini = state.evaluate(owned(P1, 0, null, -1), true, true);
        ok("fresh mini titan / satellite / wolf stamped immediately",
            dMini.action() == FollowerCleanupRules.Action.STAMP && dMini.stampMatchId() == 1L && P1.equals(dMini.stampOwner()) && dMini.stampOwnerGen() == 0);

        // Non-mob (e.g. display / projectile) is always ignored
        var nonMob = new FollowerCleanupRules.Snapshot(false, true, P1, false, 1L, P1, 0);
        ok("non-mob always ignored",
            state.evaluate(nonMob, true, true).action() == FollowerCleanupRules.Action.IGNORE);

        // 4. P1 eliminated (non-respawn death or disconnect timeout)
        ok("first elimination bumps owner gen 0 -> 1",
            state.onPlayerEliminated(P1) && state.ownerGenOf(P1) == 1 && state.isOwnerEliminated(P1));
        ok("duplicate elimination call (e.g. death + respawn) is idempotent",
            !state.onPlayerEliminated(P1) && state.ownerGenOf(P1) == 1);

        // P1's stamped follower and even freshly tamed (<1s, untagged) follower are discarded
        ok("eliminated player's stamped follower discarded",
            state.evaluate(hero(P1, 1L, P1, 0), false, true).action() == FollowerCleanupRules.Action.DISCARD);
        ok("eliminated player's freshly tamed (untagged) follower discarded",
            state.evaluate(owned(P1, 0, null, -1), false, true).action() == FollowerCleanupRules.Action.DISCARD);
        ok("eliminated player's untamed-stamped then just-tamed follower discarded",
            state.evaluate(hero(P1, 1L, null, -1), false, true).action() == FollowerCleanupRules.Action.DISCARD);

        // P2's follower and untamed match heroes remain untouched while P2 is alive
        ok("alive opponent P2's follower kept",
            state.evaluate(owned(P2, 1L, P2, 0), false, true).action() == FollowerCleanupRules.Action.KEEP);
        ok("untamed hero from current match kept until match end",
            state.evaluate(hero(null, 1L, null, -1), false, true).action() == FollowerCleanupRules.Action.KEEP);

        // 5. P1 revived by revival scroll
        state.onPlayerRevived(P1);
        ok("revival clears eliminated flag but keeps bumped gen 1",
            !state.isOwnerEliminated(P1) && state.ownerGenOf(P1) == 1);

        // Old pre-elimination follower loading from unloaded chunk still has gen 0 < 1 -> DISCARD!
        ok("pre-elimination follower loaded later from unloaded chunk is discarded",
            state.evaluate(owned(P1, 1L, P1, 0), false, true).action() == FollowerCleanupRules.Action.DISCARD);

        // New follower acquired after revival gets stamped with gen 1 -> KEEP!
        var dRev = state.evaluate(owned(P1, 0, null, -1), true, true);
        ok("new follower after revival stamped with gen 1",
            dRev.action() == FollowerCleanupRules.Action.STAMP && dRev.stampOwnerGen() == 1);
        ok("new gen 1 follower kept after revival",
            state.evaluate(owned(P1, 1L, P1, 1), false, true).action() == FollowerCleanupRules.Action.KEEP);

        // 6. Match end sweep (before teleporting players back to hall)
        ok("match end discards stamped winner follower",
            state.shouldDiscardOnMatchEnd(owned(P2, 1L, P2, 0), true));
        ok("match end discards stamped untamed hero",
            state.shouldDiscardOnMatchEnd(hero(null, 1L, null, -1), true));
        ok("match end discards freshly tamed follower even before periodic stamp",
            state.shouldDiscardOnMatchEnd(owned(P2, 0, null, -1), true));
        ok("match end does NOT discard pre-existing untagged wild boss/mob",
            !state.shouldDiscardOnMatchEnd(new FollowerCleanupRules.Snapshot(true, false, null, false, 0, null, -1), true));
        ok("forced end while idle only discards previously stamped entities, not free-play pets",
            state.shouldDiscardOnMatchEnd(owned(P2, 1L, P2, 0), false)
                && !state.shouldDiscardOnMatchEnd(owned(P2, 0, null, -1), false));

        state.endMatch();

        // 7. Match 2 starts: stale Match 1 entities loaded from unloaded chunks are rejected
        state.startMatch(2L);
        ok("match 1 owned follower rejected in match 2",
            state.evaluate(owned(P2, 1L, P2, 0), false, true).action() == FollowerCleanupRules.Action.DISCARD);
        ok("match 1 untamed hero rejected in match 2",
            state.evaluate(hero(null, 1L, null, -1), false, true).action() == FollowerCleanupRules.Action.DISCARD);
        ok("match 2 new follower stamped with matchId 2",
            state.evaluate(owned(P2, 0, null, -1), true, true).stampMatchId() == 2L);

        System.out.println("ASSERTIONS=" + checks);
    }
}
