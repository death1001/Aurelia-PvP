package pvp.lumenstaff;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.IntTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("lumenstaff")
@PrefixGameTestTemplate(false)
public final class StandaloneForgeTests {
    private static final String TEMPLATE="prism_smoke";
    private static Actor actor(ServerLevel l,Vec3 v){
        Actor p=new Actor(l);p.moveTo(v.x,v.y,v.z,0,0);p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(LumenStaff.PIERCER.get()));return p;
    }
    private static class Actor extends FakePlayer{
        Actor(ServerLevel l){super(l,new GameProfile(UUID.randomUUID(),"StaffFixture"));}
        // Forge FakePlayer disables all player-on-player hits. Use normal team check in this fixture.
        @Override public boolean canHarmPlayer(Player foe){var team=getTeam();return team==null || team!=foe.getTeam() || team.isAllowFriendlyFire();}
    }
    private static class Hostile extends Zombie {
        int hits;boolean attributed;Object marker;
        Hostile(ServerLevel l,Vec3 v){super(l);setNoAi(true);moveTo(v);}
        @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource s,float amount){
            if(s.getEntity() instanceof ServerPlayer p){
                hits++;attributed=(s.getDirectEntity()==p && s.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC));
                marker=p.getPersistentData().getString("pvp_skill_damage_cat");}
            return super.hurt(s,amount);
        }
    }
    private static Field f(Class<?> type,String name)throws Exception{
        Field v=type.getDeclaredField(name);v.setAccessible(true);return v;
    }
    private static Object read(Object o,String key)throws Exception{return f(o.getClass(),key).get(o);}
    private static Object state(ServerPlayer p)throws Exception{
        return ((Map<?,?>)f(Spells.class,"states").get(null)).get(p.getUUID());
    }
    private static void tickOwner(Actor p,Object s,long t)throws Exception{
        var m=Spells.class.getDeclaredMethod("tickOwner",ServerPlayer.class,s.getClass(),long.class);
        m.setAccessible(true);m.invoke(null,p,s,t);
    }
    private static void castNext(Actor p,Object s,int slot)throws Exception{
        ((long[])read(s,"lastKey"))[slot]=-999;Spells.cast(p,slot);
    }
    @GameTest(template=TEMPLATE, timeoutTicks=60)
    public static void standaloneAndTeams(GameTestHelper g) throws Exception{
        var l=g.getLevel();var at=g.absolutePos(new BlockPos(2,3,2)).getCenter();
        Actor caster=actor(l,at),enemy=actor(l,at),ally=actor(l,at);
        var server=l.getServer();boolean saved=server.isPvpAllowed();
        var mob=new Hostile(l,at);var cow=EntityType.COW.create(l);
        try{
            g.assertTrue(!net.minecraftforge.fml.ModList.get().isLoaded("pvpbattle"),"Harness must run without PvP Battle");
            g.assertTrue(BattleAccess.canCast(caster),"Ordinary overworld use");
            g.assertTrue(BattleAccess.area(l,new Vec3(13680,80,-2335)),"Old lobby coordinates are allowed");
            var nether=server.getLevel(net.minecraft.world.level.Level.NETHER);
            g.assertTrue(nether!=null && BattleAccess.canCast(actor(nether,at)) && BattleAccess.area(nether,at),"Nether round-free use");
            g.assertTrue(!BattleAccess.target(caster,caster)&&BattleAccess.target(caster,cow),"No self damage; neutral/passive mobs allowed");
            server.setPvpAllowed(false);
            g.assertTrue(BattleAccess.canCast(caster)&&BattleAccess.target(caster,mob)&&!BattleAccess.target(caster,enemy),"PvP-off PvE/PvP filter");
            server.setPvpAllowed(true);
            caster.addTag("al_t1");ally.addTag("al_t1");enemy.addTag("al_t2");
            g.assertTrue(BattleAccess.target(caster,enemy)&&!BattleAccess.target(caster,ally),"Enemy/ally");
            var board=l.getScoreboard();String team="stf"+UUID.randomUUID().toString().substring(0,7);
            var league=board.addPlayerTeam(team);
            try {
                // Distinct scoreboard entries: vanilla player teams match by scoreboard name.
                var groupA=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"StaffTeamA"));
                var groupB=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"StaffTeamB"));
                board.addPlayerToTeam(groupA.getScoreboardName(),league);board.addPlayerToTeam(groupB.getScoreboardName(),league);
                g.assertTrue(groupA.isAlliedTo(groupB)&&!BattleAccess.target(groupA,groupB),"Vanilla scoreboard allies protected");
            }finally{board.removePlayerTeam(league);}
            enemy.setGameMode(GameType.SPECTATOR);g.assertTrue(!BattleAccess.target(caster,enemy),"No spectators");
            enemy.setGameMode(GameType.CREATIVE);g.assertTrue(!BattleAccess.target(caster,enemy),"No creative invulnerability bypass");
            caster.setGameMode(GameType.SPECTATOR);g.assertTrue(!BattleAccess.canCast(caster),"Spectator caster");
            g.succeed();
        }finally{server.setPvpAllowed(saved);}
    }
    @GameTest(template=TEMPLATE, timeoutTicks=100)
    public static void beamMagicAndLease(GameTestHelper g)throws Exception{
        var l=g.getLevel();var at=g.absolutePos(new BlockPos(3,4,2)).getCenter();
        var caster=actor(l,at);
        Hostile foe=new Hostile(l,at.add(0,0,3)),behind=new Hostile(l,at.add(0,0,6));
        var wall=BlockPos.containing(at.x,caster.getEyeY(),at.z+4.5);
        var old=l.getBlockState(wall);boolean previous=l.getServer().isPvpAllowed();
        try{
            l.getServer().setPvpAllowed(false);l.addFreshEntity(foe);l.addFreshEntity(behind);l.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
            caster.getPersistentData().putInt("pvp_skill_damage_cat",19);
            // Right use delegates to Item (PASS), never starts the damage channel.
            var stack=caster.getMainHandItem();
            g.assertTrue(stack.getItem().use(l,caster,InteractionHand.MAIN_HAND).getResult()==net.minecraft.world.InteractionResult.PASS && state(caster)==null,"Right use started a cast");
            Spells.hold(caster,true);var s=state(caster);
            g.assertTrue(s!=null&&foe.hits==1&&foe.attributed&&"staves".equals(foe.marker)&&foe.getHealth()<foe.getMaxHealth(),"Left intent didn't hit actual hostile with credited magic");
            g.assertTrue(behind.hits==0&&IntTag.valueOf(19).equals(caster.getPersistentData().get("pvp_skill_damage_cat")),"Wall/marker restoration");
            Spells.hold(caster,true);g.assertTrue(foe.hits==1,"Same tick extra pulse");
            Spells.hold(caster,false);g.assertTrue((int)read(s,"beamId")==0 && (long)read(s,"holdUntil")==-1,"Explicit release");
            for(int i=0;i<3;i++)Spells.hold(caster,true);
            g.assertTrue(foe.hits==1,"Retapping bypassed pulse");
            // Simulate lease expiry at production update, not by feeding a release packet.
            f(s.getClass(),"lastBeamTick").setLong(s,-999);Spells.hold(caster,true);g.assertTrue((int)read(s,"beamId")!=0,"Beam state not live");
            tickOwner(caster,s,(long)read(s,"holdUntil")+1);
            g.assertTrue((int)read(s,"beamId")==0,"Missed release never expired");
            caster.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));caster.setItemInHand(InteractionHand.OFF_HAND,stack);Spells.hold(caster,true);
            g.assertTrue(!StaffHand.active(caster) && (int)read(s,"beamId")==0,"Offhand stole input from primary weapon");
            g.succeed();
        }finally{foe.discard();behind.discard();l.setBlockAndUpdate(wall,old);l.getServer().setPvpAllowed(previous);}
    }
    @GameTest(template=TEMPLATE, timeoutTicks=100)
    public static void activeSkillsAndCooldowns(GameTestHelper g)throws Exception{
        var l=g.getLevel();var floor=g.absolutePos(new BlockPos(3,2,3));var p=actor(l,new Vec3(floor.getX()+.5,floor.getY()+2,floor.getZ()+.5));
        var before=l.getBlockState(floor);var tower=new Hostile(l,p.position().add(0,22,0));
        var prey=new Hostile(l,p.position().add(0,0,5));
        var high=new Hostile(l,p.position().add(0,101,0));
        var low=new Hostile(l,p.position().add(0,-7,0));
        try{
            l.setBlockAndUpdate(floor,Blocks.SMOOTH_STONE_SLAB.defaultBlockState());l.addFreshEntity(tower);l.addFreshEntity(prey);l.addFreshEntity(high);l.addFreshEntity(low);
            Spells.cast(p,1);var s=state(p);g.assertTrue(s!=null,"No state without PvP core");
            var orbs=(List<?>)read(s,"orbs");var sockets=new HashSet<Vec3>();for(var o:orbs)sockets.add((Vec3)read(o,"pos"));
            g.assertTrue(sockets.size()==8 && Spells.snapshot(p).one()==Tuning.skillCooldown(1),"Eight sockets / authoritative cooldown");
            var same=orbs.get(0);castNext(p,s,1);g.assertTrue(same==orbs.get(0),"CD did not reject repeat");
            p.setXRot(-90);castNext(p,s,2);g.assertTrue(read(s,"seal")==null&&Spells.snapshot(p).two()==0,"Sky consumed X cooldown");
            p.setXRot(90);castNext(p,s,2);g.assertTrue(read(s,"seal")!=null && Spells.snapshot(p).two()==Tuning.skillCooldown(2),"Lower slab rune rejected");
            long born=(long)read(s,"sealBirth");
            var seal=Spells.class.getDeclaredMethod("seal",ServerPlayer.class,s.getClass(),long.class);seal.setAccessible(true);
            seal.invoke(null,p,s,born+9);g.assertTrue(tower.hits==0,"Early rune");
            seal.invoke(null,p,s,born+10);g.assertTrue(tower.hits==1 && tower.attributed,"Tick-10 high target");
            g.assertTrue(high.hits==0 && low.hits==0,"Seal exceeded vertical bounds");
            g.assertTrue(prey.hits==1 && Tuning.SEAL_RADIUS.get()==7d,"Five-block target missed");
            g.assertTrue(Tuning.BEAM_DMG.get()==5.5 && Tuning.ORB_DMG.get()==5 && Tuning.SEAL_DMG.get()==14 && Tuning.DRAGON_DMG.get()==8,"Damage tuning");
            var ready=(long[])read(read(s,"clock"),"readyAt");
            ready[2]=born;
            castNext(p,s,2);
            g.assertTrue(read(s,"seal")!=null,"X failed at cooldown boundary");
            p.setXRot(0);Spells.cast(p,3);var dragon=read(s,"wyrm");g.assertTrue(dragon!=null && Spells.snapshot(p).three()==Tuning.skillCooldown(3),"Dragon cast");
            var head=(Vec3)read(dragon,"head");
            var move=Spells.class.getDeclaredMethod("dragon",ServerPlayer.class,s.getClass(),long.class);move.setAccessible(true);move.invoke(null,p,s,born+1);
            g.assertTrue(((Vec3)read(dragon,"head")).distanceToSqr(prey.getBoundingBox().getCenter())<head.distanceToSqr(prey.getBoundingBox().getCenter()),"Dragon didn't pursue nearby hostile");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);tickOwner(p,s,born+1);
            g.assertTrue(read(s,"wyrm")==null && ((List<?>)read(s,"orbs")).isEmpty() && Spells.snapshot(p).three()>0,"Unequip cleanup or CD reset");
            g.succeed();
        }finally{l.setBlockAndUpdate(floor,before);tower.discard();prey.discard();high.discard();low.discard();}
    }
}
