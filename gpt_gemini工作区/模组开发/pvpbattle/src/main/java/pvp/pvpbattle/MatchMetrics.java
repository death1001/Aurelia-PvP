package pvp.pvpbattle;

import java.util.*;

/**
 * Server-thread-only per-match counters. No Minecraft dependency, raw event log, sampling,
 * player name, position, persistent player identity, or network service. Keys supplied by
 * the integration must be actual registry identifiers (not display text).
 */
public final class MatchMetrics {
    private MatchMetrics() {}
    public static final String RULES_VERSION = "1";
    public static final int MAX_PLAYERS = 256, MAX_WEAPONS = 512, MAX_TRANSFORMS = 96, MAX_BOSSES = 64, MAX_ACTIVE_BOSSES = 128;
    static final String UNKNOWN = "unknown", OVERFLOW = "overflow";
    private static final java.util.regex.Pattern ID=java.util.regex.Pattern.compile("[a-z0-9_.-]{1,64}:[a-z0-9_./-]{1,96}");
    private static final java.util.regex.Pattern VERSION=java.util.regex.Pattern.compile("[A-Za-z0-9_.+~-]{1,64}");
    public enum Outcome {
        NORMAL, LOVERS, KING, HUNTERS, DRAW, ABORTED, INCOMPLETE;
        public boolean claimsWinners(){return this==NORMAL||this==LOVERS||this==KING||this==HUNTERS;}
    }
    public record Weapon(String id,long useEvents,long users,long kills,long finalKills,long killers,
                         long damageEvents,long damageMilliHp) {}
    public record Transformation(String id,long activationEvents,long users,long eligibleUsers,
                                 long winningUsers,long forfeitedUsers) {}
    public record Boss(String id,long engagements,long killed,long abandoned,long unfinished,long completedTicks) {}
    public record Snapshot(UUID matchId,String version,String rulesVersion,long durationMs,Outcome outcome,
                           boolean officialWinners,long participants,long forfeited,long winners,
                           long deaths,long finalEliminations,long unattributedDeaths,long unattributedFinals,
                           long droppedEvents, boolean damageObserved,List<Weapon> weapons,
                           List<Transformation> transformations,List<Boss> bosses) {
        public Snapshot {
            Objects.requireNonNull(matchId); Objects.requireNonNull(outcome);
            version=safeVersion(version); rulesVersion=safeVersion(rulesVersion);
            weapons=List.copyOf(weapons); transformations=List.copyOf(transformations); bosses=List.copyOf(bosses);
        }
    }

    private static String safeVersion(String version){return version!=null&&VERSION.matcher(version).matches()?version:UNKNOWN;}
    // saturate rather than wrap counters (force pathological input to fail conservatively).
    static long add(long a,long b){return b>0&&a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+b;}
    private static String key(String id){return id!=null&&id.length()<=128&&ID.matcher(id).matches()?id:UNKNOWN;}
    private static class Person {
        boolean forfeited;
        final Set<String> weapons=new HashSet<>(), killers=new HashSet<>(), transforms=new HashSet<>();
    }
    private static class WC {
        long uses,users,kills,finals,killers,damageEvents,damageMilli;
    }
    private static class TC {
        long activations,users,eligible,winners,forfeits;
    }
    private static class BC {
        long begins,killed,abandoned,unfinished,ticks;
    }
    private record Engagement(String id,long tick) {}

    public static final class Session {
        private final UUID matchId;
        private final String version;
        private final long startedAtMs;
        private final Map<UUID,Person> people=new HashMap<>();
        private final Map<String,WC> weapons=new HashMap<>();
        private final Map<String,TC> transforms=new HashMap<>();
        private final Map<String,BC> bosses=new HashMap<>();
        private final Map<UUID,Engagement> activeBosses=new HashMap<>();
        private long deaths,finals,unknownDeaths,unknownFinals,dropped;
        private boolean damageObserved;
        private Snapshot finished;

        public Session(UUID matchId,String version,long startedAtMs){
            this.matchId=Objects.requireNonNull(matchId);
            this.version=safeVersion(version);
            this.startedAtMs=Math.max(0,startedAtMs);
        }
        public UUID matchId(){return matchId;}
        public boolean finished(){return finished!=null;}
        public int participantCount(){return people.size();}
        private void drop(){dropped=add(dropped,1);}
        private Person person(UUID player){
            if(finished!=null) return null;
            if(player==null){drop();return null;}
            Person p=people.get(player);
            if(p!=null)return p;
            if(people.size()>=MAX_PLAYERS){drop();return null;}
            p=new Person();people.put(player,p);return p;
        }
        public void participant(UUID player){person(player);}
        public void forfeit(UUID player){Person p=person(player);if(p!=null)p.forfeited=true;}
        private <T> String resolve(Map<String,T> map,String requested,int max){
            String id=key(requested);
            if(map.containsKey(id)||UNKNOWN.equals(id))return id;
            // Reserve the explicit UNKNOWN and OVERFLOW buckets in each dimension.
            if(map.size()>=max-2){drop();return OVERFLOW;}
            return id;
        }
        private WC weapon(Person p,String requested,boolean use){
            String id=resolve(weapons,requested,MAX_WEAPONS);
            WC w=weapons.computeIfAbsent(id,k->new WC());
            if(use)w.uses=add(w.uses,1);
            if(p.weapons.add(id))w.users=add(w.users,1);
            return w;
        }
        /** Call only when an actual weapon attack/use/skill was executed, never from inventory/tick. */
        public void weaponUse(UUID player,String weaponId){
            Person p=person(player);if(p==null||p.forfeited)return;weapon(p,weaponId,true);
        }
        /** Optional actual settled health/absorption loss. Never use planned/pre-mitigation damage. */
        public void damage(UUID player,String weaponId,double amount){
            if(finished!=null)return;
            if(!Double.isFinite(amount)||amount<=0||amount>1_000_000){drop();return;}
            Person p=person(player);if(p==null||p.forfeited)return;
            WC w=weapon(p,weaponId,false);
            w.damageEvents=add(w.damageEvents,1);w.damageMilli=add(w.damageMilli,Math.max(1,Math.round(amount*1000)));
            damageObserved=true;
        }
        /** One event per real death; a later death after legal resurrection is another event. */
        public void kill(UUID killer,String weaponId,boolean finalElimination){
            if(finished!=null)return;
            Person p=person(killer);
            if(p==null||p.forfeited){unattributedDeath(finalElimination);return;}
            String id=resolve(weapons,weaponId,MAX_WEAPONS);
            WC w=weapons.computeIfAbsent(id,k->new WC());
            if(p.weapons.add(id))w.users=add(w.users,1); // a reliable kill is proof of weapon participation
            w.kills=add(w.kills,1);deaths=add(deaths,1);
            if(finalElimination){w.finals=add(w.finals,1);finals=add(finals,1);}
            if(p.killers.add(id))w.killers=add(w.killers,1);
        }
        public void unattributedDeath(boolean finalElimination){
            if(finished!=null)return;
            deaths=add(deaths,1);unknownDeaths=add(unknownDeaths,1);
            if(finalElimination){finals=add(finals,1);unknownFinals=add(unknownFinals,1);}
        }
        /** Call only after a real transformation was entered, not acquisition of its item. */
        public void transformation(UUID player,String transformationId){
            Person p=person(player);if(p==null||p.forfeited)return;
            String id=resolve(transforms,transformationId,MAX_TRANSFORMS);
            TC t=transforms.computeIfAbsent(id,k->new TC());
            t.activations=add(t.activations,1);
            if(p.transforms.add(id))t.users=add(t.users,1);
        }
        public void bossBegin(String bossId,UUID actorEntity,long tick){
            if(finished!=null)return;
            if(actorEntity==null||tick<0){drop();return;}
            if(activeBosses.containsKey(actorEntity))return;
            if(activeBosses.size()>=MAX_ACTIVE_BOSSES){drop();return;}
            String id=resolve(bosses,bossId,MAX_BOSSES);
            BC b=bosses.computeIfAbsent(id,k->new BC());
            b.begins=add(b.begins,1);activeBosses.put(actorEntity,new Engagement(id,tick));
        }
        /** 'killed' false denotes a real disengage/unload or aborted fight, never a completed kill. */
        public void bossEnd(String bossId,UUID actorEntity,long tick,boolean killed){
            if(finished!=null)return;
            Engagement e=activeBosses.get(actorEntity);
            if(e==null)return;
            String requested=key(bossId);
            if(!e.id.equals(requested)&&!OVERFLOW.equals(e.id)){drop();return;}
            if(tick<e.tick){drop();return;}
            activeBosses.remove(actorEntity);
            BC b=bosses.get(e.id);
            if(killed){b.killed=add(b.killed,1);b.ticks=add(b.ticks,tick-e.tick);}
            else b.abandoned=add(b.abandoned,1);
        }
        /**
         * Freezes once. Only matches with validated, non-forfeited winners have a transformation
         * win-rate denominator. A draw, no valid winner, interruption and incomplete match stay separate.
         * The winner set is consulted only for the bounded recorded participants.
         */
        public Snapshot finish(long endedAtMs,Outcome outcome,Set<UUID> winners){
            if(finished!=null)return finished;
            Objects.requireNonNull(outcome);
            Set<UUID> selected=winners==null?Set.of():winners;
            long won=0,forfeited=0;
            for(var entry:people.entrySet()){
                Person p=entry.getValue();
                if(p.forfeited)forfeited++;
                else if(outcome.claimsWinners()&&selected.contains(entry.getKey()))won++;
            }
            boolean official=outcome.claimsWinners()&&won>0;
            for(var entry:people.entrySet()){
                Person p=entry.getValue();
                boolean win=official&&!p.forfeited&&selected.contains(entry.getKey());
                for(String id:p.transforms){
                    TC t=transforms.get(id);
                    if(p.forfeited)t.forfeits=add(t.forfeits,1);
                    else if(official){t.eligible=add(t.eligible,1);if(win)t.winners=add(t.winners,1);}
                }
            }
            for(Engagement e:activeBosses.values()){
                BC b=bosses.get(e.id);b.unfinished=add(b.unfinished,1);
            }
            List<Weapon> w=new ArrayList<>();
            weapons.forEach((id,c)->w.add(new Weapon(id,c.uses,c.users,c.kills,c.finals,c.killers,c.damageEvents,c.damageMilli)));
            w.sort(Comparator.comparing(Weapon::id));
            List<Transformation> t=new ArrayList<>();
            transforms.forEach((id,c)->t.add(new Transformation(id,c.activations,c.users,c.eligible,c.winners,c.forfeits)));
            t.sort(Comparator.comparing(Transformation::id));
            List<Boss> b=new ArrayList<>();
            bosses.forEach((id,c)->b.add(new Boss(id,c.begins,c.killed,c.abandoned,c.unfinished,c.ticks)));
            b.sort(Comparator.comparing(Boss::id));
            finished=new Snapshot(matchId,version,RULES_VERSION,endedAtMs<=startedAtMs?0:endedAtMs-startedAtMs,outcome,official,
                    people.size(),forfeited,won,deaths,finals,unknownDeaths,unknownFinals,dropped,damageObserved,w,t,b);
            // Discard every identity key immediately after freezing. Only immutable aggregated rows remain.
            people.clear();activeBosses.clear();weapons.clear();transforms.clear();bosses.clear();
            return finished;
        }
    }
}