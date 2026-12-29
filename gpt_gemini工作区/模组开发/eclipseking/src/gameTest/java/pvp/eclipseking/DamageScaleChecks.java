package pvp.eclipseking;

import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;
import net.minecraft.world.phys.Vec3;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class DamageScaleChecks {
    static void durable(net.minecraft.world.entity.LivingEntity e){e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(150);e.setHealth(150);}
    static final int EXPECTED_MULTIPLIER = 2;
    static void check(String id,float before,float after,float base) {
        float applied=before-after;
        System.out.println("ECLIPSE-DAMAGE ["+id+"] measured="+applied+" baseline="+base+" factor="+EXPECTED_MULTIPLIER);
        MeleeChecks.ok(Math.abs(applied-base*EXPECTED_MULTIPLIER)<0.003f,id+": "+applied);
    }
    @GameTest(template="eclipsekit") public static void boostedBladeAndAfterburn(GameTestHelper h){
        var p=MeleeChecks.king(h);
        try{
            var r=Regalia.of(p);FormChecks.settled(r,2);RoyalSkills.openDomain(p,new RoyalSkills.Cast(p,RoyalSkills.G,r));
            MeleeChecks.ok(RoyalSkills.bonus(p),"domain really active");
            var v=MeleeChecks.cow(h,p,0,3);durable(v);MeleeChecks.input(p,0);MeleeChecks.ticks(p,5);
            check("domain-sweep",150,v.getHealth(),11.5f*1.50f);
            var move=new Halberd.Move();move.type=Halberd.SLAM;move.form=2;move.yaw=0;
            v.invulnerableTime=0;float before=v.getHealth();Halberd.strike(p,move,false);
            check("domain-slam+phase-ember",before,v.getHealth(),18*1.15f*1.50f+2);
            MeleeChecks.ok(v.invulnerableTime>0,"retained immunity window");
        }finally{Transformation.end(p);}h.succeed();
    }
    @GameTest(template="eclipsekit") public static void haltAndSpearDamage(GameTestHelper h){
        var p=MeleeChecks.king(h);
        try{
            var r=Regalia.of(p);var charge=new RoyalSkills.Cast(p,RoyalSkills.E,r);
            var v=MeleeChecks.cow(h,p,0,2);durable(v);
            RoyalSkills.finishCharge(p,charge,11);check("charge-endpoint",150,v.getHealth(),18*1.50f);
            float prev=v.getHealth();v.invulnerableTime=0;RoyalSkills.finishCharge(p,charge,12);
            check("no-duplicate-endpoint",prev,v.getHealth(),0);
            var c=new RoyalSkills.Cast(p,RoyalSkills.R,r);c.points=java.util.List.of(v.position());
            v.invulnerableTime=0;prev=v.getHealth();RoyalSkills.spear(p,c,0);
            check("spear-single",prev,v.getHealth(),12);for(int i=1;i<8;i++)RoyalSkills.spear(p,c,i);
            check("spear-eight-on-one",prev,v.getHealth(),24);
        }finally{Transformation.end(p);}h.succeed();
    }
    @GameTest(template="eclipsekit") public static void twelveEmbersAndFireImmunity(GameTestHelper h){
        var p=MeleeChecks.king(h);
        try{
            var v=MeleeChecks.cow(h,p,0,3);v.invulnerableTime=15;
            for(int i=0;i<12;i++)RoyalSkills.burn(p,v);
            check("twelve-embers",100,v.getHealth(),24);
            MeleeChecks.ok(v.invulnerableTime==15,"unchanged target iframe");
            v.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,100));
            float prev=v.getHealth();RoyalSkills.burn(p,v);
            check("fire-resistance",prev,v.getHealth(),0);
        }finally{Transformation.end(p);}h.succeed();
    }
}