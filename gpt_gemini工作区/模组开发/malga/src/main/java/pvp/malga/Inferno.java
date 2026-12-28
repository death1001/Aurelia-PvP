package pvp.malga;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.ForgeRegistries;
import static pvp.malga.Art.*;
import static pvp.malga.Tuning.*;

final class Inferno {
    static int hit(CompoundTag t){return Math.max(60,t.getInt("impact"));}
    static float clock(CompoundTag t,float elapsed){
        int h=hit(t);
        return elapsed<h?72*elapsed/h:72+elapsed-h;
    }
    static void prepare(CompoundTag t,Arena arena){
        arena.write(t,Math.min(ARENA.get(),ARTS[6].range().get()));
        t.putInt("impact",FALL.get());
        t.putDouble("radius",RADIUS.get());
        t.putDouble("sky",Math.max(SKY.get(),RADIUS.get()*2.12));
        t.putDouble("width",POST.get());
    }
    // Only a supported, solid two-block portion of an authored column counts.
    static boolean sheltered(Level w,CompoundTag t,Vec3 feet){
        if(!t.getBoolean("physical"))return false;
        Vec3 center=vec(t,"center"),start=center.add(0,1.2,0),end=feet.add(0,1.2,0);
        double half=t.getDouble("width");
        for(int i=0;i<8;i++){
            if(t.getBoolean("court")&&(i&1)==0)continue;
            Vec3 anchor=vec(t,"pillar"+i);
            if(flat(feet.subtract(center)).length()<=flat(anchor.subtract(center)).length())continue;
            AABB box=new AABB(anchor.add(-half,0,-half),anchor.add(half,6,half));
            var entry=box.clip(start,end);
            if(entry.isEmpty())continue;
            Vec3 dir=end.subtract(start).normalize();
            var materials=Arrays.asList(STONE.get().replace(" ","").split(","));
            BlockPos previous=null;
            for(double u=.01;u<=3*half+.1;u+=.18){
                Vec3 sample=entry.get().add(dir.scale(u));
                if(!box.contains(sample)||sample.subtract(start).dot(dir)>=start.distanceTo(end))break;
                BlockPos pos=BlockPos.containing(sample);
                if(pos.equals(previous))continue;
                previous=pos;
                if(!w.hasChunkAt(pos))continue;
                BlockPos base=new BlockPos(pos.getX(),(int)Math.floor(anchor.y),pos.getZ());
                boolean solid=true;
                for(int k=0;k<=Math.max(1,pos.getY()-base.getY());k++){
                    var at=base.above(k);var state=w.getBlockState(at);
                    if(!state.isCollisionShapeFullBlock(w,at)||!materials.contains(String.valueOf(ForgeRegistries.BLOCKS.getKey(state.getBlock())))){
                        solid=false;break;
                    }
                }
                if(solid)return true;
            }
        }
        return false;
    }
}
