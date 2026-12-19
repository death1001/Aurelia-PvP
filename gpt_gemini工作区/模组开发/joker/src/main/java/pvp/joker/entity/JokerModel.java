package pvp.joker.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class JokerModel extends GeoModel<JokerEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("joker", "geo/entity/joker.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("joker", "textures/entity/joker.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("joker", "animations/entity/joker.json");

    @Override
    public ResourceLocation getModelResource(JokerEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(JokerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(JokerEntity animatable) {
        return ANIM;
    }
}
