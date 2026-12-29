package pvp.academy;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;
final class FieldKit {
 static final String KIT="WhitecourtFieldKit";
 static boolean own(ServerPlayer p,ItemStack st){return st.hasTag()&&st.getTag().hasUUID(Journey.LOAN)&&p.getUUID().equals(st.getTag().getUUID(Journey.LOAN))&&st.getTag().getBoolean(KIT);}
 static void arm(ServerPlayer p,int hall){
  if(!Academy.active(p))return;
  Journey.freshPracticeCooldowns(p,hall);
  if(hall==1){issue(p,Items.IRON_SWORD,false);}
  if(hall==2){var i=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("guandao:guandao"));if(i!=null&&i!=Items.AIR)issue(p,i,false);else Academy.msg(p,"未加载偃月刀，本厅可跳过，不计实操。");}
 }
 static void issue(ServerPlayer p,Item i,boolean off){
  var inv=p.getInventory();var st=new ItemStack(i);st.getOrCreateTag().putUUID(Journey.LOAN,p.getUUID());st.getOrCreateTag().putBoolean(KIT,true);
  if(off&&p.getOffhandItem().isEmpty())p.setItemSlot(EquipmentSlot.OFFHAND,st);
  else if(!off&&p.getMainHandItem().isEmpty())p.setItemSlot(EquipmentSlot.MAINHAND,st);
  else{int slot=inv.getFreeSlot();if(slot<0){Academy.msg(p,"练习栏满，未覆盖物品。");return;}inv.setItem(slot,st);if(!off&&slot<9)inv.selected=slot;}
  inv.setChanged();p.inventoryMenu.broadcastChanges();
 }
 static boolean cleanShield(ServerPlayer p){
  boolean removed=false;
  for(int i=0;i<p.getInventory().getContainerSize();i++){var st=p.getInventory().getItem(i);if(own(p,st)&&st.is(Items.SHIELD)){p.getInventory().setItem(i,ItemStack.EMPTY);removed=true;}}
  for(int i=1;i<=4;i++){var slot=p.inventoryMenu.getSlot(i);if(own(p,slot.getItem())&&slot.getItem().is(Items.SHIELD)){slot.set(ItemStack.EMPTY);removed=true;}}
  if(own(p,p.containerMenu.getCarried())&&p.containerMenu.getCarried().is(Items.SHIELD)){p.containerMenu.setCarried(ItemStack.EMPTY);removed=true;}
  if(removed){p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();}
  return removed;
 }
 static void clean(ServerPlayer p){
  for(int i=0;i<p.getInventory().getContainerSize();i++)if(own(p,p.getInventory().getItem(i)))p.getInventory().setItem(i,ItemStack.EMPTY);
  for(int i=1;i<=4;i++){var slot=p.inventoryMenu.getSlot(i);if(own(p,slot.getItem()))slot.set(ItemStack.EMPTY);}
  if(own(p,p.containerMenu.getCarried()))p.containerMenu.setCarried(ItemStack.EMPTY);p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
 }
}