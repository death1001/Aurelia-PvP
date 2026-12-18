package sky;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.server.level.ServerLevel;

public class Pad extends Block implements EntityBlock {
 public Pad(){super(Properties.of().strength(-1,3600000).noCollission().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s->6).sound(SoundType.AMETHYST));}
 public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
 public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return box(0,0,0,16,2,16);}
 public boolean canSurvive(BlockState s,LevelReader l,BlockPos p){return l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP);}
 public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Node(p,s);}
 public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
  if(!next.is(this)&&l instanceof ServerLevel w){
   if(l.getBlockEntity(p) instanceof Node n)n.unlink();
   Index.of(w).remove(p);
  }
  super.onRemove(s,l,p,next,moving);
 }
}
