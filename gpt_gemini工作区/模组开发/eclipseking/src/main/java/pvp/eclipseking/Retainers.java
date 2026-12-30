package pvp.eclipseking;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-only encounter-owned summons, never saved or claimable. */
@Mod.EventBusSubscriber(modid="eclipseking")
final class Retainers {
    static final int LIFE=600, MIN=2, MAX=8;
    static final double HEALTH=50, MELEE=20, RANGED=10, FOLLOW=36;
    private record Group(ServerPlayer owner,UUID session,ServerLevel level,long expires,List<RoyalRetainer> units){}
    private static final Map<UUID,Group> groups=new HashMap<>();
    static int count(int hunters){return Math.min(MAX,Math.max(MIN,(hunters+2)/3));}
    static boolean allowed(ServerPlayer p){return Halberd.valid(p)&&!CrownVitality.duel(p)&&(!Bridges.match()||RaidLink.current(p));}
    static boolean hunter(ServerPlayer owner,ServerPlayer p){
        if(p==owner||p.serverLevel()!=owner.serverLevel()||!p.isAlive()||p.isRemoved()||p.hasDisconnected()||p.isCreative()||p.isSpectator())return false;
        if(!RaidLink.current(owner)||RaidLink.combatRelation(owner.getUUID(),p.getUUID())>=0)return false;
        var eliminated=HudChannel.Ledger.eliminated();return eliminated!=null&&!eliminated.contains(p.getUUID());
    }
    static boolean target(ServerPlayer owner,LivingEntity v){
        if(!allowed(owner)||v==owner||v.level()!=owner.level()||!v.isAlive()||v.isRemoved()||v instanceof RoyalRetainer||v.isSpectator())return false;
        if(RaidLink.marked(owner))return v instanceof ServerPlayer p && hunter(owner,p);
        // Trial mode intentionally never summons attackers against unrelated players or passive animals.
        return v instanceof Enemy && !owner.isAlliedTo(v);
    }
    static int desired(ServerPlayer p){return count(RaidLink.current(p)?(int)p.serverLevel().players().stream().filter(v->hunter(p,v)).count():0);}
    static boolean active(ServerPlayer p){Group g=groups.get(p.getUUID());return g!=null&&g.owner==p&&g.expires>p.serverLevel().getGameTime()&&g.units.stream().anyMatch(Entity::isAlive);}
    static ServerPlayer owner(RoyalRetainer unit){
        UUID id=unit.getOwnerUUID();if(id==null||!unit.isAlive())return null;Group g=groups.get(id);
        if(g==null||!g.units.contains(unit)||!g.session.equals(Halberd.session(g.owner))||g.level!=unit.level()||g.expires<=g.level.getGameTime()||!allowed(g.owner))return null;
        return g.owner;
    }
    static boolean safe(ServerLevel level,Vec3 pos){
        BlockPos b=BlockPos.containing(pos);
        if(!level.hasChunkAt(b)||!level.getWorldBorder().isWithinBounds(b)||!level.getBlockState(b.below()).isFaceSturdy(level,b.below(),Direction.UP)||!level.getFluidState(b).isEmpty())return false;
        return level.noCollision(new AABB(pos.x-.35,pos.y,pos.z-.35,pos.x+.35,pos.y+2.02,pos.z+.35));
    }
    static List<Vec3> sites(ServerPlayer p,Vec3 center){
        int n=desired(p);List<Vec3> out=new ArrayList<>();
        for(double radius:new double[]{2.5,3.8,5})for(int i=0;i<16&&out.size()<n;i++){
            double a=Math.toRadians(p.getYRot())+i*Math.PI/8;
            double x=Math.floor(center.x+Math.sin(a)*radius)+.5,z=Math.floor(center.z+Math.cos(a)*radius)+.5;
            for(int dy:new int[]{0,1,-1,2,-2}){
                Vec3 v=new Vec3(x,Math.floor(center.y)+dy,z);
                if(v.distanceToSqr(center)<2.25||out.stream().anyMatch(q->q.distanceToSqr(v)<1.69)||!safe(p.serverLevel(),v))continue;
                out.add(v);break;
            }
        }
        return List.copyOf(out);
    }
    static boolean ready(ServerPlayer p){return allowed(p)&&!active(p)&&sites(p,p.position()).size()>=desired(p);}
    static boolean spawn(ServerPlayer p,Vec3 origin){
        if(!allowed(p)||active(p))return false;
        int n=desired(p);List<Vec3> positions=sites(p,origin);if(positions.size()<n)return false;
        clear(p);
        List<RoyalRetainer> units=new ArrayList<>();ServerLevel level=p.serverLevel();
        Group g=new Group(p,Halberd.session(p),level,level.getGameTime()+LIFE,units);groups.put(p.getUUID(),g);
        for(int i=0;i<n;i++){
            RoyalRetainer u=EclipseKing.RETAINER.get().create(level);if(u==null){clear(p);return false;}
            Vec3 v=positions.get(i);u.initialize(p);u.moveTo(v.x,v.y,v.z,p.getYRot(),0);units.add(u);
            if(!level.addFreshEntity(u)){clear(p);return false;}
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,v.x,v.y+.8,v.z,10,.3,.6,.3,.03);
        }
        return true;
    }
    static List<Vec3> arrivals(ServerPlayer p){
        return groups.get(p.getUUID()).units.stream().map(Entity::position).toList();
    }
    static void tick(ServerPlayer p){Group g=groups.get(p.getUUID());if(g==null)return;
        if(g.owner!=p||g.level!=p.serverLevel()||!g.session.equals(Halberd.session(p))||!allowed(p)||g.expires<=p.serverLevel().getGameTime()||g.units.stream().noneMatch(Entity::isAlive))clear(p);}
    static void clear(ServerPlayer p){Group g=groups.remove(p.getUUID());if(g!=null)g.units.forEach(Entity::discard);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){groups.values().forEach(g->g.units.forEach(Entity::discard));groups.clear();}
}
