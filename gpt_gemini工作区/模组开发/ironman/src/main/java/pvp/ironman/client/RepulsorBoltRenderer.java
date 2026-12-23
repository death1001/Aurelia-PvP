package pvp.ironman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.ironman.entity.RepulsorBolt;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 蓝色激光弹体渲染器：仅绘制细长蓝色光束，不附加粒子/尾迹特效。 */
public class RepulsorBoltRenderer extends GeoEntityRenderer<RepulsorBolt> {

    public RepulsorBoltRenderer(EntityRendererProvider.Context context) {
        super(context, new RepulsorBoltModel());
        this.withScale(1.0f);
    }
}
