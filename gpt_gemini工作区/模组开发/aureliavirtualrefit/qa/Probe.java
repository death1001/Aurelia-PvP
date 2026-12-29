package net.aurelia.sniperqa;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.*;
import com.tacz.guns.util.VirtualOemAttachment;

@Mod("aureliasniperqa") public class Probe {
 static final Minecraft mc=Minecraft.m_91087_(); static final Path out=Path.of(System.getProperty("taotie.vfx.capture"));
 static final String[] ids={"m700","svd","ai_awp"};
 int n; volatile boolean done,impactDone; volatile Throwable failure;
 public Probe(){MinecraftForge.EVENT_BUS.register(this);}
 static synchronized void log(String s){try{Files.writeString(out.resolve("checks.txt"),s+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);}}
 static void test(boolean state,String s){if(!state)throw new AssertionError(s);log("PASS "+s);}
 void cmd(String... cs){var server=mc.m_91092_();server.execute(()->{for(String c:cs)server.m_129892_().m_230957_(server.m_129893_(),c);});}
 void key(int k){for(int a:new int[]{1,0})mc.f_91068_.m_90893_(mc.m_91268_().m_85439_(),k,0,a,0);}
 ItemStack held(){return mc.f_91074_.m_21205_();}
 ItemStack scope(){return IGun.getIGunOrNull(held()).getAttachment(held(),AttachmentType.SCOPE);}
 static String id(ItemStack s){return s.m_41619_()?"empty":IAttachment.getIAttachmentOrNull(s).getAttachmentId(s).m_135815_();}
 void shot(String name)throws Exception{try(var im=Screenshot.m_92279_(mc.m_91385_())){im.m_85066_(out.resolve(name+".png"));}}
 void ui(String name,int step)throws Exception{
   if(step==0){cmd("gamemode survival @a","clear @p","item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:"+name+"\",GunCurrentAmmoCount:5,HasBulletInBarrel:1b,GunFireMode:\"SEMI\"}");}
   if(step==42){test(IGun.getIGunOrNull(held())!=null && IGun.getIGunOrNull(held()).getGunId(held()).m_135815_().equals(name),name+" selected/naked");key(73);}
   if(step==54){test(mc.f_91080_ instanceof GunRefitScreen,name+" I opened native refit");var slot=mc.f_91080_.m_6702_().stream().filter(w->w instanceof GunAttachmentSlot g && g.getType()==AttachmentType.SCOPE).map(w->(GunAttachmentSlot)w).findFirst().orElseThrow();test(slot.isAllow(),name+" native optic slot allowed");slot.m_5691_();}
   if(step==66){var list=mc.f_91080_.m_6702_().stream().filter(w->w instanceof InventoryAttachmentSlot).map(w->(InventoryAttachmentSlot)w).toList();String names=list.stream().map(w->id(w.getItemStack())).toList().toString();test(list.size()>=3 && names.startsWith("[scope_standard_8x, scope_mk4ert, scope_mk5hd"),name+" first native page "+names);shot("page_"+name);list.get(0).m_5691_();}
   if(step==91){test(id(scope()).equals("scope_standard_8x")&&VirtualOemAttachment.isMarked(scope()),name+" server-synchronized virtual optic installed");if(name.equals("svd"))shot("equipped_game_model");}
   if(step==125){var b=mc.f_91080_.m_6702_().stream().filter(w->w instanceof RefitUnloadButton).map(w->(RefitUnloadButton)w).findFirst().orElseThrow();b.m_5691_();}
   if(step==146){test(scope().m_41619_()&&mc.f_91074_.m_150109_().f_35974_.stream().noneMatch(s->IAttachment.getIAttachmentOrNull(s)!=null),name+" removed and no physical attachment");mc.m_91152_(null);}
 }
 static boolean local(){return yesman.epicfight.client.ClientEngine.getInstance().getPlayerPatch().isEpicFightMode();}
 boolean remote(){var srv=mc.m_91092_();return java.util.concurrent.CompletableFuture.supplyAsync(()->yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(srv.m_6846_().m_11314_().get(0),yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class).isEpicFightMode(),srv).join();}
 void pressMode(int action){var k=Arrays.stream(mc.f_91066_.f_92059_).filter(v->v.m_90860_().equals("key.epicfight.switch_mode")).findFirst().orElseThrow();mc.f_91068_.m_90893_(mc.m_91268_().m_85439_(),k.getKey().m_84873_(),0,action,0);}
 void modes(int t){
   boolean before=t>=120; int k=t%120;
   if(k==0)cmd("item replace entity @p hotbar.0 with minecraft:stick");
   if(k==18&&local()!=before)pressMode(1);
   if(k==21)pressMode(0);
   if(k==36){test(local()==before&&remote()==before,"manual starting stance="+before);cmd("item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:m700\",GunCurrentAmmoCount:5,GunFireMode:\"SEMI\"}");}
   if(k==60){test(!local()&&remote()==before,"holding game item: client noncombat, server preserves "+before);key(73);}
   if(k==70){test(mc.f_91080_ instanceof GunRefitScreen,"I available from initial stance "+before);mc.m_91152_(null);cmd("item replace entity @p hotbar.0 with minecraft:stick");}
   if(k==97)test(local()==before&&remote()==before,"switching away restored "+before);
 } static volatile String liveId="";static volatile float liveBase;static volatile boolean liveHead;
 @SubscribeEvent public void bullet(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Post e){
   if(e.getLogicalSide()==net.minecraftforge.fml.LogicalSide.SERVER && e.getHurtEntity().m_19880_().contains("range_target")){
      liveId=e.getGunId().m_135815_();liveBase=e.getBaseAmount();liveHead=e.isHeadShot();
   }
 }
 void mouse(int a)throws Exception{
    var fn=MouseHandler.class.getDeclaredMethod("m_91530_",long.class,int.class,int.class,int.class);fn.setAccessible(true);
    fn.invoke(mc.f_91067_,mc.m_91268_().m_85439_(),0,a,0);
 }
 void range(int t)throws Exception{
    int k=t%100;String name=ids[t/100];
    if(k==0){liveId="";cmd("kill @e[tag=range_target]","gamemode survival @p","gamerule doMobLoot false","tp @p ~ ~ ~ 0 0","item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:"+name+"\",GunCurrentAmmoCount:5,HasBulletInBarrel:1b,GunFireMode:\"SEMI\"}","execute at @p run summon minecraft:iron_golem ~ ~ ~4 {Tags:[\"range_target\"],NoAI:1b,Silent:1b,Health:100f}");}
    if(k==60){test(IGun.getIGunOrNull(held()).getCurrentAmmoCount(held())==5,name+" live shot loaded"); mouse(1);}
    if(k==63)mouse(0);
    if(k==90){
      double base=switch(name){case "m700"->13.5;case "svd"->10.26;default->22.5;};
      int ammo=IGun.getIGunOrNull(held()).getCurrentAmmoCount(held());
      test(name.equals(liveId)&&Math.abs(liveBase-base)<.15&&ammo<5,name+" real left mouse -> server projectile/world collision; base HP="+liveBase+" head="+liveHead+" ammo="+ammo);
    }
 } @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
   if(done||e.phase!=TickEvent.Phase.END||mc.f_91074_==null||mc.m_91092_()==null)return;
   try{n++; if(failure!=null)throw failure;
       if(n>=20&&n<20+3*165){int rel=n-20;ui(ids[rel/165],rel%165);}
       if(n>=520&&n<760)modes(n-520); if(n>=760&&n<1060)range(n-760);if(n==1065){var srv=mc.m_91092_();srv.execute(()->{try{Impact.run(srv.m_6846_().m_11314_().get(0));impactDone=true;}catch(Throwable x){failure=x;}});}
       if(impactDone){log("COMPLETE");done=true;mc.m_91395_();}
   }catch(Throwable x){log("ABORT tick="+n+" "+x);for(var a:x.getStackTrace())log(a.toString());done=true;mc.m_91395_();}
 }
}