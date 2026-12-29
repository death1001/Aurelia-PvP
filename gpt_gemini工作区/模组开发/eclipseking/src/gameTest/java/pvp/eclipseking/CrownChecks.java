package pvp.eclipseking;

import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.gametest.*;
import static pvp.eclipseking.TrialChecks.*;

@GameTestHolder("eclipseking")
@PrefixGameTestTemplate(false)
public class CrownChecks {
    @GameTest(template="eclipsekit")
    public static void helmet(GameTestHelper h){
        var p=actor(h);
        var crown=new ItemStack(EclipseKing.AUTHORITY.get());
        check(net.minecraft.world.entity.Mob.getEquipmentSlotForItem(crown)==EquipmentSlot.HEAD,"wearable");
        for(int i=0;i<8;i++){
            p.getInventory().setItem(39,crown.copy());
            var before=p.getInventory().save(new net.minecraft.nbt.ListTag());
            check(Transformation.begin(p,null,false)==null && Transformation.intact(p),"equip");
            check(Transformation.end(p)==null && before.equals(p.getInventory().save(new net.minecraft.nbt.ListTag())),"repeat restore");
        }
        check(Transformation.begin(p,null,true)==null,"consuming");
        check(Transformation.end(p)==null && p.getInventory().getItem(39).isEmpty(),"consume once");
        check(Transformation.begin(p,null,true)!=null,"no replay");
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void terrain(GameTestHelper h){
        var p=actor(h);var level=h.getLevel();var pos=p.blockPosition();
        p.getInventory().setItem(39,new ItemStack(EclipseKing.AUTHORITY.get()));
        try{
            level.setBlockAndUpdate(pos.above(2),Blocks.STONE.defaultBlockState());
            check(Transformation.begin(p,null,true)!=null && Crowning.wearing(p),"low roof keeps crown");
            level.removeBlock(pos.above(2),false);
            level.setBlockAndUpdate(pos,Blocks.WATER.defaultBlockState());
            check(Transformation.begin(p,null,false)==null && Transformation.end(p)==null,"clear water");
            level.setBlockAndUpdate(pos.east(),Blocks.STONE_BRICK_STAIRS.defaultBlockState());
            p.setPos(p.getX()+.42,p.getY(),p.getZ());
            check(Transformation.begin(p,null,true)!=null && Crowning.wearing(p),"stair intrusion");
        } finally {level.removeBlock(pos,false);level.removeBlock(pos.east(),false);}
        h.succeed();
    }
    // Fixed accepted-hit schedules. This benchmarks the server's final damage, not player aim.
    @GameTest(template="eclipsekit",timeoutTicks=400)
    public static void balance(GameTestHelper h) {
        check(EclipseKing.MIN_HUNTERS.getDefault()==1,"default minimum");
        var players=new ArrayList<net.minecraft.server.level.ServerPlayer>();
        for(int i=0;i<20;i++) players.add(actor(h));
        for(int n:new int[]{1,2,3,4,6,8,10,15,20})for(int profile=0;profile<3;profile++){
            var p=actor(h);
            check(Transformation.equip(p,null,false,null,n)==null,"roster");
            var r=Regalia.of(p);p.yBodyRot=0;
            int expected=n<4 ? 25+75*n : 300+100*n;
            check(r.max()==expected && r.hp()==expected && r.limit()==0,"scale "+n);
            int cadence=new int[]{80,120,100}[profile],hits=0,breaks=0;
            float amount=new float[]{6,24,9}[profile];
            while(r.hp()>0 && r.time()<8000){
                r.tick();r.shift(false);
                for(int i=0;i<n && r.hp()>0;i++){
                    if((r.time()+i*cadence/n)%cadence!=0)continue;
                    var a=players.get(i);
                    a.setPos(p.getX(),p.getY(),p.getZ()+2);
                    var source=p.damageSources().playerAttack(a);
                    if(profile==2){
                        var arrow=new net.minecraft.world.entity.projectile.Arrow(h.getLevel(),a);
                        arrow.setPos(p.getX(),p.getY()+KingScale.body(1.95),p.getZ()+.72);
                        arrow.setDeltaMovement(0,0,-1);
                        source=p.damageSources().arrow(arrow,a);
                    }
                    boolean was=r.down();
                    var event=new LivingDamageEvent(p,source,amount);
                    KingCombat.damage(event);
                    if(!was && r.down())breaks++;
                    p.setHealth(p.getHealth()-event.getAmount());
                    hits++;
                }
            }
            check(r.hp()==0 && r.phase()>=2 && hits>0 && breaks==0,"lethal");
            System.out.println("BALANCE "+n+" "+profile+" "+r.max()+" "+r.time()+" "+hits+" "+breaks);
            Transformation.end(p);
        }
        h.succeed();
    }
}
