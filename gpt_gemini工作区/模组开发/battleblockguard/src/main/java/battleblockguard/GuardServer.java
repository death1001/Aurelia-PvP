package battleblockguard;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.damagesource.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;

/** Server owns timing, equipment, stamina and all damage math. Only input intention crosses C2S. */
@Mod.EventBusSubscriber(modid="battleblockguard")
public final class GuardServer {
    private static final Map<UUID,State> states=new HashMap<>();
    static final class State {
        final GuardRules.Clock clock=new GuardRules.Clock();
        GuardApi.Profile profile;int slot=-1;long lastSeq,packTick=Long.MIN_VALUE;int packets;
        boolean synced;long lastSync=Long.MIN_VALUE/4,lastFeedback=Long.MIN_VALUE/4;
    }
    private static final class Stamina {
        static final Object[] METHODS=load();
        static Object[] load(){try{
            var patch=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
            var caps=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            return new Object[]{patch,caps.getMethod("getEntityPatch",Entity.class,Class.class),patch.getMethod("getStamina"),patch.getMethod("setStamina",float.class)};
        }catch(Exception|LinkageError ex){return null;}}
        static Object patch(ServerPlayer p)throws ReflectiveOperationException{return METHODS==null?null:((Method)METHODS[1]).invoke(null,p,METHODS[0]);}
        static float read(ServerPlayer p){try{var o=patch(p);return o==null?Float.NaN:((Number)((Method)METHODS[2]).invoke(o)).floatValue();}catch(Exception|LinkageError ex){return Float.NaN;}}
        static boolean spend(ServerPlayer p){try{var o=patch(p);if(o==null)return false;var f=((Number)((Method)METHODS[2]).invoke(o)).floatValue();if(!Float.isFinite(f))return false;((Method)METHODS[3]).invoke(o,Math.max(0,f-GuardRules.COST));return true;}catch(Exception|LinkageError ex){return false;}}
    }
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static boolean base(ServerPlayer p,State s){
        var pr=GuardApi.profile(p);return pr!=null&&pr.equals(s.profile)&&p.getInventory().selected==s.slot&&
            p.containerMenu==p.inventoryMenu&&!p.isSleeping()&&!p.isPassenger()&&!p.isFallFlying()&&!p.isUsingItem();
    }
    static boolean active(ServerPlayer p){
        var s=states.get(p.getUUID());return s!=null&&s.clock.active()&&base(p,s)&&GuardPose.canMaintain(p);
    }
    static boolean held(ServerPlayer p){var s=states.get(p.getUUID());return s!=null&&s.clock.down()&&s.profile!=null&&s.profile.equals(GuardApi.profile(p));}
    static void cancel(ServerPlayer p){var s=states.get(p.getUUID());if(s!=null){s.clock.cancel();sync(p,s,false);}}
    static void request(ServerPlayer p,GuardNet.Input in){
        if(p==null||!p.server.isSameThread()||in.sequence()<=0)return;long t=now(p);
        var s=states.computeIfAbsent(p.getUUID(),id->new State());
        if(in.sequence()<=s.lastSeq)return;s.lastSeq=in.sequence();
        if(t!=s.packTick){s.packTick=t;s.packets=0;}if(++s.packets>8){s.clock.cancel();sync(p,s,false);return;}
        if(in.action()==0){s.clock.release(t);s.profile=null;s.slot=-1;sync(p,s,false);return;}
        if(in.action()==2){s.clock.cancel();sync(p,s,false);return;}
        if(in.action()!=1)return;
        boolean was=s.clock.active();
        if(!s.clock.down()){s.profile=GuardApi.profile(p);s.slot=p.getInventory().selected;}
        var pr=s.profile;boolean valid=pr!=null&&pr.button().ordinal()==in.button()&&in.slot()==s.slot&&base(p,s)&&
                    (was?GuardPose.canMaintain(p):GuardPose.canHold(p));
        s.clock.hold(t,valid);
        if(!was&&s.clock.active()){
            if(pr!=null&&pr.button()==GuardApi.Button.LEFT)interruptBeam(p);
            p.setSprinting(false);
        }
        sync(p,s,false);
    }
    private static Method beamInterrupt;private static boolean beamChecked;
    private static void interruptBeam(ServerPlayer p){
        if(!beamChecked){beamChecked=true;try{if(ModList.get().isLoaded("lumenstaff"))beamInterrupt=Class.forName("pvp.lumenstaff.Spells").getMethod("interruptForGuard",ServerPlayer.class);}catch(ReflectiveOperationException|LinkageError ignored){}}
        if(beamInterrupt!=null)try{beamInterrupt.invoke(null,p);}catch(ReflectiveOperationException|RuntimeException ex){LogUtils.getLogger().warn("Guard beam interruption unavailable: {}",ex.toString());beamInterrupt=null;}
    }
    private static void sync(ServerPlayer p,State s,boolean force){
        long t=now(p);boolean on=s.clock.active()&&base(p,s);
        if(force||on!=s.synced||on&&t-s.lastSync>=40){s.synced=on;s.lastSync=t;GuardNet.state(p,on,s.clock.started());}
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;var s=states.get(p.getUUID());if(s==null)return;
        boolean valid=base(p,s)&&(!s.clock.active()||GuardPose.canMaintain(p));s.clock.tick(now(p),valid);
        if(s.clock.active())p.setSprinting(false);sync(p,s,false);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e){if(e.getEntity() instanceof ServerPlayer watcher&&e.getTarget() instanceof ServerPlayer actor){var s=states.get(actor.getUUID());if(s!=null)GuardNet.stateFor(watcher,actor,active(actor),s.clock.started());}}
    @SubscribeEvent public static void quit(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){var s=states.remove(p.getUUID());if(s!=null)GuardNet.state(p,false,0);}}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(!e.isCanceled()&&e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){if(e.getEntity() instanceof ServerPlayer p){var s=states.get(p.getUUID());if(s!=null){s.clock.cancel();GuardNet.state(p,false,0);s.synced=false;}}}
    @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)cancel(p);}
    @SubscribeEvent public static void stop(ServerStoppingEvent e){states.clear();}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void use(PlayerInteractEvent.RightClickItem e){
        var pr=GuardApi.profile(e.getEntity());if(pr!=null&&pr.button()==GuardApi.Button.RIGHT&&GuardApi.inputHeld(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void blockUse(PlayerInteractEvent.RightClickBlock e){
        var pr=GuardApi.profile(e.getEntity());if(pr!=null&&pr.button()==GuardApi.Button.RIGHT&&GuardApi.inputHeld(e.getEntity()))e.setCanceled(true);
    }
    public static boolean blockable(ServerPlayer p,DamageSource src){
        if(src==null||src.getEntity()==null||src.getEntity()==p||src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)||
               (src.is(DamageTypeTags.BYPASSES_SHIELD)&&!src.is(DamageTypes.MAGIC)&&!src.is(DamageTypes.INDIRECT_MAGIC))||
               src.is(DamageTypeTags.IS_EXPLOSION)||src.is(DamageTypeTags.IS_FALL)||src.is(DamageTypes.GENERIC_KILL)||src.is(DamageTypes.FELL_OUT_OF_WORLD))return false;
        if(src.is(yesman.epicfight.world.damagesource.EpicFightDamageTypeTags.GUARD_PUNCTURE)||src.is(yesman.epicfight.world.damagesource.EpicFightDamageTypeTags.UNBLOCKALBE))return false;
        var type=src.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("");
        if(type.equals("eclipseking:domain_burn")||type.equals("eclipseking:solar_edict"))return false;
        // AoE and anonymous environmental events do not become guardable merely because an attacker was remembered.
        if(src.getEntity().level()!=p.level())return false;
        Vec3 v=null;
        if(src.getDirectEntity() instanceof Projectile shot){var motion=shot.getDeltaMovement();if(Math.hypot(motion.x,motion.z)>.00001)v=motion.scale(-1);}
        if(v==null){Vec3 pos=src.getSourcePosition();if(pos==null)return false;v=pos.subtract(p.position());}
        var f=p.getLookAngle();return GuardRules.frontal(f.x,f.z,v.x,v.z);
    }
    /** Only called after Forge LivingHurt and native armor/magic, just before absorption. */
    public static float qualifyingReduction(ServerPlayer p,DamageSource src,float amount){
        if(!Float.isFinite(amount)||amount<=.001f||!active(p)||!blockable(p,src))return 0;
        State s=states.get(p.getUUID());long t=now(p);return s.clock.canReduce(t,Stamina.read(p))?s.clock.reductionAt(t):0;
    }
    /** Called at actual damage return; no cost or feedback for a canceled or no-loss hit. */
    public static void settled(ServerPlayer p,float fraction,float hp,float gold){
        if(fraction<=0||hp<=0&&gold<=0)return;var s=states.get(p.getUUID());if(s==null)return;long t=now(p);
        if(!s.clock.paid(t)){if(!Stamina.spend(p))return;s.clock.pay(t);}
        if(t-s.lastFeedback>=4){s.lastFeedback=t;GuardNet.feedback(p,fraction);}
    }
}

