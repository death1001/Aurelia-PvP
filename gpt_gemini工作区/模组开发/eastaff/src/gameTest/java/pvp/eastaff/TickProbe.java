package pvp.eastaff;
import java.util.*;
import com.mojang.logging.LogUtils;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
/** Test-only, no production instrumentation or profiler dependency. */
public final class TickProbe {
    private long start;
    private final List<Long> ns=new ArrayList<>();
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void begin(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.START)start=System.nanoTime();}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void end(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END&&start!=0){ns.add(System.nanoTime()-start);start=0;}}
    public void report(){if(ns.isEmpty())throw new AssertionError("no measured server ticks");Collections.sort(ns);
        LogUtils.getLogger().info("EA PERF two concurrent storms, full Forge ServerTickEvent workload n={} p50={}ms p95={}ms max={}ms",ns.size(),at(.50),at(.95),at(1));}
    private String at(double p){return String.format(Locale.ROOT,"%.3f",ns.get(Math.max(0,(int)Math.ceil(ns.size()*p)-1))/1e6);}
}
