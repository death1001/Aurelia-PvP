package pvp.hud.client;
import com.mojang.logging.LogUtils;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.hud.CombatHud;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.client.ClientEngine;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Function;

@Mod.EventBusSubscriber(modid=CombatHud.ID,value=Dist.CLIENT)
public final class MorpherModeWitness {
 static final String[] IDS={"eclipseking:authority","saiyan:saiyan_morpher","taotie:taotie_morpher","hulk:morpher","spiderman:transform_item","ironman:transformer","joker:transformer","joker:joker_mask","captainamerica:morpher","witherstorm:wither_storm_morpher","thanos:morpher"};
 static int phase,t,idx,round,checks;static int exercise; static long nFrames;static boolean stopped,held;static Method mouse;
 static void check(boolean v,String s){if(!v)throw new IllegalStateException(s);LogUtils.getLogger().info("MORPH_OK {} {}",++checks,s);}
 static <T>T server(Minecraft m,Function<ServerPlayer,T> f){var id=m.player.getUUID();var srv=m.getSingleplayerServer();return srv.submit(()->f.apply(srv.getPlayerList().getPlayer(id))).join();}
 static void equip(Minecraft mc,String id){server(mc,p->{var key=new ResourceLocation(id);if(!ForgeRegistries.ITEMS.containsKey(key))throw new IllegalStateException("Not installed: "+id);var st=new ItemStack(ForgeRegistries.ITEMS.getValue(key));if(id.equals("tacz:modern_kinetic_gun")){st.getOrCreateTag().putString("GunId","tacz:glock_17");st.getOrCreateTag().putString("GunFireMode","SEMI");}p.getInventory().selected=0;p.getInventory().setItem(0,st);p.inventoryMenu.broadcastChanges();return true;});}
  static boolean armor(Minecraft m,String ns){return server(m,p->p.getInventory().armor.stream().anyMatch(i->!i.isEmpty()&&ns.equals(ForgeRegistries.ITEMS.getKey(i.getItem()).getNamespace())));}
 static void holdExisting(Minecraft m,String key){server(m,p->{var inv=p.getInventory();for(int i=0;i<inv.items.size();i++){var stack=inv.getItem(i);if(!stack.isEmpty()&&key.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()).toString())){if(i!=inv.selected){var prev=inv.getItem(inv.selected);inv.setItem(inv.selected,stack);inv.setItem(i,prev);inv.setChanged();p.inventoryMenu.broadcastChanges();}return true;}}throw new IllegalStateException("existing morpher not in inventory: "+key);});}
 static boolean local(){return ClientEngine.getInstance().getPlayerPatch().isEpicFightMode();}
 static boolean remote(Minecraft m){return server(m,p->EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class).isEpicFightMode());}
 static boolean tx(Minecraft m){return server(m,p->{try{return (boolean)Class.forName("pvp.thanos.ability.ThanosAbilities").getMethod("isTransformed",net.minecraft.world.entity.player.Player.class).invoke(null,p);}catch(Exception e){throw new RuntimeException(e);}});}
 static void key(Minecraft mc,boolean press){var k=Arrays.stream(mc.options.keyMappings).filter(v->v.getName().equals("key.epicfight.switch_mode")).findFirst().orElseThrow();mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),k.getKey().getValue(),0,press?1:0,0);}
 static void click(Minecraft m,boolean press)throws Exception{if(mouse==null){mouse=Arrays.stream(MouseHandler.class.getDeclaredMethods()).filter(x->Arrays.equals(x.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})).findFirst().orElseThrow();mouse.setAccessible(true);}mouse.invoke(m.mouseHandler,m.getWindow().getWindow(),1,press?1:0,0);held=press;}
 static void next(int p){phase=p;t=0;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent ev){if(ev.phase!=TickEvent.Phase.END||stopped||!Boolean.getBoolean("aurelia.morphqa"))return;var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.screen!=null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName())||!mc.gameDirectory.getAbsolutePath().replace('\\','/').contains("/vfx_client_v2/runs/qa-"))return;
 try{t++;boolean battle=round==1;switch(phase){
 case 0->{if(t<30)return;mc.options.pauseOnLostFocus=false;server(mc,p->{p.setGameMode(GameType.SURVIVAL);return true;});if(local())key(mc,true);next(1);}
 case 1->{if(t==2)key(mc,false);if(t<25)return;check(local()==battle&&remote(mc)==battle,"native N/manual setup client+server mode="+battle);idx=0;next(2);}
 case 2->{equip(mc,IDS[idx]);nFrames=BattlePanel.rendered;next(3);}
 case 3->{if(t<14)return;String id=IDS[idx];check(MorpherItems.isDevice(mc.player.getMainHandItem())&&id.equals(ForgeRegistries.ITEMS.getKey(mc.player.getMainHandItem().getItem()).toString()),"hand "+id);check(local()==battle&&remote(mc)==battle,"preserved both mode values "+id+" battle="+battle);boolean shown=BattlePanel.showing(mc);check(shown==battle&&(!battle||BattlePanel.rendered>nFrames),"held-item HUD "+id+" visible="+shown);if(idx==IDS.length-1){try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"),battle?"held-battle.png":"held-ordinary.png"));}}if(++idx<IDS.length)next(2);else next(4);}
 case 4->{mc.player.setXRot(-65);click(mc,true);next(5);}
 case 5->{if(t==2)click(mc,false);if(t<35)return;check(tx(mc),"server transformed on actual mouse RMB, mode="+battle);check(local()==battle&&remote(mc)==battle,"transform left actual mode alone");click(mc,true);next(6);}
 case 6->{if(t==2)click(mc,false);if(t<50)return;check(!tx(mc),"server reverted on second mouse RMB");check(local()==battle&&remote(mc)==battle,"revert left actual mode alone");equip(mc,"minecraft:stick");next(7);}
 case 7->{if(t<14)return;check(!MorpherItems.isDevice(mc.player.getMainHandItem())&&BattlePanel.showing(mc)==battle&&local()==battle&&remote(mc)==battle,"unrelated stack not captured and both modes unchanged");equip(mc,"tacz:modern_kinetic_gun");next(8);}
 case 8->{if(t<20)return;LogUtils.getLogger().info("MORPH_GUN_SWITCH before={} held client={} server={}",battle,local(),remote(mc));check(!local()&&remote(mc)==battle,"adaptive gun stance only; server previous mode retained");check(!MorpherItems.isDevice(mc.player.getMainHandItem()),"gun excluded from morpher list");equip(mc,"thanos:morpher");next(9);}
 case 9->{if(t<25)return;LogUtils.getLogger().info("MORPH_GUN_SWITCH after select morpher before={} restored client={} server={}",battle,local(),remote(mc));check(local()==battle&&remote(mc)==battle,"selecting device after TaCZ restores prior mode"); if(Boolean.getBoolean("aurelia.morphqa.extended")){exercise=3;next(10);}else next(16);}
 case 10->{equip(mc,IDS[exercise]);next(11);}
 case 11->{if(t<10)return;mc.player.setXRot(-65);click(mc,true);next(12);}
 case 12->{if(t==2)click(mc,false);if(t<22)return;String id=IDS[exercise],ns=id.split(":")[0];check(armor(mc,ns)&&local()==battle&&remote(mc)==battle,"real RMB equipped "+id+" in mode "+battle);holdExisting(mc,id);next(13);}
 case 13->{if(t<10)return;click(mc,true);next(14);}
 case 14->{if(t==2)click(mc,false);if(t<24)return;String id=IDS[exercise],ns=id.split(":")[0];check(!armor(mc,ns)&&local()==battle&&remote(mc)==battle,"real RMB removed "+id+" in mode "+battle);if(++exercise<=9)next(10);else next(16);}
 case 16->{if(round==0){if(!local())key(mc,true);round=1;next(1);}else{LogUtils.getLogger().info("MORPH_MODE_PASS checks={}",checks);stopped=true;mc.stop();}}
 }}catch(Throwable x){stopped=true;LogUtils.getLogger().error("MORPH_MODE_FAIL phase="+phase+" tick="+t,x);try{if(held)click(mc,false);}catch(Exception ignored){}mc.stop();}}
}
