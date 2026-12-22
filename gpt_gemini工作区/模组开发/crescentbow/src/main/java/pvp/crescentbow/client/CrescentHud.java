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
        previous = drawing ? pull() : 0;
        transition = MoonFx.time();
        target = p.phase()==3 ? 1 : Math.min(1.0,(double)p.drawTicks()/Math.max(1,p.perfectStart()));
        drawTicks = p.drawTicks();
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
        for (int i = 0; i < 3; i++) {
            if (skillRem[i] > 0) skillRem[i]--;
        }
        if (fanRem > 0) fanRem--;
        if (hoverRem > 0) hoverRem--;
    }

    static void clear() {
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
            if(drawing){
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
        boolean inPerfect = perfect();
        // Top bar: Rhythm draw meter with highlighted golden perfect-release zone
        int barX = baseX - 2;
        int barW = 86;
        int barY = baseY - 18;
        g.fill(barX, barY, barX + barW, barY + 13, 0xce121622);
        g.fill(barX, barY, barX + barW, barY + 1, inPerfect ? 0xffffe066 : (hovering ? 0xff7df9ff : 0xffd4af37));

        int innerX = barX + 3;
        int innerW = barW - 6;
        int trackY = barY + 3;
        g.fill(innerX, trackY, innerX + innerW, trackY + 5, 0xff222b3d);

        // Golden perfect-release window highlight
        int pStartX = innerX + (int) Math.floor(innerW * ((float) perfectStart / maxDrawTicks));
        int pEndX = innerX + (int) Math.ceil(innerW * ((float) perfectEnd / maxDrawTicks));
        g.fill(pStartX, trackY, Math.min(innerX + innerW, pEndX), trackY + 5, 0x88ffd85e);

        if (drawing) {
            float prog = Math.max(0f, Math.min(1f, (float) drawTicks / maxDrawTicks));
            int fillW = (int) Math.ceil(innerW * prog);
            int fillColor = inPerfect ? 0xffffe066 : phase == 4 ? 0xffbc91ff : 0xff7df9ff;
            g.fill(innerX, trackY + 1, innerX + fillW, trackY + 4, fillColor);
        }

        // Secondary strip: hover remaining or left-click fan cooldown
        if (hovering) {
            float prog = Math.max(0f, Math.min(1f, (float) hoverRem / hoverTotal));
            int fillW = (int) Math.ceil(innerW * prog);
            g.fill(innerX, barY + 10, innerX + innerW, barY + 11, 0xff1c2b3d);
            g.fill(innerX, barY + 10, innerX + fillW, barY + 11, 0xff7df9ff);
        } else if (fanRem > 0) {
            float prog = 1.0f - Math.max(0f, Math.min(1f, (float) fanRem / fanTotal));
            int fillW = (int) Math.ceil(innerW * prog);
            g.fill(innerX, barY + 10, innerX + innerW, barY + 11, 0xff2d2438);
            g.fill(innerX, barY + 10, innerX + fillW, barY + 11, 0xffffb84d);
        }

        // Bottom 3 skill slots (spacing 29, matching Aurelia unified HUD)
        var font = mc.font;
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
