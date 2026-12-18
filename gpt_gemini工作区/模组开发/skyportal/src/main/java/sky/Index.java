package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

class Index extends SavedData {
 final Map<BlockPos,String> entries=new LinkedHashMap<>();
 static Index of(ServerLevel w){return w.getDataStorage().computeIfAbsent(Index::read,Index::new,"skyportal_index");}
 static Index read(CompoundTag t){
  Index i=new Index();
  for(Tag tag:t.getList("nodes",10)){CompoundTag n=(CompoundTag)tag;i.entries.put(BlockPos.of(n.getLong("pos")),n.getString("text"));}
  return i;
 }
 public CompoundTag save(CompoundTag t){
  ListTag list=new ListTag();
  entries.forEach((p,text)->{CompoundTag n=new CompoundTag();n.putLong("pos",p.asLong());n.putString("text",text);list.add(n);});
  t.put("nodes",list);return t;
 }
 void remove(BlockPos p){entries.remove(p);setDirty();}
 void put(Node n){
  String text=n.name+" @ "+n.getBlockPos().toShortString()+(n.target==null?" · 未链接":" ⇄ "+n.dest+" @ "+n.target.toShortString());
  if(!text.equals(entries.put(n.getBlockPos(),text)))setDirty();
 }
}
