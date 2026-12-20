package pvp.excalibur;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;
/** Optional isolated-world runner; never packaged in the release artifact. */
@Mod.EventBusSubscriber(modid="excalibur")
public final class ProductionFixture {
    private static boolean started;
    private static final TreeMap<Long,Runnable> jobs=new TreeMap<>();
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(!Boolean.getBoolean("excalibur.qa")||e.phase!=TickEvent.Phase.END)return;
        var s=e.getServer();long now=s.getTickCount();
        try{
            if(!started&&now>6){started=true;s.getWorldData().overworldData().setGameTime(Math.max(48000,s.overworld().getGameTime()));WorldChecks.spells(new WorldChecks.Fixture(){
                public ServerLevel getLevel(){return s.overworld();}public BlockPos absolutePos(BlockPos p){return p;}
                public void runAfterDelay(long n,Runnable r){jobs.put(now+n,r);}
                public void succeed(){LogUtils.getLogger().info("SABER QA COMPLETE");s.halt(false);}
                public void assertTrue(boolean b,String msg){if(!b)throw new AssertionError(msg);}
            });}
            while(!jobs.isEmpty()&&jobs.firstKey()<=now)jobs.pollFirstEntry().getValue().run();
        }catch(Throwable t){LogUtils.getLogger().error("SABER QA FAILED",t);jobs.clear();s.halt(false);}
    }
}
