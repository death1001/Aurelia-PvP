package pvp.thanos.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.thanos.entity.ThanosEntity;
import pvp.thanos.entity.ThanosModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 野生灭霸渲染器：0.70 缩放将头顶 68.5px (4.28b) 精确映射为 3.0 格实体高度。 */
public final class ThanosRenderer extends GeoEntityRenderer<ThanosEntity> {
    public ThanosRenderer(EntityRendererProvider.Context context) {
        super(context, new ThanosModel());
        this.withScale(ThanosPlayerRenderer.THANOS_SCALE, ThanosPlayerRenderer.THANOS_SCALE);
        this.shadowRadius = 0.85F;
    }
}
