package pvp.pvpbattle;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.ModList;
import java.util.*;
import java.lang.reflect.*;

/** Actual formal Aurelia Dodge event branch, only in the central QA world. */
final class DefenseReadabilityQA {
    private static void check(boolean pass,String detail){ReadabilityQA.ck(pass,"defense "+detail);}
    static void run(ServerPlayer p)throws Exception {
        if(!ModList.get().isLoaded("aureliadodge")){System.out.println("[DEFENSE_QA_SKIP] missing aureliadodge");return;}
        Class<?> s=Class.forName("pvp.dodge.Server");
        Method patch=ReadabilityQA.method(s,"patch",ServerPlayer.class),slot=ReadabilityQA.method(s,"slot",patch.getReturnType());
        Object pp=patch.invoke(null,p),sc=slot.invoke(null,pp);check(pp!=null&&sc!=null,"real EpicFight capability and dodge slot");
        ReadabilityQA.method(s,"grant",ServerPlayer.class,slot.getReturnType()).invoke(null,p,sc);
        float original=((Number)pp.getClass().getMethod("getStamina").invoke(pp)).floatValue();
        float max=((Number)pp.getClass().getMethod("getMaxStamina").invoke(pp)).floatValue();
        Method set=pp.getClass().getMethod("setStamina",float.class);
        var w=p.serverLevel();var z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.moveTo(p.getX()+2,p.getY(),p.getZ(),0,0);w.addFreshEntity(z);
        var incoming=w.damageSources().mobAttack(z);
        Method attack=ReadabilityQA.method(s,"attack",LivingAttackEvent.class),cast=ReadabilityQA.method(s,"cast",ServerPlayer.class,int.class,int.class),forget=ReadabilityQA.method(s,"forget",Player.class);
        var originalPos=p.position();float yaw=p.getYRot(),pitch=p.getXRot();
        try{
            CombatFeedback.clear(p.getUUID());
            LivingAttackEvent no=new LivingAttackEvent(p,incoming,5);attack.invoke(null,no);
            check(!no.isCanceled()&&!ReadabilityQA.map(CombatFeedback.class,"last").containsKey(p.getUUID()),"ordinary attack not a dodge");
            set.invoke(pp,max);
            check((Boolean)cast.invoke(null,p,1,0),"native dodge cast accepted with real stamina");
            LivingAttackEvent env=new LivingAttackEvent(p,w.damageSources().fall(),5);attack.invoke(null,env);
            check(!env.isCanceled()&&!ReadabilityQA.map(CombatFeedback.class,"last").containsKey(p.getUUID()),"environment failure not falsely reported");
            LivingAttackEvent yes=new LivingAttackEvent(p,incoming,5);attack.invoke(null,yes);
            Object result=ReadabilityQA.map(CombatFeedback.class,"last").get(p.getUUID());
            check(yes.isCanceled()&&result!=null&&ReadabilityQA.method(result.getClass(),"result").invoke(result)==CombatReadability.Result.DODGED,"real native cancellation triggers confirmed dodge feedback");
            attack.invoke(null,new LivingAttackEvent(p,incoming,5));
            check(ReadabilityQA.map(CombatFeedback.class,"last").get(p.getUUID())==result,"same-tick defensive duplicates suppressed");
        }finally{
            forget.invoke(null,p);set.invoke(pp,original);CombatFeedback.clear(p.getUUID());p.teleportTo(w,originalPos.x,originalPos.y,originalPos.z,yaw,pitch);z.discard();
        }
    }
}
