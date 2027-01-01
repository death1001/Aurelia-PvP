package pvp.eclipseking.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
import static pvp.eclipseking.HudChannel.*;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class CrownHUD {
 static final ResourceLocation ATLAS=new ResourceLocation("eclipseking","textures/gui/regalia_atlas.png");
 static final int GOLD=0xffffd894,IVORY=0xfffff4d7,MUTED=0xffcdbb9e,RED=0xffff9c81,TEAL=0xff9de0dc,INK=0xeb18151e,LINE=0xff73573c;
 static final int[] COST={1,2,2,3,4,8};
 static final String[] DIR={"南","西南","西","西北","北","东北","东","东南"};
 static final String[] PHASE={"","Ⅰ 辉日君王","Ⅱ 蚀日暴君","Ⅲ 神陨之前"};
 static final int[] CD={180,240,320,440,1200,1500};
 public static View current(){
  var mc=Minecraft.getInstance();var f=HudChannel.client();
  if(mc.player==null||mc.level==null||mc.player.isSpectator()||!mc.player.isAlive()||f==null||!f.view().dim().equals(mc.level.dimension().location().toString())||Math.abs(mc.level.getGameTime()-f.tick())>45)return null;
  if(f.view().role()==KING){KingSync s=KingSync.get(mc.player.getUUID());if(s==null||!s.session().equals(f.view().session())||!f.view().actor().equals(mc.player.getUUID()))return null;}
  return f.view();
 }
 @SubscribeEvent public static void hearts(RenderGuiOverlayEvent.Pre e){if(e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_HEALTH.id())){View v=current();if(v!=null&&v.role()==KING&&visible(Minecraft.getInstance(),e.getGuiGraphics()))e.setCanceled(true);}}
 static final ResourceLocation RETAINER_ICON=new ResourceLocation("eclipseking","textures/gui/royal_retainer_icon.png");
    static void icon(GuiGraphics g,int i,int x,int y,int size){if(i==4)g.blit(RETAINER_ICON,x,y,size,size,0f,0f,24,24,24,24);else g.blit(ATLAS,x,y,size,size,(float)(i*24),0,24,24,168,24);}
 static void txt(GuiGraphics g,String s,int x,int y,int c){g.drawString(Minecraft.getInstance().font,s,x,y,c,false);}
 static void right(GuiGraphics g,String s,int x,int y,int c){txt(g,s,x-Minecraft.getInstance().font.width(s),y,c);}
 static void center(GuiGraphics g,String s,int x,int y,int c){txt(g,s,x-Minecraft.getInstance().font.width(s)/2,y,c);}
 static void panel(GuiGraphics g,int x,int y,int w,int h){
  g.fill(x+2,y,x+w-2,y+h,INK);g.fill(x,y+2,x+2,y+h-2,INK);g.fill(x+w-2,y+2,x+w,y+h-2,INK);
  g.fill(x+2,y,x+w-2,y+1,LINE);g.fill(x+2,y+h-1,x+w-2,y+h,LINE);
  for(int a:new int[]{x+2,x+w-15})g.fill(a,y,a+13,y+1,GOLD);
 }
 static void bar(GuiGraphics g,int x,int y,int w,int h,double f,int a,int b){int n=(int)Math.round(w*Mth.clamp(f,0,1));
  g.fill(x,y,x+w,y+h,0xff48363b);if(n>0){g.fillGradient(x,y,x+n,y+h,a,b);g.fill(x+n-1,y,x+n,y+h,IVORY);}
 }
 public static int judgmentTicks(){var v=current();var mc=Minecraft.getInstance();if(v==null||v.judgmentEnd()==0||mc.level==null)return -1;long t=v.judgmentEnd()-mc.level.getGameTime();return t>=0&&t<=200?(int)t:-1;}
 public static int localJudgmentTicks(){var v=current();return v!=null&&v.role()==KING?judgmentTicks():-1;}
 public static String seconds(long ticks){return ((Math.max(0,ticks)+19)/20)+"s";}
 static boolean visible(Minecraft mc,GuiGraphics g){return !mc.options.hideGui&&!mc.options.renderDebug&&!mc.options.keyPlayerList.isDown()&&mc.screen==null&&g.guiWidth()>=150&&g.guiHeight()>=110;}
 @SubscribeEvent public static void draw(RenderGuiEvent.Post e){
  var mc=Minecraft.getInstance();View v=current();if(v==null||!visible(mc,e.getGuiGraphics()))return;
  var g=e.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();if(w<150||h<110)return;long now=mc.level.getGameTime();
  float scale=HudLayout.automatic(w,h);
  scale*=HudLayout.SCALE.get().floatValue(); scale=Math.min(scale,(w-8f)/211);int pw=204, x=(int)(HudLayout.center(w,scale)/scale)-pw/2, y=(int)(Math.min(h*.12f,26)/scale);
  int warning=judgmentTicks(),extra=warning>=0?14:0;x=Mth.clamp(x+HudLayout.X.get(),1,(int)(w/scale)-pw-1);y=Mth.clamp(y+HudLayout.Y.get(),2,Math.max(2,(int)(h/scale)-94-extra));
  // Keep corners free for the minimap and scoreboards, and leave top 22 GUI pixels for zone heading.
  var p=g.pose();p.pushPose();p.scale(scale,scale,1);panel(g,x,y,pw,55+extra);
  String name=PHASE[Mth.clamp(v.phase(),1,3)];txt(g,name,x+7,y+5,GOLD);
  String side=v.role()==KING?"王座":"讨伐";right(g,side+(v.remaining()>=0?" · 余 "+v.remaining():v.remaining()==-1?" · 试炼":" · 余 —"),x+pw-7,y+5,MUTED);
  int hp=(int)Math.ceil(v.hp());bar(g,x+7,y+18,pw-14,7,v.hp()/Math.max(1,v.max()),0xffe7b76c,0xffb87546);
  for(int n=1;n<5;n++)g.fill(x+7+(pw-14)*n/5,y+22,x+8+(pw-14)*n/5,y+25,0xff5d493a);
  txt(g,"生命 "+hp+"/"+v.max(),x+7,y+28,IVORY);
  right(g,v.exposed()?"核心暴露":v.phase()==3?"核心半开":"核心闭合",x+pw-7,y+28,v.exposed()?RED:MUTED);
  if(warning>=0){txt(g,"王权裁决",x+7,y+40,GOLD);right(g,seconds(warning),x+pw-7,y+40,RED);bar(g,x+7,y+49,pw-14,3,warning/200.0,0xffe4bd69,0xffa85c31); }
  for(int i=0;i<8;i++){int ix=x+pw/2-32+i*8;if(i<v.sun())icon(g,6,ix,y+40+extra,9);else{g.fill(ix+2,y+44+extra,ix+7,y+45+extra,LINE);}}
  String notice=null;int tint=GOLD;
  if(v.impact()>now){notice=(v.role()==KING?"终焉落点":v.danger()?"危险 · 撤出终焉范围":"终焉 · 范围外")+"   "+seconds(v.impact()-now);tint=v.danger()?RED:TEAL;}
  else if(v.domainEnd()>now){notice="王的领域 · "+seconds(v.domainEnd()-now)+(mc.level.dimensionType().hasSkyLight()?"":" · 无天空");}
  else if(v.role()==KING&&v.ultReady()){notice="终焉就绪   ["+HalberdKeys.label(5)+"]";}
  if(notice!=null){panel(g,x+22,y+55+extra,pw-44,14);center(g,notice,x+pw/2,y+58+extra,tint);}
  if(v.role()==HUNTER){
    int dy=y+extra+(notice==null?56:70);panel(g,x+6,dy,pw-12,14);
    txt(g,"王 "+(v.bossBearing()<0?"同位":DIR[v.bossBearing()]),x+11,dy+3,GOLD);
    StringBuilder allies=new StringBuilder();for(int i=0;i<8;i++)if((v.allies()&(1<<i))!=0){if(allies.length()>0)allies.append('·');allies.append(DIR[i]);}
    right(g,"友 "+(allies.length()==0?"—":allies),x+pw-11,dy+3,TEAL);
  }
  p.popPose();
  KingQuickCard.draw(g,v);
 }

 // Replace the two existing Forge overlays only for the local king.
 @SubscribeEvent public static void slots(RenderGuiOverlayEvent.Pre e){
  var id=e.getOverlay().id();
  boolean weapon=id.getNamespace().equals("alexweapon")&&id.getPath().equals("alexweapon_skills");
  if(!weapon&&!(id.getNamespace().equals("classskills")&&id.getPath().equals("class_skill_slots")))return;
  var mc=Minecraft.getInstance();var v=current();
  if(v==null||v.role()!=KING)return;
  e.setCanceled(true);
  var g=e.getGuiGraphics();
  if(!visible(mc,g))return;
  int w=g.guiWidth(),h=g.guiHeight(),stride=weapon?30:28,size=weapon?26:24;
  int x=weapon?w-98:w/2+98+pvp.classskills.ClassSkillsConfig.HUD_OFFSET_X.get();
  int y=weapon?h-94:h-28+pvp.classskills.ClassSkillsConfig.HUD_OFFSET_Y.get();
  if(!weapon&&x+80>w-2&&w<360){x=w-96;y=h-59;}
  x=Mth.clamp(x,1,w-2*stride-size-1);
  y=Mth.clamp(y,1,h-size-1);
  long now=mc.level.getGameTime();
  for(int i:weapon?HalberdKeys.WEAPON:HalberdKeys.PROFESSION){
   long left=Math.max(0,v.clocks().at(i)-now);
   boolean lock=i==5&&v.phase()<2,low=v.sun()<COST[i];
   boolean blocked=(v.blockedMask()&(1<<i))!=0,recast=(v.recastMask()&(1<<i))!=0;
   // Color AND short label distinguish readiness, including during the server-authoritative action lock.
   var binding=HalberdKeys.slot(i);
   boolean unbound=binding!=null&&binding.isUnbound();
   int status=recast?GOLD:lock||blocked||unbound?MUTED:left>0?IVORY:low?RED:TEAL;
   panel(g,x,y,size,size);icon(g,i,x+2,y+1,size-4);
   if(!recast&&(lock||low||blocked||unbound||left>0))g.fill(x+1,y+1,x+size-1,y+size-1,0x90130d18);
   if(left>0&&!recast){
    int fill=Mth.clamp((int)Math.ceil((size-2)*left/(CD[i]*((v.fastCdMask()&(1<<i))!=0?.8:1))),1,size-2);
    g.fill(x+1,y+size-1-fill,x+size-1,y+size-1,0xbd15101a);
   }
   // Small status band on top, bottom remains the actual configured key label.
   String caption=recast?KingQuickCard.local("recast"):unbound?"—":left>0?seconds(left):lock?"Ⅱ":low?KingQuickCard.local("low"):blocked?KingQuickCard.local("blocked"):KingQuickCard.local("ready");
   caption=mc.font.plainSubstrByWidth(caption,size-2);
   g.fill(x+1,y+1,x+size-1,y+10,0xd818151e);
   center(g,caption,x+size/2,y+1,status);
   g.fill(x+1,y+size-2,x+size-1,y+size-1,status);
   String key=mc.font.plainSubstrByWidth(HalberdKeys.label(i),size-3);
   g.fill(x+size-3-mc.font.width(key),y+size-10,x+size-1,y+size-1,0xe312101b);
   right(g,key,x+size-2,y+size-9,status);
   x+=stride;
  }
 }
}
