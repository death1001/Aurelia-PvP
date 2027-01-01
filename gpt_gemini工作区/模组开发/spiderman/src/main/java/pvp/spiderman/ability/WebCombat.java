package pvp.spiderman.ability;
import java.util.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.spiderman.AllyCheck;
import pvp.spiderman.item.SpiderArmor;
import pvp.spiderman.network.FxPacket;
import net.minecraft.world.effect.*;
import net.minecraft.network.chat.Component;

/** Server-thread combat rules. Marks never retain entity/world objects. */
public final class WebCombat {
    private WebCombat() {}
    public static final double REACH=WebRules.REACH, NEAR=WebRules.NEAR;
    public static final int MARK_TICKS=WebRules.MARK_TICKS;
    private record Mark(UUID target, ResourceKey<Level> dimension,long until) {}
    private static final Map<UUID,Mark> marks=new HashMap<>();

    public static boolean active(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && SpiderAbilities.isTransformed(p)
              && SpiderArmor.valid(p,SpiderAbilities.getSessionToken(p));
    }
    public static boolean enemy(ServerPlayer p, LivingEntity e) {
        if(e==null || e.isRemoved() || e.level()!=p.level() || AllyCheck.isFriendly(p,e)) return false;
        if(e instanceof ServerPlayer || e instanceof Enemy) return true;
        var id=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if(id==null) return false;
        return switch(id.toString()) {
            case "malga:ashen_grand_duke","white_night:vesper_cantor","zulan_titan:zulan_titan","zulan_titan:zulan_satellite" -> true;
            default -> false;
        };
    }
    public static void clear(UUID who){ marks.remove(who); marks.values().removeIf(m->m.target.equals(who)); }
    public static void clearAll(){ marks.clear(); }
    public static void expire(long now){marks.values().removeIf(m->m.until<=now);}
    public static LivingEntity aimMark(ServerPlayer p){
        Mark m=marks.get(p.getUUID());
        if(m==null)return null;
        Entity target=p.serverLevel().getEntity(m.target);
        if(p.serverLevel().getGameTime()>=m.until || !m.dimension.equals(p.level().dimension())
                || !(target instanceof LivingEntity e) || !enemy(p,e)){
            marks.remove(p.getUUID());return null;
        }
        return p.distanceToSqr(e)<=REACH*REACH && p.hasLineOfSight(e) ? e:null;
    }
    public static void hit(ServerPlayer p,LivingEntity e,boolean pull,Entity direct){
        if(!active(p)||!enemy(p,e)||!p.hasLineOfSight(e)||p.distanceToSqr(e)>(REACH+1)*(REACH+1))return;
        boolean near=p.distanceToSqr(e)<=NEAR*NEAR;
        if(pull&&!near&&!SpiderMotionGate.allowed(p))return;
        // Remote marked swing is a self-movement ability. The ordinary hurt cooldown just after V
        // may prevent the 4 damage; it must not swallow the caster's swing. Never move a foe
        // if the server rejected that hit, and never force damage through immunity.
        Mark live=pull?marks.get(p.getUUID()):null;
        boolean selfSwing=pull && !near && live!=null && live.target.equals(e.getUUID())
                && live.until>p.level().getGameTime() && live.dimension.equals(p.level().dimension());
        if(!e.hurt(p.level().damageSources().indirectMagic(direct,p),pull?4f:6f) && !selfSwing)return;
        if(!pull){
            if(!e.isAlive())return;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,1),p);
            marks.put(p.getUUID(),new Mark(e.getUUID(),p.level().dimension(),p.level().getGameTime()+MARK_TICKS));
            FxPacket.send(e,FxPacket.MARK,MARK_TICKS);
            p.displayClientMessage(Component.literal("蛛印命中 · 6秒内可用蛛丝突袭"),true);
        }else{
            Mark m=marks.get(p.getUUID()); if(m!=null&&m.target.equals(e.getUUID()))marks.remove(p.getUUID());
            move(near?e:p,near?p:e,near);
            FxPacket.send(e,near?FxPacket.PULL:FxPacket.DASH,p.getId());
        }
    }
    private static void move(LivingEntity moving, LivingEntity goal, boolean near) {
        if(!moving.isAlive()) return;
        Vec3 d=goal.position().subtract(moving.position());
        double len=d.length(); if(len<1.4)return;
        Vec3 lead=d.scale(Math.min(near?1.16:2.05,(len-1.15)*.60)/len);
        Vec3 v=moving.getDeltaMovement().scale(.36).add(lead).add(0,near?.12:.19,0);
        double cap=near?1.45:2.30;
        if(v.lengthSqr()>cap*cap)v=v.normalize().scale(cap);
        int n=Math.max(1,(int)Math.ceil(v.length()/.15));
        for(int i=1;i<=n;i++){
            if(!moving.level().noCollision(moving,moving.getBoundingBox().move(v.scale((double)i/n)))){
                v=v.scale((i-1d)/n);break;
            }
        }
        if(v.lengthSqr()>.005){moving.setDeltaMovement(v);moving.hurtMarked=true;moving.hasImpulse=true;}
    }
}
