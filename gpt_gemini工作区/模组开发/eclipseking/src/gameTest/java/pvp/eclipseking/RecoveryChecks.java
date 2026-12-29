package pvp.eclipseking;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class RecoveryChecks {
    static void ok(boolean b,String msg){MeleeChecks.ok(b,msg);}
    @GameTest(template="eclipsekit") public static void stompReleaseBeforeOuterRing(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);var a=MeleeChecks.cow(h,p,0,2);var b=MeleeChecks.cow(h,p,0,5);
        RoyalChecks.key(p,3);RoyalChecks.tick(p,8);
        ok(a.getHealth()==100&&r.active("action"),"precue no damage yet");
        RoyalChecks.tick(p,1);ok(a.getHealth()==52,"unchanged impact");
        RoyalChecks.tick(p,3);ok(!r.active("action")&&RoyalSkills.view(p)!=null&&b.getHealth()==64,"short recovery, scheduling intact");
        ok(RoyalPolearm.canSwing(p),"native attack unlocked during delayed effect");
        var cast=RoyalSkills.view(p);int sun=r.sun();RoyalChecks.key(p,4);
        ok(cast==RoyalSkills.view(p)&&r.sun()==sun&&!r.active("cdE"),"no second cast or cost while pending");
        RoyalChecks.tick(p,12);ok(RoyalSkills.view(p)==null&&r.active("cdQ"),"full effect and cd unchanged");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void fixedGravityAllowsMovement(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);var a=MeleeChecks.cow(h,p,0,3);
        RoyalChecks.key(p,6);var c=RoyalSkills.view(p);RoyalChecks.tick(p,17);
        ok(!RoyalSkills.rooted(p)&&!r.active("action")&&RoyalSkills.view(p)==c,"vortex released movement");
        p.setPos(c.origin.add(10,0,0));var moved=p.position();RoyalChecks.tick(p,47);
        ok(p.position().equals(moved)&&a.getHealth()==68,"fixed-origin burst, no reroot and unchanged damage");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void fixedDomainAllowsMovement(GameTestHelper h){
        var p=MeleeChecks.king(h);var r=Regalia.of(p);FormChecks.settled(r,2);
        RoyalChecks.key(p,8);var c=RoyalSkills.view(p);RoyalChecks.tick(p,100);var d=RoyalSkills.domains.get(p);
        ok(d!=null&&d.origin.equals(c.origin),"domain opens on R impact at fixed origin");
        RoyalChecks.tick(p,40);ok(!RoyalSkills.rooted(p)&&!r.active("action"),"ultimate movement released");
        p.setPos(c.origin.add(10,0,0));var moved=p.position();RoyalChecks.tick(p,20);
        ok(d==RoyalSkills.domains.get(p)&&p.position().equals(moved)&&RoyalSkills.bonus(p),"domain center unchanged");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void missesDoNotFlagImpact(GameTestHelper h){
        var p=MeleeChecks.king(h);// Each run spawns a live positive-control cow. Keep the no-target phase away from
        // entities persisted by older runs in the shared GameTest world.
        int x=h.absolutePos(new net.minecraft.core.BlockPos(0,0,0)).getX(),z=p.getBlockZ();int y=310;
        for(int i=0;i<128;i++,x+=24){var box=new net.minecraft.world.phys.AABB(x-11,y-4,z-11,x+11,y+4,z+11);
            h.getLevel().getChunk(x>>4,z>>4);if(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,box).isEmpty())break;}
        p.setPos(x+.5,y,z+.5);RoyalChecks.key(p,3);RoyalChecks.tick(p,24);
        ok(!RoyalSkills.lastImpact.containsKey(p),"empty stomp no hit feedback");
        var cow=MeleeChecks.cow(h,p,0,2);RoyalSkills.hurt(p,cow,16);
        ok(cow.getHealth()==76&&RoyalSkills.lastImpact.containsKey(p),"actual loss triggers hit");
        Transformation.end(p);h.succeed();
    }
    @GameTest(template="eclipsekit") public static void dodgeLockOwnership(GameTestHelper h){
        var p=MeleeChecks.king(h);String tag="aureliadodge.disabled";
        p.addTag(tag);RoyalSkills.ownedDodgeLock(p,true);RoyalSkills.ownedDodgeLock(p,false);
        ok(p.getTags().contains(tag),"pre-existing external disable remains");
        p.removeTag(tag);RoyalSkills.ownedDodgeLock(p,true);ok(p.getTags().contains(tag),"lock owned");
        RoyalSkills.ownedDodgeLock(p,false);ok(!p.getTags().contains(tag),"owned disable released");
        Transformation.end(p);h.succeed();
    }
}
