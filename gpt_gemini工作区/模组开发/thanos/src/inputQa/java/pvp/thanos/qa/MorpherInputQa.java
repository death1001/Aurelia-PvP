package pvp.thanos.qa;
import java.io.File;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.thanos.ThanosMod;
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.item.ThanosMorphStorage;
@Mod.EventBusSubscriber(modid=ThanosMod.MODID,value=Dist.CLIENT)
public final class MorpherInputQa {
 static int t,r; static boolean ended;
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);System.out.println("THANOS_QA_OK "+s);}
 static void server(Minecraft m,Consumer<ServerPlayer> f){var id=m.player.getUUID();var srv=m.getSingleplayerServer();srv.submit(()->f.accept(srv.getPlayerList().getPlayer(id))).join();}
 static void use(Minecraft m)throws Exception{var f=Arrays.stream(Minecraft.class.getDeclaredMethods()).filter(v->(v.getName().equals("startUseItem")||v.getName().equals("m_91277_"))&&v.getParameterCount()==0).findFirst().orElseThrow();f.setAccessible(true);f.invoke(m);}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent ev){
 if(ev.phase!=TickEvent.Phase.END||ended||!Boolean.getBoolean("thanos.input.qa"))return;
 var m=Minecraft.getInstance();if(m.player==null||m.level==null||m.screen!=null||m.getSingleplayerServer()==null)return;
 try{
 t++;
 if(t==30){m.options.pauseOnLostFocus=false;
 server(m,p->{p.getInventory().clearContent();p.getInventory().selected=0;var d=new ItemStack(ThanosMod.MORPHER.get());d.setHoverName(Component.literal("original-device"));p.setItemSlot(EquipmentSlot.MAINHAND,r==0?d:new ItemStack(Items.DIAMOND_SWORD));p.setItemSlot(EquipmentSlot.OFFHAND,r==0?new ItemStack(Items.SHIELD):d);p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.GOLDEN_HELMET));p.inventoryMenu.broadcastChanges();});
 var c=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");var patch=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch",Entity.class,Class.class).invoke(null,m.player,c);c.getMethod(r==1?"toEpicFightMode":"toVanillaMode",boolean.class).invoke(patch,true);check((boolean)c.getMethod("isEpicFightMode").invoke(patch)==(r==1),"epic mode "+r);
 check(Arrays.stream(m.options.keyMappings).noneMatch(k->k.getName().equals("key.thanos.untransform")),"no G action");}
 if(t==60||t==103){m.options.keyUse.setDown(true);use(m);}
 if(((t>=64&&t<=88)||(t>=107&&t<=156))&&t%4==0)use(m);
 if(t==88)server(m,p->{check(ThanosAbilities.isTransformed(p),"held transform no automatic exit");check(ThanosMorphStorage.isSessionMorpher(p.getMainHandItem()),"main hand bound morpher");});
 if(t==92)m.options.keyUse.setDown(false);
 if(t==96&&r==1)Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"thanos-hud.png",m.getMainRenderTarget(),msg->System.out.println("THANOS_QA_CAPTURE "+msg.getString()));
 if(t==110)server(m,p->check(ThanosAbilities.isWeaponLocked(p),"transition before 20 ticks"));
 if(t==154)server(m,p->{check(!ThanosAbilities.isWeaponLocked(p),"complete restore no held reentry");check(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),"restore armor");check((r==0?p.getOffhandItem():p.getMainHandItem()).is(r==0?Items.SHIELD:Items.DIAMOND_SWORD),"restore other hand");int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(ThanosMod.MORPHER.get()))n+=p.getInventory().getItem(i).getCount();var d=r==0?p.getMainHandItem():p.getOffhandItem();check(n==1&&d.getHoverName().getString().equals("original-device")&&!ThanosMorphStorage.isSessionMorpher(d),"single original morpher restored by name and slot");});
 if(t==160){m.options.keyUse.setDown(false);if(++r==2){ended=true;System.out.println("THANOS_INPUT_QA_PASSED"); m.stop();}else t=0;}
 }catch(Throwable e){ended=true;e.printStackTrace();System.out.println("THANOS_INPUT_QA_FAILED "+e);m.stop();}
 }
}
