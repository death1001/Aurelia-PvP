package pvp.pvpbattle;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure policy and state machine for match-scoped follower / summon cleanup.
 * Kept free of Minecraft/Forge types so it can be verified directly by standalone Java unit tests.
 */
final class FollowerCleanupRules {
    /**
     * Custom hero entities that can be spawned via loot spawn eggs in untamed form
     * and later tamed into player followers. Wild instances spawned during a match
     * are stamped with the active match id so they are cleaned up when the match ends,
     * while fixed arena bosses (zulan_titan wild boss, white_night) are untouched.
     */
    static final Set<String> UNTAMED_MATCH_HERO_TYPES = Set.of(
        "captainamerica:captain_america",
        "hulk:hulk",
        "ironman:ironman",
        "joker:joker",
        "spiderman:spiderman",
        "thanos:thanos",
        "thanos:thanos_illusion"
    );

    enum Action {
        IGNORE,
        KEEP,
        STAMP,
        DISCARD
    }

    record Snapshot(
        boolean isMob,
        boolean isOwned,
        UUID currentOwner,
        boolean isUntamedHero,
        long taggedMatchId,
        UUID taggedOwner,
        int taggedOwnerGen
    ) {}

    record Decision(Action action, long stampMatchId, UUID stampOwner, int stampOwnerGen) {
        static final Decision IGNORE = new Decision(Action.IGNORE, 0L, null, -1);
        static final Decision KEEP = new Decision(Action.KEEP, 0L, null, -1);
        static final Decision DISCARD = new Decision(Action.DISCARD, 0L, null, -1);

        static Decision stamp(long matchId, UUID owner, int ownerGen) {
            return new Decision(Action.STAMP, matchId, owner, ownerGen);
        }
    }

    private FollowerCleanupRules() {}

    static boolean isUntamedMatchHeroType(String entityTypeId) {
        return entityTypeId != null && UNTAMED_MATCH_HERO_TYPES.contains(entityTypeId);
    }

    static final class State {
        private long activeMatchId = 0L;
        private final Map<UUID, Integer> ownerGens = new HashMap<>();
        private final Set<UUID> eliminatedOwners = new HashSet<>();

        long activeMatchId() {
            return activeMatchId;
        }

        boolean isActive() {
            return activeMatchId > 0L;
        }

        void startMatch(long newMatchId) {
            if (newMatchId <= 0L) {
                throw new IllegalArgumentException("matchId must be positive: " + newMatchId);
            }
            activeMatchId = newMatchId;
            ownerGens.clear();
            eliminatedOwners.clear();
        }

        void endMatch() {
            activeMatchId = 0L;
            ownerGens.clear();
            eliminatedOwners.clear();
        }

        void reset() {
            endMatch();
        }

        /**
         * Marks a player as eliminated in the current match and bumps their survival generation.
         * Idempotent if called again while the player is already eliminated.
         */
        boolean onPlayerEliminated(UUID playerId) {
            if (playerId == null || activeMatchId <= 0L) return false;
            if (!eliminatedOwners.add(playerId)) {
                return false;
            }
            ownerGens.merge(playerId, 1, Integer::sum);
            return true;
        }

        /**
         * Clears the eliminated flag when a player is revived by a revival scroll,
         * while preserving the bumped ownerGen so any pre-elimination follower
         * loaded later from an unloaded chunk is still rejected.
         */
        void onPlayerRevived(UUID playerId) {
            if (playerId == null) return;
            eliminatedOwners.remove(playerId);
        }

        int ownerGenOf(UUID playerId) {
            if (playerId == null) return 0;
            return ownerGens.getOrDefault(playerId, 0);
        }

        boolean isOwnerEliminated(UUID playerId) {
            return playerId != null && eliminatedOwners.contains(playerId);
        }

        /**
         * Evaluates a live or newly-loaded entity against the current match state.
         *
         * @param s              immutable snapshot of the entity's ownership and persistent tags
         * @param freshlySpawned true only when newly spawned into the world (not loaded from disk or pre-existing)
         * @param matchRunning   whether BattleManager currently considers a match active
         */
        Decision evaluate(Snapshot s, boolean freshlySpawned, boolean matchRunning) {
            if (s == null || !s.isMob()) {
                return Decision.IGNORE;
            }

            boolean active = matchRunning && activeMatchId > 0L;

            // 1. Entities already stamped by a pvpbattle match take highest priority so stale
            //    followers from ended matches or pre-elimination states can never be re-stamped.
            if (s.taggedMatchId() > 0L) {
                if (!active || s.taggedMatchId() != activeMatchId) {
                    return Decision.DISCARD;
                }

                UUID owner = s.currentOwner() != null ? s.currentOwner() : s.taggedOwner();
                if (owner != null) {
                    if (eliminatedOwners.contains(owner)) {
                        return Decision.DISCARD;
                    }
                    int curGen = ownerGenOf(owner);
                    if (s.taggedOwner() != null
                        && s.taggedOwner().equals(owner)
                        && s.taggedOwnerGen() >= 0
                        && s.taggedOwnerGen() < curGen) {
                        return Decision.DISCARD;
                    }
                    if (!Objects.equals(s.taggedOwner(), owner) || s.taggedOwnerGen() != curGen) {
                        return Decision.stamp(activeMatchId, owner, curGen);
                    }
                    return Decision.KEEP;
                }

                // Stamped for this active match with no owner yet (e.g. untamed hero spawned this match).
                return Decision.KEEP;
            }

            // 2. Untagged entities outside an active match are never touched (preserves free-play/creative tests).
            if (!active) {
                return Decision.IGNORE;
            }

            // 3. Active match, untagged owned follower (including newly tamed heroes, mini titans,
            //    satellites, vanilla tamed pets, etc.).
            if (s.isOwned() && s.currentOwner() != null) {
                UUID owner = s.currentOwner();
                if (eliminatedOwners.contains(owner)) {
                    return Decision.DISCARD;
                }
                return Decision.stamp(activeMatchId, owner, ownerGenOf(owner));
            }

            // 4. Active match, freshly spawned untamed hero mob (e.g. from loot spawn eggs).
            //    Pre-existing untagged wild heroes loaded from disk or already in world are left untouched.
            if (s.isUntamedHero() && freshlySpawned) {
                return Decision.stamp(activeMatchId, null, -1);
            }

            return Decision.IGNORE;
        }

        /**
         * Determines whether a loaded entity should be discarded immediately during match-end sweep.
         *
         * @param wasActiveMatch true if a match was actively running right before this sweep
         */
        boolean shouldDiscardOnMatchEnd(Snapshot s, boolean wasActiveMatch) {
            if (s == null || !s.isMob()) return false;
            if (s.taggedMatchId() > 0L) return true;
            // Catch any follower freshly tamed within the last <1s before periodic stamping ran.
            return wasActiveMatch && s.isOwned() && s.currentOwner() != null;
        }
    }
}
