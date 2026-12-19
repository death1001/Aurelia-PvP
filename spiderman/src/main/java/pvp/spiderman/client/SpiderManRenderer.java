package pvp.spiderman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.entity.SpiderManModel;

public class SpiderManRenderer extends GeoEntityRenderer<SpiderManEntity> {
    public SpiderManRenderer(EntityRendererProvider.Context context) {
        super(context, new SpiderManModel());
        // geo.json 用方块坐标（总高 32 格），Geckolib 1 单位 = 1 方块。
        // 史蒂夫 32 像素 = 1.8 格 => 缩放 0.05625；水平略放大体现“胖”。
        this.withScale(0.068f, 0.05625f);
    }
}
