package pvp.hud.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hud.CombatHud;

@Mod.EventBusSubscriber(modid=CombatHud.ID,value=Dist.CLIENT)
public final class ShootingWitness{
 static int t,checks,round,baseRender,baseNative,baseHealth;static boolean stop;
 static void check(boolean v,String msg){if(!v)throw new IllegalStateException(msg);LogUtils.getLogger().info("SHOT_HUD_OK {} {}",++checks,msg);}
 static void item(Minecraft m,boolean gun,int ammo){MorpherModeWitness.equip(m,gun?"tacz:modern_kinetic_gun":"minecraft:stick");if(gun)MorpherModeWitness.server(m,p->{var s=p.getMainHandItem();s.getOrCreateTag().putInt("GunCurrentAmmoCount",ammo);s.getOrCreateTag().putBoolean("HasBulletInBarrel",true);p.inventoryMenu.broadcastChanges();return true;});}
 static void bump(Minecraft m,int n){BattlePanelQA.scale(m,n);baseRender=BattlePanel.shootingFrames;baseNative=BattlePanel.cancelShooting;baseHealth=BattlePanel.cancelHealth;}
 static void key(Minecraft m,int k){for(int a:new int[]{1,0})m.keyboardHandler.keyPress(m.getWindow().getWindow(),k,0,a,0);}
 static void view(Minecraft m,int n,int loaded)throws Exception{
     check(BattlePanelQA.mode(m,n),"true GUI scale "+n);
     var r=ShootingCard.read(m);var stats=BattlePanel.stats(m);var rect=BattlePanel.layout(m);var w=m.getWindow();
     check(r!=null&&r.rounds().equals(Integer.toString(loaded))&&r.mode().equals("单发"),"live held item, chamber and mode "+r);
     check(rect!=null&&rect.px()>=0&&rect.py()>0&&rect.px()+rect.pixelW()<=w.getWidth()&&rect.py()+rect.pixelH()<=w.getHeight(),"visible panel bounds "+rect);
     check(stats!=null&&stats.absorption()>0&&stats.food()>0&&stats.maxStamina()>0,"survival panels with gold absorption");
     check(BattlePanel.shootingFrames>baseRender&&BattlePanel.cancelShooting>baseNative&&BattlePanel.cancelHealth>baseHealth&&BattlePanel.cancelDodge>0,"replacement rendered; native ammo and hearts suppressed "+BattlePanel.cancelShooting);
     if(round==0)BattlePanelQA.capture(m,"shooting-gui"+n+".png");
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent evt){
  var m=Minecraft.getInstance();if(evt.phase!=TickEvent.Phase.END||stop||!Boolean.getBoolean("aurelia.shotqa")||m.player==null||m.level==null||m.getSingleplayerServer()==null||!"VfxTester".equals(m.player.getScoreboardName())||!m.gameDirectory.getAbsolutePath().replace('\\','/').contains("/vfx_client_v2/runs/qa-"))return;
  try{
   t++; boolean before=round==1;
   if(t==25){m.options.pauseOnLostFocus=false;MorpherModeWitness.server(m,p->{p.setGameMode(GameType.SURVIVAL);p.setHealth(16);p.setAbsorptionAmount(4);p.getFoodData().setFoodLevel(16);BattlePanelQA.override(p,0);return true;});if(MorpherModeWitness.local()!=before)MorpherModeWitness.key(m,true);}
   if(t==28)MorpherModeWitness.key(m,false);
   if(t==50){check(MorpherModeWitness.local()==before&&MorpherModeWitness.remote(m)==before,"starting mode "+before);item(m,true,7);bump(m,2);}
   if(t==90){view(m,2,8);check(!MorpherModeWitness.local()&&MorpherModeWitness.remote(m)==before,"pure presentation; gun stance unchanged");item(m,true,3);bump(m,3);}
   if(t==115){view(m,3,4);bump(m,4);}
   if(t==140){view(m,4,4);key(m,73);}
   if(t==155){check(m.screen!=null&&m.screen.getClass().getSimpleName().equals("GunRefitScreen"),"real I refit opened: "+m.screen+"");check(!BattlePanel.showing(m),"no HUD over refit");baseRender=BattlePanel.shootingFrames;}
   if(t==165){check(BattlePanel.shootingFrames==baseRender,"no duplicate over inventory");m.setScreen(null);}
   if(t==177){check(BattlePanel.showing(m)&&BattlePanel.shootingFrames>baseRender,"recovered on close");m.options.hideGui=true;}
   if(t==184){check(!BattlePanel.showing(m),"F1 visibility respected");m.options.hideGui=false;item(m,false,0);}
   if(t==210){check(MorpherModeWitness.local()==before&&MorpherModeWitness.remote(m)==before,"two-sided stance restored");check(ShootingCard.read(m)==null&&BattlePanel.showing(m)==before,"ordinary / Epic Fight restored");if(!before){round=1;t=0;}else{stop=true;LogUtils.getLogger().info("SHOT_HUD_PASS checks={}",checks);m.stop();}}
  }catch(Throwable x){stop=true;LogUtils.getLogger().error("SHOT_HUD_FAIL phase="+t+" round="+round,x);m.stop();}
 }
}
