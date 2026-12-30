package pvp.pvpbattle;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Dependency-free test main, no Minecraft world, no Forge, no external paths. */
public final class MatchMetricsTest {
    private static int checks;
    private static void ok(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private static UUID id(int n){return new UUID(0x13579ace02468bdfL,n);}
    private static MatchMetrics.Session session(int n){return new MatchMetrics.Session(id(n),"1.3.2",100);}
    private static MatchMetrics.Weapon weapon(MatchMetrics.Snapshot s,String key){
        return s.weapons().stream().filter(x->x.id().equals(key)).findFirst().orElseThrow();
    }
    private static MatchMetrics.Transformation morph(MatchMetrics.Snapshot s,String key){
        return s.transformations().stream().filter(x->x.id().equals(key)).findFirst().orElseThrow();
    }
    private static void semantics(){
        UUID a=id(10000),b=id(10001),c=id(10002),d=id(10003),entity=id(10004);
        var s=session(1);
        s.participant(a);s.participant(a);s.participant(b);s.participant(c);s.participant(d);
        s.weaponUse(a,"aurelia:sword");s.weaponUse(a,"aurelia:sword");s.weaponUse(b,"aurelia:sword");
        s.kill(a,"aurelia:sword",false);s.kill(a,"aurelia:sword",true);
        s.kill(b,null,true);s.unattributedDeath(false);
        s.damage(a,"aurelia:sword",2.75);s.damage(a,"aurelia:sword",0.25);
        s.damage(a,"aurelia:sword",Double.NaN);s.transformation(a,"aurelia:king");s.transformation(a,"aurelia:king");
        s.transformation(b,"aurelia:king");s.transformation(c,"aurelia:king");s.forfeit(c);
        s.bossBegin("aurelia:boss",entity,100);s.bossBegin("aurelia:boss",entity,101);
        s.bossEnd("aurelia:boss",entity,99,true);s.bossEnd("aurelia:boss",entity,200,true);
        s.bossEnd("aurelia:boss",entity,300,true);s.bossBegin("aurelia:boss",entity,300);
        s.bossEnd("aurelia:boss",entity,400,false);s.bossBegin("aurelia:boss",entity,500);
        var snap=s.finish(1_100,MatchMetrics.Outcome.NORMAL,Set.of(a,c));
        ok(snap.durationMs()==1000&&snap.participants()==4&&snap.forfeited()==1&&snap.winners()==1,"unique, forfeit");
        ok(snap.officialWinners()&&snap.deaths()==4&&snap.finalEliminations()==2&&snap.unattributedDeaths()==1,"death attribution");
        var w=weapon(snap,"aurelia:sword");
        ok(w.useEvents()==3&&w.users()==2&&w.kills()==2&&w.finalKills()==1&&w.killers()==1,"weapon metrics");
        ok(w.damageEvents()==2&&w.damageMilliHp()==3000&&snap.damageObserved(),"settled contribution");
        ok(weapon(snap,"unknown").kills()==1&&weapon(snap,"unknown").useEvents()==0,"unknown weapon");
        var t=morph(snap,"aurelia:king");
        ok(t.activationEvents()==4&&t.users()==3&&t.eligibleUsers()==2&&t.winningUsers()==1&&t.forfeitedUsers()==1,"eligible transformation denominator");
        var boss=snap.bosses().get(0);
        ok(boss.engagements()==3&&boss.killed()==1&&boss.abandoned()==1&&boss.unfinished()==1&&boss.completedTicks()==100,"boss timing");
        ok(snap.droppedEvents()==2,"invalid damage and backwards tick");
        s.kill(a,"aurelia:sword",true);s.weaponUse(a,"aurelia:other");
        ok(s.finish(9999,MatchMetrics.Outcome.DRAW,Set.of())==snap,"idempotent freeze, post-finish ignored");
        try{snap.weapons().clear();throw new AssertionError("mutable");}catch(UnsupportedOperationException expected){checks++;}
        for(var outcome:List.of(MatchMetrics.Outcome.DRAW,MatchMetrics.Outcome.ABORTED,MatchMetrics.Outcome.INCOMPLETE,MatchMetrics.Outcome.NORMAL)){
            var other=session(100+outcome.ordinal());other.participant(a);other.transformation(a,"aurelia:king");
            var ss=other.finish(200,outcome,Set.of(b));var ts=morph(ss,"aurelia:king");
            ok(!ss.officialWinners()&&ts.users()==1&&ts.eligibleUsers()==0&&ts.winningUsers()==0&&!ss.damageObserved(),"no-winner / excluded outcomes "+outcome);
        }
    }
    private static void bounds(){
        var s=session(2);UUID a=id(20000);
        for(int i=0;i<MatchMetrics.MAX_PLAYERS+20;i++)s.participant(id(20000+i));
        for(int i=0;i<MatchMetrics.MAX_WEAPONS+30;i++)s.weaponUse(a,"aurelia:w"+i);
        for(int i=0;i<MatchMetrics.MAX_TRANSFORMS+30;i++)s.transformation(a,"aurelia:t"+i);
        for(int i=0;i<MatchMetrics.MAX_ACTIVE_BOSSES+30;i++)s.bossBegin("aurelia:b"+i,id(30000+i),0);
        s.weaponUse(a,"invalid player name");s.transformation(a,"invalid");
        long now=System.nanoTime();
        for(int i=0;i<100_000;i++)s.weaponUse(a,"aurelia:w0");
        long elapsed=System.nanoTime()-now;
        var snap=s.finish(200,MatchMetrics.Outcome.ABORTED,Set.of());
        ok(snap.participants()==MatchMetrics.MAX_PLAYERS&&snap.weapons().size()<=MatchMetrics.MAX_WEAPONS&&
                snap.transformations().size()<=MatchMetrics.MAX_TRANSFORMS&&snap.bosses().size()<=MatchMetrics.MAX_BOSSES,"bounded dimensions");
        ok(weapon(snap,"overflow").users()==1&&weapon(snap,"unknown").users()==1,"unique cap buckets");
        ok(weapon(snap,"aurelia:w0").users()==1&&weapon(snap,"aurelia:w0").useEvents()==100001,"100k events, O(1) dedup");
        ok(snap.droppedEvents()>70,"cap omissions observable");
        System.out.println("100k repeated events: "+elapsed/1_000_000+" ms");
    }
    private static MatchMetrics.Snapshot snapshot(int n,String version){
        var s=new MatchMetrics.Session(id(n),version,0);
        UUID player=id(9876543);s.participant(player);s.weaponUse(player,"aurelia:sword");s.kill(player,"aurelia:sword",true);
        s.transformation(player,"aurelia:king");
        return s.finish(5000,MatchMetrics.Outcome.NORMAL,Set.of(player));
    }
    private static void store(Path root)throws Exception{
        Path data=root.resolve("metrics");
        var initial=new MatchMetricsStore(data,2);
        ok(!Files.exists(data),"constructor lazy");
        ok(initial.submit(snapshot(201,"1.3.2")),"first submission");
        initial.submit(snapshot(201,"1.3.2"));
        initial.close();ok(initial.awaitClosed(10,TimeUnit.SECONDS),"drain");
        ok(initial.status().written()==1&&initial.status().duplicates()==1&&initial.status().failures()==0&&initial.status().csvFailures()==0,"duplicate once");
        String json=Files.readString(data.resolve("match-"+id(201).toString().replace("-","")+".json"),StandardCharsets.UTF_8);
        ok(!json.contains(id(9876543).toString())&&!json.contains(id(9876543).toString().replace("-","")),"no player UUID persistence");
        var restart=new MatchMetricsStore(data,2);
        ok(restart.submit(snapshot(201,"1.3.2")),"disk duplicate enqueues");
        restart.submit(snapshot(202,"1.3.3"));
        restart.submit(snapshot(203,"1.3.3"));
        restart.close();ok(restart.awaitClosed(10,TimeUnit.SECONDS),"restart drain");
        ok(restart.status().duplicates()==1&&restart.status().written()==2&&restart.status().failures()==0&&restart.status().csvFailures()==0,"restart dedup");
        try(var files=Files.list(data)){ok(files.filter(x->x.getFileName().toString().startsWith("match-")&&x.getFileName().toString().endsWith(".json")).count()==2,"retention");}
        String csv=Files.readString(data.resolve("summary.csv"),StandardCharsets.UTF_8);
        ok(csv.contains("1.3.3,1,official,weapon,aurelia:sword,2,")&&csv.contains("1.3.3,1,official,transformation,aurelia:king,2,")&&csv.contains("100.00"),"aggregate and ratios");
        ok(!csv.contains("1.3.2,1,official"),"pruned prior version");
        var oldReplay=new MatchMetricsStore(data,2);
        oldReplay.submit(snapshot(201,"1.3.2"));oldReplay.close();
        ok(oldReplay.awaitClosed(10,TimeUnit.SECONDS)&&oldReplay.status().duplicates()==1&&oldReplay.status().written()==0,
                "recent pruned match cannot be replayed");
        try(var files=Files.list(data)){ok(files.noneMatch(x->x.getFileName().toString().endsWith(".tmp")),"no temp trash");}
        var bad=root.resolve("blocked");Files.writeString(bad,"not directory");
        var broken=new MatchMetricsStore(bad,2);ok(broken.submit(snapshot(204,"1.3.3")),"failure queued");
        broken.close();ok(broken.awaitClosed(10,TimeUnit.SECONDS)&&broken.status().failures()==1,"write fault isolated");
        ok(!broken.submit(snapshot(205,"1.3.3"))&&broken.status().rejected()==1,"after close rejects");
        var csvFail=root.resolve("csvfault");Files.createDirectories(csvFail.resolve("summary.csv"));
        var degraded=new MatchMetricsStore(csvFail,2);degraded.submit(snapshot(206,"1.3.3"));degraded.close();
        ok(degraded.awaitClosed(10,TimeUnit.SECONDS)&&degraded.status().written()==1&&degraded.status().csvFailures()==1,"JSON commit survives CSV fault");
        Files.delete(csvFail.resolve("summary.csv"));
        var retry=new MatchMetricsStore(csvFail,2);retry.submit(snapshot(206,"1.3.3"));retry.close();
        ok(retry.awaitClosed(10,TimeUnit.SECONDS)&&retry.status().duplicates()==1&&retry.status().csvFailures()==0&&Files.isRegularFile(csvFail.resolve("summary.csv")),"CSV recovery on duplicate");
    }
    public static void main(String[] args)throws Exception{
        semantics();bounds();
        Path temp=Files.createTempDirectory("aurelia-metrics-qa-");
        try{store(temp);}finally{
            // Delete only the directory created for this test; do not follow symlinks.
            try(var stream=Files.walk(temp)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
        }
        System.out.println("MatchMetricsTest PASS "+checks+" checks");
    }
}