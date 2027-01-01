package pvp.dodge;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.gameasset.EpicFightSkills;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.skill.*;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
@Mod.EventBusSubscriber(modid=Dodge.ID) public final class Server {
 static final String COUNT="AureliaAfterstepCastCount", LAST="AureliaAfterstepLastCastTick", SNAP="AureliaAfterstepStaminaOnLeave", WAIT="AureliaAfterstepRegenOnLeave", NO="aureliadodge.disabled";
 static final Map<UUID,Long> acceptedSequence=new HashMap<>();
 static final Map<UUID,Dash> live=new HashMap<>();
 static final Map<UUID,Boolean> lastEnabled=new HashMap<>();
 static final Map<UUID,Long> lastGround=new HashMap<>();
 static final class Dash {long start,last;int pose;Dash(long n,int pose){start=n;last=n;this.pose=pose;}}
 static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
 static long castCount(ServerPlayer p){return p.getPersistentData().getLong(COUNT);}
 static float cost(yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> pp){return Rules.cost(pp.getModifiedStaminaConsume(Rules.BASE_COST));}
 static boolean intent(ServerPlayer p,int f,int l,long sequence){if(sequence<=0||sequence<=acceptedSequence.getOrDefault(p.getUUID(),0L))return false;if(!cast(p,f,l))return false;acceptedSequence.put(p.getUUID(),sequence);return true;}
 static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
 static SkillContainer slot(ServerPlayerPatch pp){return pp==null?null:pp.getSkill(SkillSlots.DODGE);}
 static boolean eligible(ServerPlayer p,SkillContainer c){return Dodge.skill!=null&&c!=null&&!c.isDisabled()&&c.getSkill()==Dodge.skill&&p.isAlive()&&!p.isSpectator()&&!p.getTags().contains(NO)&&!p.getPersistentData().getBoolean(NO);}
 static void grant(ServerPlayer p,SkillContainer c){
 if(Dodge.skill==null||c==null||c.isDisabled()||p.getTags().contains(NO)||p.getPersistentData().getBoolean(NO))return;
 if(c.hasSkill()&&c.getSkill()!=EpicFightSkills.ROLL&&c.getSkill()!=EpicFightSkills.STEP)return;
 if(c.setSkill(Dodge.skill)){EpicFightNetworkManager.sendToPlayer(c.createSyncPacketToLocalPlayer(),p);}
 }
 static void sync(ServerPlayer p,boolean enabled){Net.state(p,enabled);lastEnabled.put(p.getUUID(),enabled);}
 static boolean cast(ServerPlayer p,int f,int l){long n=now(p);var id=p.getUUID();var pp=patch(p);var c=slot(pp);
 if(!Rules.valid(f,l)||!eligible(p,c)||p.isSleeping()||p.isPassenger()||p.isFallFlying()||p.isInWater()||p.getAbilities().flying)return false;
 var st=pp.getEntityState();if(st.hurt()||st.knockDown())return false;
 if((live.containsKey(id)&&Rules.active(n,live.get(id).start))||(p.getPersistentData().contains(LAST)&&!Rules.ready(n,p.getPersistentData().getLong(LAST))))return false;
 float consume=cost(pp);if(!Rules.canSpend(pp.getStamina(),consume)||!Dodge.canInterrupt(p))return false;
 boolean air=!Rules.grounded(p.onGround(),n,lastGround.getOrDefault(id,Long.MIN_VALUE/4),p.getDeltaMovement().y);
 double dist=Rules.distance(air);
 double[] d=Rules.dir(p.getYRot(),f,l);int pose=f>0?0:f<0||l==0?1:l>0?2:3;
 pp.resetActionTick();pp.setStamina(pp.getStamina()-consume);p.getPersistentData().putLong(COUNT,castCount(p)+1);p.getPersistentData().putLong(LAST,n);var dash=new Dash(n,pose);live.put(id,dash);
 Dodge.accepted(p); if(p.isUsingItem())p.stopUsingItem();
 Net.trail(p,pose);if(Dodge.poses.size()==4)pp.playAnimationSynchronized(Dodge.poses.get(pose),0.04f);
 Net.impulse(p,d[0],d[1],dist,air);sync(p,true);return true;}
 static void advance(ServerPlayer p,Dash d,long n){if(d.last==n)return;d.last=n;
 if(n==d.start+2||n==d.start+4)Net.trail(p,d.pose);}
 @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;long n=now(p);var id=p.getUUID();if(p.onGround())lastGround.put(id,n);var c=slot(patch(p));if(!lastEnabled.containsKey(id)||p.tickCount%20==0)grant(p,c);boolean ok=eligible(p,c);
 var d=live.get(id);if(d!=null){if(ok&&Rules.active(n,d.start))advance(p,d,n);else live.remove(id);}
 if(!Objects.equals(lastEnabled.get(id),ok)||p.tickCount%100==0)sync(p,ok);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(LivingAttackEvent e){if(!(e.getEntity() instanceof ServerPlayer p))return;var d=live.get(p.getUUID());if(d!=null&&eligible(p,slot(patch(p)))&&Rules.active(now(p),d.start)&&canDodge(e.getSource()))e.setCanceled(true);}
 // Epic Fight itself excludes ALL armor-bypassing/indirect magic. For this PvP skill,
 // entity-attributed magic is explicitly dodgeable; do not suppress environment, admin,
 // explosions, or attacks explicitly tagged BYPASS_DODGE/BYPASSES_INVULNERABILITY.
 static boolean canDodge(net.minecraft.world.damagesource.DamageSource src){
  return src.getEntity()!=null&&!src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&!src.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)&&!src.is(yesman.epicfight.world.damagesource.EpicFightDamageTypeTags.BYPASS_DODGE);
 }
 static void forget(Player p){live.remove(p.getUUID());lastEnabled.remove(p.getUUID());lastGround.remove(p.getUUID());}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){var old=e.getOriginal();var dst=e.getEntity();for(String k:new String[]{COUNT,LAST})if(old.getPersistentData().contains(k))dst.getPersistentData().putLong(k,old.getPersistentData().getLong(k));if(old.getPersistentData().contains(NO))dst.getPersistentData().putBoolean(NO,old.getPersistentData().getBoolean(NO));if(old.getTags().contains(NO))dst.addTag(NO);forget(dst);}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){var pp=patch(p);if(pp!=null&&slot(pp)!=null&&slot(pp).getSkill()==Dodge.skill){p.getPersistentData().putFloat(SNAP,pp.getStamina());p.getPersistentData().putInt(WAIT,pp.getStaminaRegenAwaitTicks());}acceptedSequence.remove(p.getUUID());}forget(e.getEntity());}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p&&p.getPersistentData().contains(SNAP)){var pp=patch(p);if(pp!=null){pp.setStamina(p.getPersistentData().getFloat(SNAP));pp.setStaminaRegenAwaitTicks(Math.max(0,p.getPersistentData().getInt(WAIT)));p.getPersistentData().remove(SNAP);p.getPersistentData().remove(WAIT);}}}
 @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){forget(e.getEntity());}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){live.clear();lastEnabled.clear();lastGround.clear();acceptedSequence.clear();}
}