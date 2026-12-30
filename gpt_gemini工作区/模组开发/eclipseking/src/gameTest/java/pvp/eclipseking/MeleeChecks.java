package pvp.eclipseking;

import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.effect.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class MeleeChecks {
    static void ok(boolean yes,String msg){TrialChecks.check(yes,msg);}
    static FakePlayer king(GameTestHelper h){
        var p=TrialChecks.actor(h);
        ok(Transformation.begin(p,null,false)==null,"transform");
        p.setPos(p.getX(),245,p.getZ());p.setYRot(0);p.yBodyRot=0;return p;
    }
    static Cow cow(GameTestHelper h,FakePlayer p,double x,double z){
        var v=EntityType.COW.create(h.getLevel());v.setNoAi(true);v.setNoGravity(true);
        v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        v.setHealth(100);v.setPos(p.getX()+x,p.getY(),p.getZ()+z);h.getLevel().addFreshEntity(v);return v;
    }
    static void input(FakePlayer p,int op){
        var m=Halberd.view(p);Halberd.input(p,Halberd.session(p),m==null?1:m.sequence+1,op);
    }
    static void ticks(FakePlayer p,int n){var r=Regalia.of(p);for(int i=0;i<n;i++){r.tick();Halberd.update(p,r);}}
    @GameTest(template="eclipsekit") public static void meleeChain(GameTestHelper h){
        var p=king(h);var front=cow(h,p,0,3);var rear=cow(h,p,0,-3);front.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(160);front.setHealth(160);
        input(p,0);ticks(p,4);ok(front.getHealth()==160,"windup");
        ticks(p,1);ok(front.getHealth()==130 && rear.getHealth()==100,"sweep front only");
        ticks(p,2);input(p,0);ok(!Halberd.view(p).buffered,"early buffer");
        ticks(p,1);input(p,0);ticks(p,4);ok(Halberd.view(p).type==2,"queued rise");
        front.invulnerableTime=0;ticks(p,7);ok(front.getHealth()==94 && front.getDeltaMovement().y>.5,"launch");
        ticks(p,3);input(p,0);ticks(p,5);ok(Halberd.view(p).type==3,"queued slam");
        var rim=cow(h,p,2.4,4);front.invulnerableTime=0;ticks(p,13);
        ok(front.getHealth()==40&&rim.getHealth()==100,"slam width");
        front.invulnerableTime=0;ticks(p,3);ok(front.getHealth()==40&&rim.getHealth()==76,"rim once front="+front.getHealth()+" rim="+rim.getHealth()+" player="+p.position()+" cow="+rim.position()+" victims="+Halberd.view(p).victims+" rimid="+rim.getUUID()+" eye="+p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),rim.getEyePosition(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType());
        ticks(p,8);ok(Halberd.view(p).type==0,"end");Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void guardAndCounter(GameTestHelper h){
        var p=king(h);var r=Regalia.of(p);r.d.putInt("sun",3);var a=cow(h,p,0,3);
        var rear=cow(h,p,0,-3);input(p,1);
        var wrong=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().mobAttack(rear),10);
        Halberd.guard(wrong);ok(wrong.getAmount()==10 && !wrong.isCanceled(),"back bypass");
        ticks(p,6);var event=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().mobAttack(a),10);
        Halberd.guard(event);ok(event.isCanceled()&&r.sun()==4,"perfect on last frame");
        var again=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().mobAttack(a),10);Halberd.guard(again);
        ok(!again.isCanceled()&&Math.abs(again.getAmount()-2)<.01&&r.sun()==4,"perfect only once");
        input(p,0);ok(Halberd.view(p).type==5&&r.sun()==2,"riposte start cost");
        ticks(p,5);ok(a.getHealth()==58&&rear.getHealth()==100&&a.getDeltaMovement().horizontalDistance()>.5,"riposte arc and knockback");
        ticks(p,8);input(p,1);ok(!Halberd.guarding(p),"shared cooldown");Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void blockedAndInterrupted(GameTestHelper h){
        var p=king(h);var v=cow(h,p,0,4);var r=Regalia.of(p);
        var l=p.serverLevel();var loc=net.minecraft.core.BlockPos.containing(p.getX(),p.getEyeY(),p.getZ()+2);
        for(int j=-2;j<=1;j++) l.setBlockAndUpdate(loc.above(j),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        input(p,0);ticks(p,5);ok(v.getHealth()==100,"solid wall occludes");for(int j=-2;j<=1;j++) l.removeBlock(loc.above(j),false);
        r.d.putInt("guard",1);r.hit(UUID.randomUUID(),true,false,false);ticks(p,1);ok(Halberd.view(p).type!=0&&!r.down()&&r.guard()==0,"obsolete guard NBT cannot interrupt an attack");
        input(p,1);ok(!Halberd.guarding(p),"attack recovery blocks guard");ticks(p,80);
        input(p,1);ticks(p,7);var hit=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().mobAttack(v),75);
        Halberd.guard(hit);ok(hit.getAmount()==15&&!Halberd.guarding(p)&&r.active("cdRIPOSTE"),"break after 60");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void inputIsolation(GameTestHelper h){
        var p=king(h);Halberd.input(p,UUID.randomUUID(),0,0);ok(Halberd.view(p)==null,"wrong transformation");
        input(p,1);Halberd.input(p,Halberd.session(p),1,2);ok(Halberd.guarding(p),"same sequence ignored");
        ticks(p,60);ok(!Halberd.guarding(p),"max duration");ticks(p,119);input(p,1);ok(!Halberd.guarding(p),"cooldown exact");
        ticks(p,1);input(p,1);ok(Halberd.guarding(p),"ready");input(p,2);
        ok(!Halberd.guarding(p)&&Regalia.of(p).active("cdRIPOSTE"),"release");
        Transformation.end(p);ok(Halberd.view(p)==null,"no retained state");h.succeed();
    }
    @GameTest(template="eclipsekit") public static void shapeLimits(GameTestHelper h){
        ok(Halberd.shape(1,false,5.5,0,3)&&!Halberd.shape(1,false,5.51,0,3),"sweep boundary");
        ok(!Halberd.shape(2,false,2,4,0)&&Halberd.shape(1,false,2,4,0),"rise narrower");
        ok(Halberd.shape(3,true,9,2.75,0)&&!Halberd.shape(3,false,8,1.751,0),"rim");
        ok(!Halberd.shape(5,false,-1,0,0)&&!Halberd.shape(5,false,8,0,3.1),"rear and elevation");
        var p=king(h);input(p,0);ticks(p,25);input(p,0);ok(Halberd.view(p).type==1,"expired combo");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void meleeDuel(GameTestHelper h){
        // Forge FakePlayer is invulnerable unconditionally; this fixture accepts attacks like a survival client.
        var p=new FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"DuelKing")){
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s){return false;}
        };
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setPos(h.absolutePos(new net.minecraft.core.BlockPos(0,6,0)).getCenter());
        ok(Transformation.begin(p,null,false)==null,"duel equip");p.setPos(p.getX(),245,p.getZ());p.setYRot(0);
        var r=Regalia.of(p);r.d.putInt("sun",3);
        var enemy=cow(h,p,0,3);enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(128);enemy.setHealth(128);var friend=cow(h,p,-1,3);
        var board=p.level().getScoreboard();String team="e6"+UUID.randomUUID().toString().substring(0,9);
        var t=board.addPlayerTeam(team);
        try{
            board.addPlayerToTeam(p.getScoreboardName(),t);board.addPlayerToTeam(friend.getScoreboardName(),t);
            input(p,1);float hp=r.hp();
            // The fresh unconnected test player also has vanilla spawn protection. Dispatch the normal
            // Forge attack event; verify-melee separately exercises real ServerPlayer.hurt twice per mode.
            var incoming=new net.minecraftforge.event.entity.living.LivingAttackEvent(p,p.damageSources().mobAttack(enemy),9);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(incoming);
            ok(incoming.isCanceled()&&r.hp()==hp && p.hurtTime==0 && r.sun()==4,"exact parry event and resource");
            input(p,0);ticks(p,5);ok(enemy.getHealth()==86 && friend.getHealth()==100,"enemy only counter");
            ticks(p,8);input(p,0);enemy.invulnerableTime=0;ticks(p,5);ok(enemy.getHealth()==56,"sweep");
            ticks(p,3);input(p,0);ticks(p,4);enemy.invulnerableTime=0;ticks(p,7);ok(enemy.getHealth()==20,"rise");
            ticks(p,3);input(p,0);ticks(p,5);enemy.invulnerableTime=0;ticks(p,13);
            ok(enemy.isDeadOrDying()&&friend.getHealth()==100,"melee victory, no friendly damage");Transformation.end(p);
        }finally{board.removePlayerTeam(t);}
        h.succeed();
    }
    @GameTest(template="eclipsekit") public static void parryConditions(GameTestHelper h){
        var p=king(h);var r=Regalia.of(p);r.d.putInt("sun",1);
        input(p,1);input(p,0);ok(Halberd.guarding(p)&&r.sun()==1,"counter requires two sun");
        var neutral=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().generic(),10);
        Halberd.guard(neutral);ok(neutral.getAmount()==10&&!neutral.isCanceled(),"environment bypass");
        var e=cow(h,p,0,3);ticks(p,7);
        var large=new net.minecraftforge.event.entity.living.LivingHurtEvent(p,p.damageSources().mobAttack(e),200);
        Halberd.guard(large);ok(large.getAmount()==140 && !Halberd.guarding(p),"guard cap and overflow");
        Transformation.end(p);h.succeed();
    }
}
