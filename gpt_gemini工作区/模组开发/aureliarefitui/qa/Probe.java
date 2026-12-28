package net.aurelia.inputqa;
import java.nio.file.*;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("aureliainputqa") public class Probe {
 public static int reloadCalls; private int n; private boolean done; private static final Minecraft mc=Minecraft.m_91087_();
 private static final Path out=Path.of(System.getProperty("taotie.vfx.capture"));
 public Probe(){MinecraftForge.EVENT_BUS.register(this);}
 private void trace(String s){ try {Files.writeString(out.resolve("checks.txt"),s+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);} }
 private void ok(boolean yes,String s){trace((yes?"PASS ":"FAIL ")+s);if(!yes)throw new AssertionError(s);}
 private void key(int k,int action){mc.f_91068_.m_90893_(mc.m_91268_().m_85439_(),k,0,action,0);}
 private void tap(int k){key(k,1);key(k,0);}
 private void cmd(String... commands){var server=mc.m_91092_(); server.execute(()->{for(String c:commands) server.m_129892_().m_230957_(server.m_129893_(),c);});}
 private Item item(String id){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("minecraft",id));}
 private boolean gun(){return mc.f_91074_.m_21205_().m_41720_() instanceof IGun;}
 private boolean main(Item item){return mc.f_91074_.m_21205_().m_41720_()==item;}
 private boolean off(Item item){return mc.f_91074_.m_21206_().m_41720_()==item;}
 private int ammo(){var s=mc.f_91074_.m_21205_();return s.m_41720_() instanceof IGun g?g.getCurrentAmmoCount(s):-1;}
 private void shot() throws Exception {try(var img=Screenshot.m_92279_(mc.m_91385_())){img.m_85066_(out.resolve("verified.png"));}}
 @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
  if(done || e.phase!=TickEvent.Phase.END || mc.f_91074_==null || mc.m_91092_()==null) return;
  try {n++;
   switch(n) {
    case 10 -> cmd("gamemode survival @a","clear @a","item replace entity @p weapon.offhand with minecraft:stick","item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:m4a1\",GunCurrentAmmoCount:3,HasBulletInBarrel:1b,GunFireMode:\"AUTO\"}","give @p tacz:ammo{AmmoId:\"tacz:556x45\"} 60");
    case 45 -> {ok(gun()&&off(item("stick"))&&ammo()==3,"known mainhand and offhand, 3 rounds");ok(InputExtraCheck.isInGame(),"native TaCZ input enabled");ok(mc.f_91066_.f_92093_.m_90832_(70,0),"formal F swap binding");ok(ReloadKey.RELOAD_KEY.m_90832_(96,0),"formal native alternate binding retained");}
    case 46 -> {mc.m_91152_(new ChatScreen(""));tap(70);ok(reloadCalls==0,"chat ignores F");mc.m_91152_(null);}
    case 50 -> {mc.m_91152_(new InventoryScreen(mc.f_91074_));tap(70);ok(reloadCalls==0,"inventory does not reload");mc.m_91152_(null);}
    case 60 -> {key(70,1);key(70,2);key(70,2);key(70,0);ok(reloadCalls==1,"one native reload for press + repeat + repeat + release");}
    case 156 -> {ok(gun()&&off(item("stick"))&&ammo()>3,"reload changed ammunition and preserved both hands");shot();cmd("item replace entity @p hotbar.0 with minecraft:apple");}
    case 168 -> {ok(main(item("apple")),"holding non-gun apple");tap(70);}
    case 178 -> {ok(main(item("stick"))&&off(item("apple"))&&reloadCalls==1,"non-gun vanilla swap confirmed in live world");cmd("item replace entity @p hotbar.0 with air");}
    case 190 -> {ok(mc.f_91074_.m_21205_().m_41619_(),"empty main hand");tap(70);}
    case 200 -> {ok(main(item("apple"))&&mc.f_91074_.m_21206_().m_41619_()&&reloadCalls==1,"empty hand vanilla swap");cmd("item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:m4a1\",GunCurrentAmmoCount:3,HasBulletInBarrel:1b,GunFireMode:\"AUTO\"}");}
    case 218 -> {ok(gun(),"switch back to gun");KeyMapping swap=mc.f_91066_.f_92093_;swap.m_90848_(InputConstants.m_84827_(304,0));KeyMapping.m_90854_();tap(70);ok(reloadCalls==1,"old F no longer triggers after local rebind");tap(304);tap(304);ok(reloadCalls==3,"two deliberate presses on rebound F15, got "+reloadCalls+" total native calls; current screen="+mc.f_91080_);}
    case 236 -> {ReloadKey.RELOAD_KEY.m_90848_(mc.f_91066_.f_92093_.getKey());KeyMapping.m_90854_();tap(304);ok(reloadCalls==4,"shared native/swap key total calls="+reloadCalls+" (expected 4)");}
    case 245 -> {ok(gun()&&mc.f_91074_.m_21206_().m_41619_(),"gun retained through rebound inputs");trace("COMPLETE");done=true;mc.m_91395_();}
   }
  } catch(Throwable x){trace("ABORT at tick "+n+": "+x);done=true;mc.m_91395_();}
 }
}
