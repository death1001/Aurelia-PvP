package pvp.excalibur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import pvp.excalibur.compat.EpicMotions;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-owned presentation. No pose, animation event or packet grants gameplay effects. */
public final class Motions {
    public enum Clip { WIND, GUARD, RIPOSTE, LIGHT }
    private record Active(Clip clip,int slot,ItemStack item){}
    private static final Map<ServerPlayer,Active> active = new WeakHashMap<>();
    private static boolean epic;
    private Motions(){}
    static void install(IEventBus bus){
        epic=ModList.get().getModContainerById("epicfight")
            .map(m->"20.14.17".equals(m.getModInfo().getVersion().toString())).orElse(false);
        if(epic)EpicMotions.register(bus);
    }
    static void start(ServerPlayer p,Clip clip){
        if(epic&&EpicMotions.play(p,clip)){
            active.put(p,new Active(clip,p.getInventory().selected,p.getMainHandItem()));
        }else if(clip!=Clip.LIGHT){
            p.swing(InteractionHand.MAIN_HAND,true);
        }
    }
    static void charge(ServerPlayer p,int ticks){
        if(epic)EpicMotions.aim(p,p.getYRot(),p.getXRot(),ticks,1);
        start(p,Clip.LIGHT);
    }
    static void release(ServerPlayer p,int ticks,float yaw,float pitch){
        if(!epic){p.swing(InteractionHand.MAIN_HAND,true);return;}
        if(!Saber.holding(p))return;
        // Another permitted ability may have played an upper-body pose during charge.
        // Retain the original aim and seek to the downstroke instead of replaying the lift.
        EpicMotions.aim(p,yaw,pitch,ticks,2);
        if(!EpicMotions.playing(p,Clip.LIGHT))start(p,Clip.LIGHT);
    }
    static void tick(){
        if(!epic)return;
        active.entrySet().removeIf(entry->{
            var p=entry.getKey();
            var a=entry.getValue();
            if(p==null)return true;
            boolean invalid=!Saber.holding(p)||p.getInventory().selected!=a.slot||p.getMainHandItem()!=a.item;
            if(invalid)EpicMotions.stop(p,a.clip);
            return invalid||!EpicMotions.playing(p,a.clip);
        });
    }
    static void cancel(ServerPlayer p){
        if(!epic)return;
        var a=active.remove(p);
        if(a!=null)EpicMotions.stop(p,a.clip);
        EpicMotions.aim(p,0,0,1,0);
    }
    static void cancelLight(ServerPlayer p){
        if(!epic)return;
        var a=active.get(p);
        if(a!=null&&a.clip==Clip.LIGHT){
            active.remove(p);
            EpicMotions.stop(p,Clip.LIGHT);
        }
        EpicMotions.aim(p,0,0,1,0);
    }
    static void reset(){
        active.clear();
        if(epic)EpicMotions.clearServer();
    }
    public static void receiveAim(LivingEntity entity,Net.Motion msg){
        if(epic)EpicMotions.receiveAim(entity,msg);
    }
}
