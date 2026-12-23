package pvp.captainamerica.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class CaptainAmericaModel extends GeoModel<CaptainAmericaEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("captainamerica", "geo/entity/captain_america.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("captainamerica", "textures/entity/captain_america.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("captainamerica", "animations/entity/captain_america.json");

    @Override
    public ResourceLocation getModelResource(CaptainAmericaEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(CaptainAmericaEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CaptainAmericaEntity animatable) {
        return ANIM;
    }
}
