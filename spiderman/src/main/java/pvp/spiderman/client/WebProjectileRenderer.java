package pvp.spiderman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import pvp.spiderman.entity.WebProjectile;
import pvp.spiderman.entity.WebProjectileModel;

/** 蛛丝投射物渲染器。geo 用方块坐标，缩放到约 0.5 格大小。 */
public class WebProjectileRenderer extends GeoEntityRenderer<WebProjectile> {
    public WebProjectileRenderer(EntityRendererProvider.Context context) {
        super(context, new WebProjectileModel());
        this.withScale(0.045f);
    }
}
