package pvp.spiderman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.entity.SpiderManModel;

public class SpiderManRenderer extends GeoEntityRenderer<SpiderManEntity> {
    public SpiderManRenderer(EntityRendererProvider.Context context) {
        super(context, new SpiderManModel());
        // Geckolib 会把 geo.json 的像素坐标自动 /16（16 像素 = 1 格），
        // 所以这里只能给「相对倍数」，不能再用 1/16 量级的缩放，否则会双重缩小。
        // 模型 baked 后约 1.44 格宽 × 2.0 格高，碰撞箱为 1.2 宽 × 1.9 高：
        // 垂直 0.95 精确贴合碰撞箱，水平保持 1.0 略宽于碰撞箱以体现胖体型。
        this.withScale(1.0f, 0.95f);
    }
}
