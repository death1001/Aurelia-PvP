package pvp.excalibur;
import java.util.*;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;

@GameTestHolder("excalibur")
@PrefixGameTestTemplate(false)
public final class WorldChecks {
    static final class Sink extends Connection{
        Sink(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> p){}
        @Override public void send(Packet<?> p, PacketSendListener s){}
    }
    static int serial;
    static ServerPlayer actor(ServerLevel w,Vec3 a){
        var p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"SabQA"+(++serial)));var c=new Sink();new EmbeddedChannel(c);
        w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);for(int t=0;t<65;t++)p.tick();p.teleportTo(w,a.x,a.y,a.z,0,0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Saber.SWORD.get()));return p;
    }
    static final class Enemy extends Zombie{
        int hits;float requested;boolean credited=true,staff=true;
        Enemy(ServerLevel w,Vec3 pos){super(w);setNoAi(true);setNoGravity(true);setPersistenceRequired();moveTo(pos);setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));}
        @Override public boolean isPushable(){return false;}
        @Override public void push(net.minecraft.world.entity.Entity other){}
        @Override public boolean hurt(DamageSource s,float amount){
            if(s.getEntity() instanceof ServerPlayer p){hits++;requested+=amount;credited&=s.is(DamageTypes.INDIRECT_MAGIC);staff&="staves".equals(p.getPersistentData().getString("pvp_skill_damage_cat"));}
            return super.hurt(s,amount);
        }
    }
    static Enemy mob(ServerLevel w,Vec3 a){var e=new Enemy(w,a);w.addFreshEntity(e);return e;}
    interface Fixture {
        ServerLevel getLevel(); BlockPos absolutePos(BlockPos p);void runAfterDelay(long n,Runnable r); void succeed(); void assertTrue(boolean b,String s);
    }
    static void check(Fixture g,boolean ok,String msg){g.assertTrue(ok,msg);LogUtils.getLogger().info("EXCALIBUR WORLD PASS: {}",msg);}
    @GameTest(template="empty",timeoutTicks=160)
    public static void spells(GameTestHelper h){spells(new Fixture(){
        public ServerLevel getLevel(){return h.getLevel();}public BlockPos absolutePos(BlockPos p){return h.absolutePos(p);}
        public void runAfterDelay(long n,Runnable r){h.runAfterDelay(n,r);}public void succeed(){h.succeed();}public void assertTrue(boolean b,String s){h.assertTrue(b,s);}
    });}
    static void spells(Fixture g){
        var w=g.getLevel();w.getServer().setPvpAllowed(true);
        var pos=g.absolutePos(new BlockPos(8,0,8));var base=new BlockPos(pos.getX(),180,pos.getZ());Vec3 o=Vec3.atBottomCenterOf(base);
        for(int x=-5;x<=5;x++)for(int z=-3;z<=22;z++)w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        var p=actor(w,o);var a=actor(w,o.add(4,0,0));p.setYRot(0);p.setXRot(0);a.setYRot(0);a.setXRot(0);
        var ally=actor(w,o.add(0,0,3));p.addTag("al_t1");ally.addTag("al_t1");
        double h=p.getEyeHeight()-.975;var in=mob(w,o.add(0,h,14.99));var out=mob(w,o.add(0,h,15.02));var rear=mob(w,o.add(0,h,-5));var side=mob(w,o.add(5,h,0));
        var wall=mob(w,o.add(-2,h,8));w.setBlockAndUpdate(base.offset(-1,1,4),Blocks.STONE.defaultBlockState());
        Magic.set(p,1,Magic.now(p)+250);
        long expected=Magic.times(p)[0];Magic.hud(p);Magic.hud(p);
        check(g,Magic.times(p)[0]==expected,"HUD cannot mutate stored absolute cooldown deadline");
        Magic.set(p,1,0);
        check(g,Magic.cast(p,1)&&!Magic.cast(p,1),"single Z activation");
        MotionChecks.clip(g,p,Motions.Clip.WIND);
        check(g,in.hits==1&&out.hits==0&&rear.hits==0&&side.hits==0&&wall.hits==0&&ally.getHealth()==20,"Z boundary, rear, side, ally, obstruction");
        for(var m:List.of(in,out,rear,side,wall))m.discard();
        check(g,Magic.cast(p,2)&&Magic.cast(a,2),"both combatants can enter guard");MotionChecks.clip(g,p,Motions.Clip.GUARD);
        p.invulnerableTime=0;a.invulnerableTime=0;float ah=a.getHealth();
        p.hurt(w.damageSources().playerAttack(a),6);check(g,p.getHealth()==20&&a.getHealth()<ah,"real damage blocked and counter cannot trigger other guard");MotionChecks.clip(g,p,Motions.Clip.RIPOSTE);
        check(g,Magic.times(p)[1]==0&&Magic.times(a)[1]>Magic.now(a),"only defender reset to ready");check(g,Magic.cast(p,2),"successful guard can immediately recast");MotionChecks.clip(g,p,Motions.Clip.GUARD);
        p.invulnerableTime=0;p.hurt(w.damageSources().fall(),2);check(g,p.getHealth()<20&&Magic.times(p)[1]>0,"environment damage not blocked");
        a.teleportTo(w,o.x+11,o.y,o.z,0,0);float remoteHp=a.getHealth();p.invulnerableTime=0;
        var arrow=new net.minecraft.world.entity.projectile.Arrow(w,a);
        float defHp=p.getHealth();p.hurt(w.damageSources().arrow(arrow,a),6);
        check(g,p.getHealth()==defHp&&a.getHealth()==remoteHp&&Magic.times(p)[1]==0,"distant arrow blocked without distant retaliation");
        check(g,Magic.cast(p,2),"reset can activate guard on a fresh press");
        var hit=mob(w,o.add(5.99,h,12));var miss=mob(w,o.add(6.01,h,12));var cover=mob(w,o.add(-1,h,12));var pen=mob(w,o.add(2,h,18));var beyond=mob(w,o.add(2,h,44));
        check(g,Magic.cast(p,3),"C cast");MotionChecks.clip(g,p,Motions.Clip.LIGHT);p.setYRot(180);
        g.runAfterDelay(8,()->{check(g,hit.hits==0,"charge telegraphs without early damage");check(g,!Magic.cast(p,2),"missed second guard leaves cooldown");});
        // Aim follows the player until key-up. Turn away again after release.
        g.runAfterDelay(10,()->{p.setYRot(0);Magic.releaseInput(p);p.setYRot(180);});
        g.runAfterDelay(59,()->{
            check(g,hit.hits==1&&pen.hits==1&&miss.hits==0&&cover.hits==0&&beyond.hits==0,"C fixed aim; 5.99/6.01, penetration, partial cover, range, one hit");
            p.setYRot(0);Magic.set(p,3,0);check(g,Magic.cast(p,3),"start second charge");p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        });
        g.runAfterDelay(79,()->{check(g,hit.hits==1&&pen.hits==1,"switched weapon cancels charge");MotionChecks.stopped(g,p);
            for(var m:List.of(hit,miss,cover,pen,beyond))m.discard();
            for(var q:List.of(p,a,ally))w.getServer().getPlayerList().remove(q);g.succeed();});
    }
}
