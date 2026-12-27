package pvp.dodge;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.types.DodgeAnimation;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.gameasset.EpicFightSkills;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.skill.*;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
@Mod.EventBusSubscriber(modid=Dodge.ID) public final class Server {
 static final String DEBT="AureliaAfterstepFullAt", NO="aureliadodge.disabled";
 static final Map<UUID,Dash> live=new HashMap<>();
 static final Map<UUID,Boolean> lastEnabled=new HashMap<>();
 static final class Dash {long start,last; double x,z;int pose;Dash(long n,double x,double z,int pose){start=n;last=n-1;this.x=x;this.z=z;this.pose=pose;}}
 static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
 static long full(ServerPlayer p){return p.getPersistentData().getLong(DEBT);}
 static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
 static SkillContainer slot(ServerPlayerPatch pp){return pp==null?null:pp.getSkill(SkillSlots.DODGE);}
 static boolean eligible(ServerPlayer p,SkillContainer c){return Dodge.skill!=null&&c!=null&&!c.isDisabled()&&c.getSkill()==Dodge.skill&&p.isAlive()&&!p.isSpectator()&&!p.getTags().contains(NO)&&!p.getPersistentData().getBoolean(NO);}
 static void grant(ServerPlayer p,SkillContainer c){
 if(Dodge.skill==null||c==null||c.isDisabled()||p.getTags().contains(NO)||p.getPersistentData().getBoolean(NO))return;
 if(c.hasSkill()&&c.getSkill()!=EpicFightSkills.ROLL&&c.getSkill()!=EpicFightSkills.STEP)return;
 if(c.setSkill(Dodge.skill)){EpicFightNetworkManager.sendToPlayer(c.createSyncPacketToLocalPlayer(),p);}
 }
 static void sync(ServerPlayer p,boolean enabled){Net.state(p,(int)Math.max(0,Math.min(200,full(p)-now(p))),enabled);lastEnabled.put(p.getUUID(),enabled);}
 static boolean cast(ServerPlayer p,int f,int l){long n=now(p);var id=p.getUUID();var pp=patch(p);var c=slot(pp);
 if(!Rules.valid(f,l)||!eligible(p,c)||p.isSleeping()||p.isPassenger()||p.isFallFlying()||p.isInWater()||p.getAbilities().flying||!p.onGround()||!pp.getEntityState().canUseSkill()||pp.getEntityState().movementLocked())return false;
 if((live.containsKey(id)&&Rules.active(n,live.get(id).start))||Rules.charges(n,full(p))==0)return false;
 double[] d=Rules.dir(p.getYRot(),f,l);int pose=f>0?0:f<0||l==0?1:l>0?2:3;
 p.getPersistentData().putLong(DEBT,Rules.spend(n,full(p)));var dash=new Dash(n,d[0],d[1],pose);live.put(id,dash);
 p.setDeltaMovement(Vec3.ZERO);Net.trail(p,pose);if(Dodge.poses.size()==4)pp.playAnimationSynchronized(Dodge.poses.get(pose),0);advance(p,dash,n);sync(p,true);return true;}
 static void advance(ServerPlayer p,Dash d,long n){if(d.last==n)return; d.last=n;
 // Vanilla collision shape resolver sweeps the player AABB before the authoritative position update.
 var b=p.level().getWorldBorder();var bb=p.getBoundingBox();
 double dx=Math.max(Math.min(0,b.getMinX()-bb.minX),Math.min(d.x*4/6,Math.max(0,b.getMaxX()-bb.maxX)));
 double dz=Math.max(Math.min(0,b.getMinZ()-bb.minZ),Math.min(d.z*4/6,Math.max(0,b.getMaxZ()-bb.maxZ)));
 var at=p.position();p.setDeltaMovement(0,p.getDeltaMovement().y,0);var requested=new Vec3(dx,0,dz);var allowed=net.minecraft.world.entity.Entity.collideBoundingBox(p,requested,bb,p.level(),p.level().getEntityCollisions(p,bb.expandTowards(requested)));if(allowed.lengthSqr()>1e-9){var dest=at.add(allowed);p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());}
 if(n==d.start+2||n==d.start+4)Net.trail(p,d.pose);}
 @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;long n=now(p);var id=p.getUUID();var c=slot(patch(p));if(!lastEnabled.containsKey(id)||p.tickCount%20==0)grant(p,c);boolean ok=eligible(p,c);
 var d=live.get(id);if(d!=null){if(ok&&Rules.active(n,d.start))advance(p,d,n);else live.remove(id);}
 if(!Objects.equals(lastEnabled.get(id),ok)||n==full(p)||n==full(p)-100||p.tickCount%100==0)sync(p,ok);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(LivingAttackEvent e){if(!(e.getEntity() instanceof ServerPlayer p))return;var d=live.get(p.getUUID());if(d!=null&&eligible(p,slot(patch(p)))&&Rules.active(now(p),d.start)&&canDodge(e.getSource()))e.setCanceled(true);}
 // Epic Fight itself excludes ALL armor-bypassing/indirect magic. For this PvP skill,
 // entity-attributed magic is explicitly dodgeable; do not suppress environment, admin,
 // explosions, or attacks explicitly tagged BYPASS_DODGE/BYPASSES_INVULNERABILITY.
 static boolean canDodge(net.minecraft.world.damagesource.DamageSource src){
  return src.getEntity()!=null&&!src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&!src.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)&&!src.is(yesman.epicfight.world.damagesource.EpicFightDamageTypeTags.BYPASS_DODGE);
 }
  static void forget(Player p){live.remove(p.getUUID());lastEnabled.remove(p.getUUID());}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){e.getEntity().getPersistentData().putLong(DEBT,e.getOriginal().getPersistentData().getLong(DEBT));forget(e.getEntity());}
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){forget(e.getEntity());}
 @SubscribeEvent public static void dim(PlayerEvent.PlayerChangedDimensionEvent e){forget(e.getEntity());}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){live.clear();lastEnabled.clear();}
}