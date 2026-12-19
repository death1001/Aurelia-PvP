package pvp.spiderman.client;

import net.minecraft.resources.ResourceLocation;
import pvp.spiderman.item.SpiderArmorItem;
import software.bernie.geckolib.model.GeoModel;

/** 变身战甲的模型资源：复用蜘蛛侠实体的贴图/动画，geo 用按部位拆分的盔甲骨骼版本。 */
public final class SpiderArmorModel extends GeoModel<SpiderArmorItem> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("spiderman", "geo/item/spiderman_armor.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("spiderman", "textures/entity/spiderman.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("spiderman", "animations/entity/spiderman.json");

    @Override
    public ResourceLocation getModelResource(SpiderArmorItem animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(SpiderArmorItem animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(SpiderArmorItem animatable) { return ANIM; }
}
