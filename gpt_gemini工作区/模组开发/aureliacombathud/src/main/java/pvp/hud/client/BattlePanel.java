package pvp.hud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.config.ClientConfig;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import pvp.hud.CombatHud;
import java.util.Locale;
import java.util.List;

@Mod.EventBusSubscriber(modid=CombatHud.ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class BattlePanel {
 private static final ResourceLocation STAMINA=new ResourceLocation("epicfight","stamina_bar"), CLASS=new ResourceLocation("classskills","class_skill_slots");
 static final int WIDTH=168,HEIGHT=89,STATUS_H=53,JUDGMENT_H=14;
 private static final int[] ICON={0xFFF98383,0xFFF6D785,0xFF9ED69B}, BASE={0xFFB3363E,0xFFB98E3E,0xFF458B5A}, HIGH={0xFFEE7076,0xFFFFCE68,0xFF80BE77}, SHADE={0xFF6F212C,0xFF756032,0xFF285739};
 private static final String[] NAMES={"生命","耐力","饱食"};
 private static final float[] ratio={1,1,1},trail={1,1,1};
 private static long lastNanos;private static LocalPlayer previous;private static String previousTransform="";
 static int shootingFrames,cancelShooting,cancelDodge; public static boolean replaceDodgeReadout(){var m=Minecraft.getInstance();if(showing(m)&&skills(m).transform()==null&&ShootingCard.read(m)!=null){cancelDodge++;return true;}return false;} static int rendered,cancelHealth,cancelFood,cancelStamina,cancelArmor,cancelClass,cancelWeapon,cancelInnate,relocatedInnate;
 record Stats(float hp,float maxHp,float stamina,float maxStamina,int food,float absorption,boolean boss) {
   boolean valid(){return Float.isFinite(hp)&&Float.isFinite(maxHp)&&Float.isFinite(stamina)&&Float.isFinite(maxStamina)&&Float.isFinite(absorption)&&maxHp>0&&maxStamina>0;}
 }
 /** Screen physical coordinates, converted to GUI space only at render. Scale follows the native GUI multiplier on normal windows. On genuinely cramped framebuffers only this HUD scales down. */
 record Layout(float x,float y,float scale,int px,int py,int pixelW,int pixelH){}
 static Layout layout(int framebufferW,int framebufferH,double guiScale){
  var r=PanelGeometry.panel(framebufferW,framebufferH,guiScale,WIDTH,HEIGHT);return r==null?null:new Layout((float)(r.x()/guiScale),(float)(r.y()/guiScale),(float)(r.scale()/guiScale),r.x(),r.y(),r.w(),r.h());
 }
 static Layout layout(Minecraft mc){var w=mc.getWindow();if(TransformBridge.kingJudgmentTicks()<0)return layout(w.getWidth(),w.getHeight(),w.getGuiScale());double scale=w.getGuiScale();var r=PanelGeometry.panel(w.getWidth(),w.getHeight(),scale,WIDTH,HEIGHT+JUDGMENT_H);return r==null?null:new Layout((float)(r.x()/scale),(float)(r.y()/scale),(float)(r.scale()/scale),r.x(),r.y(),r.w(),r.h());}
 private static SkillBridge.State frameState;private static long frameTicks=-1;private static Object framePlayer;
 static SkillBridge.State skills(Minecraft mc){
   long tick=mc.level==null?-1:mc.level.getGameTime();
   if(frameState==null||frameTicks!=tick||framePlayer!=mc.player){frameTicks=tick;framePlayer=mc.player;frameState=SkillBridge.read(mc);}
   return frameState;
 }
 static Stats stats(Minecraft mc){
   var p=mc.player;if(p==null||mc.gameMode==null||mc.getConnection()==null||mc.getCameraEntity()!=p||p.isCreative()||p.isSpectator()||!p.isAlive()||p.isPassenger()||!mc.gameMode.canHurtPlayer()||
      mc.options.hideGui||mc.options.renderDebug||mc.options.keyPlayerList.isDown()||SkillBridge.nativePicker())return null;
   var es=ClientEngine.getInstance();LocalPlayerPatch e=es==null?null:es.getPlayerPatch();
   if(e==null||e.getOriginal()!=p)return null;
   SkillBridge.State ss=skills(mc);SkillBridge.Transform t=ss.transform(); if(t!=null&&"spiderman".equals(t.source()))return null; if(!ss.weapon().replaceable()||!ss.profession().replaceable())return null;
   boolean king=t!=null&&t.active()&&"eclipseking".equals(t.source());
   if(mc.screen!=null&&!king)return null; // Crown retains compact real vitals behind menus, never vanilla 700HP heart stacks.
   if(!king&&!e.isEpicFightMode()&&!(t==null&&ShootingCard.read(mc)!=null))return null;
   if(java.util.Set.of("guandao","starbolt","eclipseking").contains(ss.weapon().source())&&ResourceBridge.read(mc,ss)==null)return null;
   boolean boss=t!=null&&t.active()&&t.authoritativeHealth();
   // King reads the same synchronized player Health/MAX_HEALTH as the ordinary combat panel.
   boolean otherPool=boss&&!king;
   if(otherPool&&(t.health()==null||t.maxHealth()==null))return null;
   float hp=otherPool?t.health():p.getHealth(),max=otherPool?t.maxHealth():p.getMaxHealth();
   var s=new Stats(hp,max,e.getStamina(),e.getMaxStamina(),p.getFoodData().getFoodLevel(),otherPool?0:p.getAbsorptionAmount(),boss);
   return s.valid()?s:null;
 }
 static boolean showing(Minecraft mc){return layout(mc)!=null&&stats(mc)!=null;}
 public static boolean kingSlots(){Minecraft mc=Minecraft.getInstance();if(!showing(mc))return false;var st=skills(mc);return st.transform()!=null&&st.transform().active()&&"eclipseking".equals(st.transform().source())&&st.weapon().replaceable()&&st.profession().replaceable();}
 @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){ShootingCard.reset();lastNanos=0;previous=null;frameState=null;framePlayer=null;frameTicks=-1;}
 @SubscribeEvent(priority=EventPriority.HIGHEST)
 public static void skip(RenderGuiOverlayEvent.Pre e){
    var mc=Minecraft.getInstance();if(!showing(mc))return;
    var id=e.getOverlay().id();var s=skills(mc);boolean cancel=false;
    if(s.transform()==null&&ShootingCard.read(mc)!=null&&ShootingCard.nativeOverlay(e.getOverlay().overlay())){cancelShooting++;cancel=true;} else if(id.toString().equals("epicfight:weapon_innate") && ResourceBridge.read(mc,s)!=null){cancelInnate++;cancel=true;}
    else if(id.equals(STAMINA)){cancelStamina++;cancel=true;}
    else if(id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id())){cancelHealth++;cancel=true;}
    else if(id.equals(VanillaGuiOverlay.FOOD_LEVEL.id())){cancelFood++;cancel=true;}
    else if(id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())){cancelArmor++;cancel=true;}
    else if(id.equals(CLASS)&&s.profession().replaceable()){cancelClass++;cancel=true;}
    else if(s.weapon().replaceable()&&id.equals(WeaponBridge.overlay(s.weapon()))){cancelWeapon++;cancel=true;}
    else if(s.transform()!=null&&s.weapon().replaceable()&&id.equals(TransformBridge.overlay(s.transform()))){cancelWeapon++;cancel=true;}
    if(kingSlots()&&(id.equals(CLASS)||"alexweapon:alexweapon_skills".equals(id.toString())))cancel=true;
    if(cancel)e.setCanceled(true);
 }
 /** Keep Epic Fight innate/passive widgets unless an authoritative dedicated charge badge replaces the innate overlay; move normal bottom-right anchors just above the unified panel
  *  without changing ClientConfig. Use the exact registered callback with try/finally instead of mismatched pose push/pop. */
 @SubscribeEvent(priority=EventPriority.LOWEST)
 public static void relocate(RenderGuiOverlayEvent.Pre e){
  if(e.isCanceled())return;Minecraft mc=Minecraft.getInstance();if(mc.screen!=null||!showing(mc)||!(mc.gui instanceof ForgeGui gui))return;
  String id=e.getOverlay().id().toString();Layout l=layout(mc);float shift,shiftX=0;ResourceBridge.Charge resource=ResourceBridge.read(mc,skills(mc));
  int sw=e.getWindow().getGuiScaledWidth(),sh=e.getWindow().getGuiScaledHeight();
  if(id.equals("epicfight:weapon_innate")){
   var pos=ClientConfig.getWeaponInnatePosition(sw,sh);
   if(resource!=null)return; // the HIGHEST handler replaces this exact overlay
   if(pos==null||pos.x<l.x-40||pos.y+48<l.y)return;shift=l.y-pos.y-39*l.scale;
  }else if(id.equals("epicfight:skills")){
   if(!"RIGHT".equals(ClientConfig.passiveBaseX.name())||!"BOTTOM".equals(ClientConfig.passiveBaseY.name()))return;
   shift=l.y-(sh-ClientConfig.passiveY)-34-(resource==null?0:36*l.scale);
  }else{return;}
  if(shift>=0&&shiftX==0)return;
  e.setCanceled(true);GuiGraphics g=e.getGuiGraphics();g.pose().pushPose();
  try{g.pose().translate(shiftX,Math.min(0,shift),0);e.getOverlay().overlay().render(gui,g,e.getPartialTick(),sw,sh);if(id.equals("epicfight:weapon_innate"))relocatedInnate++;}
  finally{g.pose().popPose();}
 }
 private static float smooth(float a,float b,float dt,float speed){return b+(a-b)*(float)Math.exp(-speed*dt);}
 static String number(float n){float f=Math.max(0,n);int r=Math.round(f);return Math.abs(f-r)<.05?Integer.toString(r):String.format(Locale.ROOT,"%.1f",f);}
 static void frame(GuiGraphics g,int x,int y,int w,int h,int border,int cap){
  g.fill(x+1,y+1,x+w+1,y+h+1,0x75000000);g.fill(x,y+1,x+w,y+h-1,0xEF171B20);g.fill(x+1,y,x+w-1,y+h,0xEF171B20);
  g.fill(x+1,y,x+w-1,y+1,border);g.fill(x,y+1,x+1,y+h-1,border);g.fill(x+w-1,y+1,x+w,y+h-1,border);g.fill(x+1,y+h-1,x+w-1,y+h,border);
  g.fill(x+1,y,x+10,y+1,cap);g.fill(x+w-10,y,x+w-1,y+1,cap);
 }
 static void render(ForgeGui gui,GuiGraphics g,float pt,int w,int h){
  var mc=Minecraft.getInstance();Layout l=layout(mc);Stats val=stats(mc);if(l==null||val==null){lastNanos=0;return;}
  var state=skills(mc);String transformed=state.transform()==null?"":state.transform().source();
  long now=System.nanoTime();float dt=lastNanos==0?0:Math.min(.05f,(now-lastNanos)/1e9f);boolean fresh=lastNanos==0||previous!=mc.player||!transformed.equals(previousTransform)||now-lastNanos>400_000_000L;
  lastNanos=now;previous=mc.player;previousTransform=transformed;
  g.pose().pushPose();
  try{
   g.pose().translate(l.x,l.y,0);g.pose().scale(l.scale,l.scale,1);
   if(mc.screen==null){
    var card=state.transform()==null?ShootingCard.read(mc):null; if(card!=null){ShootingCard.draw(g,mc,card,0,0);shootingFrames++;} else group(g,mc,state.weapon(),0,0,0xFFAF8D52,0xFF392D1C,pt);
    group(g,mc,state.profession(),85,0,0xFF9985C7,0xFF282239,pt);
    var resource=ResourceBridge.read(mc,state);if(resource!=null)badge(g,mc.font,resource,WIDTH-32,-38);
   }
   int y=HEIGHT-STATUS_H;int warning=TransformBridge.kingJudgmentTicks(),warningExtra=warning>=0?JUDGMENT_H:0;frame(g,0,y,WIDTH,STATUS_H+warningExtra,0xFF525456,0xFFD4BD82);
   float absorb=Math.max(0,val.absorption);float combined=val.maxHp+absorb;
   float[] current={val.hp,val.stamina,val.food},max={combined,val.maxStamina,20};
   Font f=mc.font;
   for(int i=0;i<3;i++){
    float target=Mth.clamp(current[i]/max[i],0f,1f);ratio[i]=fresh||i==0&&absorb>0?target:smooth(ratio[i],target,dt,14);trail[i]=fresh?target:Math.max(ratio[i],smooth(trail[i],target,dt,3.6f));
    int top=y+4+i*16+(i>0?warningExtra:0);icon(g,5,top+1,i);
    String value=(i==0&&val.boss?Integer.toString(PanelGeometry.kingHpDisplay(val.hp)):number(current[i]))+" / "+number(i==0?val.maxHp:max[i]);
    String bonus=i==0&&absorb>0?" +"+number(absorb):"";
    int vx=WIDTH-5-f.width(value)-f.width(bonus);
    String label=i==0&&val.boss?"君王生命":NAMES[i];
    if(vx>20+f.width(label))g.drawString(f,label,19,top,0xFFE9E4D9,false);
    if(vx<16){g.pose().pushPose();g.pose().translate(WIDTH-5,top,0);float factor=Math.min(1,(WIDTH-23f)/(f.width(value)+f.width(bonus)));g.pose().scale(factor,factor,1);g.drawString(f,value,-f.width(value)-f.width(bonus),0,0xFFF4F0E4,false);g.drawString(f,bonus,-f.width(bonus),0,0xFFF5CF6F,false);g.pose().popPose();}
    else {g.drawString(f,value,vx,top,0xFFF4F0E4,false);if(!bonus.isEmpty())g.drawString(f,bonus,vx+f.width(value),top,0xFFF5CF6F,false);}
    int bx=18,by=top+10,bw=WIDTH-23,full=bw-2;
    g.fill(bx,by,bx+bw,by+5,0xFF0B1014);g.fill(bx+1,by+1,bx+bw-1,by+4,0xFF343940);
    int tr=Mth.clamp(Math.round(full*trail[i]),0,full),live=Mth.clamp(Math.round(full*ratio[i]),0,full);if(i==0&&absorb>0)live=PanelGeometry.health(val.hp,val.maxHp,absorb,full).red();
    if(tr>0&&!(i==0&&absorb>0))g.fill(bx+1,by+1,bx+1+tr,by+4,SHADE[i]);
    if(live>0){g.fill(bx+1,by+1,bx+1+live,by+4,BASE[i]);g.fill(bx+1,by+1,bx+1+live,by+2,HIGH[i]);}
    if(i==0&&absorb>0){
     int extra=PanelGeometry.health(val.hp,val.maxHp,absorb,full).absorption(); extra=Math.min(full-live,extra);if(extra>0){g.fill(bx+1+live,by+1,bx+1+live+extra,by+4,0xFFCC9B40);g.fill(bx+1+live,by+1,bx+1+live+extra,by+2,0xFFFFE294);}
    }
   }
   if(warning>=0){int top=y+20;g.drawString(f,"王权裁决",19,top,0xFFF5CF6F,false);String sec=((warning+19)/20)+"s";g.drawString(f,sec,WIDTH-5-f.width(sec),top,0xFFFF9C81,false);int bx=18,by=top+9,bw=WIDTH-23;g.fill(bx,by,bx+bw,by+4,0xFF0B1014);int fill=Mth.clamp(Math.round((bw-2)*warning/200f),0,bw-2);if(fill>0){g.fill(bx+1,by+1,bx+1+fill,by+3,0xFFB98E3E);g.fill(bx+1,by+1,bx+1+fill,by+2,0xFFFFCE68);}}
  }finally{g.pose().popPose();}
  rendered++;
 }
 private static String clip(Font f,String s,int width){if(s==null)return "";return f.width(s)<=width?s:f.plainSubstrByWidth(s,Math.max(0,width-4))+".";}
 private static void group(GuiGraphics g,Minecraft mc,SkillBridge.Track tr,int x,int y,int accent,int tone,float pt){
  frame(g,x,y,83,34,accent,accent);Font f=mc.font;
  List<SkillBridge.Slot> slots=tr.slots();
  for(int i=0;i<3;i++){
   int a=x+3+i*26,b=y+3;SkillBridge.Slot s=i<slots.size()?slots.get(i):SkillBridge.empty("");
   boolean filled=s.label()!=null&&!s.label().isBlank();g.fill(a,b,a+24,b+28,filled?tone:0xFF1A1D23);int edge=filled?accent:0xFF50545C;
   g.fill(a,b,a+24,b+1,edge);g.fill(a,b+27,a+24,b+28,edge);g.fill(a,b+1,a+1,b+27,edge);g.fill(a+23,b+1,a+24,b+27,edge);
   if(tr.replaceable()&&filled){
    if(s.icon()!=null){var atlas=s.atlas();if(atlas==null)g.blit(s.icon(),a+4,b+2,0,0,16,16,16,16);
      else g.blit(s.icon(),a+4,b+2,16,16,atlas.u(),atlas.v(),atlas.uw(),atlas.vh(),atlas.tw(),atlas.th());}
    else if(s.stack()!=null&&!s.stack().isEmpty())g.renderFakeItem(s.stack(),a+4,b+2);
    if(s.known()&&s.cooldownTicks()>0){float r=Mth.clamp((s.cooldownTicks()-pt)/Math.max(1,s.durationTicks()),0,1);int cov=Math.max(1,(int)Math.ceil(17*r));g.fill(a+1,b+19-cov,a+23,b+19,0xC7000000);}
    else if(!s.known()||!s.ready())g.fill(a+1,b+1,a+23,b+19,0xA00A0A12);
   }
   String key=clip(f,s.key(),27);g.fill(a+1,b+19,a+23,b+27,0xDE11141A);g.pose().pushPose();g.pose().translate(a+12,b+20,0);g.pose().scale(.82f,.82f,1);g.drawCenteredString(f,key,0,0,filled?0xFFEDE8DD:0xFF999FA6);g.pose().popPose();
  }
 }
 /** Original Epic Fight innate visual vocabulary: a 32-unit textured icon, circular progress and white point count.
     Conditional replacement of the innate overlay only; no write to WeaponInnateSkill, SkillContainer or actual resources. */
 private static void badge(GuiGraphics g,Font font,ResourceBridge.Charge r,int x,int y){
  float fraction=(r.current()+r.progress())/(float)r.max();fraction=Mth.clamp(fraction,0,1);
  int ink=0xB5162228,ring= r.overdrive()||"eclipseking".equals(r.source())?0xFFDDB76B:0xFF63D6D0;
  for(int py=0;py<32;py++){float dy=py-15.5f;int outer=(int)Math.floor(Math.sqrt(Math.max(0,15.5f*15.5f-dy*dy)));if(outer>0)g.fill(x+15-outer,y+py,x+16+outer,y+py+1,0xC04C5A5D);if(Math.abs(dy)<12.5f){int inner=(int)Math.floor(Math.sqrt(12.5f*12.5f-dy*dy));g.fill(x+15-inner,y+py,x+16+inner,y+py+1,ink);}}
  for(int i=0;i<48;i++){if(i/48f>=fraction)break;double angle=i*Math.PI*2/48;int px=x+15+(int)Math.round(Math.sin(angle)*14),py=y+15-(int)Math.round(Math.cos(angle)*14);g.fill(px,py,px+2,py+2,ring);}
  SkillBridge.Atlas a=r.atlas();
  if(a==null)g.blit(r.icon(),x+6,y+5,0,0,20,20,20,20);
  else g.blit(r.icon(),x+6,y+5,20,20,a.u(),a.v(),a.uw(),a.vh(),a.tw(),a.th());
  String number=r.current()+"/"+r.max();int tw=font.width(number);g.fill(x+16-tw/2-2,y+23,x+16+(tw+1)/2+2,y+32,0xC011171B);
  g.drawCenteredString(font,number,x+16,y+24,0xFFF6F5E9);
 }
 private static void icon(GuiGraphics g,int x,int y,int i){
   String[] pixels=switch(i){case 0->new String[]{"0110110","1111111","1111111","0111110","0011100","0001000"};case 1->new String[]{"0001100","0011000","0111110","0001100","0011000","0100000"};default->new String[]{"0001110","0011111","0011110","0011000","0101000","1100000"};};
   for(int row=0;row<pixels.length;row++)for(int col=0;col<7;col++)if(pixels[row].charAt(col)=='1')g.fill(x+col,y+row,x+col+1,y+row+1,ICON[i]);
 }
 @Mod.EventBusSubscriber(modid=CombatHud.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
 public static final class Registration{
   @SubscribeEvent public static void register(RegisterGuiOverlaysEvent e){e.registerAboveAll("battle_panel",BattlePanel::render);}
 }
}
