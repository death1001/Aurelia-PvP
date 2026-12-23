package pvp.ironman.client;

import net.minecraft.resources.ResourceLocation;
import pvp.ironman.IronManMod;
import pvp.ironman.entity.RepulsorBolt;
import software.bernie.geckolib.model.GeoModel;

/** 飞牌投射物的 Geckolib 模型：立体扑克牌 + 自转动画。 */
public final class RepulsorBoltModel extends GeoModel<RepulsorBolt> {
    private static final ResourceLocation MODEL = IronManMod.rl("geo/entity/card.json");
    private static final ResourceLocation TEXTURE = IronManMod.rl("textures/entity/card.png");
    private static final ResourceLocation ANIM = IronManMod.rl("animations/entity/card.json");

    @Override public ResourceLocation getModelResource(RepulsorBolt a) { return MODEL; }
    @Override public ResourceLocation getTextureResource(RepulsorBolt a) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(RepulsorBolt a) { return ANIM; }
}
