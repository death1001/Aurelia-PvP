package pvp.captainamerica.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import pvp.captainamerica.entity.CaptainAmericaEntity;
import pvp.captainamerica.entity.CaptainAmericaModel;

public class CaptainAmericaRenderer extends GeoEntityRenderer<CaptainAmericaEntity> {
    public CaptainAmericaRenderer(EntityRendererProvider.Context context) {
        super(context, new CaptainAmericaModel());
        // 标准 64x64 人形建模已按 Bedrock 约定正面朝 -Z，使用标准玩家比例 0.9375f
        this.withScale(0.9375f);
    }
}
