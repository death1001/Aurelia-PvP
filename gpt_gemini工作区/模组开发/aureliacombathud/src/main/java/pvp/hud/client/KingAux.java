package pvp.hud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraft.util.Mth;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.Locale;

/** Only when the replacement's King/HP and sun are both verified: keep every non-duplicate local King
 * top signal and the exact original F8 card; never affect hunter-side telemetry. */
public final class KingAux {
 private static final String[] PHASE={"","Ⅰ 辉日君王","Ⅱ 蚀日暴君","Ⅲ 神陨之前"};
 private static final int GOLD=0xFFFFD894, IVORY=0xFFFFF4D7, MUTED=0xFFCDC0A0, RED=0xFFFF9C81, TEAL=0xFF9DE0DC, INK=0xEB18151E, LINE=0xFF73573C;
 private record Refs(Method automatic,Method center,Method quickCard,Field scale,Field x,Field y){}
 private static Refs cached;
 private static boolean attempted; static int renders;
 private static Refs bind(Object v){
  if(attempted)return cached;attempted=true;
  try{var layout=Class.forName("pvp.eclipseking.HudLayout");var card=Class.forName("pvp.eclipseking.client.KingQuickCard");var draw=card.getDeclaredMethod("draw",GuiGraphics.class,v.getClass());if(!draw.trySetAccessible())return null;
    return cached=new Refs(layout.getMethod("automatic",int.class,int.class),layout.getMethod("center",int.class,float.class),draw,layout.getField("SCALE"),layout.getField("X"),layout.getField("Y"));}
  catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
 }
 private static int iv(Object v,String n){return ResourceBridge.intVal(ResourceBridge.call(v,n));}
 private static long lv(Object v,String n){var o=ResourceBridge.call(v,n);return o instanceof Number num?num.longValue():-1;}
 private static Boolean bv(Object v,String n){var o=ResourceBridge.call(v,n);return o instanceof Boolean b?b:null;}
 private static Number config(Field f)throws IllegalAccessException{Object o=f.get(null);return o instanceof ForgeConfigSpec.ConfigValue<?> c && c.get() instanceof Number n?n:null;}
 private static void panel(GuiGraphics g,int x,int y,int w,int h){g.fill(x+2,y,x+w-2,y+h,INK);g.fill(x,y+2,x+2,y+h-2,INK);g.fill(x+w-2,y+2,x+w,y+h-2,INK);g.fill(x+2,y,x+w-2,y+1,LINE);g.fill(x+2,y+h-1,x+w-2,y+h,LINE);g.fill(x+2,y,x+15,y+1,GOLD);g.fill(x+w-15,y,x+w-2,y+1,GOLD);}
 private static void right(GuiGraphics g,Font f,String s,int x,int y,int c){g.drawString(f,s,x-f.width(s),y,c,false);}
 private static String seconds(long t){return String.format(Locale.ROOT,"%.1fs",Math.max(0,t)/20f);}
 public static boolean draw(GuiGraphics g){
  Minecraft mc=Minecraft.getInstance();if(!BattlePanel.kingSlots())return false;
  var ss=BattlePanel.skills(mc);var ch=ResourceBridge.read(mc,ss);var v=ResourceBridge.kingView();
  if(ch==null||!"eclipseking".equals(ch.source())||v==null||iv(v,"role")!=1)return false;
  var r=bind(v);if(r==null)return false;
  int phase=iv(v,"phase"),guard=iv(v,"guard"),limit=iv(v,"limit"),remaining=iv(v,"remaining");long impact=lv(v,"impact"),domain=lv(v,"domainEnd");
  Boolean down=bv(v,"down"),exposed=bv(v,"exposed"),ult=bv(v,"ultReady"),danger=bv(v,"danger");
  if(phase<=0||phase>3||guard<0||limit<=0||remaining<-2||impact<0||domain<0||down==null||exposed==null||ult==null||danger==null)return false;
  int w=g.guiWidth(),h=g.guiHeight();float scale;int x,y,pw=204;
  try{Number sc=config(r.scale),nx=config(r.x),ny=config(r.y);if(sc==null||nx==null||ny==null)return false;
   scale=((Number)r.automatic.invoke(null,w,h)).floatValue()*sc.floatValue();scale=Math.min(scale,(w-8f)/211f);if(scale<=0)return false;
   x=(int)(((Number)r.center.invoke(null,w,scale)).floatValue()/scale)-pw/2;
   y=(int)(Math.min(h*.12f,26)/scale);
   x=Mth.clamp(x+nx.intValue(),1,(int)(w/scale)-pw-1);
   y=Mth.clamp(y+ny.intValue(),2,Math.max(2,(int)(h/scale)-94));
   // Keep the exact original quick-card, bindings and show/hide behavior (F8).
   r.quickCard.invoke(null,g,v);
  }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
  long now=mc.level.getGameTime();Font f=mc.font;
  String notice=null;int tint=GOLD;
  if(impact>now){notice="终焉落点   "+seconds(impact-now);tint=danger?RED:TEAL;}
  else if(domain>now)notice="王的领域 · "+seconds(domain-now)+(mc.level.dimensionType().hasSkyLight()?"":" · 无天空");
  else if(ult){notice="终焉就绪   ["+ss.profession().slots().get(2).key()+"]";}
  g.pose().pushPose();
  try{
   g.pose().scale(scale,scale,1);panel(g,x,y,pw,31);
   g.drawString(f,PHASE[phase],x+7,y+5,GOLD,false);
   right(g,f,"王座"+(remaining>=0?" · 余 "+remaining:remaining==-1?" · 试炼":" · 余 —"),x+pw-7,y+5,MUTED);
   g.drawString(f,down?"失衡 · 进攻":exposed?"核心暴露":phase==3?"核心半开":"核心闭合",x+7,y+19,exposed?RED:MUTED,false);
   g.drawString(f,"韧",x+80,y+19,MUTED,false);g.fill(x+92,y+22,x+150,y+25,0xFF39363D);
   int bar=Mth.clamp(Math.round(58*guard/(float)limit),0,58);if(bar>0){g.fill(x+92,y+22,x+92+bar,y+25,0xFF488E92);g.fill(x+92,y+22,x+92+bar,y+23,TEAL);}
   right(g,f,guard+"/"+limit,x+pw-7,y+19,TEAL);
   if(notice!=null){panel(g,x+22,y+31,pw-44,14);g.drawCenteredString(f,notice,x+pw/2,y+34,tint);}
  }finally{g.pose().popPose();}
  renders++;return true;
 }
}