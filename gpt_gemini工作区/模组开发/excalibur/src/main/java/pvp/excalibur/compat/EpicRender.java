package pvp.excalibur.compat;

import net.minecraftforge.common.MinecraftForge;
import pvp.excalibur.Saber;
import yesman.epicfight.api.client.forgeevent.RenderEpicFightPlayerEvent;

/** Request the skeletal renderer only while one of our clips is active in third person. */
final class EpicRender {
    private EpicRender(){}
    static void register(){
        MinecraftForge.EVENT_BUS.addListener(EpicRender::render);
    }
    private static void render(RenderEpicFightPlayerEvent e){
        var p=e.getPlayerPatch();
        if(!e.getShouldRender()&&Saber.holding(p.getOriginal())&&EpicMotions.animating(p))e.setShouldRender(true);
    }
}
