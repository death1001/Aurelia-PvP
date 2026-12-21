package pvp.banquet67.client;

import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.MjCloneEntity;
import software.bernie.geckolib.model.GeoModel;

public class MjCloneModel extends GeoModel<MjCloneEntity> {
    @Override
    public ResourceLocation getModelResource(MjCloneEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "geo/entity/echo.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(MjCloneEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "textures/entity/regalia.png");
    }

    @Override
    public ResourceLocation getAnimationResource(MjCloneEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "animations/entity/echo.animation.json");
    }
}
