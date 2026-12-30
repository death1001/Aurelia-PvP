package pvp.pvpbattle;

import java.util.*;

/** Short-lived, server-local ledger. One entry per actual settled hit, not per attempted attack. */
final class RecapBook {
    static final int WINDOW = 160, LIMIT = 256;
    record Hit(long tick, String label, float hp, float shield) {}
    record Row(String label,double hp,double shield) {double amount(){return hp+shield;}}
    record Report(List<Row> rows,double hp,double shield,boolean partial) {}
    private final ArrayDeque<Hit> tail=new ArrayDeque<>();
    private long clipped=Long.MIN_VALUE;
    void add(long tick,String label,float hp,float shield) {
        if(!Float.isFinite(hp)||!Float.isFinite(shield)||hp<0||shield<0||(hp<=0&&shield<=0)) return;
        prune(tick);
        if(tail.size()>=LIMIT) clipped=tail.removeFirst().tick();
        tail.addLast(new Hit(tick,label,hp,shield));
    }
    private void prune(long t){while(!tail.isEmpty() && t-tail.getFirst().tick()>=WINDOW)tail.removeFirst();}
    Report finish(long t){
        prune(t);double hp=0,shield=0;
        Map<String,double[]> sums=new LinkedHashMap<>();
        for(Hit h:tail){hp+=h.hp();shield+=h.shield();double[] n=sums.computeIfAbsent(h.label(),k->new double[2]);n[0]+=h.hp();n[1]+=h.shield();}
        var rows=sums.entrySet().stream().map(e->new Row(e.getKey(),e.getValue()[0],e.getValue()[1]))
            .sorted(Comparator.comparingDouble(Row::amount).reversed().thenComparing(Row::label)).limit(3).toList();
        return new Report(rows,hp,shield,clipped!=Long.MIN_VALUE && t-clipped<WINDOW);
    }
}