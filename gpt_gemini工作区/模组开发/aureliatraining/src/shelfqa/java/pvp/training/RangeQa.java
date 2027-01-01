package pvp.training;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.*;
import net.minecraft.client.gui.components.Button;
import static pvp.training.ShelfQa.*;

final class RangeQa {
 static volatile int slot,ct;static volatile String fitted;static ItemStack loan;static int cap;
 static void key(Minecraft m,int k){for(int a:new int[]{1,0})m.keyboardHandler.keyPress(m.getWindow().getWindow(),k,0,a,0);}
 static boolean client(Minecraft m)throws Exception{
   if(client==4&&ack!=4){
     int t=++ct;
     if(t==12)key(m,49+slot);
     if(t==75){check("I in active pack, main-hand training gun",m.player.getInventory().selected==slot&&Training.loan(m.player.getMainHandItem())&&com.tacz.guns.client.input.RefitKey.REFIT_KEY.matches(73,0));key(m,73);}
     if(t==95){check("physical I opened native loan UI",m.screen instanceof GunRefitScreen);
       var scr=(GunRefitScreen)m.screen;var cat=scr.children().stream().filter(w->w instanceof GunAttachmentSlot a&&a.isAllow()&&a.getType()==AttachmentType.SCOPE).findFirst().orElseThrow();((Button)cat).onPress();}
     if(t==111){var scr=(GunRefitScreen)m.screen;var b=(InventoryAttachmentSlot)scr.children().stream().filter(InventoryAttachmentSlot.class::isInstance).findFirst().orElseThrow();
       var st=b.getItemStack();fitted=IAttachment.getIAttachmentOrNull(st).getAttachmentId(st).toString();
       try(var im=net.minecraft.client.Screenshot.takeScreenshot(m.getMainRenderTarget())){im.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"),"training-refit.png"));}
       ((Button)b).onPress();ack=4;}
     return true;}
   if(client==5&&ack!=5){if(m.screen!=null)m.screen.onClose();ack=5;return true;}
   if(client==6&&ack!=6&&m.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen&&m.screen.getTitle().getString().contains("靶场装备")){m.gameMode.handleInventoryMouseClick(m.player.containerMenu.containerId,31,0,ClickType.PICKUP,m.player);ack=6;return true;}
   return false;}
 static void begin(ServerPlayer p,ItemStack a){loan=a;slot=p.getInventory().items.indexOf(a);check("loan hotbar slot",slot>=0&&slot<9);click(p,53);client=4;step=40;}
 static void server(ServerPlayer p){
 var g=IGun.getIGunOrNull(loan);var s=Training.sessions.get(p.getUUID());
 switch(step){
 case 40->{if(ack!=4||!g.getAttachmentId(loan,AttachmentType.SCOPE).toString().equals(fitted))return;check("client install validated on server",com.tacz.guns.util.VirtualOemAttachment.isMarked(g.getAttachment(loan,AttachmentType.SCOPE)));client=5;step++;}
 case 41->{if(ack!=5)return;check("/train second ordinary entry",p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"train")==1);step++;}
 case 42->{if(page(p,0)){click(p,13);step++;}}
 case 43->{if(page(p,2)){click(p,39);step++;}}
 case 44->{if(!page(p,20))return;cap=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(g.getGunId(loan)).orElseThrow().getGunData().getAmmoAmount()*6;g.setDummyAmmoAmount(loan,1);client=6;step++;}
 case 45->{if(ack!=6||g.getDummyAmmoAmount(loan)!=cap)return;
  check("native resupply button set correct cap without replacing attachment",p.getMainHandItem()==loan&&g.getAttachmentId(loan,AttachmentType.SCOPE).toString().equals(fitted));
  check("capped repeat",!TrialShelf.Guns.refill(s)&&g.getDummyAmmoAmount(loan)==cap);
  g.setDummyAmmoAmount(loan,2);click(p,31);check("consumed then replenished",g.getDummyAmmoAmount(loan)==cap);
  var inv=p.getInventory();int i=inv.selected;inv.selected=8;check("private same-id game item not refilled/refit guard does not intercept",!TrialShelf.Guns.refill(s)&&!ShelfCustody.denyVirtualRefit(p)&&ItemStack.matches(p.getMainHandItem(),personal));inv.selected=i;
  inv.setItem(i,ItemStack.EMPTY);inv.setItem(40,loan);check("offhand not refilled",!TrialShelf.Guns.refill(s));inv.setItem(40,ItemStack.EMPTY);inv.setItem(i,loan);
  var bad=loan.copy();bad.getTag().putUUID(TrialShelf.SEAL,java.util.UUID.randomUUID());inv.setItem(i,bad);check("bad ticket refused",!TrialShelf.Guns.refill(s)&&ShelfCustody.denyVirtualRefit(p));
  bad=loan.copy();bad.getTag().putUUID(Training.LOAN,java.util.UUID.randomUUID());inv.setItem(i,bad);check("other owner refused",!TrialShelf.Guns.refill(s)&&ShelfCustody.denyVirtualRefit(p));inv.setItem(i,loan);
  click(p,10);var renewed=p.getMainHandItem();inv.setItem(i,loan);check("stale loan refused after swap",!TrialShelf.Guns.refill(s)&&ShelfCustody.denyVirtualRefit(p));inv.setItem(i,renewed);
  check("no physical ammo minted",inv.items.stream().noneMatch(a->net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(a.getItem()).toString().equals("tacz:ammo")));
  click(p,49);step=5;}
 }}
}