package pvp.pvpbattle.client.mixin;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import pvp.pvpbattle.*;

/** Optional read-only adapter; no direct Malga dependency and no substitution of its damage math. */
@Pseudo @Mixin(targets="pvp.malga.Duke",remap=false)
abstract class MalgaBlastMixin implements CastIdentity {
    @Shadow(remap=false) abstract CompoundTag cast();
    @Shadow(remap=false) abstract boolean member(ServerPlayer p);
    @Shadow(remap=false) private boolean visible(ServerPlayer p){throw new AssertionError();}
    @Unique private static int[] aurelia$blast;
    @Unique private java.util.Set<UUID> aurelia$sent;
    @Unique private Danger.Cue aurelia$cue;
    @Unique private boolean aurelia$hitting;
    // Resolve the existing enum's name + hit marker once rather than duplicate a tick or skill ordinal.
    @Unique private static int[] aurelia$art(){
        if(aurelia$blast==null){int[] a={-1,-1};try{Class<?> k=Class.forName("pvp.malga.Art");
            var f=k.getDeclaredField("hit");f.setAccessible(true);for(Object o:k.getEnumConstants())if(((Enum<?>)o).name().equals("BLAST")){a[0]=((Enum<?>)o).ordinal();a[1]=f.getInt(o);break;}
        }catch(ReflectiveOperationException|LinkageError ignored){}aurelia$blast=a;}
        return aurelia$blast;
    }
    @Inject(method="damage",at=@At("HEAD"))
    private void aurelia$identify(ServerPlayer p,double amount,boolean magic,CallbackInfoReturnable<Boolean> ci){
        aurelia$hitting=magic&&cast().getInt("skill")==aurelia$art()[0];
    }
    @Inject(method="damage",at=@At("RETURN"))
    private void aurelia$forget(ServerPlayer p,double amount,boolean magic,CallbackInfoReturnable<Boolean> ci){aurelia$hitting=false;}
    @Override public String aurelia$knownHit(){return aurelia$hitting?"熔炉爆发":null;}
    @Unique private void aurelia$off(ServerLevel w){
        if(aurelia$sent!=null&&aurelia$cue!=null){for(var id:aurelia$sent){var p=w.getServer().getPlayerList().getPlayer(id);if(p!=null)Danger.send(p,aurelia$cue.off());}aurelia$sent.clear();}
        aurelia$cue=null;
    }
    @Inject(method={"tick","m_8119_"},at=@At("RETURN"))
    private void aurelia$outline(CallbackInfo ci){
        var self=(LivingEntity)(Object)this;if(!(self.level() instanceof ServerLevel w))return;
        var t=cast();int[] art=aurelia$art();long start=t.getLong("start"),now=w.getGameTime(),hit=start+art[1];
        if(!self.isAlive()||t.getInt("skill")!=art[0]||art[0]<0||now<start||now>=hit){if(aurelia$cue!=null)aurelia$off(w);return;}
        if(aurelia$cue==null||aurelia$cue.seq()!=t.getInt("seq")){
            aurelia$off(w);var a=new DangerSpec(DangerSpec.Shape.CIRCLE,t.getDouble("ox"),t.getDouble("oy"),t.getDouble("oz"),t.getDouble("r"),0,0);
            if(!a.valid()||!t.contains("ox")||!t.contains("oy")||!t.contains("oz"))return;
            aurelia$cue=Danger.Cue.blast(self,t.getInt("seq"),start,hit,a);
        }
        if(aurelia$sent==null)aurelia$sent=new HashSet<>();var keep=new HashSet<UUID>();var a=aurelia$cue.area();
        for(var pl:w.players()){
            if(pl.distanceToSqr(a.x(),a.y(),a.z())>Math.pow(a.radius()+16,2)||!member(pl)||!visible(pl))continue;
            keep.add(pl.getUUID());if(aurelia$sent.add(pl.getUUID()))Danger.send(pl,aurelia$cue);
        }
        var it=aurelia$sent.iterator();while(it.hasNext()){var old=it.next();if(!keep.contains(old)){var pl=w.getServer().getPlayerList().getPlayer(old);if(pl!=null)Danger.send(pl,aurelia$cue.off());it.remove();}}
    }
    @Inject(method="onRemovedFromWorld",at=@At("HEAD"))
    private void aurelia$removed(CallbackInfo ci){if(((LivingEntity)(Object)this).level() instanceof ServerLevel w)aurelia$off(w);}
}