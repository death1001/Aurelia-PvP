package pvp.hud.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ActiveSkillSpec;
import pvp.hud.CombatHud;
import java.io.File;
import java.util.ArrayList;

@Mod.EventBusSubscriber(modid=CombatHud.ID,value=Dist.CLIENT)
public final class BattlePanelQA {
 private static final org.slf4j.Logger LOG=LogUtils.getLogger();
 static volatile int requested,done;static int stage,t,checks;static int[] at;static boolean ended;static int fixedW,fixedH,starMax,atCancel,atNative,innatePosts;
 static void check(boolean ok,String desc){if(!ok)throw new IllegalStateException(desc);LOG.info("BATTLE_HUD_OK {} {}",++checks,desc);}
 static int[] counters(){return new int[]{BattlePanel.rendered,BattlePanel.cancelHealth,BattlePanel.cancelFood,BattlePanel.cancelStamina,BattlePanel.cancelArmor,BattlePanel.cancelClass,BattlePanel.cancelWeapon};}
 static boolean increase(){int[] q=counters();for(int i=0;i<q.length;i++)if(q[i]<=at[i])return false;return true;}
 static boolean stable(){return java.util.Arrays.equals(counters(),at);}
 static void next(int s){stage=s;t=0;at=counters();atCancel=BattlePanel.cancelInnate;atNative=innatePosts+BattlePanel.relocatedInnate;}
 @SubscribeEvent public static void innate(net.minecraftforge.client.event.RenderGuiOverlayEvent.Post e){if(e.getOverlay().id().toString().equals("epicfight:weapon_innate"))innatePosts++;}
 static void unique(String weapon){check(BattlePanel.cancelInnate>atCancel&&innatePosts+BattlePanel.relocatedInnate==atNative,weapon+" single authoritative resource; native innate overlay canceled, not relocated or drawn");}
 static void nativeRestored(){check(BattlePanel.cancelInnate==atCancel&&innatePosts+BattlePanel.relocatedInnate>atNative,"non-resource weapon keeps native innate overlay");}
 static void capture(Minecraft mc,String name)throws Exception{try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())){frame.writeToFile(new File(System.getProperty("taotie.vfx.capture"),name));}LOG.info("BATTLE_HUD_CAPTURE {} actualScale={} layout={} stats={} skills={}",name,mc.getWindow().getGuiScale(),BattlePanel.layout(mc),BattlePanel.stats(mc),BattlePanel.skills(mc));LOG.info("RESOURCE_QA capture {}",ResourceBridge.read(mc,BattlePanel.skills(mc)));}
 static void equip(ServerPlayer p,String id){var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));if(item==null||id.equals("minecraft:air"))throw new IllegalStateException(id);p.getInventory().setItem(0,new ItemStack(item));p.getInventory().selected=0;}
 static void override(ServerPlayer p,int cd){
   var slots=new ArrayList<ClassSkillsAPI.OverrideSlot>();
   for(int i=1;i<=3;i++){var entry=ActiveSkillSpec.resolve("warrior","warrior_active_"+i);if(entry==null)throw new IllegalStateException("warrior spec "+i);
    slots.add(new ClassSkillsAPI.OverrideSlot(entry.skillNodeId(),entry.displayName(),entry.iconItemId(),i==2?cd:0,entry.defaultCooldownTicks()));}
   ClassSkillsAPI.setOverride(p,new ClassSkillsAPI.OverrideLoadout("warrior",slots,(player,slot)->{}));
 }
 static Object call(Object recv,Class<?> c,String m,Class<?>[] args,Object... values)throws Exception{var method=c.getDeclaredMethod(m,args);method.setAccessible(true);return method.invoke(recv,values);}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
  if(event.phase!=TickEvent.Phase.END||requested==done||!Boolean.getBoolean("aurelia.hudqa"))return;
  var server=event.getServer();if(!server.isSingleplayer()||server.getPlayerList().getPlayerCount()!=1)return;
  var p=server.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
  ServerPlayerPatch patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);if(patch==null)return;
  try{
   switch(requested){
    case 1->{p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);equip(p,"guandao:guandao");
      p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(0);p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(0);patch.toEpicFightMode(true);patch.setStamina(patch.getMaxStamina());patch.setStaminaRegenAwaitTicks(1600);override(p,0);
      var src=server.createCommandSourceStack().withSuppressedOutput();server.getCommands().performPrefixedCommand(src,"gamerule naturalRegeneration false");server.getCommands().performPrefixedCommand(src,"gamerule doMobSpawning false");}
    case 2->{p.setHealth(15);p.setAbsorptionAmount(55);p.getFoodData().setFoodLevel(7);patch.setStamina(patch.getMaxStamina()*.36f);patch.setStaminaRegenAwaitTicks(1200);override(p,200);var c=Class.forName("pvp.guandao.Magic");var f=c.getDeclaredField("states");f.setAccessible(true);Object st=((java.util.Map<?,?>)f.get(null)).get(p);if(st==null)throw new IllegalStateException("missing live Guandao state");call(st,st.getClass(),"gain",new Class<?>[]{long.class},p.serverLevel().getGameTime());call(st,st.getClass(),"gain",new Class<?>[]{long.class},p.serverLevel().getGameTime());}
    case 3->{p.invulnerableTime=0;p.hurt(p.damageSources().magic(),8);}
    case 4->{p.setAbsorptionAmount(0);equip(p,"excalibur:excalibur");}
    case 5->{ClassSkillsAPI.clearOverride(p,"warrior");p.setHealth(p.getMaxHealth());String error=(String)call(null,Class.forName("pvp.eclipseking.Transformation"),"begin",new Class<?>[]{ServerPlayer.class,InteractionHand.class,boolean.class},p,null,false);if(error!=null)throw new IllegalStateException(error);}
    case 6->{var c=Class.forName("pvp.eclipseking.Regalia");Object r=call(null,c,"of",new Class<?>[]{ServerPlayer.class},p);int max=((Number)call(r,c,"max",new Class<?>[0])).intValue();var f=c.getDeclaredField("d");f.setAccessible(true);((net.minecraft.nbt.CompoundTag)f.get(r)).putFloat("hp",max*.6f);((net.minecraft.nbt.CompoundTag)f.get(r)).putInt("sun",5);}
    case 7->{String error=(String)call(null,Class.forName("pvp.eclipseking.Transformation"),"end",new Class<?>[]{ServerPlayer.class},p);if(error!=null)throw new IllegalStateException(error);patch.toEpicFightMode(true);}
    case 8->patch.toVanillaMode(true);
    case 9->{patch.toEpicFightMode(true);p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);} case 10->equip(p,"starbolt:starbolt_crossbow"); case 11->{Object ok=call(null,Class.forName("pvp.starbolt.StarboltEngine"),"tryFireHeavy",new Class<?>[]{ServerPlayer.class},p);if(!Boolean.TRUE.equals(ok))throw new IllegalStateException("Starbolt real heavy failed");}
    default->{}
   }done=requested;
  }catch(Throwable x){LOG.error("BATTLE_HUD_FAIL server stage "+requested,x);done=-1;}
 }
 static void scale(Minecraft mc,int n){mc.options.guiScale().set(n);mc.resizeDisplay();}
 static boolean source(Minecraft mc,String id){return BattlePanel.skills(mc).weapon().source().equals(id)&&BattlePanel.skills(mc).weapon().replaceable();}
 static boolean mode(Minecraft mc,int n){return (int)mc.getWindow().getGuiScale()==n;}
 static void press(Minecraft mc,String map){for(KeyMapping k:mc.options.keyMappings)if(k.getName().equals(map)){KeyMapping.click(k.getKey());return;}throw new IllegalArgumentException(map);}
 @SubscribeEvent public static void frame(TickEvent.ClientTickEvent event){
  if(event.phase!=TickEvent.Phase.END||!Boolean.getBoolean("aurelia.hudqa")||ended)return;
  var mc=Minecraft.getInstance();if(mc.player==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
  String g=mc.gameDirectory.getAbsolutePath().replace('\\','/').toLowerCase(java.util.Locale.ROOT);
  if(!g.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")||System.getProperty("taotie.vfx.capture","").isBlank())return;
  try{
   mc.getToasts().clear();if(done<0||++t>250)throw new IllegalStateException("stage "+stage+" timeout stats="+BattlePanel.stats(mc)+" skills="+BattlePanel.skills(mc));
   var v=BattlePanel.stats(mc);var s=BattlePanel.skills(mc);var resource=ResourceBridge.read(mc,s);
   switch(stage){
    case 0->{if(t<20)return;scale(mc,2);requested=1;next(1);}
    case 1->{if(done!=1||t<60||v==null||!source(mc,"guandao")||s.profession().slots().get(0).label().isBlank())return;
      check(v.maxHp()==40&&v.hp()==40&&v.stamina()==v.maxStamina()&&v.food()==20,"real synchronized full status");
      check(increase(),"health food stamina armor and both legacy skill slots suppressed");check(resource!=null&&resource.current()==0&&resource.max()==3,"Guandao actual first HUD packet observed, 0/3");
      check(BattlePanel.cancelInnate>atCancel,"Guandao native innate overlay cancellation");check(s.weapon().slots().stream().allMatch(k->k.known()&&k.icon()!=null)&&s.profession().slots().stream().allMatch(k->k.known()&&k.icon()!=null),"six live image assets and sync data");
      var l=BattlePanel.layout(mc);fixedW=l.pixelW();fixedH=l.pixelH();check(mode(mc,2),"actual GUI2");capture(mc,"01-gui2.png");scale(mc,3);next(2);}
    case 2->{if(t<30)return;var l=BattlePanel.layout(mc);check(mode(mc,3)&&l.pixelW()==Math.round(fixedW*1.5f)&&l.pixelH()==Math.round(fixedH*1.5f),"GUI3 exactly 1.5x GUI2");capture(mc,"02-gui3.png");scale(mc,4);next(3);}
    case 3->{if(t<30)return;var l=BattlePanel.layout(mc);check(mode(mc,4)&&l.pixelW()==fixedW*2&&l.pixelH()==fixedH*2,"GUI4 exactly 2x GUI2");unique("Guandao GUI4");scale(mc,3);press(mc,"key.guandao.sweep");requested=2;next(4);}
    case 4->{if(done!=2||t<25||v==null||v.absorption()!=55||s.weapon().slots().get(0).cooldownTicks()<=0||s.profession().slots().get(1).cooldownTicks()<=0)return;
      check(resource!=null&&resource.current()==2&&resource.max()==3,"Guandao authoritative state changed to 2/3");check(v.hp()==15&&v.food()==7&&v.stamina()<v.maxStamina()*.4&&v.absorption()>v.maxHp(),"depleted true stats plus absorption exceeding max HP");
      check(s.weapon().slots().get(0).cooldownTicks()>0&&s.profession().slots().get(1).cooldownTicks()>0,"real weapon activation and independent profession packet cooldown");
      unique("Guandao 2/3");capture(mc,"04-absorption-cooldowns.png");requested=3;next(5);}
    case 5->{if(done!=3||t<10||v==null)return;check(v.absorption()<55&&v.absorption()>0&&v.hp()==15,"server magic damage consumes real absorption before HP");requested=4;next(6);}
    case 6->{if(done!=4||t<30||v==null||!source(mc,"excalibur"))return;check(v.absorption()==0&&s.weapon().slots().get(0).icon().getNamespace().equals("excalibur"),"switch weapon updates icons; absorption cleared");next(20);}
    case 20->{if(t<20)return;nativeRestored();check(resource==null,"Excalibur has no dedicated charge badge");capture(mc,"03-excalibur-native.png");requested=5;next(7);}
    case 7->{if(done!=5||t<40||s.transform()==null||!s.transform().source().equals("eclipseking")||v==null)return;check(v.boss()&&s.transform().authoritativeHealth()&&BattlePanel.kingSlots(),"actual King transform, authoritative HP and six slots");requested=6;next(8);}
    case 8->{if(done!=6||t<40||v==null||!v.boss())return;check(Math.abs(v.hp()/v.maxHp()-.6f)<.03f&&v.maxHp()>mc.player.getMaxHealth(),"King independent HP differs from vanilla proxy");check(PanelGeometry.kingHpDisplay(v.hp())==(int)Math.ceil(v.hp()),"King HUD matches CrownHUD ceil display");check(resource!=null&&resource.max()==8&&resource.current()>=1&&resource.current()<8&&KingAux.renders>0,"King real SUN badge and duplicate-free unique telemetry");unique("King");capture(mc,"05-king.png");requested=7;next(9);}
    case 9->{if(done!=7||t<25||v==null||v.boss()||s.transform()!=null)return;check(v.hp()==mc.player.getHealth(),"revert restores ordinary real health routing");check(resource==null,"Excalibur no fabricated resource after transform");requested=10;next(17);}
    case 10->{if(t<10)return;check(stable(),"F1 no HUD takeover");mc.options.hideGui=false;mc.setScreen(new InventoryScreen(mc.player));next(11);}
    case 11->{if(t<10)return;check(stable(),"inventory owns screen");mc.setScreen(null);requested=8;next(12);}
    case 12->{if(done!=8||t<10)return;next(13);}
    case 13->{if(t<12)return;check(stable()&&BattlePanel.cancelInnate==atCancel,"normal mode no HUD takeover");requested=9;next(14);}
    case 14->{if(done!=9||t<15)return;next(15);}
    case 15->{if(t<12)return;check(stable(),"creative no HUD takeover");requested=1;org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(),700,400);next(16);}
    case 17->{if(done!=10||t<12||v==null||resource==null||!source(mc,"starbolt"))return;starMax=resource.max();check(resource.current()==starMax,"Starbolt first real server ammo packet");requested=11;next(18);}
    case 18->{if(done!=11||resource==null||resource.current()>=starMax)return;check(resource.current()>=0&&resource.max()==starMax,"Starbolt native heavy consumed real ammo");unique("Starbolt");capture(mc,"06-starbolt-resource.png");next(19);}
    case 19->{if(resource==null||resource.current()!=starMax||t<15)return;check(resource.current()==resource.max(),"native Starbolt magazine recovery reflected");mc.options.hideGui=true;next(10);}
    case 16->{if(done!=1||t<25||mc.getWindow().getWidth()>750)return;var l=BattlePanel.layout(mc);check(l!=null&&l.pixelW()<fixedW&&BattlePanel.layout(300,180,1)==null,"actual narrow-window resize and tiny fallback");LOG.info("BATTLE_HUD_PASS checks={} full, scale2/3/4, cooldown/switch/absorption, King authority",checks);ended=true;mc.stop();}
   }
  }catch(Throwable x){LOG.error("BATTLE_HUD_FAIL",x);ended=true;mc.stop();}
 }
}