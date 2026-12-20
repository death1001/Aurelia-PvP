package sky;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import java.util.*;

public class Node extends BlockEntity {
 String name="星轨之门",dest="";
 BlockPos target;
 boolean violet,charging;
 UUID id=UUID.randomUUID(),pair;
 public Node(BlockPos p,BlockState s){super(Sky.NODE.get(),p,s);}
 public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(3,4,3);}
 static final Set<Node> nearby=Collections.newSetFromMap(new WeakHashMap<>());
 public void onLoad(){if(level.isClientSide)nearby.add(this);super.onLoad();if(level instanceof ServerLevel w)Index.of(w).put(this);}
 protected void saveAdditional(CompoundTag t){
  super.saveAdditional(t);t.putString("Name",name);t.putString("Destination",dest);
  t.putBoolean("Violet",violet);t.putUUID("Identity",id);
  if(target!=null&&pair!=null){t.putLong("Target",target.asLong());t.putUUID("Pair",pair);}
 }
 public void load(CompoundTag t){
  super.load(t);name=t.getString("Name");dest=t.getString("Destination");violet=t.getBoolean("Violet");
  if(t.hasUUID("Identity"))id=t.getUUID("Identity");
  pair=t.hasUUID("Pair")?t.getUUID("Pair"):null;
  target=pair==null?null:BlockPos.of(t.getLong("Target"));charging=t.getBoolean("Charging");
 }
 public CompoundTag getUpdateTag(){var t=saveWithoutMetadata();t.putBoolean("Charging",charging);return t;}
 public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
 void sync(){if(level instanceof ServerLevel w){setChanged();Index.of(w).put(this);w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}}
 void charge(boolean b){if(b!=charging){charging=b;sync();}}
 static Node get(ServerLevel w,BlockPos p){
  if(p==null||!w.isInWorldBounds(p))return null;
  w.getChunk(p.getX()>>4,p.getZ()>>4);
  return w.getBlockEntity(p) instanceof Node n?n:null;
 }
 Node peer(){
  if(target==null)return null;
  Node n=get((ServerLevel)level,target);
  return n!=null&&worldPosition.equals(n.target)&&pair.equals(n.pair)?n:null;
 }
 void clear(){target=null;dest="";pair=null;charging=false;sync();}
 void unlink(){Node n=peer();clear();if(n!=null)n.clear();}
 void link(Node n){
  if(n==this||n.level!=level)return;
  unlink();n.unlink();target=n.worldPosition;n.target=worldPosition;
  pair=n.pair=UUID.randomUUID();dest=n.name;n.dest=name;n.violet=violet;sync();n.sync();
 }
 void change(String label,boolean style){
  name=label;violet=style;Node n=peer();
  if(n!=null){n.violet=style;n.dest=name;n.sync();}sync();
 }
}
