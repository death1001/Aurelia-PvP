package pvp.ironman.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import pvp.ironman.entity.IronManEntity;
import pvp.ironman.entity.IronManModel;

public class IronManRenderer extends GeoEntityRenderer<IronManEntity> {
    public IronManRenderer(EntityRendererProvider.Context context) {
        super(context, new IronManModel());
        // 标准 64x64 人形建模已按 Bedrock 约定正面朝 -Z，使用标准玩家比例 0.9375f
        this.withScale(0.9375f);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
