package pvp.joker.client;

import net.minecraft.resources.ResourceLocation;
import pvp.joker.item.JokerArmorItem;
import software.bernie.geckolib.model.GeoModel;

/** 变身战甲的模型资源：复用小丑实体的贴图/动画，geo 用按部位拆分的盔甲骨骼版本。 */
public final class JokerArmorModel extends GeoModel<JokerArmorItem> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("joker", "geo/item/joker_armor.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("joker", "textures/entity/joker.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation("joker", "animations/entity/joker.json");

    @Override
    public ResourceLocation getModelResource(JokerArmorItem animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(JokerArmorItem animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(JokerArmorItem animatable) { return ANIM; }
}
