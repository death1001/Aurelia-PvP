package pvp.academy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.commands.Commands;
import pvp.academy.AcademyNet.View;
import pvp.academy.Coursebook;
import java.util.List;

@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT)
public final class AcademyGuide {
 static final int GOLD=0xFFE9C47B, WHITE=0xFFFAF4E5, TEAL=0xFF8EDCC9, DIM=0xFFBACBC9, INK=0xED16272D, EDGE=0xFF52645F, PASS=0xFF8FDFB0;
 static boolean compact, invited, priorPassed; static int previousHall=-1,last=-1,promptTicks; static String feedback="";
 private AcademyGuide(){}
 static String ell(Font f,String s,int width){return f.width(s)<=width?s:f.plainSubstrByWidth(s,Math.max(0,width-f.width("…")))+"…";}
 static void line(GuiGraphics g,Font f,String s,int x,int y,int w,int color){g.drawString(f,ell(f,s,w),x,y,color,false);}
 static List<FormattedCharSequence> wrap(Font f,String s,int w){return f.split(Component.literal(s),w);}
 static void panel(GuiGraphics g,int x,int y,int w,int h){
  g.fill(x,y,x+w,y+h,INK);g.fill(x,y,x+w,y+1,EDGE);g.fill(x,y+1,x+2,y+h,GOLD);g.fill(x+w-12,y,x+w,y+1,GOLD);
 }
 static void tracks(GuiGraphics g,View v,int selected,int x,int y,int w){int gap=2;
  for(int i=0;i<6;i++){int a=x+i*(w+gap)/6,b=x+(i+1)*(w+gap)/6-gap;
   int c=GuideText.done(v,i)?PASS:GuideText.skipped(v,i)?GOLD:i==selected?TEAL:EDGE;
   g.fill(a,y,b,y+2,c);if(GuideText.skipped(v,i))g.fill((a+b)/2-1,y,(a+b)/2+1,y+2,INK);}
 }
 static boolean inside(Minecraft mc,View v){return GuideText.member(v)&&mc.level!=null&&"aurelia:training_ground".equals(mc.level.dimension().location().toString());}
 @SubscribeEvent public static void commands(RegisterClientCommandsEvent e){
   e.getDispatcher().register(Commands.literal("academyguide").executes(ctx->{Minecraft mc=Minecraft.getInstance();
    mc.tell(()->{if(mc.player!=null&&(mc.screen==null||mc.screen instanceof ChatScreen))mc.setScreen(new GuideScreen());});return 1;}));
 }
 @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){invited=false;previousHall=-1;last=-1;promptTicks=0;feedback=""; compact=false;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
   if(e.phase!=TickEvent.Phase.END)return;
   var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;View v=AcademyClient.view();
   if(!inside(mc,v)){last=-1;previousHall=-1;promptTicks=0;}
   else {int h=Coursebook.index(v.hall());
    if(h<0&&previousHall>=0){last=previousHall;feedback=priorPassed?"回廊 · 已有通过记录：":GuideText.done(v,last)?"已记录实操 · "+Coursebook.HALLS.get(last).title():GuideText.skipped(v,last)?"已记为跳过 · "+Coursebook.HALLS.get(last).title():"已回到中庭";promptTicks=85;}
    if(h>=0)priorPassed=GuideText.done(v,h);previousHall=h;if(promptTicks>0&&!mc.isPaused())promptTicks--;
   }
   // A quiet, clickable invitation once per connection near the lobby, never a forced screen.
   if(!invited&&mc.screen==null&&mc.level.dimension().equals(Level.OVERWORLD)&&mc.player.distanceToSqr(13680.5,75,-2335.5)<24*24){
     invited=true;mc.player.sendSystemMessage(Component.literal("白石学院  ›  [打开新手手册]  自愿入院，旧演武场照常开放。").withStyle(s->s.withColor(0xE9C47B).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/academyguide"))));
   }
 }
 @SubscribeEvent public static void draw(RenderGuiEvent.Post e){
   Minecraft mc=Minecraft.getInstance();var v=AcademyClient.view();
   if(mc.player==null||!inside(mc,v)||mc.screen!=null||mc.isPaused()||mc.options.hideGui||mc.options.renderDebug||mc.options.keyPlayerList.isDown())return;
   GuiGraphics g=e.getGuiGraphics();Font f=mc.font;int sw=g.guiWidth(), sh=g.guiHeight(),w=Math.min(206,Math.max(150,sw/3+30)),x=7,y=8;
   // Keep the learning card away from the crosshair, minimap and action bar.
   boolean small=compact||sw<365||sh<210; int hall=Coursebook.index(v.hall()), selected=hall>=0?hall:GuideText.next(v,last);
   GuideText.Cue cue=GuideText.cue(v.expected());
   var goal=GuideText.goal(v,last);String nav=goal==null?"":GuideText.bearing(mc.player.getX(),mc.player.getZ(),mc.player.getYRot(),goal);
   String book="/academyguide";
   String title=hall>=0?Coursebook.HALLS.get(hall).title()+"  "+(v.step()+1)+"/"+Coursebook.HALLS.get(hall).tasks().size():selected<0?"课程结算":"中庭导览";
   String action=hall>=0?cue.heading():promptTicks>0?feedback:selected<0?"课程已浏览 · 可回访补课":"下一站 · "+Coursebook.HALLS.get(selected).title();
   var detail=hall>=0?wrap(f,cue.detail(),w-16):java.util.List.<FormattedCharSequence>of();
   int n=small?0:Math.min(2,detail.size());
   int h=(small?51:54)+n*10+(!small&&!nav.isEmpty()?12:0);
   panel(g,x,y,w,h);line(g,f,"白石  /  "+title,x+7,y+5,w-13,GOLD);tracks(g,v,selected,x+7,y+17,w-14);
   String keys=hall>=0?GuideText.keys(cue):"";
   line(g,f,action,x+7,y+23,w-14,WHITE);
   if(small){line(g,f,keys.isEmpty()?nav:"按键  "+keys,x+7,y+36,w-14,TEAL);return;}
   for(int i=0;i<n;i++)g.drawString(f,detail.get(i),x+7,y+36+i*10,DIM,false);
   int row=y+36+n*10;
   if(!nav.isEmpty()){line(g,f,nav,x+7,row,w-13,TEAL);row+=12;}
   String keyrow=keys.isEmpty()?GuideText.tally(v):"按键  "+keys; boolean linkFits=f.width(keyrow)+f.width(book)+7<=w-14;line(g,f,keyrow,x+7,row,w-14,TEAL);
   if(linkFits)g.drawString(f,book,x+w-6-f.width(book),row,0xFFB9B7A6,false);
 }
}