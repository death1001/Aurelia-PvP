package pvp.thanos.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import pvp.thanos.*;
import pvp.thanos.entity.ThanosIllusionEntity;
import pvp.thanos.network.*;
import java.util.Comparator;

public final class ThanosSkillActions {
    private ThanosSkillActions() {}
    static void fx(ServerPlayer p,int kind,Vec3 start,Vec3 end,int ticks){
        ThanosVfxPacket.player(p,kind,start,end,ticks);
    }
    static void sound(ServerPlayer p,SoundEvent sound,float pitch){
        p.serverLevel().playSound(null,p.blockPosition(),sound,SoundSource.PLAYERS,1f,pitch);
    }
    public static boolean enemy(ServerPlayer p, LivingEntity e) {
        return p.level()==e.level() && !(e instanceof ThanosIllusionEntity) && !AllyCheck.isFriendly(p,e);
    }
    public static boolean visible(ServerPlayer p,Vec3 from,LivingEntity e){
        return p.level().clip(new ClipContext(from,e.getBoundingBox().getCenter(),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static Vec3 hand(ServerPlayer p) {
        Vec3 d=p.getLookAngle(), eye=p.getEyePosition();
        Vec3 v=eye.add(d.scale(.45)).add(0,-.24,0).subtract(d.cross(new Vec3(0,1,0)).scale(.3));
        return p.level().clip(new ClipContext(eye,v,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS?v:eye;
    }
    public static void preparePower(ServerPlayer p){
        Vec3 h=hand(p); fx(p,0,h,h.add(p.getLookAngle().scale(6)),3);
        ThanosAbilities.triggerSkillAnim(p,ThanosStatePacket.ACTION_ATTACK,8);
    }
    public static boolean castPowerStone(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),d=p.getLookAngle(),end=eye.add(d.scale(6));
        boolean hit=false;
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(6),v->enemy(p,v))){
            Vec3 delta=e.getBoundingBox().getCenter().subtract(eye);
            if(delta.lengthSqr()>36 || delta.normalize().dot(d)<.45 || !visible(p,eye,e))continue;
            if(e.hurt(p.damageSources().playerAttack(p),30f)){
                hit=true; end=e.getBoundingBox().getCenter();
                e.knockback(.85,p.getX()-e.getX(),p.getZ()-e.getZ());e.hurtMarked=true;
            }
        }
        fx(p,1,hand(p),end,7);sound(p,ThanosMod.SOUND_POWER_PUNCH.get(),.94f);
        return hit;
    }
    public static boolean castSpaceStone(ServerPlayer p){
        Vec3 spot=ThanosMath.findPlayerBlinkSpot(p.serverLevel(),p,24);
        if(spot==null){p.displayClientMessage(Component.literal("前方没有安全落点"),true);return false;}
        Vec3 old=p.position();
        fx(p,2,old,spot,8);
        p.teleportTo(p.serverLevel(),spot.x,spot.y,spot.z,p.getYRot(),p.getXRot());
        p.fallDistance=0;fx(p,3,spot,old,8);ThanosAbilities.triggerSkillAnim(p,ThanosStatePacket.ACTION_BLINK,6);
        sound(p,ThanosMod.SOUND_SPACE_BLINK.get(),1.05f);return true;
    }
    public static void castTimeStone(ServerPlayer p){
        fx(p,4,p.position(),p.getEyePosition(),12);sound(p,ThanosMod.SOUND_TIME_DODGE.get(),1.25f);
        p.displayClientMessage(Component.literal("时间预知 · 四秒内抵消下一次有效伤害"),true);
    }
    public static void counter(ServerPlayer p){
        fx(p,5,p.position(),p.getEyePosition(),10);sound(p,ThanosMod.SOUND_TIME_DODGE.get(),.86f);
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(4),
            v->enemy(p,v)&&v.distanceToSqr(p)<=16&&visible(p,p.getEyePosition(),v))){
            e.knockback(.9,p.getX()-e.getX(),p.getZ()-e.getZ());e.hurtMarked=true;
        }
    }
    public static void castRealityStone(ServerPlayer p){
        ServerLevel sl=p.serverLevel();
        var nearest=sl.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(14),
            v->enemy(p,v)&&v.distanceToSqr(p)<=196&&visible(p,p.getEyePosition(),v)).stream()
            .min(Comparator.comparingDouble(v->v.distanceToSqr(p))).orElse(null);
        Vec3 center=nearest!=null?nearest.position():p.position();
        for(int i=0;i<3;i++){
            var e=ThanosMod.THANOS_ILLUSION.get().create(sl);if(e==null)continue;
            double ang=Math.toRadians(p.getYRot()+120*i);
            Vec3 at=center.add(3*Math.cos(ang),0,3*Math.sin(ang));
            if(!sl.hasChunkAt(BlockPos.containing(at)) || !sl.noCollision(e,e.getBoundingBox().move(at.subtract(e.position()))) || !sl.getWorldBorder().isWithinBounds(BlockPos.containing(at)))at=p.position();
            e.moveTo(at.x,at.y,at.z,p.getYRot(),0);e.setOwnerUUID(p.getUUID());e.setArmDelay(8+10*i);
            if(sl.addFreshEntity(e))fx(p,6,at,center,10);
        }
        sound(p,ThanosMod.SOUND_REALITY_CLONE.get(),1);
    }
    public static void castSixStoneBeam(ServerPlayer p){
        Vec3 h=hand(p);
        var tr=ThanosMath.traceBeam(p.serverLevel(),p,h,p.getLookAngle(),26,0,1,e->false);
        fx(p,8,h,tr.end(),4);ThanosAbilities.startBeamSession(p);sound(p,ThanosMod.SOUND_SIX_BEAM.get(),1);
    }
    public static void tickSixStoneBeam(ServerPlayer p,ThanosAbilities.BeamSession s,boolean damage){
        long elapsed=p.serverLevel().getGameTime()-(s.endTick-SkillCooldowns.BEAM_DURATION);
        if(elapsed<4 || (!damage && elapsed%2!=0))return;
        Vec3 h=hand(p);
        var tr=ThanosMath.traceBeam(p.serverLevel(),p,h,p.getLookAngle(),26,1,0,v->enemy(p,v)&&visible(p,h,v));
        fx(p,9,h,tr.end(),3);
        if(!damage)return;
        for(var e:tr.targets()){
            int n=s.hitCounts.getOrDefault(e.getUUID(),0);
            if(n<5 && e.hurt(p.damageSources().indirectMagic(p,p),8f))s.hitCounts.put(e.getUUID(),n+1);
        }
    }
    public static void beginSnapSkill(ServerPlayer p){
        ThanosAbilities.startSnapWindup(p);fx(p,10,hand(p),p.position(),10);
    }
    public static void spawnSnapWindupParticles(ServerPlayer p){ /* The windup renderer spans all ten ticks. */ }
    public static void executeSnapBurst(ServerPlayer p){
        Vec3 c=p.position();fx(p,11,c,c.add(14,0,0),14);sound(p,ThanosMod.SOUND_SNAP.get(),.94f);
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(14),
            v->enemy(p,v)&&v.distanceToSqr(p)<=196&&visible(p,p.getEyePosition(),v))){
            if(e.hurt(ThanosMath.snapDamageSource(p.serverLevel(),p),32f))ThanosMath.pushAway3To5Blocks(c,e);
        }
    }
}