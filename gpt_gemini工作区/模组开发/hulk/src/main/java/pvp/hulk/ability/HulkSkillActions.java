package pvp.hulk.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.hulk.AllyCheck;
import pvp.hulk.HulkMod;
import pvp.hulk.network.HulkStatePacket;
import pvp.hulk.network.HulkVfxPacket;

import java.util.List;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.sounds.SoundEvents;

public final class HulkSkillActions {
    public static final double SUPER_JUMP_VY=0.96, LEAP_SPEED=1.88;
    public static final double LAND_SLAM_RADIUS=6.5, ROAR_RANGE=16, SMASH_RANGE=5.5;
    public static final float LAND_SLAM_DAMAGE=13, ROAR_DAMAGE=20;
    public static final double ROAR_HALF_ANGLE_COS=Math.cos(Math.toRadians(50));
    public static final double ROAR_KB_HORIZ=1.50, ROAR_KB_VERT=.48;
    private HulkSkillActions() {}

    public static boolean isInRoarCone(Vec3 origin,Vec3 dir,Vec3 target,double range) {
        return inside(origin,dir,target,range,ROAR_HALF_ANGLE_COS);
    }
    private static boolean inside(Vec3 origin,Vec3 dir,Vec3 target,double range,double cos) {
        Vec3 delta=target.subtract(origin).multiply(1,0,1);
        return Math.abs(target.y-origin.y)<=3 && delta.lengthSqr()<=range*range
            && (cos<0 || delta.lengthSqr()>1e-6 && delta.normalize().dot(dir)>=cos);
    }
    // Use the arena module's own polygon only in its designated world.
    static double clearance(ServerPlayer p,LivingEntity t,Vec3 dir) {
        var border=p.level().getWorldBorder();
        double rx=t.getBbWidth()*.5, x=t.getX(), z=t.getZ();
        double xRoom=dir.x>1e-8?(border.getMaxX()-rx-x)/dir.x:dir.x< -1e-8?(border.getMinX()+rx-x)/dir.x:Double.POSITIVE_INFINITY;
        double zRoom=dir.z>1e-8?(border.getMaxZ()-rx-z)/dir.z:dir.z< -1e-8?(border.getMinZ()+rx-z)/dir.z:Double.POSITIVE_INFINITY;
        double room=Math.max(0,Math.min(xRoom,zRoom));
        if (room>0 && net.minecraftforge.fml.ModList.get().isLoaded("aureliabounds")
                && p.level().dimension()==net.minecraft.world.level.Level.OVERWORLD
                && pvp.bounds.Arena.inside(t.getX(),t.getY(),t.getZ())
                && "Aurelia".equals(p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                        .toAbsolutePath().normalize().getFileName().toString())) {
            for(int i=0;i<=22;i++) {
                if (!pvp.bounds.Arena.inside(t.getX()+i*dir.x,t.getY(),t.getZ()+i*dir.z))
                    return Math.min(room,Math.max(0,i-1.5));
            }
        }
        return room;
    }

    public static void castSuperJump(ServerPlayer p) {
        Vec3 dir=horizontalLook(p);
        HulkAbilities.markSuperJumping(p);
        p.setDeltaMovement(dir.scale(LEAP_SPEED).add(0,SUPER_JUMP_VY,0));
        p.hurtMarked=p.hasImpulse=true;
        p.resetFallDistance();
        HulkAbilities.triggerSkillAnim(p,HulkStatePacket.ACTION_SUPER_JUMP,22);
        p.serverLevel().playSound(null,p.blockPosition(),HulkMod.SOUND_SUPER_JUMP.get(),SoundSource.PLAYERS,1.2f,.83f);
        HulkVfxPacket.sendToTracking(p.serverLevel(),p.position(),1,2.8f,dir);
    }
    public static void executeLandingShockwave(ServerPlayer p) {
        var c=GammaCombat.cast(p);
        double range=GammaCombat.fury(p)>=50?7:LAND_SLAM_RADIUS;
        boolean dive=c!=null && c.plunge && p.level().getGameTime()>=c.dropAt;
        burst(p,p.position(),horizontalLook(p),dive?12:2,range,-1,dive?10:LAND_SLAM_DAMAGE,.79,.44);
        p.serverLevel().playSound(null,p.blockPosition(),HulkMod.SOUND_LAND_SLAM.get(),SoundSource.PLAYERS,1.4f,.82f);
    }
    public static void castRageSmash(ServerPlayer p) {
        GammaCombat.start(p,1,6);
        HulkAbilities.triggerSkillAnim(p,HulkStatePacket.ACTION_SMASH,12);
        HulkVfxPacket.sendToTracking(p.serverLevel(),p.position(),6,(float)SMASH_RANGE,horizontalLook(p));
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.IRON_GOLEM_ATTACK,SoundSource.PLAYERS,.9f,.65f);
    }
    static void smash(ServerPlayer p,GammaCombat.Cast c) {
        if (GammaCombat.spend(p)) {
            p.addEffect(new MobEffectInstance(HulkMod.RAGE_EFFECT.get(),SkillCooldowns.RAGE_DURATION_TICKS,0,false,false,true));
            HulkAbilities.activateRage(p,SkillCooldowns.RAGE_DURATION_TICKS);
        }
        if(c.charge>0 && p.onGround() && clearance(p,p,c.dir)>2){
            Vec3 step=c.dir.scale(.34);
            if(p.level().noCollision(p,p.getBoundingBox().expandTowards(step.scale(2)))){
                p.setDeltaMovement(step);p.hurtMarked=true;
            }
        }
        burst(p,c.origin,c.dir,c.charge==2?13:3,SMASH_RANGE,0,c.charge==2?20:c.charge==1?16:14,.98+.14*c.charge,.36);
        p.serverLevel().playSound(null,p.blockPosition(),HulkMod.SOUND_SMASH_RAGE.get(),SoundSource.PLAYERS,1.2f,.88f);
    }
    public static void castHulkRoar(ServerPlayer p) {
        HulkAbilities.scheduleRoarBurst(p,9);
        HulkAbilities.triggerSkillAnim(p,HulkStatePacket.ACTION_ROAR,17);
        HulkVfxPacket.sendToTracking(p.serverLevel(),p.position(),7,(float)ROAR_RANGE,horizontalLook(p));
        p.serverLevel().playSound(null,p.blockPosition(),HulkMod.SOUND_ROAR.get(),SoundSource.PLAYERS,1.4f,.9f);
    }
    public static void executeRoarCone(ServerPlayer p) {
        GammaCombat.Cast c=GammaCombat.cast(p);
        if(c!=null && c.slot==2) burst(p,c.origin,c.dir,4,ROAR_RANGE,ROAR_HALF_ANGLE_COS,ROAR_DAMAGE,ROAR_KB_HORIZ,ROAR_KB_VERT);
    }
    static void punch(ServerPlayer p,LivingEntity main,Vec3 hit,int step,int fury){
        var level=p.serverLevel();
        Vec3 dir=horizontalLook(p);
        HulkVfxPacket.sendToTracking(level,hit,20+step,step==4?3:1.25f,dir);
        level.playSound(null,main.blockPosition(),step==4?SoundEvents.GENERIC_EXPLODE:
            step==2?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.PLAYER_ATTACK_STRONG,
            SoundSource.PLAYERS,step==4?.62f:.8f,1.16f-.13f*step);
        if(step==3 && p.onGround() && clearance(p,p,dir)>2 && p.distanceToSqr(main)>2.25
                && p.level().noCollision(p,p.getBoundingBox().expandTowards(dir.scale(.7)))){
            p.setDeltaMovement(dir.scale(.29));p.hurtMarked=true;
        }
        if(step!=2 && step!=4 && fury<25)return;
        double radius=step==4?3:step==2?2.3:1.35;
        int hits=0;
        for(var t:level.getEntitiesOfClass(LivingEntity.class,new AABB(hit,hit).inflate(radius,1.6,radius))){
            if(t==main || !GammaCombat.enemy(p,t) || !p.hasLineOfSight(t) || t.distanceToSqr(hit)>radius*radius
                    || step==2 && !inside(p.position(),dir,t.position(),4,0)
                    || level.clip(new ClipContext(hit.add(0,.9,0),t.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            float before=t.getHealth()+t.getAbsorptionAmount();
            if(!GammaCombat.skillHit(p,t,step==4?4:step==2?2:1) || t.getHealth()+t.getAbsorptionAmount()>=before)continue;
            if(step==4)t.knockback(.52,hit.x-t.getX(),hit.z-t.getZ());
            if(++hits>=4)break;
        }
    }
    private static void burst(ServerPlayer p,Vec3 origin,Vec3 dir,int type,double range,double cos,float damage,double speed,double up) {
        ServerLevel level=p.serverLevel();

        for (LivingEntity t:level.getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(type==13?10:range,3.1,type==13?10:range))) {
            Vec3 delta=t.position().subtract(origin);
            double along=delta.dot(dir);
            boolean lane=type==13 && along>0 && along<=10 && Math.abs(delta.y)<=3
                    && Math.abs(delta.x*dir.z-delta.z*dir.x)<=1.2;
            if (!GammaCombat.enemy(p,t) || (!lane && !inside(origin,dir,t.position(),range,cos)) || !p.hasLineOfSight(t)
                    || level.clip(new ClipContext(origin.add(0,1.2,0),t.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
            Vec3 away=t.position().subtract(origin).multiply(1,0,1).normalize();
            if (away.lengthSqr()<.1) away=dir;
            // Shield faces the locked impact origin, even if the caster strafes during wind-up.
            if (t.isBlocking() && t.getViewVector(1).dot(away)<0) {
                HulkVfxPacket.sendToTracking(level,t.position(),25,1,dir);
                level.playSound(null,t.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.85f,.86f);
                continue;
            }
            float before=t.getHealth()+t.getAbsorptionAmount();
            boolean core=type==12 && delta.horizontalDistanceSqr()<=9;
            if (!GammaCombat.skillHit(p,t,core?16:damage) || !t.isAlive() || t.getHealth()+t.getAbsorptionAmount()>=before) continue;
            if(type!=4) HulkVfxPacket.sendToTracking(level,t.position(),26,1,dir);
            double factor=Mth.clamp(1-t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),0,1);
            double margin=clearance(p,t,away);
            t.setDeltaMovement(away.scale(Math.min((core?.32:speed)*factor,margin/12)).add(0,(core?.60:up)*factor,0));
            t.hurtMarked=t.hasImpulse=true;
            level.playSound(null,t.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.8f,.7f);
        }
        HulkVfxPacket.sendToTracking(level,origin,type,(float)range,dir);
    }

    public static Vec3 horizontalLook(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 h = new Vec3(look.x, 0.0D, look.z);
        if (h.lengthSqr() > 1.0e-5D) return h.normalize();
        float yawRad = sp.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
    }
}
