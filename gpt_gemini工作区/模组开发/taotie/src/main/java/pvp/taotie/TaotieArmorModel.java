package pvp.taotie;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** 魔武饕餮 · 焚纹兽铠 3D 盔甲模型资源（Bedrock 1.12 几何 + 256×256 UV 图集）。 */
public final class TaotieArmorModel extends GeoModel<TaotieMod.TaotieArmorItem> {
    private static final ResourceLocation MODEL =
        new ResourceLocation(TaotieMod.MOD_ID, "geo/armor/cinder_liturgy.geo.json");
    private static final ResourceLocation TEXTURE =
        new ResourceLocation(TaotieMod.MOD_ID, "textures/entity/armor/cinder_liturgy.png");
    private static final ResourceLocation ANIM =
        new ResourceLocation(TaotieMod.MOD_ID, "animations/armor/cinder_liturgy.animation.json");

    @Override
    public ResourceLocation getModelResource(TaotieMod.TaotieArmorItem animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(TaotieMod.TaotieArmorItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(TaotieMod.TaotieArmorItem animatable) {
        return ANIM;
    }
}
