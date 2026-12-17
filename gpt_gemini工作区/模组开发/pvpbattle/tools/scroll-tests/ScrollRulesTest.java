package pvp.pvpbattle;

import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntUnaryOperator;

public final class ScrollRulesTest {
    static final UUID A=new UUID(1,1),B=new UUID(2,2),C=new UUID(3,3),N=new UUID(4,4),N2=new UUID(5,5);
    static int checks;
    static void ok(String label,boolean yes) {
        checks++; if (!yes) throw new AssertionError(label);
        System.out.println("PASS "+label);
    }
    static ScrollRules.View v(UUID id,String team,boolean enrolled,boolean alive,boolean spect,boolean playing,boolean elim,boolean pending,long death) {
        return new ScrollRules.View(id,team,enrolled,alive,spect,playing,elim,pending,death);
    }
    record Pending(ScrollRules.Ticket ticket) implements ScrollRules.Pending {}
    public static void main(String[] args) {
        var caster=v(A,"t1",true,true,false,true,false,false,0);
        var ally=v(B,"t1",true,true,false,true,false,false,0);
        var enemy=v(C,"t2",true,true,false,true,false,false,0);
        var spect=v(B,"t1",true,true,true,false,false,false,0);
        var dead=v(B,"t1",true,true,true,false,true,false,7);
        ok("live enemy in same world",ScrollRules.opponent(caster,enemy,true,false));
        ok("own team excluded",!ScrollRules.opponent(caster,ally,true,false));
        ok("vanilla/mod-friendly relation vetoes enemy",!ScrollRules.opponent(caster,enemy,true,true));
        ok("self excluded",!ScrollRules.opponent(caster,caster,true,false));
        ok("different dimension",!ScrollRules.opponent(caster,enemy,false,false));
        ok("legitimate late elimination",ScrollRules.revivable(caster,dead,true,false));
        ok("natural respawn still open",!ScrollRules.revivable(caster,dead,true,true));
        ok("ordinary spectator",!ScrollRules.revivable(caster,spect,true,false));
        ok("living teammate",!ScrollRules.revivable(caster,ally,true,false));
        ok("wrong world",!ScrollRules.revivable(caster,dead,false,false));
        ok("wrong team",!ScrollRules.revivable(enemy,dead,true,false));
        ok("self even when spoofed",!ScrollRules.revivable(caster,v(A,"t1",true,true,true,false,true,false,7),true,false));
        ok("outsider",!ScrollRules.revivable(caster,v(B,"t1",false,true,true,false,true,false,7),true,false));
        ok("death screen before spectator respawn",!ScrollRules.revivable(caster,v(B,"t1",true,false,false,true,true,false,7),true,false));
        ok("early death pending",!ScrollRules.revivable(caster,v(B,"t1",true,true,true,false,true,true,7),true,false));
        ok("cutoff crossed mid-death or missing receipt",!ScrollRules.revivable(caster,v(B,"t1",true,true,true,false,true,false,0),true,false));
        ok("inactive caster denied",!ScrollRules.revivable(spect,dead,true,false));
        ok("solo UUIDs are different teams",ScrollRules.opponent(v(A,"solo:"+A,true,true,false,true,false,false,0),v(B,"solo:"+B,true,true,false,true,false,false,0),true,false));
        var seen=new int[3]; var rnd=new Random(21354);
        for (int i=0;i<9000;i++) seen[ScrollRules.shuffled(List.of(0,1,2),rnd::nextInt).get(0)]++;
        ok("seeded uniform candidate order "+Arrays.toString(seen),Arrays.stream(seen).allMatch(n->n>2700 && n<3300));
        var pos=ScrollRules.nearby(0,62,0,new Random(711)::nextInt,(x,y,z)->x==2 && z==1 && y==64);
        ok("second level floor candidate",new ScrollRules.Cell(2,64,1).equals(pos));
        var visited=new HashSet<ScrollRules.Cell>();
        ok("bounded unique ring; never anchor",ScrollRules.nearby(0,62,0,new Random(7)::nextInt,(x,y,z)->{
             if (!visited.add(new ScrollRules.Cell(x,y,z)) || x*x+z*z<4 || x*x+z*z>16 || Math.abs(y-62)>3) throw new AssertionError("bounds");
             return false;
        })==null && visited.size()==280);
        ok("storm center valid",ScrollRules.inCircle(0,0,0,0,5,0.425));
        ok("storm contains whole standing box",!ScrollRules.inCircle(4.8,0,0,0,5,0.425));
        ok("final circle zero unsafe",!ScrollRules.inCircle(0,0,0,0,0,0.425));
        var pending=new HashMap<UUID,Long>(); pending.put(B,7L);
        var tk=new ScrollRules.Ticket(N,4,500,pending);
        pending.put(C,9L);
        ok("authorized selection",tk.matches(N,4,499,B,7));
        ok("expiration exclusive",!tk.matches(N,4,500,B,7));
        ok("prior round",!tk.matches(N,5,300,B,7));
        ok("old elimination generation",!tk.matches(N,4,300,B,8));
        ok("unoffered selection / immutable roster",!tk.matches(N,4,300,C,9));
        ok("no token reuse across users",!tk.matches(N2,4,300,B,7));
        var book=new ScrollRules.Book<Pending>(); var menu=new Pending(tk);
        book.put(A,menu);
        ok("other player cannot take",book.take(C,N)==null);
        ok("invalid nonce leaves legitimate menu",book.take(A,N2)==null && book.take(A,N)==menu);
        ok("server rejects duplicate click",book.take(A,N)==null);
        book.put(A,menu);book.put(C,menu);book.invalidate(B);
        ok("teammate logout, dimension or prior revival clears both menus",book.take(A,N)==null && book.take(C,N)==null);
        book.put(A,menu);book.prune((id,m)->true);
        ok("hand/slot/timeout invalidation",book.take(A,N)==null);
        book.put(A,menu);book.reset();
        ok("stop/victory clears menu",book.take(A,N)==null);
        AtomicInteger charges=new AtomicInteger(); AtomicBoolean stillEliminated=new AtomicBoolean(true);
        ok("no safe spot or veto = no charge",!ScrollRules.commit(()->false,charges::incrementAndGet) && charges.get()==0);
        boolean first=ScrollRules.commit(()->stillEliminated.compareAndSet(true,false),charges::incrementAndGet);
        boolean second=ScrollRules.commit(()->stillEliminated.compareAndSet(true,false),charges::incrementAndGet);
        ok("two sequential server confirmations: one revival, one debit", first && !second && charges.get()==1);
        System.out.println("ASSERTIONS="+checks);
    }
}
