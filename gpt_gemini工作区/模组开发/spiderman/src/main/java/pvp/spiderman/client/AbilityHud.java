package pvp.spiderman.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsConfig;

/** Only transient accents. ClassSkills owns icons, key labels and cooldown text. */
@Mod.EventBusSubscriber(modid="spiderman",value=Dist.CLIENT)
public final class AbilityHud {
    private static final long[] cast=new long[3], ready=new long[3];

    private static long jumpUntil;
    private static final net.minecraft.resources.ResourceLocation JUMP_ICON =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("spiderman","textures/gui/skill_jump.png");

    static void jump(long tick) { jumpUntil=tick+12; }

    static void flash(String action,int ticks) {
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        int i=switch(action) {
            case "slow" -> 0;
            case "pull" -> 1;
            case "domain" -> 2;
            default -> -1;
        };
        if(i<0) return;
        cast[i]=level.getGameTime();
        ready[i]=cast[i]+ticks;
    }

    @SubscribeEvent
    public static void reset(ClientPlayerNetworkEvent.LoggingOut e) {
        jumpUntil=0;
        java.util.Arrays.fill(ready,0);
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.options.hideGui || !ClientAbilityState.localTransformed()) return;
        var g=e.getGuiGraphics();
        long now=mc.player.level().getGameTime();
        int y=g.guiHeight()-28+ClassSkillsConfig.HUD_OFFSET_Y.get();
        if(now<jumpUntil && jumpUntil-now<=12)
            g.blit(JUMP_ICON,g.guiWidth()/2+98+ClassSkillsConfig.HUD_OFFSET_X.get()+64,
                    y-24+(int)(jumpUntil-now)/2,0,0,14,14,14,14);
        for(int i=0;i<3;i++) {
            int x=g.guiWidth()/2+98+ClassSkillsConfig.HUD_OFFSET_X.get()+28*i;
            if(ready[i]!=0 && now>=cast[i] && now-cast[i]<4)
                g.fill(x+1,y+1,x+23,y+23,0x66ffffff);
            if(ready[i]!=0 && now>=ready[i] && now-ready[i]<9) {
                int k=(int)(now-ready[i])+4;
                g.renderOutline(x+12-k,y+12-k,k*2,k*2,0xcc94ffff);
            }
            if(i==2 && ClientDomainHandler.active(mc.player.getId()))
                g.renderOutline(x,y,24,24,((int)(175+75*Math.sin(now*.24))<<24)|0xffac37);
        }
    }
}
