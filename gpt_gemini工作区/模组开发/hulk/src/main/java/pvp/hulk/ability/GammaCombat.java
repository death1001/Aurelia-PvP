package pvp.hulk.ability;

import java.util.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import pvp.hulk.item.HulkMorpherItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import pvp.hulk.*;
import pvp.hulk.network.*;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

@Mod.EventBusSubscriber(modid=HulkMod.MODID)
public final class GammaCombat {
    private static final Map<UUID,State> states = new HashMap<>();
    private static final String DODGE = "AureliaAfterstepLastCastTick";
    private static final String AIR = "qinggong:air_next";
    private static final boolean EPIC = ModList.get().isLoaded("epicfight");
    private static final boolean MATCH = ModList.get().isLoaded("pvpbattle");
    private static java.lang.reflect.Method bell;
    private static class State {
        int fury,combo,chargeShown;
        long lastPunch=-100;
        boolean secondary;
        LivingEntity struck;
        Vec3 impact;
        long lastHit, recover;
        final Deque<Long> points = new ArrayDeque<>();
        Cast cast;
    }
    static class Cast {
        final Vec3 origin;
        Vec3 dir;
        final float yaw;
        long held=-1;
        int charge;
        boolean released, plunge;
        long dropAt;
        Vec3 last;
        final long start, due;
        final int slot;
        boolean airborne;
        Cast(ServerPlayer p, int slot, int delay) {
            yaw=p.getYRot();
            origin = last = p.position();
            dir = HulkSkillActions.horizontalLook(p);
            start = p.level().getGameTime();
            due = start + delay;
            this.slot = slot;
        }
    }
    static State state(ServerPlayer p) { return states.computeIfAbsent(p.getUUID(), k -> new State()); }
    static void interruptActive(ServerPlayer p) {
        State s=states.get(p.getUUID());
        if (s==null || s.cast==null) return;
        s.cast=null;
        modifier(p,Attributes.MOVEMENT_SPEED,WIND,0,false);
        if(s.chargeShown!=0){s.chargeShown=0;ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new HulkVfxPacket(14,0,0,0,0,0,0,0));}
        HulkAbilities.broadcastState(p,HulkStatePacket.ACTION_NONE,0,true);
    }
    public static int fury(ServerPlayer p) { return HulkAbilities.isTransformed(p)?state(p).fury:0; }
    private static final UUID WIND=UUID.fromString("cb540e08-a671-411a-a3a6-c255cd000001");
    private static final UUID BRACE=UUID.fromString("cb540e08-a671-411a-a3a6-c255cd000002");
    private static void modifier(ServerPlayer p,net.minecraft.world.entity.ai.attributes.Attribute attr,UUID key,double value,boolean active) {
        var a=p.getAttribute(attr);
        if(a==null)return;
        if(!active){if(a.getModifier(key)!=null)a.removeModifier(key);}
        else if(a.getModifier(key)==null)a.addTransientModifier(new AttributeModifier(key,"Gamma stance",value,
                key.equals(WIND)?AttributeModifier.Operation.MULTIPLY_TOTAL:AttributeModifier.Operation.ADDITION));
    }
    static void clear(ServerPlayer p) {
        states.remove(p.getUUID());
        modifier(p,Attributes.MOVEMENT_SPEED,WIND,0,false);
        modifier(p,Attributes.KNOCKBACK_RESISTANCE,BRACE,0,false);
    }
    static int combo(ServerPlayer p){return state(p).combo;}
    static boolean bare(ServerPlayer p) {
        return (p.getMainHandItem().isEmpty() || p.getMainHandItem().getItem() instanceof HulkMorpherItem)
                && p.getOffhandItem().isEmpty();
    }
    public static void input(ServerPlayer p,int action) {
        Cast c=cast(p);
        if(c==null || blocked(p))return;
        long now=p.level().getGameTime();
        if(c.slot==1 && !c.released){
            if(action==HulkActionSyncPacket.HOLD)c.held=now;
            if(action==HulkActionSyncPacket.RELEASE)c.released=true;
            if(action==HulkActionSyncPacket.CANCEL)state(p).cast=null;
        } else if(action==HulkActionSyncPacket.DIVE && c.slot==0 && !c.plunge && !p.onGround()
                && now-c.start>=3 && now<c.due-5 && p.getPersistentData().getLong(AIR)<=now){
            var pos=p.position();
            var ray=p.level().clip(new net.minecraft.world.level.ClipContext(pos,pos.add(0,-12,0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            if(ray.getType()==net.minecraft.world.phys.HitResult.Type.MISS || pos.y-ray.getLocation().y<1.6)return;
            c.plunge=true;c.dropAt=now+3;
            p.setDeltaMovement(0,Math.min(.12,Math.max(0,p.getDeltaMovement().y)),0);
            p.hurtMarked=true;
            HulkVfxPacket.sendToTracking(p.serverLevel(),ray.getLocation(),9,fury(p)>=50?7:6.5f,c.dir);
            HulkAbilities.triggerSkillAnim(p,HulkStatePacket.ACTION_SMASH,10);
        }
    }
    static boolean skillHit(ServerPlayer p,LivingEntity t,float damage) {
        State s=state(p);
        boolean was=s.secondary;
        s.secondary=true;
        try {return t.hurt(p.damageSources().playerAttack(p),damage);}
        finally {s.secondary=was;}
    }
    static boolean busy(ServerPlayer p) {
        State s = state(p);
        return s.cast != null || s.recover > p.level().getGameTime();
    }
    private static boolean epicStunned(ServerPlayer p) {
        var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        return patch != null && (patch.getEntityState().hurt() || patch.getEntityState().knockDown());
    }
    private static boolean blocked(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping() || p.isFallFlying()
                || p.getAbilities().flying || p.isInWaterOrBubble() || p.isInLava() || p.isBlocking()
                || p.getAttributeValue(Attributes.MOVEMENT_SPEED) <= 0 || (EPIC && epicStunned(p))) return true;
        if (p.getPersistentData().contains(DODGE) && p.server.overworld().getGameTime() - p.getPersistentData().getLong(DODGE) < 6) return true;
        if (MATCH) try {
            if (bell == null) bell = Class.forName("pvp.pvpbattle.HolyBell").getMethod("blocksActiveSkill",ServerPlayer.class);
            return (boolean)bell.invoke(null,p);
        } catch (ReflectiveOperationException ex) { return true; }
        return false;
    }
    static boolean ready(ServerPlayer p, int slot) {
        return !busy(p) && !blocked(p) && (slot != 0 || (p.onGround()
                && HulkSkillActions.clearance(p,p,HulkSkillActions.horizontalLook(p))>=17
                && p.getPersistentData().getLong(AIR) <= p.level().getGameTime()
                && p.level().noCollision(p,p.getBoundingBox().move(0,.65,0))));
    }
    static void start(ServerPlayer p,int slot,int delay) { state(p).cast = new Cast(p,slot,delay); }
    static Cast cast(ServerPlayer p) { return state(p).cast; }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void teleport(EntityTeleportEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && HulkAbilities.isTransformed(p)) state(p).cast = null;
    }
    static boolean enemy(ServerPlayer p, LivingEntity t) {
        return !(t instanceof ArmorStand) && t.isAttackable() && !t.isInvulnerable() && !AllyCheck.isFriendly(p,t)
                && (!(t instanceof ServerPlayer target) || p.canHarmPlayer(target) && p.server.isPvpAllowed());
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void physical(LivingHurtEvent e) {
        var src=e.getSource();
        if(e.getEntity() instanceof ServerPlayer target && fury(target)>=50
            && src.getEntity() instanceof LivingEntity attacker && enemy(target,attacker)
            && !src.is(DamageTypeTags.BYPASSES_ARMOR))e.setAmount(e.getAmount()*.94f);
        if (src.getEntity() instanceof ServerPlayer p && src.getDirectEntity()==p && HulkAbilities.isEnraged(p)
                && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) && enemy(p,e.getEntity()))
            e.setAmount(e.getAmount()*1.15f);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity source)) return;
        var victim=e.getEntity();
        float amount=Math.min(victim.getHealth(),e.getAmount());
        if (!(amount>0) || source==victim) return;
        if (source instanceof ServerPlayer p && HulkAbilities.isTransformed(p) && enemy(p,victim)) {
            State s=state(p);
            long now=p.level().getGameTime();
            if(!s.secondary && !busy(p) && bare(p) && e.getSource().getDirectEntity()==p
                && (e.getSource().is(DamageTypes.PLAYER_ATTACK) || e.getSource().getClass().getName().startsWith("yesman.epicfight."))
                && p.distanceToSqr(victim)<=25 && now-s.lastPunch>=4){
                s.combo=now-s.lastPunch>24?1:s.combo%4+1;
                s.lastPunch=now;
                s.struck=victim;
                s.impact=victim.position();
                HulkAbilities.triggerSkillAnim(p,20+s.combo,s.combo==4?11:7);
            }
            gain(p,amount);
        }
        if (victim instanceof ServerPlayer p && HulkAbilities.isTransformed(p) && enemy(p,source)) gain(p,amount*1.5f);
    }
    private static void gain(ServerPlayer p,float damage) {
        State s=state(p);
        long now=s.lastHit=p.level().getGameTime();
        while (!s.points.isEmpty() && now-s.points.peekFirst()>=20) s.points.removeFirst();
        int n=Math.min(Math.min(16,32-s.points.size()),Math.min(100-s.fury,(int)Math.ceil(damage*1.5)));
        if (n<=0) return;
        for(int i=0;i<n;i++) s.points.addLast(now);
        int before=s.fury;
        s.fury+=n;
        sync(p,s, before<40 && s.fury>=40 || before/25!=s.fury/25 ? 2 : 1);
    }
    static boolean spend(ServerPlayer p) {
        State s=state(p);
        if (s.fury<40 || HulkAbilities.isEnraged(p)) return false;
        s.fury-=40;
        sync(p,s,3);
        return true;
    }
    private static void sync(ServerPlayer p, State s, int cue) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new HulkVfxPacket(8,0,0,0,s.fury,cue,0,0));
    }
    static void tick(ServerPlayer p) {
        State s=state(p);
        long now=p.level().getGameTime();
        if (s.fury>0 && now-s.lastHit>100 && (now-s.lastHit)%5==0) { s.fury--; sync(p,s,0); }
        modifier(p,Attributes.KNOCKBACK_RESISTANCE,BRACE,.12,s.fury>=75);
        if(!bare(p) || now-s.lastPunch>24){s.combo=0;s.struck=null;}
        if(s.struck!=null){
            LivingEntity target=s.struck;
            s.struck=null;
            if(!blocked(p) && target.level()==p.level() && p.position().distanceToSqr(s.impact)<36)
                HulkSkillActions.punch(p,target,s.impact,s.combo,s.fury);
        }
        Cast c=s.cast;
        int display=c!=null && c.slot==1 && c.held>=0 && !c.released?(int)(now-c.start):0;
        if(display!=s.chargeShown){
            s.chargeShown=display;
            ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new HulkVfxPacket(14,0,0,0,display,0,0,0));
        }
        modifier(p,Attributes.MOVEMENT_SPEED,WIND,-.45,c!=null && c.slot==1 && c.held>=0);
        if (c==null) return;
        if (blocked(p) || c.last.distanceToSqr(p.position())>12 || !p.connection.isAcceptingMessages()
                || (c.slot!=0 && c.origin.distanceToSqr(p.position())>6.25)) { interruptActive(p); return; }
        c.last=p.position();
        if (c.slot==0) {
            if (now>c.due || p.getPersistentData().getLong(AIR)>now || p.horizontalCollision
                    || (!c.airborne && now-c.start>10)) { s.cast=null; return; }
            if(c.plunge && now==c.dropAt && !p.onGround()){
                p.setDeltaMovement(0,-1.65,0);p.hurtMarked=true;
            }
            if (!p.onGround()) { c.airborne=true; return; }
            if (!c.airborne || p.level().noCollision(p,p.getBoundingBox().move(0,-.08,0))) return;
            s.recover=now+4;
            try { HulkSkillActions.executeLandingShockwave(p); }
            finally {s.cast=null;}
        } else if (now>=c.due) {
            if(c.slot==1 && c.held>=0){
                // A missing lease ends charging at the last confirmed level; never silently eat the committed skill.
                    if(!c.released && now-c.held>5)c.released=true;
                int duration=(int)Math.min(26,c.held-c.start);
                c.charge=duration>=17?2:duration>=7?1:0;
                if(now-c.start<26 && !c.released) {
                    float turn=net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(p.getYRot()-c.yaw),-35,35);
                    c.dir=Vec3.directionFromRotation(0,c.yaw+turn);
                    if((now-c.start)%3==0)HulkVfxPacket.sendToTracking(p.serverLevel(),c.origin,c.charge==2?11:10,5.5f,c.dir);
                    if(now-c.start==7 || now-c.start==17)p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.IRON_GOLEM_REPAIR,SoundSource.PLAYERS,.6f,c.charge==1?.75f:1.1f);
                    return;
                }
                HulkAbilities.triggerSkillAnim(p,HulkStatePacket.ACTION_SMASH,10);
            }
            s.recover=now+5;
            try {
                if (c.slot==1) HulkSkillActions.smash(p,c);
                else HulkSkillActions.executeRoarCone(p);
            } finally { s.cast=null; }
        }
    }
}
