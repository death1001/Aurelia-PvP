package pvp.spiderman.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class WebProjectileModel extends GeoModel<WebProjectile> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("spiderman", "geo/entity/web.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("spiderman", "textures/entity/web.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("spiderman", "animations/entity/web.json");

    @Override
    public ResourceLocation getModelResource(WebProjectile animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(WebProjectile animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(WebProjectile animatable) { return ANIM; }
}
