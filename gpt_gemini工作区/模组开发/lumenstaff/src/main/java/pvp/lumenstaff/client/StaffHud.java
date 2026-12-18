package pvp.lumenstaff.client;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import pvp.lumenstaff.StaffHand;
import pvp.lumenstaff.StaffNet;

final public class StaffHud {
    private StaffHud(){}
    private static final ResourceLocation[] ICONS=Arrays.stream(StaffKeys.NAMES).map(n->new ResourceLocation("lumenstaff","textures/gui/"+n+".png")).toArray(ResourceLocation[]::new);
    private static final int[] remaining=new int[3],total=new int[3];
    public static void receive(StaffNet.Hud p){
        remaining[0]=p.one();remaining[1]=p.two();remaining[2]=p.three();
        total[0]=p.totalOne();total[1]=p.totalTwo();total[2]=p.totalThree();
    }
    static void tick(){
        // Only a server update clears the last tick.
        for(int i=0;i<3;i++)if(remaining[i]>1)remaining[i]--;
    }
    static void clear(){Arrays.fill(remaining,0);Arrays.fill(total,0);}
    static void draw(GuiGraphics g,int w,int h){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui || mc.screen!=null || !StaffHand.active(mc.player))return;
        int y=h-68;
        for(int i=0;i<3;i++){
            int x=w-92+i*29,rem=remaining[i];
            g.fill(x-2,y-2,x+26,y+26,0xce121c2c);
            g.fill(x-1,y-1,x+25,y+25,rem>0?0xff70617e:0xffaee9fa);
            g.fill(x,y,x+24,y+24,0xff172235);
            g.blit(ICONS[i],x,y,24,24,0f,0f,48,48,48,48);
            if(rem>0){
                int hh=Math.min(24,(int)Math.ceil(24d*rem/Math.max(1,total[i])));
                g.fill(x,y+24-hh,x+24,y+24,0xb010182a);
                g.drawCenteredString(mc.font,Integer.toString((rem+19)/20),x+12,y+8,0xffffffff);
            }
            Component key=StaffKeys.KEYS[i].getTranslatedKeyMessage();
            int width=Math.max(1,mc.font.width(key));
            var pose=g.pose();pose.pushPose();pose.translate(x+12,y+27,0);
            float scale=Math.min(1f,26f/width);pose.scale(scale,scale,1);
            g.drawCenteredString(mc.font,key,0,0,0xffe0f7ff);pose.popPose();
        }
    }
}
