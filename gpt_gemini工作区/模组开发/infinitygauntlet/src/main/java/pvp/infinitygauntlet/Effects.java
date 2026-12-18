package pvp.infinitygauntlet;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
        gateFx(p.serverLevel(),g);Fx.sound(p.serverLevel(),a,SoundEvents.BEACON_ACTIVATE,1.45f);
        Snap.msg(p,"gate");return true;
    }
    private static boolean near(ServerPlayer p,Vec3 g){
        double dx=p.getX()-g.x,dz=p.getZ()-g.z;return dx*dx+dz*dz<.95*.95 && Math.abs(p.getY()-g.y)<1.35;
    }
    private static void gateFx(ServerLevel w,Gate g){
        for(Vec3 at:List.of(g.a,g.b))Fx.ring(w,at.add(0,1.05,0),Stone.SPACE,.96,14,true);
    }
    private static void updateGate(ServerPlayer owner,Gate g,long now){
        if(now%8==0)gateFx(owner.serverLevel(),g);
        var current=new HashSet<UUID>();
        for(var p:owner.serverLevel().players()){
            if(!Snap.candidatesMatch(owner,p,g.owner.scope)||p.isPassenger()||p.isSleeping())continue;
            boolean a=near(p,g.a),b=near(p,g.b);UUID id=p.getUUID();if(!a&&!b)continue;current.add(id);
            if(Rules.enter(true,g.inside.contains(id),now,GATE_LOCKS.getOrDefault(id,0L))){
                Vec3 dest=a?g.b:g.a;
                if(Places.move(p,dest)){
                    GATE_LOCKS.put(id,now+12);Fx.sound(owner.serverLevel(),dest,SoundEvents.ENDERMAN_TELEPORT,1.3f);
                }else Snap.msg(p,"blocked");
            }
        }
        g.inside.clear();g.inside.addAll(current);
    }
    private static boolean time(ServerPlayer p){
        var id=p.getUUID();var a=MARKS.get(id);
        if(a!=null){
            if(a.owner.get(p.server)!=p){MARKS.remove(id);cooldown(p,Stone.TIME);return Snap.deny(p,"expired");}
            if(!Places.move(p,a.pos))return Snap.deny(p,"blocked");
            MARKS.remove(id);Fx.spark(p.serverLevel(),p.position().add(0,.8,0),Stone.TIME,20,.38);
            Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.8f);Snap.msg(p,"recalled");return true;
        }
        if(!Places.safe(p,p.position(),true))return Snap.deny(p,"mark_unsafe");
        MARKS.put(id,new Mark(Owner.of(p,Settings.TIME_TICKS.get()),p.position()));
        Fx.ring(p.serverLevel(),p.position().add(0,.12,0),Stone.TIME,.7,13,false);
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,1.5f); Snap.msg(p,"marked");return true;
    }
    private static boolean power(ServerPlayer p){
        Vec3 aim=p.getLookAngle().normalize();long now=Snap.now(p);int delay=Settings.POWER_DELAY.get();
        WAVES.put(p.getUUID(),new Wave(Owner.of(p,delay+3),p.getEyePosition(),aim,now+delay));
        for(int i=1;i<=4;i++)Fx.point(p.serverLevel(),p.getEyePosition().add(aim.scale(i*.75)),Stone.POWER,1.3f);
        Fx.sound(p.serverLevel(),p.position(),SoundEvents.BEACON_POWER_SELECT,.7f);
        return true;
    }
    private static void impact(ServerPlayer p,Wave q){
        var w=p.serverLevel();var range=Settings.POWER_RANGE.get(); Vec3 horizontal=q.aim.multiply(1,0,1).normalize();
        if(horizontal.lengthSqr()<.01)horizontal=new Vec3(0,0,1);
        var side=new Vec3(-horizontal.z,0,horizontal.x);
        for(int i=1;i<=5;i++)for(int k=-2;k<=2;k++){
            Vec3 pt=q.origin.add(q.aim.scale(range*i/5.0)).add(side.scale(k*i*.19)); Fx.point(w,pt,Stone.POWER,1.5f);
        }
        for(var foe:w.getEntitiesOfClass(LivingEntity.class,new AABB(q.origin,q.origin).inflate(range),e->Teams.enemy(p,e))){
            Vec3 delta=foe.getBoundingBox().getCenter().subtract(q.origin);
            if(!Rules.cone(delta.x,delta.y,delta.z,q.aim.x,q.aim.y,q.aim.z,range,.72))continue;
            var to=foe.getBoundingBox().getCenter();
            if(!Places.loadedRay(w,q.origin,to)||w.clip(new net.minecraft.world.level.ClipContext(q.origin,to,
                   net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            if(foe instanceof ServerPlayer sp && sp.isBlocking()&&delta.lengthSqr()<=9){
                var shield=sp.getUseItem().getItem();sp.stopUsingItem();sp.getCooldowns().addCooldown(shield,35);
                sp.level().broadcastEntityEvent(sp,(byte)30);
            }
            if(foe.hurt(p.damageSources().playerAttack(p),Settings.POWER_DAMAGE.get().floatValue())){
                foe.knockback(Settings.POWER_PUSH.get(),-delta.x,-delta.z);foe.hurtMarked=true;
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
        if(e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof RealityWall){
            e.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
            if(!e.getProjectile().level().isClientSide)e.getProjectile().discard();
        }
    }
    private static boolean ward(ServerPlayer p){
        LivingEntity hit=p.isShiftKeyDown()?p:Places.entityAim(p,Settings.TARGET_RANGE.get(),e->true);
        if(!(hit instanceof ServerPlayer ally)||!Teams.ally(p,ally))return Snap.deny(p,"no_ally");
        if(WARDS.containsKey(ally.getUUID()))return Snap.deny(p,"already_warded");
        WARDS.put(ally.getUUID(),new Target(Owner.of(p,Settings.SOUL_TICKS.get()),ally.getUUID()));
        Fx.spark(p.serverLevel(),ally.position().add(0,1,0),Stone.SOUL,18,.35);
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
        Fx.spark(p.serverLevel(),p.position().add(0,1,0),Stone.SOUL,30,.48);Snap.msg(p,"ward_saved");
    }
    private static boolean mind(ServerPlayer p){
        // The nearest visible body intercepts the aim even when that body is not a valid enemy.
        var target=Places.entityAim(p,Settings.TARGET_RANGE.get(),e->true);
        if(target==null||!Teams.enemy(p,target))return Snap.deny(p,"no_enemy");
        TRACES.put(p.getUUID(),new Trace(Owner.of(p,Settings.MIND_TICKS.get()),target));
        showTrace(p,target,Vec3.ZERO);Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,1.75f);return true;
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
            if(now%8==0){Fx.ring(p.serverLevel(),m.pos.add(0,.11,0),Stone.TIME,.65,10,false);Fx.spark(p.serverLevel(),m.pos.add(0,1,0),Stone.TIME,4,.22);}
            return false;
        });
        for(var en:new ArrayList<>(GATES.entrySet())){var g=en.getValue();var p=g.owner.get(srv);
            if(p==null){GATES.remove(en.getKey(),g);continue;}updateGate(p,g,now);}
        for(var key:new ArrayList<>(WAVES.keySet())){
            var q=WAVES.get(key);if(q==null)continue;var p=q.owner.get(srv);
            if(p==null || now>=q.impact){WAVES.remove(key);if(p!=null)impact(p,q);}
        }
        WARDS.entrySet().removeIf(entry->{var m=entry.getValue();var p=m.owner.get(srv);var target=srv.getPlayerList().getPlayer(m.target);
            if(p==null || target==null || !Teams.ally(p,target))return true;
            if(now%12==0)Fx.spark(p.serverLevel(),target.position().add(0,1.3,0),Stone.SOUL,3,.2);return false;});
        TRACES.entrySet().removeIf(entry->{var m=entry.getValue();var p=m.owner.get(srv);
            if(p==null||!(p.serverLevel().getEntity(m.target) instanceof LivingEntity target)||!Teams.enemy(p,target))return true;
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
