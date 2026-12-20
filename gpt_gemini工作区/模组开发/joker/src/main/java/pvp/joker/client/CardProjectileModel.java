package pvp.joker.client;

import net.minecraft.resources.ResourceLocation;
import pvp.joker.JokerMod;
import pvp.joker.entity.CardProjectile;
import software.bernie.geckolib.model.GeoModel;

/** 飞牌投射物的 Geckolib 模型：立体扑克牌 + 自转动画。 */
public final class CardProjectileModel extends GeoModel<CardProjectile> {
    private static final ResourceLocation MODEL = JokerMod.rl("geo/entity/card.json");
    private static final ResourceLocation TEXTURE = JokerMod.rl("textures/entity/card.png");
    private static final ResourceLocation ANIM = JokerMod.rl("animations/entity/card.json");

    @Override public ResourceLocation getModelResource(CardProjectile a) { return MODEL; }
    @Override public ResourceLocation getTextureResource(CardProjectile a) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(CardProjectile a) { return ANIM; }
}
