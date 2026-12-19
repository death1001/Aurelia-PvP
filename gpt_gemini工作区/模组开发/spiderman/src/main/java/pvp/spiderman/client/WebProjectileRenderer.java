package pvp.spiderman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import pvp.spiderman.entity.WebProjectile;
import pvp.spiderman.entity.WebProjectileModel;

/** 蛛丝投射物渲染器。geo 为像素坐标，Geckolib 自动 /16 后为 0.625 格。 */
public class WebProjectileRenderer extends GeoEntityRenderer<WebProjectile> {
    public WebProjectileRenderer(EntityRendererProvider.Context context) {
        super(context, new WebProjectileModel());
        // 0.625 格 × 0.8 ≈ 0.5 格，匹配 .sized(0.5f, 0.5f) 的碰撞箱。
        // 注意不能再乘 1/16 量级：Geckolib 已完成像素→方块的换算。
        this.withScale(0.8f);
    }
}
