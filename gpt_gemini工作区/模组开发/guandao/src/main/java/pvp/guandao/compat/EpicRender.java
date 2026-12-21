package pvp.guandao.compat;

import net.minecraftforge.common.MinecraftForge;
import pvp.guandao.Saber;
import yesman.epicfight.api.client.forgeevent.RenderEpicFightPlayerEvent;

/** Request the skeletal renderer only while one of our clips is active in third person. */
public final class EpicRender {
    private EpicRender(){}
    public static boolean attacking(net.minecraft.world.entity.player.Player p){
        var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getPlayerPatchAsOptional(p);
        if(patch.isEmpty())return false;
        var ap=patch.get().getAnimator().getPlayerFor(null);
        return ap!=null&&!ap.isEnd()&&ap.getRealAnimation()!=null
            &&ap.getRealAnimation().get() instanceof yesman.epicfight.api.animation.types.AttackAnimation;
    }
    static void register(){
        MinecraftForge.EVENT_BUS.addListener(EpicRender::render);
    }
    private static void render(RenderEpicFightPlayerEvent e){
        var p=e.getPlayerPatch();
        if(!e.getShouldRender()&&Saber.holding(p.getOriginal())&&EpicMotions.animating(p))e.setShouldRender(true);
    }
}
