package pvp.spiderman.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.AllyCheck;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.item.SpiderArmor;
import pvp.spiderman.network.FxPacket;

/** Only warns about visible, approaching danger; no evasion, immunity, enemy location,
 * extra damage processing, projectile edits, or world-wide entity scans. */
@Mod.EventBusSubscriber(modid=SpidermanMod.MODID)
public final class SpiderSense {
    private static final String LAST="spiderman_sense_last";
    private static final int INTERVAL=4,COOLDOWN=28;
    private SpiderSense(){}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)
           ||!SpiderAbilities.isTransformed(p)||p.isSpectator()||!p.isAlive()
           ||p.tickCount%INTERVAL!=0||!SpiderArmor.valid(p,SpiderAbilities.getSessionToken(p)))return;
        long now=p.serverLevel().getGameTime(), last=p.getPersistentData().getLong(LAST);
        if(p.getPersistentData().contains(LAST)&&now>=last&&now-last<COOLDOWN)return;
        if(incoming(p)||closeSwing(p)){
            p.getPersistentData().putLong(LAST,now);
            FxPacket.sendSense(p);
        }
    }

    private static boolean incoming(ServerPlayer p){
        var box=p.getBoundingBox().inflate(.35);
        var shots=p.serverLevel().getEntitiesOfClass(Projectile.class,box.inflate(14), q->
            q.isAlive() && (q instanceof AbstractArrow || q instanceof AbstractHurtingProjectile)
                  && q.getDeltaMovement().lengthSqr()>.025);
        // Bounded geometry work per check; the query only touches nearby loaded sections.
        int checked=0;
        Vec3 motion=p.getDeltaMovement();
        if(motion.lengthSqr()>1.5)motion=motion.normalize().scale(1.2);
        for(Projectile q:shots){
            if(++checked>24)break;
            if(!(q.getOwner() instanceof LivingEntity foe)||AllyCheck.isFriendly(p,foe))continue;
            Vec3 pos=q.position(),velocity=q.getDeltaMovement();
            Vec3 relative=velocity.subtract(motion);
            Vec3 center=box.getCenter();
            if(center.subtract(pos).dot(relative)<=0)continue;
            double t=SenseMath.closestTick(center.x-pos.x,center.y-pos.y,center.z-pos.z,relative.x,relative.y,relative.z);
            if(t<.25||t>8)continue;
            if(box.clip(pos,pos.add(relative.scale(8))).isEmpty())continue;
            Vec3 hit=pos.add(velocity.scale(t));
            if(p.serverLevel().clip(new ClipContext(pos,hit,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,q)).getType()!=HitResult.Type.MISS)continue;
            if(!p.hasLineOfSight(q))continue;
            return true;
        }
        return false;
    }

    private static boolean closeSwing(ServerPlayer p){
        var nearby=p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(3.4),
            foe->foe!=p&&foe.isAlive()&&!foe.isSpectator());
        int checked=0;
        for(LivingEntity foe:nearby){
            if(++checked>12)break;
            if(AllyCheck.isFriendly(p,foe)||!p.hasLineOfSight(foe))continue;
            if(foe instanceof Mob mob&&mob.getTarget()!=p)continue;
            if(foe.distanceToSqr(p)>12.25)continue;
            Vec3 toward=p.getEyePosition().subtract(foe.getEyePosition()).normalize();
            if(foe.getLookAngle().dot(toward)<.73)continue;
            float swing=foe.getAttackAnim(0f);
            if(swing>0&&swing<.35f)return true;
        }
        return false;
    }
}