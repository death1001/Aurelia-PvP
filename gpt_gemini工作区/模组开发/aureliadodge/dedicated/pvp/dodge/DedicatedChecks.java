package pvp.dodge;
import net.minecraftforge.gametest.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.BlockPos;
@GameTestHolder("aureliadodge") @PrefixGameTestTemplate(false)
public final class DedicatedChecks{
 static void check(GameTestHelper g,boolean v,String k){g.assertTrue(v,k);System.out.println("DODGE_DEDICATED "+k+"=true");}
 @GameTest(template="empty",timeoutTicks=80)
 public static void dedicated(GameTestHelper g){
 check(g,Dodge.skill!=null,"registered_server_skill");
 check(g,Dodge.poses.size()==4,"registered_server_poses");
 for(int i=0;i<4;i++)check(g,Dodge.poses.get(i).get().getAnimationClip()!=null&&Dodge.poses.get(i).get().getTotalTime()>0,"clip_"+i);
 var w=g.getLevel();var z=EntityType.ZOMBIE.create(w);z.setPos(g.absolutePos(BlockPos.ZERO).getX(),g.absolutePos(BlockPos.ZERO).getY()+1,g.absolutePos(BlockPos.ZERO).getZ());w.addFreshEntity(z);
 check(g,Server.canDodge(z.damageSources().mobAttack(z)),"mob_allowed");
 check(g,Server.canDodge(z.damageSources().indirectMagic(z,z)),"indirect_magic_allowed");
 check(g,!Server.canDodge(z.damageSources().cactus()),"cactus_excluded");
 check(g,!Server.canDodge(z.damageSources().fellOutOfWorld()),"void_excluded");
 check(g,!Server.canDodge(z.damageSources().genericKill()),"admin_excluded");
 z.discard();g.succeed();
 }
}