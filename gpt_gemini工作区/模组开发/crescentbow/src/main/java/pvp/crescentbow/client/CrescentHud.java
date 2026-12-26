package pvp.crescentbow.client;

import java.util.Arrays;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import pvp.crescentbow.BowHand;
import pvp.crescentbow.CrescentNet;

/**
 * Bottom-right 3-slot skill HUD + rhythm-draw golden-window bar (Aurelia unified HUD layout).
 * Pixel icons with vector borders and cooldown masks.
 */
public final class CrescentHud {
    private static final ResourceLocation[] ICONS = {
        new ResourceLocation("crescentbow", "textures/gui/leap.png"),
        new ResourceLocation("crescentbow", "textures/gui/ricochet.png"),
        new ResourceLocation("crescentbow", "textures/gui/starfall.png")
    };

    // During hover the server snaps a full draw into the perfect interval.
    private static boolean perfect() {
        return drawing && phase == 3;
    }

    static int phase() { return drawing ? phase : 0; }
    private static double previous, target, transition;
    static double pull() {
        return LunarMotion.pull(1,previous,target,MoonFx.time()-transition,1);
    }

    // Predict only the initial motion. Damage and the gold window always use the server phase.
    private static double started = -100, released = -100;
    static void begin(){
        started=MoonFx.time();
        released=-100;
    }
    static void stop(){
        started=-100;
        released=MoonFx.time();
    }
    static boolean releasing(){return MoonFx.time()-released<5;}
    static double windup(){
        double age=MoonFx.time()-started;
        return age>=0 && age<6 ? Math.min(.32,(age+1)/Math.max(1,perfectStart)) : 0;
    }

    private static int fullTicks = 10;
    private static int feedback, feedbackLife;
    static void feedback(int code) {
        if (feedbackLife > 0 && feedback == 2 && code != 3) return;
        feedback = code;
        feedbackLife = code == 3 ? 22 : code == 2 ? 12 : 6;
    }
    private static int drawTicks = 0;
    private static int maxDrawTicks = 28;
    private static int perfectStart = 14;
    private static int perfectEnd = 22;
    private static int phase;
    private static boolean drawing = false;
    private static int hoverRem = 0;
    private static int hoverTotal = 30;
    private static int fanRem = 0;
    private static int fanTotal = 50;
    private static final int[] skillRem = new int[3];
    private static final int[] skillTotal = {180, 200, 360};

    private CrescentHud() {}

    public static void receive(CrescentNet.S2CHudPacket p) {
        previous = drawing ? pull() : windup();
        if(p.drawing())started=-100;
        if(!p.drawing())released=-100;
        transition = MoonFx.time();
        target = p.phase()==3 ? 1 : Math.min(1.0,(double)p.drawTicks()/Math.max(1,p.perfectStart()));
        drawTicks = p.drawTicks();
        fullTicks = p.fullTicks();
        maxDrawTicks = Math.max(1, p.maxDrawTicks());
        perfectStart = p.perfectStart();
        perfectEnd = p.perfectEnd();
        drawing = p.drawing();
        phase = p.phase();
        hoverRem = p.hoverRem();
        hoverTotal = Math.max(1, p.hoverTotal());
        fanRem = p.fanRem();
        fanTotal = Math.max(1, p.fanTotal());
        skillRem[0] = p.cd1();
        skillRem[1] = p.cd2();
        skillRem[2] = p.cd3();
        skillTotal[0] = Math.max(1, p.max1());
        skillTotal[1] = Math.max(1, p.max2());
        skillTotal[2] = Math.max(1, p.max3());
    }

    static void tick() {
        if (feedbackLife > 0) feedbackLife--;
        for (int i = 0; i < 3; i++) {
            if (skillRem[i] > 0) skillRem[i]--;
        }
        if (fanRem > 0) fanRem--;
        if (hoverRem > 0) hoverRem--;
    }

    static void clear() {
        started=released=-100;
        feedbackLife=0;
        previous=target=transition=0;
        drawTicks = 0;
        drawing = false;
        hoverRem = 0;
        fanRem = 0;
        Arrays.fill(skillRem, 0);
    }

    private static void arc(GuiGraphics g,int x,int y,double r,double start,double span,int color){
        int steps=(int)Math.ceil(r*span*1.25);
        for(int i=0;i<steps;i++){
            double a=start+span*i/steps;
            int px=x+(int)Math.round(r*Math.cos(a)),py=y+(int)Math.round(r*Math.sin(a));
            g.fill(px,py,px+1,py+1,color);
        }
    }
    static void draw(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || !BowHand.active(mc.player)) {
            return;
        }

        if(mc.options.getCameraType().isFirstPerson()){
            int x=w/2,y=h/2;
            if(drawing && !releasing()){
                double u=pull();
                int color=phase==3?0xffffdb56:phase==4?0xffbc91ff:0xff81f4ff;
                double span=phase==4?1.84:phase==3?Math.PI:.7+2.2*u;
                for(int i=0;i<2;i++)arc(g,x,y,16-6*u,i*Math.PI-span/2,span,color);
                if(phase==3){
                    int remaining=Math.max(0,perfectEnd-drawTicks);
                    if(hoverRem==0)arc(g,x,y,13,-Math.PI/2,Math.PI*2*remaining/Math.max(1,perfectEnd-perfectStart),0xccfff5c4);
                    for(int i:new int[]{-1,1})g.fill(x+i*12-1,y-1,x+i*12+2,y+2,color);
                }
            }
            if(hoverRem>0)arc(g,x,y,19,-Math.PI/2,2*Math.PI*hoverRem/hoverTotal,0xc878edff);
        }
        int baseX = w - 92;
        int baseY = h - 68;
        boolean hovering = hoverRem > 0;
        var font = mc.font;
        int cx=w/2, cy=h/2;
        if(feedbackLife>0){
            int tint=switch(feedback){case 2 -> 0xffffcb51; case 3 -> 0xffff7766; case 4 -> 0xff9999ad; default -> 0xffedffff;};
            for(int sign:new int[]{-1,1}) for(int side:new int[]{-1,1})
                for(int k=4;k<=6;k++)g.fill(cx+k*sign,cy+k*side,cx+k*sign+1,cy+k*side+1,tint);
            String status=switch(feedback){case 2 -> "破盾"; case 3 -> "未锁定 · 请瞄准目标或地面"; case 4 -> "未造成伤害"; default -> "";};
            if(!status.isEmpty())g.drawCenteredString(font,status,cx,cy-32,tint);
        }
        if(drawing && !releasing()){
            int left=cx-54, y=cy+24;
            int start=left+108*perfectStart/maxDrawTicks;
            int end=left+108*perfectEnd/maxDrawTicks;
            int full=left+108*fullTicks/maxDrawTicks;
            int cursor=left+108*Math.min(drawTicks,maxDrawTicks)/maxDrawTicks;
            boolean ready=perfect(), late=phase==4;
            int tint=ready?0xffffda54:late?0xffd2a7ff:0xff87edff;
            String label=ready?(hovering?"踏空 · 松手破盾":"黄金弦鸣 · 松手破盾"):
                late?"已过黄金区 · 满弦射击":drawTicks>=perfectStart-2?"即将弦鸣":drawTicks>=fullTicks?"已满弦 · 等待金区":"拉弦中 · 金区松手";
            g.fill(left-4,y-2,left+112,y+18,0xde0b1022);
            g.drawCenteredString(font,label,cx,y,tint);
            y+=11;
            g.fill(left,y,left+108,y+4,0xff304565);
            g.fill(full,y,start,y+4,0xff447e96);
            g.fill(start,y,end,y+4,0xffe7aa32);
            g.fill(end,y,left+108,y+4,0xff64458a);
            g.fill(left,y+1,cursor,y+3,tint);
            for(int x:new int[]{start,end})g.fill(x,y-1,x+1,y+5,0xffffe687);
            g.fill(cursor-2,y-2,cursor+2,y+6,0xff081529);
            g.fill(cursor-1,y-2,cursor+1,y+6,0xffffffff);
        }
        if(hovering || fanRem>0){
            String note = hovering ? "踏空 " + (hoverRem+1)/2/10.0+"s" : "散射 " + (fanRem+1)/2/10.0+"s";
            int tint=hovering && hoverRem<=5?0xffffbf52:0xff9ceaff;
            g.fill(baseX,baseY-14,baseX+82,baseY-2,0xd00b1221);
            g.drawCenteredString(font,note,baseX+41,baseY-12,tint);
        }

        for (int i = 0; i < 3; i++) {
            int sx = baseX + i * 29;
            int sy = baseY;
            boolean ready = skillRem[i] <= 0;

            g.fill(sx, sy, sx + 24, sy + 24, 0xc8121824);
            int border = ready ? 0xffd4af37 : 0xff3b465c;
            g.fill(sx, sy, sx + 24, sy + 1, border);
            g.fill(sx, sy + 23, sx + 24, sy + 24, border);
            g.fill(sx, sy, sx + 1, sy + 24, border);
            g.fill(sx + 23, sy, sx + 24, sy + 24, border);

            g.blit(ICONS[i], sx + 2, sy + 2, 0, 0, 20, 20, 20, 20);

            if(ready){
                int accent=i==0?0xff78efff:i==1?0xffbf89ff:0xffffc75a;
                g.fill(sx+6,sy+23,sx+18,sy+24,accent);
                g.fill(sx+11,sy+22,sx+13,sy+25,accent);
            }
            if (!ready) {
                float frac = Math.max(0f, Math.min(1f, (float) skillRem[i] / skillTotal[i]));
                int maskH = (int) Math.ceil(22 * frac);
                g.fill(sx + 1, sy + 23 - maskH, sx + 23, sy + 23, 0xaa0b0f18);
                String sec = String.format("%.1f", skillRem[i] / 20.0f);
                int sw = font.width(sec);
                g.fill(sx + 1, sy + 7, sx + 23, sy + 17, 0xe010132c);
                g.drawString(font, sec, sx + (24 - sw) / 2, sy + 8, 0xffffd85e, true);
            }

            String keyStr = CrescentKeys.KEYS[i].getTranslatedKeyMessage().getString();
            int kw = font.width(keyStr);
            g.drawString(font, keyStr, sx + (24 - kw) / 2, sy + 26, 0xffe8e0c8, true);
        }
    }
}
