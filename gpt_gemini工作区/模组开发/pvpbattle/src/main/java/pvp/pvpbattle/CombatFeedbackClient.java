package pvp.pvpbattle;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class CombatFeedbackClient {
    private static CombatFeedback.Packet last;private static long until;
    static void receive(CombatFeedback.Packet p){var m=Minecraft.getInstance();if(m.level==null)return;last=p;until=m.level.getGameTime()+18;}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){last=null;}
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        var m=Minecraft.getInstance();if(last==null||m.level==null||m.player==null||m.player.isDeadOrDying()||m.player.isSpectator()||m.options.hideGui||m.screen!=null||m.level.getGameTime()>=until||!PvpBattleConfig.SHOW_DEFENSE_RESULT.get())return;
        String text=switch(last.result()){case BLOCKED->"◆ 格挡";case DODGED->"◇ 闪避";case IMMUNE->"○ 免疫";};
        if(!last.label().isBlank()&&!text.contains(last.label()))text+=" · "+last.label();
        int rgb=switch(last.result()){case BLOCKED->0xffe8cf91;case DODGED->0xffa7e9f6;case IMMUNE->0xffd5d8e1;};
        var g=e.getGuiGraphics();int x=e.getWindow().getGuiScaledWidth()/2,y=e.getWindow().getGuiScaledHeight()/2+26,w=m.font.width(text);
        g.fill(x-w/2-4,y-3,x+w/2+4,y+11,0xb0181b22);g.drawCenteredString(m.font,text,x,y,rgb);
    }
}

