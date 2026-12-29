package pvp.eclipseking;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class PassiveChecks {
    static void near(float value,float wanted,String why){MeleeChecks.ok(Math.abs(value-wanted)<.005f,why+" actual="+value+" expected="+wanted);}
    static float speed(FakePlayer p){var a=p.getAttribute(Attributes.MOVEMENT_SPEED);return (float)(a.getValue()/a.getBaseValue());}
    static float hp(FakePlayer p){return Regalia.of(p).hp();}
    static void wound(FakePlayer p,float raw) {p.setHealth(p.getHealth()-raw);}
    static class DummyPlayer extends FakePlayer{
        DummyPlayer(ServerLevel l){super(l,new GameProfile(UUID.randomUUID(),"EKPassiveTarget"));setGameMode(GameType.SURVIVAL);}
        @Override public boolean isInvulnerableTo(DamageSource src){return false;}
        // A just-created server player has spawn protection; exercise the real protected player
        // damage method. The separate packaged-client witness uses a naturally joined player.
        void receive(DamageSource source,float n){super.actuallyHurt(source,n);}
    }
    @GameTest(template="eclipsekit") public static void lifestealActualHpAndOverkill(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);
        try{
            wound(p,40);float original=r.hp();near(original,r.max()-40,"direct loss once");
            var cow=MeleeChecks.cow(h,p,0,3);cow.setAbsorptionAmount(10);
            cow.hurt(p.damageSources().playerAttack(p),10);near(cow.getHealth(),95,"15 physical minus 10 absorption");
            near(hp(p),original+.75f,"only five real HP heal");
            cow.invulnerableTime=0;cow.setHealth(2);cow.hurt(p.damageSources().playerAttack(p),40);
            near(hp(p),original+1.05f,"two HP overkill cap");
            var protectedCow=MeleeChecks.cow(h,p,1,3);protectedCow.setAbsorptionAmount(50);
            protectedCow.hurt(p.damageSources().playerAttack(p),10);near(protectedCow.getHealth(),100,"absorbed");
            near(hp(p),original+1.05f,"zero damage no healing");
            p.heal(10);near(hp(p),original+1.05f,"external healing remains blocked");
            near(p.getHealth(),p.getMaxHealth()*hp(p)/r.max(),"HUD projection");
        }finally{Transformation.end(p);}h.succeed();
    }
    @GameTest(template="eclipsekit") public static void damageTypesAndFriendIsolation(GameTestHelper h){
        var p=MeleeChecks.king(h);var v=MeleeChecks.cow(h,p,0,4);
        var board=p.level().getScoreboard();var team=board.addPlayerTeam("kp"+UUID.randomUUID().toString().substring(0,10));
        try{
            wound(p,60);float before=hp(p);
            var arrow=new Arrow(h.getLevel(),p);v.hurt(p.damageSources().arrow(arrow,p),10);
            near(v.getHealth(),85,"physical owner arrow x1.5");
            v.invulnerableTime=0;RoyalSkills.sunDamage(p,v,10);near(v.getHealth(),75,"solar unboosted");
            v.invulnerableTime=0;RoyalSkills.burn(p,v);near(v.getHealth(),71,"fire unboosted");
            near(hp(p),before+29*.15f,"arrow solar and burn siphon");
            board.addPlayerToTeam(p.getScoreboardName(),team);board.addPlayerToTeam(v.getScoreboardName(),team);
            v.invulnerableTime=0;v.hurt(p.damageSources().playerAttack(p),10);
            near(v.getHealth(),61,"ally receives no bonus");near(hp(p),before+29*.15f,"no friendly siphon");
            board.removePlayerFromTeam(v.getScoreboardName(),team);v.invulnerableTime=0;v.setInvulnerable(true);
            v.hurt(p.damageSources().playerAttack(p),10);near(hp(p),before+29*.15f,"invulnerable no siphon");
        }finally{board.removePlayerTeam(team);Transformation.end(p);}h.succeed();
    }
    @GameTest(template="eclipsekit") public static void kingLedgerAndPhysicalSpeedLifecycle(GameTestHelper h){
        var p=MeleeChecks.king(h);var v=new DummyPlayer(h.getLevel());v.setPos(p.position().add(0,0,4));
        try{
            near(speed(p),1.4f,"speed phase one");KingCombat.resume(p);near(speed(p),1.4f,"idempotent resume");
            float before=hp(p);wound(p,25);float wounded=hp(p);near(before-wounded,25f,"exact lifecycle setHealth");
            v.receive(p.damageSources().playerAttack(p),8);near(v.getHealth(),8,"real Player damage setter");
            near(hp(p),wounded+1.8f,"player branch siphon");
            var r=Regalia.of(p);FormChecks.settled(r,3);KingCombat.resume(p);near(speed(p),1.68f,"phase three bonus stacks with tempo");
            near(r.factor(false),.85f,"three retains basic reduction");near(r.factor(true),1.25f*.85f,"core preserved");
            Transformation.end(p);near(speed(p),1,"speed cleared");float vanilla=p.getHealth();v.setHealth(20);
            v.receive(p.damageSources().playerAttack(p),8);near(v.getHealth(),12,"uncrowned unboosted");near(p.getHealth(),vanilla,"uncrowned no siphon");
        }finally{if(Transformation.pending(p))Transformation.end(p);}h.succeed();
    }
    @GameTest(template="eclipsekit") public static void attachedKingVsKingAfterMitigation(GameTestHelper h){
        var attacker=MeleeChecks.king(h);var victim=new DummyPlayer(h.getLevel());victim.setPos(attacker.position().add(5,0,5));
        try{
            MeleeChecks.ok(Transformation.begin(victim,null,false)==null,"equip defender");
            wound(attacker,40);float before=hp(victim),start=hp(attacker);
            // Magic bypasses armor. Use the vanilla indirectMagic for explicit ownership.
            victim.receive(attacker.damageSources().indirectMagic(attacker,attacker),20);
            near(before-hp(victim),17,"no duplicate reduction");
            near(hp(attacker)-start,2.55f,"seventeen real boss ledger HP not projected hearts");
            float a=hp(victim);victim.receive(victim.damageSources().indirectMagic(victim,victim),10);
            near(a-hp(victim),8.5f,"no self siphon");
            near(victim.getHealth(),victim.getMaxHealth()*hp(victim)/Regalia.of(victim).max(),"projected hearts");
        }finally{if(Transformation.pending(victim))Transformation.end(victim);Transformation.end(attacker);}h.succeed();
    }
}
