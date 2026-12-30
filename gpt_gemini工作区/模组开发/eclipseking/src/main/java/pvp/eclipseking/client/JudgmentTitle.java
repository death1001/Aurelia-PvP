package pvp.eclipseking.client;

import java.lang.reflect.Field;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField;

/** Read the actual title timer. Leave unrelated titles and roomy vanilla layouts alone. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class JudgmentTitle {
    private static final Field TIME=findField(Gui.class,"f_93000_"), MAIN=findField(Gui.class,"f_93001_"),
        SUB=findField(Gui.class,"f_93002_"), IN=findField(Gui.class,"f_92970_"),
        STAY=findField(Gui.class,"f_92971_"), OUT=findField(Gui.class,"f_92972_");

    private static boolean matches(Component title) {
        String s=ChatFormatting.stripFormatting(title.getString());
        return s.startsWith("王权裁决 · ") || s.equals("终局降临 · 复活已禁用")
            || s.endsWith(" 击败君王") || s.endsWith(" 结束裁决") || s.endsWith(" 离线淘汰")
            || s.endsWith(" 退出裁决") || s.endsWith(" 被君王击败") || s.endsWith(" 被处决");
    }

    static boolean compact(GuiGraphics g) {
        var mc=Minecraft.getInstance();
        try {
            if(TIME.getInt(mc.gui)<=0)return false;
            Component title=(Component)MAIN.get(mc.gui), sub=(Component)SUB.get(mc.gui);
            if(title==null || sub==null || !matches(title))return false;
            int width=Math.max(4*mc.font.width(title),2*mc.font.width(sub));
            return g.guiHeight()<360 || width>g.guiWidth()-200;
        } catch(IllegalAccessException ignored){return false;}
    }

    @SubscribeEvent public static void render(RenderGuiOverlayEvent.Pre e) throws IllegalAccessException {
        if(!e.getOverlay().id().equals(VanillaGuiOverlay.TITLE_TEXT.id()))return;
        var g=e.getGuiGraphics();
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui || !compact(g))return;
        var gui=mc.gui;
        int in=IN.getInt(gui),stay=STAY.getInt(gui),out=OUT.getInt(gui);
        float left=TIME.getInt(gui)-e.getPartialTick();
        float opacity=left>out+stay && in>0 ? (in+stay+out-left)/in : out>0 ? left/out : 1;
        int alpha=Mth.clamp((int)(opacity*255),0,255);
        e.setCanceled(true);
        if(alpha<4)return;
        int w=g.guiWidth(),h=g.guiHeight();
        // Keep the card above chat and clear the fixed right-hand skill and scoreboard columns.
        var view=CrownHUD.current();
        boolean squad=h<300 && view!=null && view.role()==pvp.eclipseking.HudChannel.HUNTER;
        int right=squad?108:h<300?Math.min(w-178,w/2-14):w-104, x=right/2+4;
        int width=Math.max(80,right-18);
        Component title=(Component)MAIN.get(gui), sub=(Component)SUB.get(gui);
        if(title.getString().startsWith("§4"))title=Component.literal("§c"+title.getString().substring(2));
        String subText=sub.getString();
        int split=h<300?subText.indexOf(" §f全场永久淘汰"):-1;
        Component tail=null;
        if(split>0){
            sub=Component.literal(subText.substring(0,split));
            tail=Component.literal(subText.substring(split+1));
        }
        float a=Math.min(h<300?2f:3f,width/(float)Math.max(1,mc.font.width(title)));
        float b=Math.min(h<300?1f:1.5f,width/(float)Math.max(1,mc.font.width(sub)));
        if(tail!=null)b=Math.min(b,width/(float)Math.max(1,mc.font.width(tail)));
        int height=Mth.ceil(10*(a+b)+(tail==null?0:11*b))+10;
        int y=Math.min(h-64-height,Math.max((int)(h*.44)-height/2,
            30+Math.round(85*pvp.eclipseking.HudLayout.automatic(w,h))));
        if(h<300)y=squad?60:Math.min(76,h-113-height);
        else y=Math.min(y,h/2-height-10);
        int half=Mth.ceil(Math.max(a*mc.font.width(title),b*mc.font.width(sub))/2)+5;
        if(tail!=null)half=Math.max(half,Mth.ceil(b*mc.font.width(tail)/2)+5);
        g.fill(x-half,y,x+half,y+height,(alpha*205/255<<24)|0x18151e);
        g.fill(x-half,y,x+half,y+1,(alpha<<24)|0xd6a55a);
        line(g,title,x,y+5,a,alpha);
        line(g,sub,x,y+6+10*a,b,alpha);
        if(tail!=null)line(g,tail,x,y+6+10*a+11*b,b,alpha);
    }

    private static void line(GuiGraphics g,Component text,int x,float y,float scale,int alpha){
        var font=Minecraft.getInstance().font;
        var p=g.pose();p.pushPose();
        try {
            p.translate(x,y,0); p.scale(scale,scale,1);
            g.drawString(font,text,-font.width(text)/2,0,(alpha<<24)|0xffffff,true);
        } finally {p.popPose();}
    }
}
