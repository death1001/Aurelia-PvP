package pvp.eclipseking.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.eclipseking.HudChannel;
import java.util.UUID;

/** A passive field-reference, not a screen: it never captures the mouse or pauses combat. */
@Mod.EventBusSubscriber(modid="eclipseking", value=Dist.CLIENT)
public final class KingQuickCard {
    static final KeyMapping TOGGLE = new KeyMapping("key.eclipseking.reference", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, "key.categories.eclipseking");
    static UUID shownSession;
    static boolean showing;
    static long showUntil;
    @Mod.EventBusSubscriber(modid="eclipseking", value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(TOGGLE);}
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        var v=CrownHUD.current();
        if(mc.level==null){shownSession=null;showing=false;}
        if(v!=null && v.role()==HudChannel.KING){
            long now=mc.level.getGameTime();
            if(!v.session().equals(shownSession)){
                shownSession=v.session();showing=true;showUntil=now+400;
            }
            if(showing&&now>=showUntil)showing=false;
            while(TOGGLE.consumeClick()){
                if(mc.screen==null){showing=!showing;showUntil=Long.MAX_VALUE;}
            }
        } else while(TOGGLE.consumeClick()){}
    }

    static String local(String key,Object... args){return Component.translatable("hud.eclipseking."+key,args).getString();}
    static String cd(int index, int phase){
        int ticks=phase==3?CrownHUD.CD[index]*4/5:CrownHUD.CD[index];return ticks%20==0?(ticks/20)+"s":String.format(java.util.Locale.ROOT,"%.1fs",ticks/20f);
    }
    static void draw(GuiGraphics g,HudChannel.View v){
        if(!showing||v.role()!=HudChannel.KING||JudgmentTitle.compact(g))return;
        var mc=Minecraft.getInstance();
        int w=g.guiWidth(),h=g.guiHeight(),pw=230,ph=92;
        float scale=Math.min(1f,Math.min((w*.49f-10f)/pw,(h-65f)/ph));
        if(scale<.5f)return; // ultra-small GUI: leave HUD slots accessible
        int x=8,y=(int)((h-63)/scale)-ph;
        if(y<6)y=6;
        // Lower left, above hotbar and away from central crosshair. No input interception.
        var p=g.pose();p.pushPose();p.scale(scale,scale,1);
        CrownHUD.panel(g,x,y,pw,ph);
        CrownHUD.txt(g,local("reference"),x+6,y+5,CrownHUD.GOLD);
        String toggle=TOGGLE.isUnbound()?local("unbound"):TOGGLE.getTranslatedKeyMessage().getString();
        CrownHUD.right(g,mc.font.plainSubstrByWidth("["+toggle+"] "+local("hide"),110),x+pw-6,y+5,CrownHUD.MUTED);
        int row=0;
        for(int i:new int[]{0,1,2,4,3,5}){
            int yy=y+19+row*11;
            String key=HalberdKeys.label(i);
            String name=local("skill."+i+(i==3&&v.phase()>=2?".apex":""));
            CrownHUD.txt(g,mc.font.plainSubstrByWidth(key,28),x+6,yy,CrownHUD.TEAL);
            CrownHUD.txt(g,mc.font.plainSubstrByWidth(name,155),x+37,yy,CrownHUD.IVORY);
            CrownHUD.right(g,cd(i,v.phase()),x+pw-6,yy,CrownHUD.GOLD);
            row++;
        }
        p.popPose();
    }
}
