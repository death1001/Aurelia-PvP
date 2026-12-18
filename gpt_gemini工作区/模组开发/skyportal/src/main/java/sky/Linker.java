package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;

class Linker extends Item {
 Linker(){super(new Properties().stacksTo(1));}
 public InteractionResult useOn(UseOnContext c){
  var p=c.getPlayer();
  if(p==null||!p.isCreative()||!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof Node b))return InteractionResult.PASS;
  if(!(c.getLevel() instanceof ServerLevel w))return InteractionResult.SUCCESS;
  var stack=c.getItemInHand();var t=stack.getOrCreateTag();
  String dim=w.dimension().location().toString(),msg;
  if(p.isShiftKeyDown()){
   b.change(b.name,!b.violet);msg=b.violet?"星辉紫":"青金色";
  }else if(!t.hasUUID("First")||!dim.equals(t.getString("World"))){
   t.putUUID("First",b.id);t.putLong("Pos",b.getBlockPos().asLong());t.putString("World",dim);
   msg="已选中 "+b.name+" · 再右键另一座法阵";
  }else{
   Node a=Node.get(w,BlockPos.of(t.getLong("Pos")));
   if(a==null||!a.id.equals(t.getUUID("First")))msg="起点已失效，请重新选择";
   else if(a==b)msg="已取消选择";
   else{a.link(b);msg="已双向链接 "+a.name+" ⇄ "+b.name;}
   t.remove("First");t.remove("World");t.remove("Pos");
  }
  p.sendSystemMessage(Component.literal(msg));return InteractionResult.CONSUME;
 }
}
