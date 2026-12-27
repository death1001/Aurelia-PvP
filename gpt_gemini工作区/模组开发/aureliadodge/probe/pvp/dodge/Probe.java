package pvp.dodge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
@Mod.EventBusSubscriber(modid=Dodge.ID) public final class Probe{
 static int step=0;static long base; static Vec3 origin;static int wallX;static net.minecraft.world.entity.monster.Zombie zombie;
 static void check(String name,boolean ok){System.out.println("DODGE_QA "+name+"="+ok);if(!ok)throw new AssertionError(name);}
 @SubscribeEvent public static void server(TickEvent.PlayerTickEvent e){
 if(!Boolean.getBoolean("dodge.qa")||e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
 long n=Server.now(p);if(step==0&&p.tickCount>140){base=n;step=1;var w=p.serverLevel();int y=Math.max(140,p.getBlockY()+5);
 for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState());for(int h=1;h<=4;h++)w.setBlockAndUpdate(new BlockPos(x,y+h,z),Blocks.AIR.defaultBlockState());}
 p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.connection.teleport(.5,y+1,.5,0,0);p.setHealth(20);p.removeAllEffects();zombie=EntityType.ZOMBIE.create(w);zombie.setNoAi(true);zombie.setSilent(true);zombie.setPos(10,y+1,10);w.addFreshEntity(zombie);return;}
 if(step==0)return;long t=n-base;
 if(t==15){check("default_granted",Server.eligible(p,Server.slot(Server.patch(p))));p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().mobAttack(zombie),2);check("baseline_mob",p.getHealth()<h);}
 if(t==35){p.invulnerableTime=0;p.hurtTime=0;float h=p.getHealth();p.hurt(p.damageSources().indirectMagic(zombie,zombie),2);check("baseline_magic",p.getHealth()<h);}
 if(t==55){p.invulnerableTime=0;p.hurtTime=0;float h=p.getHealth();origin=p.position();check("first_cast",Server.cast(p,1,1));check("first_charge",Rules.charges(n,Server.full(p))==1);p.hurt(p.damageSources().indirectMagic(zombie,zombie),2);check("in_window_magic",p.getHealth()==h);check("duplicate_rejected",!Server.cast(p,1,0));}
 if(t==58){p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().cactus(),1);check("environment_not_blocked",p.getHealth()<h);}if(t==60){p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().mobAttack(zombie),2);check("tick5_mob",p.getHealth()==h);}
 if(t==61){System.out.println("DODGE_QA diagonal_distance="+p.position().subtract(origin).horizontalDistance()+" from "+origin+" to "+p.position());check("diagonal_exact_four",Math.abs(p.position().subtract(origin).horizontalDistance()-4)<.25);p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().mobAttack(zombie),2);check("tick6_mob",p.getHealth()<h);}
 if(t==70){p.setDeltaMovement(Vec3.ZERO);p.connection.teleport(3.5,p.getY(),3.5,0,0);wallX=1;int by=p.getBlockY();for(int z=-2;z<=9;z++)for(int y=by;y<=by+2;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(wallX,y,z),Blocks.STONE.defaultBlockState());}if(t==80){System.out.println("DODGE_QA wall_start="+p.getBoundingBox().minX);check("wall_starts_clear",p.getBoundingBox().minX>wallX+1);check("second_cast",Server.cast(p,0,-1));check("empty",Rules.charges(n,Server.full(p))==0);}
 if(t==92){System.out.println("DODGE_QA wall_minX="+p.getBoundingBox().minX+" expected="+(wallX+1));check("wall_stop",p.getBoundingBox().minX>=wallX+1-.001);check("empty_rejected",!Server.cast(p,0,1));}
 if(t==154)check("not_early",Rules.charges(n,Server.full(p))==0);
 if(t==155)check("one_restored",Rules.charges(n,Server.full(p))==1);
 if(t==255){check("both_restored",Rules.charges(n,Server.full(p))==2);step=2;}
 }
}
