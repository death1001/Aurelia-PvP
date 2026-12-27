package pvp.training;
import java.util.Locale;

/** One player's burst; time is in server ticks. */
final class Meter {
    long start,last;
    double total,peak,recent;
    int hits;
    private String summary;
    void hit(long now, float amount) {
        if (!Float.isFinite(amount) || amount<=0) return;
        if(hits==0 || now-last>=100 || now<last) {
            start=now;
            hits=0;
            total=peak=0;
        }
        last=now;
        hits++;
        summary=null;
        recent=amount;
        total+=amount;
        peak=Math.max(peak,amount);
    }
    double seconds(){return Math.max(1,(last-start+1)/20.0);}
    double dps(){return total/seconds();}
    String brief(){if(summary==null)summary=String.format(Locale.ROOT,"§e%.1f §7│ §b%.1f DPS §7│ §f%d击 §7│ §6Σ %.1f",recent,dps(),hits,total);return summary;}
    String report(){return String.format(Locale.ROOT,"§6总伤 %.2f  §bDPS %.2f  §f%d 击  §e最高 %.2f  §7用时 %.2f 秒",total,dps(),hits,peak,seconds());}
}
