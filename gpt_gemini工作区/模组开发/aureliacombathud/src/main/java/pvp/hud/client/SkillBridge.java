package pvp.hud.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class SkillBridge {
 record Atlas(int u,int v,int uw,int vh,int tw,int th){}
 record Slot(String key,String label,ResourceLocation icon,int cooldownTicks,int durationTicks,boolean ready,boolean known,ItemStack stack,Atlas atlas){
  Slot(String key,String label,ResourceLocation icon,int cd,int total,boolean ready,boolean known,ItemStack stack){this(key,label,icon,cd,total,ready,known,stack,null);}
  Slot(String key,String label,ResourceLocation icon,int cooldownTicks,int durationTicks,boolean ready,boolean known){
   this(key,label,icon,cooldownTicks,durationTicks,ready,known,ItemStack.EMPTY,null);
  }
 }
 record Track(String source,List<Slot> slots,boolean replaceable,String detail){ Track(String source,List<Slot> slots,boolean replaceable){this(source,slots,replaceable,"");} }
 record Transform(String source,Track weapon,Track profession,Float health,Float maxHealth,boolean authoritativeHealth,boolean active){}
 record State(Track weapon,Track profession,Transform transform){}
 static final String[] WEAPON={"Z","X","C"},PROFESSION={"V","B","R"};
 static Slot empty(String key){return new Slot(key,"",null,-1,0,false,true);}
 static Track emptyTrack(String source,String[] keys){return new Track(source,List.of(empty(keys[0]),empty(keys[1]),empty(keys[2])),true);}
 static String key(Minecraft mc,String mapping,String fallback){
  for(KeyMapping k:mc.options.keyMappings)if(k.getName().equals(mapping))return k.isUnbound()?"未绑":k.getTranslatedKeyMessage().getString();
  return fallback;
 }
 static String[] classKeys(Minecraft mc){return new String[]{key(mc,"key.classskills.slot_1","V"),key(mc,"key.classskills.slot_2","B"),key(mc,"key.classskills.slot_3","R")};}
 private static final class Profession {
  static Field field(String name){
   try{var f=Class.forName("pvp.classskills.ClassSkillsClient",false,SkillBridge.class.getClassLoader()).getDeclaredField(name);return f.trySetAccessible()?f:null;}
   catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
  }
  static final Field CLASS=field("clientClassId"),IDS=field("clientSkillIds"),NAMES=field("clientDisplayNames"),ICONS=field("clientTextures"),STACKS=field("clientIcons"),REMAIN=field("clientCooldownRemain"),TOTAL=field("clientCooldownTotal"),SELECTING=field("selectingSlot");
  static Object get(Field f){try{return f==null?null:f.get(null);}catch(ReflectiveOperationException|RuntimeException e){return null;}}
  static boolean modal(){return get(SELECTING) instanceof Integer i && i>=0;}
  static final String[] TITLES={"战士","弓箭手","刺客","法师"};
  static Track read(Minecraft mc){
   String[] keys=classKeys(mc);String cls=get(CLASS) instanceof String s?s:"";
   if(cls.isEmpty())return emptyTrack("职业",keys);
   // Storm's native HUD carries extra charge & ultimate telemetry; leave it authoritative.
   if(cls.equals("witherstorm"))return new Track("职业专属",java.util.Arrays.stream(keys).map(k->new Slot(k,"原生",null,-1,0,false,false)).toList(),false);
   if(!(get(IDS) instanceof String[] ids)||!(get(NAMES) instanceof String[] names)||!(get(ICONS) instanceof ResourceLocation[] icons)||!(get(STACKS) instanceof ItemStack[] stacks)||!(get(REMAIN) instanceof int[] cd)||!(get(TOTAL) instanceof int[] total))
     return new Track("职业未同步",java.util.Arrays.stream(keys).map(k->new Slot(k,"等待",null,-1,0,false,false)).toList(),false);
   if(ids.length<3||names.length<3||icons.length<3||stacks.length<3||cd.length<3||total.length<3)return null;
   var out=new ArrayList<Slot>(3);
   for(int i=0;i<3;i++)out.add(ids[i]==null||ids[i].isBlank()?empty(keys[i]):new Slot(keys[i],names[i],icons[i],Math.max(0,cd[i]),Math.max(1,total[i]),cd[i]==0,true,stacks[i]==null?ItemStack.EMPTY:stacks[i]));
   return new Track("职业",List.copyOf(out),true);
  }
 }
 static boolean nativePicker(){return Profession.modal();}
 static State read(Minecraft mc){
  Transform t=TransformBridge.read(mc);Track w,p;
  if(t!=null&&t.active()){
   w=t.weapon()==null?(java.util.Set.of("eclipseking","thanos","saiyan","taotie","captainamerica").contains(t.source())?new Track(t.source(),java.util.Arrays.stream(WEAPON).map(k->new Slot(k,"原生",null,-1,0,false,false)).toList(),false):emptyTrack("变身武技",WEAPON)):t.weapon();
   p=t.profession()==null?Profession.read(mc):t.profession();
  }else{
   t=null;w=MorpherItems.isDevice(mc.player.getMainHandItem()) ? emptyTrack("武器",WEAPON) : WeaponBridge.read(mc);p=Profession.read(mc);
  }
  if(w==null) { var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(mc.player.getMainHandItem().getItem()); String ns=id==null?"":id.getNamespace(); if(java.util.Set.of("guandao","excalibur","eastaff","crescentbow","lumenstaff","starbolt","alexweapon","captainamerica","swordmagic","thegaze","arcanegrapple","banquet67","saiyan","taotie","thanos","eclipseking","skyportal","white_night","infinitygauntlet","magicbroom","geminiitems","joker","spiderman","ironman","hulk","witherstorm").contains(ns)) w=new Track(ns,java.util.Arrays.stream(WEAPON).map(k->new Slot(k,"原生",null,-1,0,false,false)).toList(),false);else w=emptyTrack("武器",WEAPON); }
  if(p==null)p=emptyTrack("职业",classKeys(mc));
  return new State(w,p,t);
 }
}