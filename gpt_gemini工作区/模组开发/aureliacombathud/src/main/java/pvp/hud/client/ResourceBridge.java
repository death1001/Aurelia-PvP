package pvp.hud.client;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hud.CombatHud;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

@Mod.EventBusSubscriber(modid=CombatHud.ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class ResourceBridge {
 record Charge(String source,ResourceLocation icon,SkillBridge.Atlas atlas,int current,int max,float progress,boolean overdrive){}
 private static Object observedPlayer,world;
 private static String observedWeapon="";
 private static final HashMap<String,Optional<Field>> FIELDS=new HashMap<>();
 private static final HashMap<String,Optional<Method>> METHODS=new HashMap<>();
 private static Object field(String cls,String name){
  try{var f=FIELDS.computeIfAbsent(cls+"#"+name,k->{try{var a=Class.forName(cls,false,ResourceBridge.class.getClassLoader()).getDeclaredField(name);return a.trySetAccessible()?Optional.of(a):Optional.empty();}
   catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return Optional.empty();}}).orElse(null);return f==null?null:f.get(null);}
  catch(ReflectiveOperationException|RuntimeException ex){return null;}
 }
 static Object call(Object recv,String name){
   if(recv==null)return null;Class<?> c=recv instanceof Class<?> cl?cl:recv.getClass();
   try{var m=METHODS.computeIfAbsent(c.getName()+"#"+name,k->{try{var a=c.getDeclaredMethod(name);return a.trySetAccessible()?Optional.of(a):Optional.empty();}
    catch(ReflectiveOperationException|RuntimeException ex){return Optional.empty();}}).orElse(null);return m==null?null:m.invoke(recv instanceof Class<?>?null:recv);}
   catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return null;}
 }
 static Object kingView(){try{return call(Class.forName("pvp.eclipseking.client.CrownHUD",false,ResourceBridge.class.getClassLoader()),"current");}
  catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}}
 static int intVal(Object v){return v instanceof Number n?n.intValue():-1;}
 private static String held(Minecraft mc){if(mc.player==null)return "";var id=ForgeRegistries.ITEMS.getKey(mc.player.getMainHandItem().getItem());
  if(id==null)return "";return switch(id.toString()){case "guandao:guandao"->"guandao";case "starbolt:starbolt_crossbow"->"starbolt";default->"";};}
 /** Called by the two optional passive packet-receive observers. Default static caches are not authority. */
 public static void note(String source){
  Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!source.equals(held(mc)))return;
  observedWeapon=source;observedPlayer=mc.player;world=mc.level;
 }
 @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){observedWeapon="";observedPlayer=null;world=null;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getInstance();
  if(mc.player!=observedPlayer||mc.level!=world||!observedWeapon.equals(held(mc))){observedWeapon="";observedPlayer=null;world=null;}
 }
 static Charge read(Minecraft mc,SkillBridge.State state){
  if(mc.player==null||state==null)return null;String id=state.weapon().source();
  ResourceLocation icon;SkillBridge.Atlas atlas=null;int n,max;float progress=0;boolean over=false;
  if("eclipseking".equals(id)&&state.transform()!=null&&state.transform().authoritativeHealth()){
    var v=kingView();if(intVal(call(v,"role"))!=1)return null;n=intVal(call(v,"sun"));max=8;
    icon=new ResourceLocation("eclipseking","textures/gui/regalia_atlas.png");atlas=new SkillBridge.Atlas(144,0,24,24,168,24);
  }else if("guandao".equals(id)&&mc.player==observedPlayer&&mc.level==world&&id.equals(observedWeapon)&&id.equals(held(mc))){
    n=intVal(field("pvp.guandao.client.Client","stacks"));max=3;
    icon=new ResourceLocation("guandao","textures/gui/dragon.png");
  }else if("starbolt".equals(id)&&mc.player==observedPlayer&&mc.level==world&&id.equals(observedWeapon)&&id.equals(held(mc))){
    String c="pvp.starbolt.client.StarboltHud";n=intVal(field(c,"ammo"));max=intVal(field(c,"maxAmmo"));int rem=intVal(field(c,"rechargeRem")),total=intVal(field(c,"rechargeTotal"));
    if(rem<0||total<=0)return null;progress=n<max?Math.max(0,Math.min(1f,1-rem/(float)total)):0;over=intVal(field(c,"overdriveRem"))>0;
    icon=new ResourceLocation("starbolt","textures/item/starbolt_crossbow.png");
  }else return null;
  if(max<1||max>20||n<0||n>max||mc.getResourceManager().getResource(icon).isEmpty())return null;
  return new Charge(id,icon,atlas,n,max,progress,over);
 }
}