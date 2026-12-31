package pvp.pvpbattle;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Included ONLY with -PmatchPlacementQA. Launcher is responsible for screenshot completion and shutdown. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class CombinedHotfixQA {
    private static int ready; private static boolean prepared,finished;
    private static void invoke(String cls,MinecraftServer s)throws Exception{Class.forName(cls).getMethod("run",MinecraftServer.class).invoke(null,s);}
    private static void fail(String group,Throwable t){System.err.println("[COMBINED_HOTFIX_FAIL] "+group+" "+t);t.printStackTrace();}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(finished||!Boolean.getBoolean("aurelia.combinedQA")||e.phase!=TickEvent.Phase.END)return;
        var s=e.getServer();if(s.getPlayerCount()==0)return;
        if(!FMLPaths.GAMEDIR.get().toString().contains(".work")||!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("HotfixTrial"))return;
        if(++ready<100)return;
        if(!prepared){
            prepared=true;
            try{MatchPlacementQA.remote(s);return;}
            catch(Throwable t){fail("remote-setup",t);}
        }else if(!MatchPlacementQA.ready(s)&&ready<700)return;
        finished=true;
        try{
            if(!MatchPlacementQA.ready(s))throw new AssertionError("court and loot chunks not entity-ticking");
            MatchPlacementQA.run(s);
        }catch(Throwable t){fail("placement",t);}finally{MatchPlacementQA.release(s);}
        try{invoke("pvp.dodge.PriorityQA",s);}catch(Throwable t){fail("dodge",t);}
        try{invoke("pvp.damagepop.FeedAttributionQA",s);}catch(Throwable t){fail("damage",t);}
        System.out.println("[COMBINED_HOTFIX_DISPATCHED] waiting for client DamageFeed screenshot and assertions");
    }
}
