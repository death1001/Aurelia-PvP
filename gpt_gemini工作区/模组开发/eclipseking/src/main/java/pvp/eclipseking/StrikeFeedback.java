package pvp.eclipseking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.*;
import static pvp.eclipseking.KingSync.Contact.*;

/** Sole damage presentation entry, called after the final (including duel) health setter. */
final class StrikeFeedback {
    static KingSync.Contact classify(ServerPlayer p, DamageSource src){
        if(RoyalRetainer.fromGuard(src))return GUARD;
        if(src.typeHolder().unwrapKey().map(k->k.location().toString().equals("eclipseking:domain_burn")).orElse(false))return DOMAIN;
        if(RoyalPolearm.nativeDamage(src))return RoyalPolearm.finisher(src)?FINISH:NORMAL;
        if(src==RoyalSkills.directSkill.get()||src.is(RoyalSkills.SOLAR))return SKILL;
        if(!src.is(DamageTypes.PLAYER_ATTACK))return null;
        var m=Halberd.view(p);
        if(m!=null&&m.type==Halberd.COUNTER)return COUNTER;
        if(m!=null&&m.type>=1&&m.type<=3)return m.type==3?FINISH:NORMAL;
        return null;
    }
    static void loss(ServerPlayer p,LivingEntity target,DamageSource src){
        var kind=classify(p,src);if(kind==null)return;
        if(target instanceof ServerPlayer victim)KingSync.impact(victim,kind,true);
        // Persistent damage never drives the owner's camera.
        if(kind==GUARD||kind==DOMAIN)return;
        long now=p.level().getGameTime();
        if(now-RoyalSkills.lastImpact.getOrDefault(p,-999L)<3)return;
        RoyalSkills.lastImpact.put(p,now);
        KingSync.impact(p,kind,false);
        if(p.connection!=null&&!(p instanceof net.minecraftforge.common.util.FakePlayer))
            KingSounds.privateTo(p,KingSounds.MELEE_CONTACT,kind==FINISH?.72f:.52f);
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,target.getX(),
            target.getY()+target.getBbHeight()*.55,target.getZ(),kind==FINISH?8:4,.17,.19,.17,.065);
    }
}
