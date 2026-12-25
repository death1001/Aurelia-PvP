package pvp.hulk.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import pvp.hulk.entity.HulkEntity;
import pvp.hulk.entity.HulkModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 野生成体浩克渲染器：0.94 缩放将 51.09px 模型精确映射为 3.0 格实体高度。 */
public final class HulkRenderer extends GeoEntityRenderer<HulkEntity> {
    public HulkRenderer(EntityRendererProvider.Context context) {
        super(context, new HulkModel());
        this.withScale(0.94F, 0.94F);
        this.shadowRadius = 0.85F;
    }
}
