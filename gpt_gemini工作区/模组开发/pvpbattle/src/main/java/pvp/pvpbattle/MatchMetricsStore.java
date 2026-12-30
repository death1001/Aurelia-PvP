package pvp.pvpbattle;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;

/**
 * Local-only lazy single writer. submit() and close() do not touch disk or wait for it.
 * The worker commits one JSON per match, then rebuilds a CSV from retained JSON records.
 * A JSON commit remains recoverable when the independent CSV refresh fails.
 */
public final class MatchMetricsStore implements AutoCloseable {
    public static final int DEFAULT_RETAIN=100, MAX_RETAIN=200, QUEUE_LIMIT=8, RECENT_ID_LIMIT=1024;
    private static final int MAX_FILE_BYTES=512*1024, MAX_ROWS=MatchMetrics.MAX_WEAPONS+MatchMetrics.MAX_TRANSFORMS+MatchMetrics.MAX_BOSSES+1;
    private static final String[] COUNTS={
            "matches","duration_ms","participants","forfeited","winners","deaths","final_eliminations","unattributed_deaths","unattributed_finals","dropped_events","damage_sampled_matches",
            "use_events","unique_users","kills","final_kills","unique_killers","damage_events","damage_milli_hp",
            "activations","eligible_users","winning_users","forfeited_users",
            "engagements","boss_killed","boss_abandoned","boss_unfinished","completed_ticks"
    };
    private static final int N=COUNTS.length;
    private static final Pattern FILE=Pattern.compile("match-[0-9a-f]{32}\\.json");
    private static final Pattern TOKEN=Pattern.compile("[A-Za-z0-9_.:/+~-]{1,128}");
    private static final Pattern HEADER=Pattern.compile("\"(version|rules_version|result_group)\":\"([A-Za-z0-9_.+~-]{1,64})\",?");
    private static final Pattern ROW=Pattern.compile("\\{\"category\":\"(overview|weapon|transformation|boss)\",\"id\":\"([A-Za-z0-9_.:/+~-]{1,128})\",\"counts\":\\[([0-9,]+)]},?");
    private static final Set<String> GROUPS=Set.of("official","draw","no_winner","aborted","incomplete");

    private final Path directory;
    private final int retain;
    private final ThreadPoolExecutor writer;
    private final Set<UUID> pending=ConcurrentHashMap.newKeySet();
    private final AtomicLong accepted=new AtomicLong(),written=new AtomicLong(),duplicates=new AtomicLong(),
            rejected=new AtomicLong(),failures=new AtomicLong(),csvFailures=new AtomicLong();
    private final AtomicReference<String> lastError=new AtomicReference<>("");
    public record Status(long accepted,long written,long duplicates,long rejected,long failures,long csvFailures,
                         int pending,String lastError,boolean closed) {}
    private record Row(String category,String id,long[] counts) {}
    private record Record(String version,String rulesVersion,String group,List<Row> rows) {}
    private record Key(String version,String rulesVersion,String group,String category,String id) {}
    private record Group(String version,String rulesVersion,String group) {}
    private record Saved(Path path,FileTime modified) {}
    public MatchMetricsStore(Path directory){this(directory,DEFAULT_RETAIN);}
    public MatchMetricsStore(Path directory,int retain){
        this.directory=Objects.requireNonNull(directory).toAbsolutePath().normalize();
        if(retain<1||retain>MAX_RETAIN)throw new IllegalArgumentException("retain must be 1.."+MAX_RETAIN);
        this.retain=retain;
        writer=new ThreadPoolExecutor(1,1,0L,TimeUnit.SECONDS,new ArrayBlockingQueue<>(QUEUE_LIMIT),r->{
            Thread t=new Thread(r,"Aurelia-match-metrics");t.setDaemon(true);return t;
        },new ThreadPoolExecutor.AbortPolicy());
    }

    /** true = queued, not a disk success promise. Duplicates already on disk are resolved by writer. */
    public boolean submit(MatchMetrics.Snapshot snapshot){
        if(snapshot==null || writer.isShutdown() || snapshot.weapons().size()>MatchMetrics.MAX_WEAPONS ||
                snapshot.transformations().size()>MatchMetrics.MAX_TRANSFORMS || snapshot.bosses().size()>MatchMetrics.MAX_BOSSES){
            rejected.incrementAndGet();return false;
        }
        // Bounded pending reservation. No disk/serialization on the caller. Multiple callers
        // cannot grow the set unboundedly even if the single writer is stopped.
        synchronized(pending){
            if(pending.contains(snapshot.matchId())){duplicates.incrementAndGet();return false;}
            if(pending.size()>=QUEUE_LIMIT+1){rejected.incrementAndGet();return false;}
            pending.add(snapshot.matchId());
        }
        try{
            writer.execute(()->{
                try{persist(snapshot);}
                catch(IOException|RuntimeException ex){failures.incrementAndGet();remember(ex);}
                finally{pending.remove(snapshot.matchId());}
            });
            accepted.incrementAndGet();return true;
        }catch(RejectedExecutionException ex){pending.remove(snapshot.matchId());rejected.incrementAndGet();return false;}
    }
    public Status status(){return new Status(accepted.get(),written.get(),duplicates.get(),rejected.get(),
            failures.get(),csvFailures.get(),pending.size(),lastError.get(),writer.isShutdown());}
    /** Request a final drain. No synchronous waits, even at Minecraft shutdown. */
    @Override public void close(){writer.shutdown();}
    /** Off-thread tooling/tests only; never call from the Minecraft server thread. */
    public boolean awaitClosed(long timeout,TimeUnit unit)throws InterruptedException{return writer.awaitTermination(timeout,unit);}
    private void remember(Exception ex){lastError.set(ex.getClass().getSimpleName());}

    private static long[] values(long... pairs) {
        long[] c=new long[N];
        for(int i=0;i<pairs.length;i+=2)c[(int)pairs[i]]=Math.max(0,pairs[i+1]);
        return c;
    }
    private static String resultGroup(MatchMetrics.Snapshot s){
        if(s.outcome()==MatchMetrics.Outcome.ABORTED)return "aborted";
        if(s.outcome()==MatchMetrics.Outcome.INCOMPLETE)return "incomplete";
        if(s.outcome()==MatchMetrics.Outcome.DRAW)return "draw";
        return s.officialWinners()?"official":"no_winner";
    }
    private static Record rows(MatchMetrics.Snapshot s){
        List<Row> rows=new ArrayList<>();
        rows.add(new Row("overview",s.outcome().name(),values(
                0,1,1,s.durationMs(),2,s.participants(),3,s.forfeited(),4,s.winners(),5,s.deaths(),6,s.finalEliminations(),
                7,s.unattributedDeaths(),8,s.unattributedFinals(),9,s.droppedEvents(),10,s.damageObserved()?1:0)));
        for(var w:s.weapons())rows.add(new Row("weapon",safeId(w.id()),values(0,1,11,w.useEvents(),12,w.users(),13,w.kills(),
                14,w.finalKills(),15,w.killers(),16,w.damageEvents(),17,w.damageMilliHp())));
        for(var t:s.transformations())rows.add(new Row("transformation",safeId(t.id()),values(0,1,18,t.activationEvents(),12,t.users(),
                19,t.eligibleUsers(),20,t.winningUsers(),21,t.forfeitedUsers())));
        for(var b:s.bosses())rows.add(new Row("boss",safeId(b.id()),values(0,1,22,b.engagements(),23,b.killed(),
                24,b.abandoned(),25,b.unfinished(),26,b.completedTicks())));
        return new Record(s.version(),s.rulesVersion(),resultGroup(s),rows);
    }
    private static String safeId(String id){return id!=null&&TOKEN.matcher(id).matches()?id:"unknown";}
    private static String fileName(UUID id){return "match-"+id.toString().replace("-","")+".json";}
    private void persist(MatchMetrics.Snapshot s)throws IOException{
        Files.createDirectories(directory);
        if(!Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS))throw new IOException("not a regular metrics directory");
        Path target=directory.resolve(fileName(s.matchId()));
        String token=s.matchId().toString().replace("-","");
        LinkedHashSet<String> seen=readRecentIds();
        if(seen.contains(token)||Files.exists(target,LinkOption.NOFOLLOW_LINKS)){
            // Never replace an already committed match; also reject replays of recently pruned IDs.
            duplicates.incrementAndGet();
        }else{
            Record r=rows(s);
            atomicWrite(target,encode(s.matchId(),r),false);written.incrementAndGet();
        }
        if(seen.add(token)){
            while(seen.size()>RECENT_ID_LIMIT)seen.remove(seen.iterator().next());
            try{writeRecentIds(seen);}
            catch(IOException|RuntimeException ex){
                // Keep the JSON commit and bound storage even if the dedup index failed.
                failures.incrementAndGet();remember(ex);
            }
        }
        try{rebuildCsv();}
        catch(IOException|RuntimeException ex){csvFailures.incrementAndGet();remember(ex);}
    }
    private LinkedHashSet<String> readRecentIds()throws IOException{
        Path path=directory.resolve("recent-match-ids.json");
        LinkedHashSet<String> ids=new LinkedHashSet<>();
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return ids;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>64*1024)
            throw new IOException("invalid recent ID index");
        try(BufferedReader reader=Files.newBufferedReader(path,StandardCharsets.UTF_8)){
            String line;boolean began=false,ended=false;
            while((line=reader.readLine())!=null){
                if(!began&&line.equals("[")){began=true;continue;}
                if(began&&!ended&&line.equals("]")){ended=true;continue;}
                if(!began||ended||!line.matches("\"[0-9a-f]{32}\",?")||ids.size()>=RECENT_ID_LIMIT)
                    throw new IOException("invalid recent ID index");
                ids.add(line.substring(1,33));
            }
            if(!began||!ended)throw new IOException("invalid recent ID index");
        }
        return ids;
    }
    private void writeRecentIds(Set<String> ids)throws IOException{
        StringBuilder b=new StringBuilder("[\n");boolean first=true;
        for(String id:ids){if(!first)b.append(",\n");first=false;b.append('"').append(id).append('"');}
        b.append("\n]\n");
        atomicWrite(directory.resolve("recent-match-ids.json"),b.toString(),true);
    }
    private static String encode(UUID id,Record r){
        StringBuilder b=new StringBuilder(1024);
        b.append("{\n\"schema\":1,\n\"match_id\":\"").append(id.toString().replace("-","")).append("\",\n")
                .append("\"version\":\"").append(r.version).append("\",\n\"rules_version\":\"").append(r.rulesVersion)
                .append("\",\n\"result_group\":\"").append(r.group).append("\",\n\"count_columns\":[\"")
                .append(String.join("\",\"",COUNTS)).append("\"],\n\"rows\":[\n");
        boolean first=true;
        for(Row row:r.rows){
            if(!first)b.append(",\n");first=false;
            b.append("{\"category\":\"").append(row.category).append("\",\"id\":\"").append(row.id).append("\",\"counts\":[");
            for(int i=0;i<N;i++){if(i>0)b.append(',');b.append(row.counts[i]);}
            b.append("]}");
        }
        return b.append("\n]\n}\n").toString();
    }
    private void atomicWrite(Path target,String content,boolean replace)throws IOException{
        Path temp=Files.createTempFile(directory,".matchmetrics-",".tmp");
        try{
            Files.writeString(temp,content,StandardCharsets.UTF_8,StandardOpenOption.TRUNCATE_EXISTING);
            if(replace)Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(temp);}
    }
    /** Strictly read only our compact numeric schema, never load bytes from arbitrary files/symlinks. */
    private static Record decode(Path file)throws IOException{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>MAX_FILE_BYTES)throw new IOException("bad metrics file");
        String version=null,rules=null,group=null;
        boolean schema=false,columns=false;
        int overview=0;
        List<Row> rows=new ArrayList<>();
        String expectedColumns="\"count_columns\":[\""+String.join("\",\"",COUNTS)+"\"],";
        try(BufferedReader reader=Files.newBufferedReader(file,StandardCharsets.UTF_8)){
            String line;
            while((line=reader.readLine())!=null){
                if(line.equals("\"schema\":1,"))schema=true;
                if(line.equals(expectedColumns))columns=true;
                Matcher h=HEADER.matcher(line);
                if(h.matches()){
                    switch(h.group(1)){case "version"->version=h.group(2);case "rules_version"->rules=h.group(2);case "result_group"->group=h.group(2);}
                    continue;
                }
                Matcher row=ROW.matcher(line);
                if(row.matches()){
                    if(rows.size()>=MAX_ROWS)throw new IOException("too many rows");
                    String[] parts=row.group(3).split(",",-1);
                    if(parts.length!=N)throw new IOException("bad counts");
                    long[] c=new long[N];
                    for(int i=0;i<N;i++)c[i]=Long.parseLong(parts[i]);
                    if(row.group(1).equals("overview"))overview++;
                    rows.add(new Row(row.group(1),row.group(2),c));
                }else if(line.startsWith("{\"category\""))throw new IOException("bad row");
            }
        }catch(NumberFormatException ex){throw new IOException("invalid counts",ex);}
        if(!schema||!columns||version==null||rules==null||!GROUPS.contains(group)||overview!=1)throw new IOException("bad metrics schema");
        return new Record(version,rules,group,List.copyOf(rows));
    }
    /** Keep only our regular snapshots, at most retain. Enumeration is streaming and memory bounded. */
    private List<Path> latest()throws IOException{
        Comparator<Saved> age=Comparator.comparing(Saved::modified).thenComparing(x->x.path.getFileName().toString());
        PriorityQueue<Saved> keep=new PriorityQueue<>(age);
        try(DirectoryStream<Path> list=Files.newDirectoryStream(directory)){
            for(Path p:list){
                if(!FILE.matcher(p.getFileName().toString()).matches()||!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))continue;
                keep.add(new Saved(p,Files.getLastModifiedTime(p,LinkOption.NOFOLLOW_LINKS)));
                if(keep.size()>retain)Files.deleteIfExists(keep.remove().path);
            }
        }
        return keep.stream().sorted(age).map(Saved::path).toList();
    }
    private void rebuildCsv()throws IOException{
        List<Path> files=latest();
        // Bound keys by retained snapshot limit * per-match row limit. No player keys.
        Map<Key,long[]> sum=new HashMap<>();
        int corrupt=0;
        for(Path f:files){
            Record r;
            try{r=decode(f);}catch(IOException|RuntimeException ex){corrupt++;continue;}
            for(Row row:r.rows){
                Key k=new Key(r.version,r.rulesVersion,r.group,row.category,row.id);
                long[] into=sum.computeIfAbsent(k,x->new long[N]);
                for(int i=0;i<N;i++)into[i]=MatchMetrics.add(into[i],row.counts[i]);
            }
        }
        Map<Group,long[]> totals=new HashMap<>();
        for(var entry:sum.entrySet()){
            Key k=entry.getKey();
            if(!k.category.equals("overview"))continue;
            long[] totalsForGroup=totals.computeIfAbsent(new Group(k.version,k.rulesVersion,k.group),g->new long[N]);
            for(int i=0;i<N;i++)totalsForGroup[i]=MatchMetrics.add(totalsForGroup[i],entry.getValue()[i]);
        }
        // UTF-8 BOM permits Excel to display UTF-8. Values contain only controlled tokens;
        // no spreadsheet formula injection, raw player names, UUIDs or coordinates.
        StringBuilder csv=new StringBuilder("\uFEFF");
        csv.append("version,rules_version,result_group,category,id,").append(String.join(",",COUNTS))
                .append(",group_participant_slots,group_deaths,group_attributed_deaths,weapon_user_rate_pct,weapon_kill_share_pct,observed_damage_hp,unique_user_kill_rate_pct,transformation_win_rate_pct,mean_completed_boss_seconds,corrupt_snapshots_skipped\n");
        var sorted=new ArrayList<>(sum.keySet());
        sorted.sort(Comparator.comparing(Key::version).thenComparing(Key::rulesVersion).thenComparing(Key::group)
                .thenComparing(Key::category).thenComparing(Key::id));
        for(Key k:sorted){
            long[] c=sum.get(k);
            csv.append(csvToken(k.version)).append(',').append(csvToken(k.rulesVersion)).append(',').append(k.group).append(',')
                    .append(k.category).append(',').append(csvToken(k.id));
            for(long v:c)csv.append(',').append(v);
            long[] t=totals.get(new Group(k.version,k.rulesVersion,k.group));
            if(t==null)t=new long[N];
            long attributed=Math.max(0,t[5]-t[7]);
            boolean weapon=k.category.equals("weapon");boolean knownWeapon=weapon&&!k.id.equals("unknown")&&!k.id.equals("overflow");
            csv.append(',').append(t[2]).append(',').append(t[5]).append(',').append(attributed)
                    .append(',').append(knownWeapon?ratio(c[12],t[2],100):"")
                    .append(',').append(weapon?ratio(c[13],attributed,100):"")
                    .append(',').append(weapon&&c[16]>0?ratio(c[17],1,0.001):"")
                    .append(',').append(knownWeapon?ratio(c[15],c[12],100):"")
                    .append(',').append(k.category.equals("transformation")?ratio(c[20],c[19],100):"")
                    .append(',').append(k.category.equals("boss")?ratio(c[26],c[23],0.05):"")
                    .append(',').append(corrupt).append('\n');
        }
        // Always preserve a readable report status even when all files were corrupt.
        if(sorted.isEmpty()&&corrupt>0){
            csv.append("unknown,unknown,incomplete,overview,report_status");
            for(int i=0;i<N;i++)csv.append(",0");
            csv.append(",0,0,0,,,,,,,").append(corrupt).append('\n');
        }
        atomicWrite(directory.resolve("summary.csv"),csv.toString(),true);
        if(corrupt>0){csvFailures.incrementAndGet();lastError.set("corrupt_snapshot");}
    }
    private static String csvToken(String token){
        // All metadata is already constrained; protection for tokens interpreted by Excel.
        return token.startsWith("+")||token.startsWith("-")||token.startsWith("=")||token.startsWith("@")?"'"+token:token;
    }
    private static String ratio(long num,long den,double scale){
        return den==0?"":String.format(Locale.ROOT,"%.2f",(double)num/den*scale);
    }
}