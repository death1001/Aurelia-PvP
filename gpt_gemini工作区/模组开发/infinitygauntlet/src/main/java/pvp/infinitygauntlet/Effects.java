package pvp.infinitygauntlet;

import java.util.*;
import net.minecraft.core.BlockPos;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;

public final class Effects {
    private record Owner(UUID id,ResourceKey<Level> dim,long scope,long until) {
        static Owner of(ServerPlayer p,int ticks){return new Owner(p.getUUID(),p.level().dimension(),BattleBridge.scope(p),Snap.now(p)+ticks);}
        ServerPlayer get(MinecraftServer s){
            var p=s.getPlayerList().getPlayer(id);
            return p!=null&&Snap.online(p)&&p.isAlive()&&!p.isSpectator()&&p.level().dimension()==dim
                && BattleBridge.scope(p)==scope && Snap.now(p)<until?p:null;
        }
    }
    private record Mark(Owner owner,Vec3 pos){}
    private record Gate(Owner owner,Vec3 a,Vec3 b,Set<UUID> inside){}
    private record Wave(Owner owner,Vec3 origin,Vec3 aim,long impact){}
    private record Target(Owner owner,UUID target){}
    private static final class Trace {
        final Owner owner; final UUID target; Vec3 previous;
        Trace(Owner owner,LivingEntity e){this.owner=owner;this.target=e.getUUID();this.previous=e.position();}
    }
    private static final Map<UUID,Mark> MARKS=new HashMap<>();
    private static final Map<UUID,Gate> GATES=new HashMap<>();
    private static final Map<UUID,Wave> WAVES=new HashMap<>();
    private static final Map<UUID,Target> WARDS=new HashMap<>();
    private static final Map<UUID,Trace> TRACES=new HashMap<>();
    private static final Map<UUID,Long> GATE_LOCKS=new HashMap<>();
    private static final Map<UUID,Long> LAST_CAST=new HashMap<>();

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void beforeItem(PlayerInteractEvent.RightClickItem e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getItemStack().is(Gauntlet.GLOVE.get()))return;
        if(e.getEntity().isSpectator())return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        if(e.getEntity() instanceof ServerPlayer p)Snap.use(p);
    }
    static boolean cast(ServerPlayer p,Stone s){
        if(!p.server.isSameThread()||!p.isAlive()||p.isSpectator()||p.isRemoved()||p.isPassenger()||p.isSleeping()
                ||!p.getMainHandItem().is(Gauntlet.STONES.get(s).get()))return false;
        if(!BattleBridge.ready())return Snap.deny(p,"bridge");
        if(BattleBridge.scope(p)<0)return Snap.deny(p,"ineligible");
        long now=Snap.now(p);
        if(LAST_CAST.getOrDefault(p.getUUID(),Long.MIN_VALUE)==now)return false;
        // Vanilla HUD cooldown keyed by Item (not stack). Forge Item calls and normal right click share the same gate.
        if(Recharge.active(p,s))return Snap.deny(p,"cooldown");
        boolean success=switch(s){
            case SPACE->space(p);case TIME->time(p);case POWER->power(p);case REALITY->wall(p);case SOUL->ward(p);case MIND->mind(p);
        };
        if(success){LAST_CAST.put(p.getUUID(),now);
            if(s!=Stone.TIME || !MARKS.containsKey(p.getUUID()))cooldown(p,s);
        }
        return success;
    }
    private static void cooldown(ServerPlayer p,Stone s){Recharge.start(p,s);}
    private static boolean space(ServerPlayer p){
        Vec3 a=p.position(),b=Places.aimFloor(p,Settings.RANGE_GATE.get());
        if(b==null||!Places.safe(p,a,true)||b.distanceToSqr(a)<16)return Snap.deny(p,"gate_unsafe");
        var g=new Gate(Owner.of(p,Settings.GATE_TICKS.get()),a,b,new HashSet<>());
        for(var t:p.serverLevel().players())if(near(t,a)||near(t,b))g.inside().add(t.getUUID());
        GATES.put(p.getUUID(),g);
        gateFx(p.serverLevel(),g,Settings.GATE_TICKS.get(),true);
        Snap.msg(p,"gate");return true;
    }
    private static boolean near(ServerPlayer p,Vec3 g){
        double dx=p.getX()-g.x,dz=p.getZ()-g.z;return dx*dx+dz*dz<.95*.95 && Math.abs(p.getY()-g.y)<1.35;
    }
    private static void gateFx(ServerLevel w,Gate g,long left,boolean opening){
        Vec3 axis=g.b.subtract(g.a);
        Fx.gate(w,g.a,axis,left,opening);
        Fx.gate(w,g.b,axis,left,opening);
    }
    private static void updateGate(ServerPlayer owner,Gate g,long now){
        long left=g.owner.until-now;
        if(left%3==1 && left!=Settings.GATE_TICKS.get())gateFx(owner.serverLevel(),g,left,false);
        var current=new HashSet<UUID>();
        for(var p:owner.serverLevel().players()){
            if(!Snap.candidatesMatch(owner,p,g.owner.scope)||p.isPassenger()||p.isSleeping())continue;
            boolean a=near(p,g.a),b=near(p,g.b);UUID id=p.getUUID();if(!a&&!b)continue;current.add(id);
            if(Rules.enter(true,g.inside.contains(id),now,GATE_LOCKS.getOrDefault(id,0L))){
                Vec3 from=p.position(),dest=a?g.b:g.a;
                if(Places.move(p,dest)){
                    GATE_LOCKS.put(id,now+12);
                    Fx.transit(owner.serverLevel(),from);Fx.transit(owner.serverLevel(),p.position());
                }else Snap.msg(p,"blocked");
            }
        }
        g.inside.clear();g.inside.addAll(current);
    }
    private static boolean time(ServerPlayer p){
        var id=p.getUUID();var a=MARKS.get(id);
        if(a!=null){
            if(a.owner.get(p.server)!=p){MARKS.remove(id);cooldown(p,Stone.TIME);return Snap.deny(p,"expired");}
            Vec3 from=p.position();
            if(!Places.move(p,a.pos))return Snap.deny(p,"blocked");
            MARKS.remove(id);Fx.recall(p.serverLevel(),from,p.position());
            Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.8f);Snap.msg(p,"recalled");return true;
        }
        if(!Places.safe(p,p.position(),true))return Snap.deny(p,"mark_unsafe");
        MARKS.put(id,new Mark(Owner.of(p,Settings.TIME_TICKS.get()),p.position()));
        Fx.clock(p.serverLevel(),p.position(),Settings.TIME_TICKS.get());
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.BEACON_AMBIENT,1.6f);
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,1.5f); Snap.msg(p,"marked");return true;
    }
    static final double CONE_COS=.72;
    private static boolean power(ServerPlayer p){
        Vec3 aim=p.getLookAngle().normalize();long now=Snap.now(p);int delay=Settings.POWER_DELAY.get();
        WAVES.put(p.getUUID(),new Wave(Owner.of(p,delay+3),p.getEyePosition(),aim,now+delay));
        Fx.power(p.serverLevel(),p.getEyePosition(),aim,delay);
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.RESPAWN_ANCHOR_CHARGE,.62f);
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.BEACON_POWER_SELECT,.7f);
        return true;
    }
    private static void impact(ServerPlayer p,Wave q){
        var w=p.serverLevel();var range=Settings.POWER_RANGE.get();
        Fx.power(w,q.origin,q.aim,0);
        for(var foe:w.getEntitiesOfClass(LivingEntity.class,new AABB(q.origin,q.origin).inflate(range),e->Teams.enemy(p,e))){
            Vec3 delta=foe.getBoundingBox().getCenter().subtract(q.origin);
            if(!Rules.cone(delta.x,delta.y,delta.z,q.aim.x,q.aim.y,q.aim.z,range,CONE_COS))continue;
            var to=foe.getBoundingBox().getCenter();
            if(!Places.loadedRay(w,q.origin,to)||w.clip(new net.minecraft.world.level.ClipContext(q.origin,to,
                   net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            if(foe instanceof ServerPlayer sp && sp.isBlocking()&&delta.lengthSqr()<=9){
                var shield=sp.getUseItem().getItem();sp.stopUsingItem();sp.getCooldowns().addCooldown(shield,35);
                sp.level().broadcastEntityEvent(sp,(byte)30);
                Fx.hit(w,sp.getEyePosition().add(sp.getLookAngle().scale(.45)).add(0,-.4,0),true);
            }
            var pd=p.getPersistentData();
            net.minecraft.nbt.Tag prevCat=pd.get("pvp_skill_damage_cat");
            if(prevCat!=null)prevCat=prevCat.copy();
            pd.putString("pvp_skill_damage_cat","none");
            boolean hitPower;
            try{
                hitPower=foe.hurt(p.damageSources().playerAttack(p),Settings.POWER_DAMAGE.get().floatValue());
            }finally{
                if(prevCat==null)pd.remove("pvp_skill_damage_cat");
                else pd.put("pvp_skill_damage_cat",prevCat);
            }
            if(hitPower){
                foe.knockback(Settings.POWER_PUSH.get(),-delta.x,-delta.z);foe.hurtMarked=true;
                Fx.hit(w,to,false);
            }
        }
        Fx.sound(w,q.origin,SoundEvents.GENERIC_EXPLODE,.85f);
    }
    private static boolean wall(ServerPlayer p){
        Vec3 base=Places.aimFloor(p,Settings.TARGET_RANGE.get());
        if(base==null)return Snap.deny(p,"wall_unsafe");
        var w=p.serverLevel();boolean x=Math.abs(p.getLookAngle().z)>=Math.abs(p.getLookAngle().x);
        var box=RealityWall.box(base,x);
        if(!w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
           ||box.minX<w.getWorldBorder().getMinX()||box.maxX>w.getWorldBorder().getMaxX()
           ||box.minZ<w.getWorldBorder().getMinZ()||box.maxZ>w.getWorldBorder().getMaxZ()||!w.noCollision(p,box)
           ||!w.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive()&&!e.isSpectator()).isEmpty())return Snap.deny(p,"wall_unsafe");
        if(!w.addFreshEntity(RealityWall.create(p,base,x)))return false;
        Fx.sound(w,base,SoundEvents.AMETHYST_CLUSTER_PLACE,.7f);return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public void projectile(ProjectileImpactEvent e){
        if(e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof RealityWall wall){
            e.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
            if(e.getProjectile().level() instanceof ServerLevel w){
                Fx.block(w,wall,hit.getLocation());
                e.getProjectile().discard();
            }
        }
    }
    private static boolean ward(ServerPlayer p){
        LivingEntity hit=p.isShiftKeyDown()?p:Places.entityAim(p,Settings.TARGET_RANGE.get(),e->true);
        if(!(hit instanceof ServerPlayer ally)||!Teams.ally(p,ally))return Snap.deny(p,"no_ally");
        if(WARDS.containsKey(ally.getUUID()))return Snap.deny(p,"already_warded");
        WARDS.put(ally.getUUID(),new Target(Owner.of(p,Settings.SOUL_TICKS.get()),ally.getUUID()));
        Fx.bind(p,ally);
        Snap.msg(ally,"warded");return true;
    }
    /** Final damage after mitigation. A ward does not counter generic-kill/snap or override a death after the fact. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void soulDamage(LivingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getAmount()<=0||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        var m=WARDS.get(p.getUUID());if(m==null||e.getAmount()<p.getHealth())return;
        var caster=m.owner.get(p.server);
        if(caster==null||!Teams.ally(caster,p)){WARDS.remove(p.getUUID());return;}
        WARDS.remove(p.getUUID());
        if(p.getHealth()<1)p.setHealth(1);
        e.setAmount(Math.max(0,p.getHealth()-1));
        Fx.rescue(p);Snap.msg(p,"ward_saved");
    }
    private static boolean mind(ServerPlayer p){
        // The nearest visible body intercepts the aim even when that body is not a valid enemy.
        var target=Places.entityAim(p,Settings.TARGET_RANGE.get(),e->true);
        if(target==null||!Teams.enemy(p,target))return Snap.deny(p,"no_enemy");
        TRACES.put(p.getUUID(),new Trace(Owner.of(p,Settings.MIND_TICKS.get()),target));
        showTrace(p,target,Vec3.ZERO);Fx.mind(p,target,Settings.MIND_TICKS.get(),true);return true;
    }
    private static void showTrace(ServerPlayer caster,LivingEntity target,Vec3 motion){
        for(var viewer:caster.serverLevel().players())if(Teams.ally(caster,viewer)){
            double dx=target.getX()-viewer.getX(),dz=target.getZ()-viewer.getZ();
            double bearing=Math.toDegrees(Math.atan2(-dx,dz));
            double rel=Mth.wrapDegrees(bearing-viewer.getYRot());
            String[] arrows={"↑","↗","→","↘","↓","↙","←","↖"};int ix=Math.floorMod((int)Math.round(rel/45),8);
            String move=motion.horizontalDistanceSqr()<.0009?"·":
                arrows[Math.floorMod((int)Math.round(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-motion.x,motion.z))-viewer.getYRot())/45),8)];
            Snap.msg(viewer,"trace",target.getDisplayName(),arrows[ix],Math.round(viewer.distanceTo(target)),move);
        }
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        MinecraftServer srv=e.getServer();long now=srv.overworld().getGameTime();
        MARKS.entrySet().removeIf(entry->{
            var m=entry.getValue();var p=m.owner.get(srv);
            if(p==null){var online=srv.getPlayerList().getPlayer(entry.getKey());if(online!=null)cooldown(online,Stone.TIME);return true;}
            long left=m.owner.until-now;
            if(left%3==1 && left!=Settings.TIME_TICKS.get())Fx.clock(p.serverLevel(),m.pos,left);
            return false;
        });
        for(var en:new ArrayList<>(GATES.entrySet())){var g=en.getValue();var p=g.owner.get(srv);
            if(p==null){GATES.remove(en.getKey(),g);continue;}updateGate(p,g,now);}
        for(var key:new ArrayList<>(WAVES.keySet())){
            var q=WAVES.get(key);if(q==null)continue;var p=q.owner.get(srv);
            if(p==null || now>=q.impact){WAVES.remove(key);if(p!=null)impact(p,q);}
            else if(q.impact-now<Settings.POWER_DELAY.get() && (q.impact-now)%2==1)
                Fx.power(p.serverLevel(),q.origin,q.aim,q.impact-now);
        }
        WARDS.entrySet().removeIf(entry->{var m=entry.getValue();var p=m.owner.get(srv);var target=srv.getPlayerList().getPlayer(m.target);
            if(p==null || target==null || !Teams.ally(p,target))return true;
            if((m.owner.until-now)%4==1)Fx.ward(target,m.owner.until-now);
            return false;});
        TRACES.entrySet().removeIf(entry->{var m=entry.getValue();var p=m.owner.get(srv);
            if(p==null||!(p.serverLevel().getEntity(m.target) instanceof LivingEntity target)||!Teams.enemy(p,target))return true;
            long left=m.owner.until-now;
            if(left%5==0 && left!=Settings.MIND_TICKS.get())Fx.mind(p,target,left,false);
            if(now%10==0){Vec3 pos=target.position();showTrace(p,target,pos.subtract(m.previous));m.previous=pos;}return false;});
        GATE_LOCKS.values().removeIf(t->t<=now); LAST_CAST.values().removeIf(t->t<now-2);Snap.RECENT.values().removeIf(t->t<now-2);
    }
    private static void clear(ServerPlayer p){
        var id=p.getUUID();Snap.clearHint(id);
        if(MARKS.remove(id)!=null)cooldown(p,Stone.TIME);
        GATES.remove(id);WAVES.remove(id); WARDS.entrySet().removeIf(e->e.getKey().equals(id)||e.getValue().owner.id.equals(id));
        TRACES.entrySet().removeIf(e->e.getKey().equals(id)||e.getValue().target.equals(id));GATE_LOCKS.remove(id);LAST_CAST.remove(id);
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)Recharge.sync(p);}
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)Recharge.sync(p);}
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public void changed(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public void died(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public void stop(ServerStoppedEvent e){
        MARKS.clear();GATES.clear();WAVES.clear();WARDS.clear();TRACES.clear();GATE_LOCKS.clear();LAST_CAST.clear();Snap.RECENT.clear();Snap.clearHints();
    }
}
