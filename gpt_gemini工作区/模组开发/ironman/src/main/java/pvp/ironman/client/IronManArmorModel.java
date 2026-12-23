package pvp.ironman.client;

import net.minecraft.resources.ResourceLocation;
import pvp.ironman.item.IronManArmorItem;
import software.bernie.geckolib.model.GeoModel;

/** 变身战甲的模型资源：复用钢铁侠实体的贴图/动画，geo 用按部位拆分的盔甲骨骼版本。 */
public final class IronManArmorModel extends GeoModel<IronManArmorItem> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("ironman", "geo/item/ironman_armor.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("ironman", "textures/entity/ironman.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("ironman", "animations/entity/ironman.json");

    @Override
    public ResourceLocation getModelResource(IronManArmorItem animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(IronManArmorItem animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(IronManArmorItem animatable) { return ANIM; }
}
