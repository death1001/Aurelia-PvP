package pvp.banquet67.client;

import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.MjMasterEntity;
import software.bernie.geckolib.model.GeoModel;

public class MjMasterModel extends GeoModel<MjMasterEntity> {
    @Override
    public ResourceLocation getModelResource(MjMasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "geo/entity/maestro.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(MjMasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "textures/entity/regalia.png");
    }

    @Override
    public ResourceLocation getAnimationResource(MjMasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "animations/entity/maestro.animation.json");
    }
}
