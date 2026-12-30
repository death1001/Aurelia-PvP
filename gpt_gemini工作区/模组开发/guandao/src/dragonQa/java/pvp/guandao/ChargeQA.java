package pvp.guandao;

import com.mojang.logging.LogUtils;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

@Mod.EventBusSubscriber(modid="guandao",value=Dist.CLIENT)
public final class ChargeQA {
 static volatile int clientRequest,prepared,stage,checks;
 static volatile Throwable failed;
 static long[] prior=new long[3];
 static int wait,shots; static boolean clicked,ended;
 static void ok(boolean b,String why){if(!b)throw new IllegalStateException(why);checks++;}
 static String key(int n){return "guandao_cd"+n;}
 static long until(ServerPlayer p,int n){return p.getPersistentData().getLong(key(n));}
 static void setup(ServerPlayer p, Magic.State s,int choice){
    s.cancel(); s.stacks=0; for(int n=0;n<3;n++)s.gain(Magic.now(p));
    for(int n=1;n<=3;n++){prior[n-1]=Magic.now(p)+Magic.CD[n-1]-15;p.getPersistentData().putLong(key(n),prior[n-1]);}
    s.sent=null;Magic.sync(p,s);
 }
 static void boundaries(ServerPlayer p,Magic.State s){
    setup(p,s,0);
    for(int n=1;n<=3;n++)for(int k=0;k<3;k++){s.stacks=k;ok(!Magic.cast(p,n)&&s.stacks==k&&until(p,n)==prior[n-1],"partial stack blocked "+k+"/"+n);}
    s.stacks=3;ok(!Magic.cast(p,0)&&!Magic.cast(p,4)&&s.stacks==3,"invalid slots");
    s.lock=5;ok(!Magic.cast(p,2)&&s.stacks==3,"action lock");s.lock=0;
    p.setGameMode(GameType.SPECTATOR);ok(!Magic.cast(p,1)&&s.stacks==3,"spectator");p.setGameMode(GameType.SURVIVAL);
    var weapon=p.getMainHandItem();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    ok(!Magic.cast(p,3)&&s.stacks==3&&until(p,3)==prior[2],"unequipped");p.setItemInHand(InteractionHand.MAIN_HAND,weapon);
    s.weapon=weapon;s.follow=30;s.empowered=false;ok(Magic.cast(p,2)&&s.action==4&&!s.empowered&&s.stacks==3&&until(p,2)==prior[1],"X follow first, no consume or restart");
    s.cancel();s.stacks=0;for(int n=1;n<=3;n++){p.getPersistentData().remove(key(n));s.cancel();ok(Magic.cast(p,n)&&!s.empowered&&Magic.left(p,n)==Magic.CD[n-1],"normal ready "+n);}
    s.cancel();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);Magic.step(p);p.setItemInHand(InteractionHand.MAIN_HAND,weapon);Magic.step(p);
    ok(!Magic.cast(p,3)&&Magic.left(p,3)>0,"equip swap preserves cooldown");
    s.cancel();s.stacks=3;p.getPersistentData().remove(key(2));ok(Magic.cast(p,2)&&s.empowered&&s.stacks==0,"ready skill consumes full stack too");
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent ev){
    if(ev.phase!=TickEvent.Phase.END||!Boolean.getBoolean("guandao.chargeqa")||failed!=null)return;
    var svr=ev.getServer();if(!svr.isSingleplayer()||svr.getPlayerList().getPlayerCount()!=1)return;
    var p=svr.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
    try{
      if(clientRequest>prepared){
        if(clientRequest==1){p.setGameMode(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Saber.SWORD.get()));var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);patch.toEpicFightMode(true);}
        var s=Magic.states.computeIfAbsent(p,k->new Magic.State());
        if(clientRequest==1)boundaries(p,s);
        if(clientRequest<=3)setup(p,s,clientRequest);
        prepared=clientRequest;
      }
      if(stage!=0||prepared<1||prepared>3)return;
      var s=Magic.states.get(p);if(s.action!=prepared)return;
      int n=prepared;ok(s.stacks==0&&s.empowered,"real key activates empowered "+n);ok(Magic.left(p,n)>=Magic.CD[n-1]-2,"normal full cooldown "+n);
      for(int i=1;i<=3;i++)if(i!=n)ok(until(p,i)==prior[i-1],"other timer unchanged "+i);
      ok(!Magic.cast(p,n),"server refuses queued duplicate "+n);stage=n;
    }catch(Throwable t){failed=t;}
 }
 static Object call(Object o,String key,Class<?>[] sig,Object... args)throws Exception{Class<?> c=o instanceof Class<?> k?k:o.getClass();var m=c.getDeclaredMethod(key,sig);m.setAccessible(true);return m.invoke(o instanceof Class<?>?null:o,args);}
 static Object field(String name)throws Exception{var f=Class.forName("pvp.guandao.client.Client").getDeclaredField(name);f.setAccessible(true);return f.get(null);}
 static void hud(Minecraft mc,boolean ready)throws Exception{
    var panel=Class.forName("pvp.hud.client.BattlePanel");var skills=call(panel,"skills",new Class<?>[]{Minecraft.class},mc);
    var weapon=call(skills,"weapon",new Class<?>[0]);ok(call(weapon,"source",new Class<?>[0]).equals("guandao"),"HUD source");var slots=(java.util.List<?>)call(weapon,"slots",new Class<?>[0]);
    for(var sl:slots)ok((boolean)call(sl,"ready",new Class<?>[0])==ready,"unified ready="+ready);
 }
 static void pic(Minecraft mc,String name)throws Exception{try(var im=Screenshot.takeScreenshot(mc.getMainRenderTarget())){im.writeToFile(new File(System.getProperty("taotie.vfx.capture"),name));}shots++;}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
    if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("guandao.chargeqa")||ended)return;
    var mc=Minecraft.getInstance();if(mc.getSingleplayerServer()==null||mc.player==null||!mc.gameDirectory.getAbsolutePath().replace((char)92,'/').contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")||!"VfxTester".equals(mc.player.getScoreboardName()))return;
    try{
      if(failed!=null)throw new RuntimeException(failed);
      if(++wait>230)throw new IllegalStateException("timeout "+clientRequest+"/"+prepared+"/"+stage+"/"+clicked+" screen="+mc.screen);
      if(clientRequest==0){if(wait<18)return;mc.options.guiScale().set(2);mc.resizeDisplay();mc.options.pauseOnLostFocus=false;clientRequest=1;wait=0;return;}
      if(prepared!=clientRequest||wait<9||!Saber.holding(mc.player))return;
      int stacks=(int)field("stacks");if(!clicked){if(stacks!=3||mc.screen!=null)return;var raw=(int[])field("remaining"); for(int i:raw)ok(i>0,"raw cooldown still active");hud(mc,true);if(clientRequest==1)pic(mc,"01-full-available.png");
        KeyMapping k=((KeyMapping[])field("KEYS"))[clientRequest-1];KeyMapping.click(k.getKey());clicked=true;wait=0;return;}
      if(stage==clientRequest&&stacks==0&&wait>=10){hud(mc,false);if(clientRequest==1)pic(mc,"02-consumed-normal-cooldowns.png");if(clientRequest<3){stage=0;clientRequest++;clicked=false;wait=0;}else{
        String msg="PASS "+checks+" checks, three real key bindings, graphics="+mc.options.graphicsMode().get();LogUtils.getLogger().info(msg);Files.writeString(Path.of(System.getProperty("taotie.vfx.capture"),"checks.txt"),msg);ended=true;mc.stop();}}
    }catch(Throwable t){LogUtils.getLogger().error("DRAGON_QA_FAIL",t);ended=true;mc.stop();}
 }
}