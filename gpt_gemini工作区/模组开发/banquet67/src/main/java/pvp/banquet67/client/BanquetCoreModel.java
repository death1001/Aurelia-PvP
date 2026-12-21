package pvp.banquet67.client;

import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.BanquetCoreEntity;
import software.bernie.geckolib.model.GeoModel;

public class BanquetCoreModel extends GeoModel<BanquetCoreEntity> {
    @Override
    public ResourceLocation getModelResource(BanquetCoreEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "geo/entity/relic" + animatable.stage() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BanquetCoreEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "textures/entity/regalia.png");
    }

    @Override
    public ResourceLocation getAnimationResource(BanquetCoreEntity animatable) {
        return new ResourceLocation(Banquet67Mod.MODID, "animations/entity/relic.animation.json");
    }
}
