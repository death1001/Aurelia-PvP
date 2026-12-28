package pvp.academy.qa;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.GunAttachmentSlot;
import com.tacz.guns.client.gui.components.refit.InventoryAttachmentSlot;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.Locale;

/** QA-only. Drives Minecraft's own key callback, current user mappings and real mod UI;
 * no global input, network proof forgery, server-side reload/refit, teleports or scoring writes. */
public final class SupplyPilot {
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static String previous="",serverStep="";
 private static boolean tab,forward,pressed,second,opticSent,stationSent;
 private static int lastI,lastScope,lastStation;
 private static String prevDetail="";
 private static boolean active(Minecraft mc){
    return mc.player!=null && mc.getSingleplayerServer()!=null && "VfxTester".equals(mc.player.getScoreboardName()) &&
      mc.gameDirectory.getAbsolutePath().replace('\\','/').toLowerCase(Locale.ROOT).contains("/tools/vfx/.work/vfx_client_v2/runs/qa-");
 }
 private static boolean handled(String s){return s!=null&&(s.startsWith("loot_")||s.startsWith("team_"));}
 private static void raw(Minecraft mc,int code,int action){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),code,0,action,0);}
 private static int code(KeyMapping k){
    if(k.isUnbound()||k.getKey().getType()!=InputConstants.Type.KEYSYM)throw new IllegalStateException("Supply QA needs keyboard-bound "+k.getName()+" actual="+k.getKey().getName());
    return k.getKey().getValue();
 }
 private static void tap(Minecraft m,KeyMapping k){int v=code(k);raw(m,v,1);raw(m,v,0);LOG.info("ACADEMY_E2E_INPUT {} {}",k.getName(),k.getKey().getName());}
 private static void escape(Minecraft m){raw(m,256,1);raw(m,256,0);}
 private static KeyMapping lookup(Minecraft mc,String n){for(var k:mc.options.keyMappings)if(n.equals(k.getName()))return k;throw new IllegalStateException("Missing key mapping "+n);}
 private static void hold(Minecraft m,KeyMapping k,boolean down){raw(m,code(k),down?1:0);}
 private static void clearHeld(Minecraft m){
   if(tab){hold(m,m.options.keyPlayerList,false);tab=false;}
   if(forward){hold(m,m.options.keyUp,false);forward=false;}
 }
 private static String screen(Minecraft mc){return mc.screen==null?"world":mc.screen.getClass().getName();}
 private static boolean mapScreen(Minecraft m){return "dev.ftb.mods.ftblibrary.ui.ScreenWrapper".equals(screen(m));}
 private static boolean click(Screen s,AbstractWidget b){
    if(!b.active||!b.visible||b.getWidth()<=0||b.getHeight()<=0)return false;
    double x=b.getX()+b.getWidth()*.5,y=b.getY()+b.getHeight()*.5;
    if(x<0||x>=s.width||y<0||y>=s.height)return false;
    boolean hit=s.mouseClicked(x,y,0);s.mouseReleased(x,y,0);return hit;
 }
 public static void client(String expected,int age){
    final var m=Minecraft.getInstance();if(!active(m))return;if(expected==null)expected="";
    if(!expected.equals(previous)){clearHeld(m);previous=expected;pressed=second=opticSent=stationSent=false;lastI=lastScope=lastStation=-100;}
    if(!handled(expected))return;
    var p=m.player;var main=p.getMainHandItem();boolean gun=IGun.getIGunOrNull(main)!=null;
    if(age==1||age%80==0){String d=screen(m)+" main="+main+" off="+p.getOffhandItem()+" pos="+p.blockPosition();LOG.info("ACADEMY_E2E_SUPPLY {} age={} {}",expected,age,d);}
    switch(expected){
    case "loot_inventory" -> {
      if(m.screen==null && !pressed && age>=5){tap(m,m.options.keyInventory);pressed=true;}
      // Let even a locally pausing menu render before closing, so the signed observation can reach the server.
      if(pressed&&age>=25&&m.screen instanceof InventoryScreen){escape(m);second=true;}
    }
    case "loot_offhand" -> {
      if(m.screen instanceof InventoryScreen){escape(m);return;}
      if(m.screen==null&&!pressed&&age>=5&&main.is(Items.ECHO_SHARD)){tap(m,m.options.keySwapOffhand);pressed=true;}
    }
    case "loot_discard" -> {
      if(m.screen!=null)return;
      if(!pressed&&age>=5&&p.getOffhandItem().is(Items.ECHO_SHARD)){tap(m,m.options.keySwapOffhand);pressed=true;return;}
      if(!second&&age>=12&&main.is(Items.ECHO_SHARD)){tap(m,m.options.keyDrop);second=true;}
    }
    case "loot_reload" -> {
      // Wait for TaCZ's draw animation; the callback redirects F only if main hand is a gun.
      if(!gun||m.screen!=null)return;
      if(age>=50 && !pressed){tap(m,m.options.keySwapOffhand);pressed=true;}
      else if(age==180 && gun){tap(m,m.options.keySwapOffhand);}
    }
    case "loot_refit" -> {
      if(!gun)return;
      if(m.screen==null){
        if(age>=35 && age-lastI>=35){tap(m,lookup(m,"key.tacz.refit.desc"));lastI=age;}
        return;
      }
      if(!(m.screen instanceof GunRefitScreen s))return;
      if(RefitTransform.getCurrentTransformType()!=AttachmentType.SCOPE){
        if(age-lastScope<10)return;
        for(var w:s.children())if(w instanceof GunAttachmentSlot b&&b.getType()==AttachmentType.SCOPE&&b.isAllow()&&click(s,b)){
          LOG.info("ACADEMY_E2E_REFIT_CLICK scope selector");lastScope=age;return;}
      }else if(!opticSent || age-lastScope>=40){
        for(var w:s.children())if(w instanceof InventoryAttachmentSlot b){
          var a=b.getItemStack();var item=IAttachment.getIAttachmentOrNull(a);
          if(item!=null&&item.getType(a)==AttachmentType.SCOPE&&click(s,b)){
            LOG.info("ACADEMY_E2E_REFIT_CLICK virtual scope {}",item.getAttachmentId(a));opticSent=true;lastScope=age;return;}
        }
      }
    }
    case "loot_mode" -> {
      if(m.screen instanceof GunRefitScreen){escape(m);return;}
      if(m.screen==null&&gun&&age>=18&&!pressed){tap(m,lookup(m,"key.tacz.fire_select.desc"));pressed=true;}
    }
    case "team_roster" -> {
      if(m.screen==null&&age>=7&&!tab){hold(m,m.options.keyPlayerList,true);tab=true;}
    }
    case "team_map" -> {
      if(m.screen==null&&!pressed&&age>=7){tap(m,lookup(m,"key.ftbchunks.map"));pressed=true;}
      if(pressed&&age>=30&&mapScreen(m)){escape(m);second=true;}
    }
    case "team_rally","team_secure" -> {
      if(mapScreen(m)){escape(m);return;}
      if(m.screen!=null || age<5)return;
      double goal=expected.equals("team_rally")?34.5:48.5;
      double dx=484.5-p.getX(),dz=goal-p.getZ();double d=Math.hypot(dx,dz);
      if(d>1.0){
        p.setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));p.setXRot(8);
        if(!forward){hold(m,m.options.keyUp,true);forward=true;}
      }else{
        if(forward){hold(m,m.options.keyUp,false);forward=false;}
        if(p.onGround()&&(!stationSent||age-lastStation>=28)){
           // This is one of the student's documented commands; server validates ground/position
           // and requires forty continuously held ticks, independent of the client.
           p.connection.sendCommand("academy practice");lastStation=age;stationSent=true;
        }
      }
    }
    default -> {}
    }
 }
 /** Independent read-only server telemetry. Success is determined by the ordinary course engine. */
 public static void server(ServerPlayer p,String expected,int age){
    if(p==null||!p.server.isSingleplayer()||!handled(expected)||!"VfxTester".equals(p.getScoreboardName()))return;
    var a=p.getMainHandItem();var g=IGun.getIGunOrNull(a);
    String value=g==null?("main="+a+" off="+p.getOffhandItem()):("ammo="+g.getCurrentAmmoCount(a)+" chamber="+g.hasBulletInBarrel(a)
        +" virtualScope="+g.getAttachmentId(a,AttachmentType.SCOPE)+" mode="+g.getFireMode(a));
    if(!expected.equals(serverStep)||!value.equals(prevDetail)||age==100){
      LOG.info("ACADEMY_E2E_SUPPLY_SERVER {} age={} {} pos={}",expected,age,value,p.blockPosition());prevDetail=value;serverStep=expected;
    }
 }
 private SupplyPilot(){}
}