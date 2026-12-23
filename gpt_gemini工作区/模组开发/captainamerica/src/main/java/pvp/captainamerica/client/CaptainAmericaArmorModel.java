package pvp.captainamerica.client;

import net.minecraft.resources.ResourceLocation;
import pvp.captainamerica.item.CaptainAmericaArmorItem;
import software.bernie.geckolib.model.GeoModel;

/** 变身战甲的模型资源：复用钢铁侠实体的贴图/动画，geo 用按部位拆分的盔甲骨骼版本。 */
public final class CaptainAmericaArmorModel extends GeoModel<CaptainAmericaArmorItem> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("captainamerica", "geo/item/captainamerica_armor.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("captainamerica", "textures/entity/captain_america.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("captainamerica", "animations/entity/captain_america.json");

    @Override
    public ResourceLocation getModelResource(CaptainAmericaArmorItem animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(CaptainAmericaArmorItem animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(CaptainAmericaArmorItem animatable) { return ANIM; }
}
