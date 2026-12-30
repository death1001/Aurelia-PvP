package abyss;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import java.util.function.BooleanSupplier;

/** Scoped native -> KubeJS handoff; no persistent tags, no guessing by recent nearby players. */
public final class GazeDamageContext {
    private GazeDamageContext(){}
    private record Strike(LivingEntity target, ServerPlayer caster, boolean sky){}
    private static final ThreadLocal<Strike> active=new ThreadLocal<>();
    static boolean run(LivingEntity target, ServerPlayer caster, boolean sky, BooleanSupplier hit){
        Strike previous=active.get();active.set(new Strike(target,caster,sky));
        try{return hit.getAsBoolean();}finally{if(previous==null)active.remove();else active.set(previous);}
    }
    public static ServerPlayer skillOwner(LivingEntity target){return owner(target,false);}
    public static ServerPlayer skyOwner(LivingEntity target){return owner(target,true);}
    private static ServerPlayer owner(LivingEntity target, boolean sky){
        Strike s=active.get();return s!=null&&s.target()==target&&s.sky()==sky?s.caster():null;
    }
}