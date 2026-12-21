package pvp.guandao;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import pvp.guandao.compat.EpicMotions;

public final class Motions {
    public enum Clip { SWEEP, REVERSAL, DRAG, LIFT, BACKCUT, CLEAVE }
    private static boolean epic;
    static void install(IEventBus bus){
        epic=ModList.get().getModContainerById("epicfight")
            .map(m->"20.14.17".equals(m.getModInfo().getVersion().toString())).orElse(false);
        if(epic)EpicMotions.register(bus);
    }
    static void start(ServerPlayer p,Magic.State s,Clip clip){
        s.clip=epic&&EpicMotions.play(p,clip)?clip:null;
    }
    static boolean playing(ServerPlayer p,Clip clip){
        return epic&&EpicMotions.playing(p,clip);
    }
    static void stop(ServerPlayer p,Magic.State s){
        if(s.clip!=null)EpicMotions.stop(p,s.clip);
        if(s.action!=0||s.clip!=null)Net.flight(p,0,s,p.position(),0);
        s.clip=null;
    }
}
