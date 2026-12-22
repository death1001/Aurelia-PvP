package pvp.ironman.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class IronManModel extends GeoModel<IronManEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("ironman", "geo/entity/ironman.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("ironman", "textures/entity/ironman.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("ironman", "animations/entity/ironman.json");

    @Override
    public ResourceLocation getModelResource(IronManEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(IronManEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(IronManEntity animatable) {
        return ANIM;
    }
}
