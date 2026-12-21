package pvp.banquet67.client;

import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.Clown67MasterEntity;
import software.bernie.geckolib.model.GeoModel;

public class Clown67MasterModel extends GeoModel<Clown67MasterEntity> {
    @Override
    public ResourceLocation getModelResource(Clown67MasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "geo/entity/marshal.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(Clown67MasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "textures/entity/regalia.png");
    }

    @Override
    public ResourceLocation getAnimationResource(Clown67MasterEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "animations/entity/marshal.animation.json");
    }
}
