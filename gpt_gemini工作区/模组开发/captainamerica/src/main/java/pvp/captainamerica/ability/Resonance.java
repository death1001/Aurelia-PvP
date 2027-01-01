package pvp.captainamerica.ability;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;

/** One transient charge. Only actual parry/wall interception or Rally can prime it. */
public final class Resonance {
    private Resonance() {}
    private static final Map<UUID,Long> charge = new HashMap<>();
    private static final Set<UUID> wallSpent = new HashSet<>();
    public static void clear(ServerPlayer p){ charge.remove(p.getUUID());wallSpent.remove(p.getUUID()); }
    public static void newWall(ServerPlayer p){wallSpent.remove(p.getUUID());}
    public static void intercept(ServerPlayer p){if(wallSpent.add(p.getUUID())) prime(p);}
    public static void prime(ServerPlayer p){
        charge.put(p.getUUID(),p.level().getGameTime()+120);
        CaptainAmericaFx.signal(p, pvp.captainamerica.network.CapVfxPacket.RESONANCE);
        p.displayClientMessage(Component.literal("§6振金共鸣 §f· 6秒内下次飞盾首击 +8"),true);
    }
    public static boolean ready(ServerPlayer p){return charge.getOrDefault(p.getUUID(),-1L)>p.level().getGameTime();}
    public static boolean spend(ServerPlayer p){boolean had=ready(p);charge.remove(p.getUUID());return had;}
    public static boolean visible(LivingEntity from,Vec3 a,Vec3 b){return from.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,from)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;}
    public static boolean inFront(ServerPlayer p,LivingEntity e){Vec3 v=p.getLookAngle(),u=e.position().subtract(p.position());return v.x*u.x+v.z*u.z >= 0.342*Math.sqrt((v.x*v.x+v.z*v.z)*(u.x*u.x+u.z*u.z)) && u.lengthSqr() < 36;}
    public static boolean protectedSource(DamageSource s){return s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)||s.is(DamageTypeTags.BYPASSES_SHIELD);}
    public static boolean blocked(ServerPlayer p){
        return !p.isAlive()||p.isSpectator();
    }
}
