package net.aurelia.refitcatalogqa;
import java.nio.file.*;import java.util.*;import java.util.stream.*;
import net.minecraft.client.Minecraft;import net.minecraft.client.Screenshot;import net.minecraft.world.item.ItemStack;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.common.Mod;
import com.tacz.guns.api.TimelessAPI;import com.tacz.guns.api.item.*;import com.tacz.guns.api.item.builder.AttachmentItemBuilder;import com.tacz.guns.api.item.attachment.AttachmentType;import com.tacz.guns.client.gui.GunRefitScreen;import com.tacz.guns.client.gui.components.refit.*;import com.tacz.guns.util.VirtualOemAttachment;
@Mod("aureliarefitcatalogqa") public class CatalogProbe {
 static final Minecraft m=Minecraft.m_91087_();static final Path dir=Path.of(System.getProperty("taotie.vfx.capture"));
 int tick;boolean done;String chosen;List<String> expected;Set<String> seen;String gun;
 static void log(String t){try{Files.writeString(dir.resolve("catalog.txt"),t+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception x){throw new RuntimeException(x);}}
 static void yes(boolean b,String t){if(!b)throw new AssertionError(t);log("PASS "+t);}
 public CatalogProbe(){MinecraftForge.EVENT_BUS.register(this);}
 void command(String... cmd){var s=m.m_91092_();s.execute(()->{for(String line:cmd)s.m_129892_().m_230957_(s.m_129893_(),line);});}
 void key(int key){for(int a:new int[]{1,0})m.f_91068_.m_90893_(m.m_91268_().m_85439_(),key,0,a,0);}
 GunRefitScreen screen(){return (GunRefitScreen)m.f_91080_;}ItemStack held(){return m.f_91074_.m_21205_();}
 IGun api(){return IGun.getIGunOrNull(held());}static String id(ItemStack s){return IAttachment.getIAttachmentOrNull(s).getAttachmentId(s).toString();}
 List<InventoryAttachmentSlot> slots(){return screen().m_6702_().stream().filter(InventoryAttachmentSlot.class::isInstance).map(InventoryAttachmentSlot.class::cast).toList();}
 List<String> available(AttachmentType cat){return TimelessAPI.getAllCommonAttachmentIndex().stream().filter(e->e.getValue().getType()==cat && !e.getKey().equals(api().getAttachmentId(held(),cat))).map(e->AttachmentItemBuilder.create().setId(e.getKey()).build()).filter(s->api().allowAttachment(held(),s)).map(CatalogProbe::id).distinct().sorted().toList();}
 void choose(AttachmentType t){screen().m_6702_().stream().filter(w->w instanceof GunAttachmentSlot s && s.isAllow() && s.getType()==t).map(GunAttachmentSlot.class::cast).findFirst().orElseThrow().m_5691_();}
 void roll(int d){screen().m_6050_(screen().f_96543_-22,80,d);}
 void shot(String name)throws Exception{try(var img=Screenshot.m_92279_(m.m_91385_())){img.m_85066_(dir.resolve(name+".png"));}}
 void pages(AttachmentType t)throws Exception{
   choose(t);expected=available(t);seen=new LinkedHashSet<>();int page=0;
   while(true){var widgets=slots();var v=widgets.stream().map(w->id(w.getItemStack())).toList();yes(!v.isEmpty()&&Collections.disjoint(v,seen),gun+" "+t+" page "+(++page)+" distinct "+v.size());seen.addAll(v);
     if(seen.size()>=expected.size()){chosen=v.get(v.size()-1);break;}
     if(!screen().m_6050_(screen().f_96543_-22,80,-1)||page>=16)throw new AssertionError("unreachable next page "+page);
   }
   yes(new TreeSet<>(seen).equals(new TreeSet<>(expected)),gun+" "+t+" all "+expected.size()+" native-compatible ids and no extras");
   var bad=TimelessAPI.getAllCommonAttachmentIndex().stream().filter(e->e.getValue().getType()==t).filter(e->!api().allowAttachment(held(),AttachmentItemBuilder.create().setId(e.getKey()).build())).findFirst();if(bad.isPresent()){var badId=bad.get().getKey();yes(net.aurelia.virtualrefit.VirtualRefit.choice(held(),api(),t,badId).m_41619_()&&!seen.contains(badId.toString()),gun+" rejects incompatible catalog id in shared choice validator "+t); }
 }
 void test(String id,int phase)throws Exception{
   if(phase==0){gun=id;command("gamemode survival @a","clear @p","item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:"+id+"\",GunCurrentAmmoCount:5,HasBulletInBarrel:1b,GunFireMode:\"SEMI\"}");}
   if(phase==45){yes(api()!=null && api().getGunId(held()).m_135815_().equals(id),id+" bare game item in survival");key(73);}
   if(phase==55){yes(m.f_91080_ instanceof GunRefitScreen,id+" genuine I key opened native screen");pages(AttachmentType.SCOPE);}
   if(phase==60&&id.equals("m700"))shot("scope-last-page");
   if(phase==77){choose(AttachmentType.EXTENDED_MAG);var values=slots().stream().map(w->id(w.getItemStack())).toList();var nativeVals=available(AttachmentType.EXTENDED_MAG);
      yes(!values.isEmpty() && nativeVals.containsAll(values),id+" switch from last scope page to smaller slot resets to real first-page choices");
      }
   if(phase==92){String last=chosen;pages(AttachmentType.SCOPE);yes(last.equals(chosen),id+" final-page choice stable after switching slots");slots().get(slots().size()-1).m_5691_();}
   if(phase==116){ItemStack equipped=api().getAttachment(held(),AttachmentType.SCOPE);yes(!equipped.m_41619_()&&id(equipped).equals(chosen)&&VirtualOemAttachment.isMarked(equipped),id+" installed last-page choice, synced from server");}
   if(phase==140){screen().m_6702_().stream().filter(RefitUnloadButton.class::isInstance).map(RefitUnloadButton.class::cast).findFirst().orElseThrow().m_5691_();}
   if(phase==164){yes(api().getAttachment(held(),AttachmentType.SCOPE).m_41619_()&&m.f_91074_.m_150109_().f_35974_.stream().noneMatch(s->IAttachment.getIAttachmentOrNull(s)!=null),id+" clean unequip with zero physical attachment items");m.m_91152_(null);}
 }
 static final String[] chest={"glock_17","hk_mp5a5","m870","ak47","m4a1","hk416d","scar_l","sks_tactical","ai_awp","m700","svd","scar_h","m249","pkm","rpg7","m320","minigun"};
 static final AttachmentType[] cats=Arrays.stream(AttachmentType.values()).filter(c->c!=AttachmentType.NONE).toArray(AttachmentType[]::new);
 void all(String id,int step)throws Exception{
  if(step==0){gun=id;command("clear @p","item replace entity @p hotbar.0 with tacz:modern_kinetic_gun{GunId:\"tacz:"+id+"\"}");}
  if(step==27){yes(api()!=null && api().getGunId(held()).m_135815_().equals(id),id+" selected for complete catalog");key(73);}
  if(step>=40 && (step-40)%13==0 && (step-40)/13<cats.length){var t=cats[(step-40)/13];yes(m.f_91080_ instanceof GunRefitScreen,id+" opened for "+t);var nativeSet=available(t);var menu=screen().m_6702_().stream().filter(w->w instanceof GunAttachmentSlot s && s.getType()==t && s.isAllow()).toList();
   if(!api().allowAttachmentType(held(),t)){yes(menu.isEmpty(),id+" correctly disabled unsupported "+t);return;}
   if(nativeSet.isEmpty()){choose(t);yes(slots().isEmpty(),id+" no entries when catalog is empty: "+t);}
   else pages(t);
  }
  if(step==40+cats.length*13+3)m.m_91152_(null);
 }
 @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){if(done||e.phase!=TickEvent.Phase.END||m.f_91074_==null||m.m_91092_()==null)return;
  try{tick++;int off=tick-20;if(off>=0 && off<3*175)test(new String[]{"m4a1","m700","svd"}[off/175],off%175);
   int stride=48+cats.length*13;int full=off-532;if(full>=0&&full<chest.length*stride)all(chest[full/stride],full%stride);
   if(full==chest.length*stride){log("COMPLETE");done=true;m.m_91395_();}}
  catch(Throwable x){log("ABORT "+tick+" "+x);for(var f:x.getStackTrace())log(f.toString());done=true;m.m_91395_();}
 }
}