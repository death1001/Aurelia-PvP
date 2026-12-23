package pvp.ironman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.MicroMissile;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 横置微型导弹渲染器：仅绘制导弹本体，不附加尾迹/爆炸特效。 */
public class MicroMissileRenderer extends GeoEntityRenderer<MicroMissile> {

    public MicroMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new MicroMissileModel());
        this.withScale(1.0f);
    }
}
