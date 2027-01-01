package pvp.eclipseking;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;

/** Use exact reward UUIDs. Empty modifier names are shared by unrelated mods. */
public final class Rewards {
    private static final Map<ServerPlayer,Map<Attribute,Map<UUID,AttributeModifier>>> known=new WeakHashMap<>();
    public static void updated(ServerPlayer p,Attribute a,List<UUID> ids) {
        var instance=p.getAttribute(a);
        if(instance==null) return;
        var rewards=known.computeIfAbsent(p,k->new HashMap<>()).computeIfAbsent(a,k->new HashMap<>());
        for(UUID id:ids) {
            var modifier=instance.getModifier(id);
            if(modifier==null) rewards.remove(id);
            else {
                rewards.put(id,modifier);
                if(Transformation.pending(p)) instance.removeModifier(id);
            }
        }
    }
    static void transfer(ServerPlayer old,ServerPlayer copy) {
        var saved=known.remove(old);if(saved!=null)known.put(copy,saved);
    }
    static void suspend(ServerPlayer p) {
        known.getOrDefault(p,Map.of()).forEach((a,list)-> {
            var instance=p.getAttribute(a);
            if(instance!=null) {
                list.keySet().removeIf(id->instance.getModifier(id)==null);
                list.keySet().forEach(instance::removeModifier);
            }
        });
    }
    static void restore(ServerPlayer p) {
        known.getOrDefault(p,Map.of()).forEach((a,list)-> {
            var instance=p.getAttribute(a);
            if(instance!=null) for(var m:list.values())
                if(!instance.hasModifier(m)) instance.addTransientModifier(m);
        });
    }
}
