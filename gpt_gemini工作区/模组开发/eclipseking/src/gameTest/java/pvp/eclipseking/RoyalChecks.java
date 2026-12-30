package pvp.eclipseking;
import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class RoyalChecks {
    static void ok(boolean a,String text){MeleeChecks.ok(a,text);}
    static void tick(FakePlayer p,int n){var r=Regalia.of(p);for(int i=0;i<n;i++){r.tick();RoyalSkills.update(p,r);}}
    static void key(FakePlayer p,int n){MeleeChecks.input(p,n);}
    static void plant(FakePlayer p,double x,double z){p.level().setBlockAndUpdate(BlockPos.containing(p.getX()+x,p.getY()-1,p.getZ()+z),Blocks.STONE.defaultBlockState());}
    @GameTest(template="eclipsekit") public static void stomp(GameTestHelper h){
        var p=MeleeChecks.king(h);var a=MeleeChecks.cow(h,p,0,2);var b=MeleeChecks.cow(h,p,0,5);var c=MeleeChecks.cow(h,p,0,8);var jump=MeleeChecks.cow(h,p,1,8);
        plant(p,0,8);key(p,3);tick(p,8);ok(a.getHealth()==100,"windup");
        tick(p,1);ok(a.getHealth()==52&&b.getHealth()==100,"inner");
        tick(p,3);ok(b.getHealth()==64&&c.getHealth()==100,"mid");
        tick(p,3);ok(c.getHealth()==76&&jump.getHealth()==100,"jump outer");
        tick(p,9);ok(RoyalSkills.view(p)==null&&Regalia.of(p).active("cdQ"),"end");
        p.level().removeBlock(BlockPos.containing(p.getX(),p.getY()-1,p.getZ()+8),false);Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void charge(GameTestHelper h){
        var p=MeleeChecks.king(h);var a=MeleeChecks.cow(h,p,0,3);Vec3 start=p.position();key(p,4);tick(p,10);ok(p.position().equals(start),"windup");
        tick(p,1);ok(p.getZ()-start.z>1.5&&a.getHealth()==58,"swept");
        p.setYRot(90);tick(p,1);var c=RoyalSkills.view(p);ok(Math.abs(c.yaw-4)<.01,"turn rate");
        key(p,4);ok(c.end==12,"manual stop");tick(p,9);ok(RoyalSkills.view(p)==null,"recovery");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void fullCharge(GameTestHelper h){
        var p=MeleeChecks.king(h);p.setPos(p.getX(),275,p.getZ());var base=p.position();
        p.serverLevel().getChunkAt(BlockPos.containing(base));p.serverLevel().getChunkAt(BlockPos.containing(base.add(0,0,12)));p.serverLevel().getChunkAt(BlockPos.containing(base.add(0,0,24)));
        key(p,4);tick(p,23);ok(Math.abs(p.getZ()-base.z-24)<1e-6&&RoyalSkills.view(p).end==23,"exact 24 block free path: "+p.position().subtract(base));
        tick(p,9);ok(RoyalSkills.view(p)==null,"recovery");Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void chargeWall(GameTestHelper h){
        var p=MeleeChecks.king(h);var z=p.getZ();var pos=BlockPos.containing(p.getX(),p.getY(),z+4);
        for(int j=0;j<3;j++)p.level().setBlockAndUpdate(pos.above(j),Blocks.STONE.defaultBlockState());
        key(p,4);tick(p,15);ok(RoyalSkills.view(p).end>=0&&p.getZ()<z+4,"solid stop");
        for(int j=0;j<3;j++)p.level().removeBlock(pos.above(j),false);
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void locksAndCap(GameTestHelper h){
        var p=MeleeChecks.king(h);var a=MeleeChecks.cow(h,p,0,3);var b=MeleeChecks.cow(h,p,0,8);
        RoyalSkills.ranged.put(p,new java.util.HashMap<>(java.util.Map.of(b.getUUID(),0)));
        key(p,5);tick(p,24);var c=RoyalSkills.view(p);ok(!c.points.isEmpty()&&c.points.get(0).equals(b.position()),"priority "+c.points+" expected "+b.position());
        c.points=java.util.List.of(b.position(),a.position());tick(p,16);ok(b.getHealth()==76&&a.getHealth()==100,"locked first");
        tick(p,28);ok(b.getHealth()==52&&a.getHealth()==52,"two impacts cap");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void gravity(GameTestHelper h){
        var p=MeleeChecks.king(h);var a=MeleeChecks.cow(h,p,0,3);var b=MeleeChecks.cow(h,p,0,12);key(p,6);tick(p,14);var r=Regalia.of(p);
        ok(r.open()&&RoyalSkills.rooted(p)&&a.getDeltaMovement().z<0&&b.getDeltaMovement().z<0,"open and gravity");
        b.setPos(b.getX(),b.getY(),p.getZ()+18);tick(p,50);ok(a.getHealth()==68&&b.getHealth()==100,"explosion");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void gravityInterrupt(GameTestHelper h){
        var p=MeleeChecks.king(h);var a=MeleeChecks.cow(h,p,0,3);var r=Regalia.of(p);key(p,6);tick(p,14);key(p,6);ok(RoyalSkills.view(p)==null&&r.active("cdF")&&!r.active("action"),"early no refund");
        tick(p,70);ok(a.getHealth()==100,"no latent explosion");r.d.remove("cdF");key(p,6);tick(p,5);r.d.putInt("guard",1);r.hit(UUID.randomUUID(),true,false,false);tick(p,1);ok(RoyalSkills.view(p)!=null&&!r.down(),"posture cannot interrupt");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void domain(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);
        p.setHealth(r.max()*.5f);r.settle();key(p,8);tick(p,100);var d=RoyalSkills.domains.get(p);
        ok(d!=null&&RoyalSkills.bonus(p)&&r.active("domain")&&r.sun()==0&&!r.begin(Regalia.Skill.G),"R opens independent domain once");
        var origin=d.origin;tick(p,40);p.setPos(origin.add(25,0,0));ok(!RoyalSkills.bonus(p),"outside");p.setPos(origin);ok(RoyalSkills.bonus(p),"reentry");
        tick(p,120);ok(r.sun()>1,"regen after R exposure");tick(p,100);ok(!RoyalSkills.domains.containsKey(p)&&!r.active("domain"),"expiry");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void domainCleanup(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);p.setHealth(r.max()*.5f);r.settle();key(p,8);tick(p,100);ok(RoyalSkills.domains.containsKey(p)&&r.active("domain"),"domain before logout");RoyalSkills.logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));ok(!RoyalSkills.domains.containsKey(p)&&!r.active("domain"),"logout clear");
        r.d.putInt("sun",8);r.d.remove("cdG");r.d.remove("open");r.d.remove("weak");key(p,8);tick(p,20);ok(RoyalSkills.view(p)!=null,"cast before dimension");RoyalSkills.dimension(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(p,net.minecraft.world.level.Level.OVERWORLD,net.minecraft.world.level.Level.NETHER));ok(RoyalSkills.view(p)==null&&!r.active("action"),"dimension windup interrupted");
        ok(RoyalSkills.inside(Vec3.ZERO,new Vec3(24,12,0),24,12)&&!RoyalSkills.inside(Vec3.ZERO,new Vec3(24,12.01,0),24,12),"boundary");
        ok(r.active("cdG")&&r.open(),"dimension retains cooldown and exposes core");tick(p,80);ok(!r.open()&&r.active("cdG"),"exposure ends before cooldown");r.d.remove("cdG");r.d.putInt("sun",8);ok(r.begin(Regalia.Skill.G),"fixture ultimate resource");r.d.remove("cdV");key(p,7);ok(RoyalSkills.view(p)==null,"ultimate excludes V");r.interrupt();
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void independentFire(GameTestHelper h){
        var p=MeleeChecks.king(h);var v=MeleeChecks.cow(h,p,0,4);v.invulnerableTime=18;RoyalSkills.burn(p,v);ok(v.getHealth()==96&&v.invulnerableTime==18,"pulse damages yet preserves timer");
        v.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,100));RoyalSkills.burn(p,v);ok(v.getHealth()==96,"fire resistance");
        Transformation.end(p);h.succeed();
    }
}
