package pvp.captainamerica.client;

import net.minecraft.resources.ResourceLocation;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import software.bernie.geckolib.model.GeoModel;

/** 振金盾牌投射物模型（32×32 像素贴图 + 圆盘厚度）。 */
public final class CaptainShieldModel extends GeoModel<CaptainShieldProjectile> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("captainamerica", "geo/entity/captain_shield.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("captainamerica", "textures/entity/captain_shield.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("captainamerica", "animations/entity/captain_shield.json");

    @Override public ResourceLocation getModelResource(CaptainShieldProjectile a) { return MODEL; }
    @Override public ResourceLocation getTextureResource(CaptainShieldProjectile a) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(CaptainShieldProjectile a) { return ANIM; }
}
