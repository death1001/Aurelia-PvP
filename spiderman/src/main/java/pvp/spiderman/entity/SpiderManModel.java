package pvp.spiderman.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class SpiderManModel extends GeoModel<SpiderManEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("spiderman", "geo/entity/spiderman.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("spiderman", "textures/entity/spiderman.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("spiderman", "animations/entity/spiderman.json");

    @Override
    public ResourceLocation getModelResource(SpiderManEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(SpiderManEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(SpiderManEntity animatable) {
        return ANIM;
    }
}
