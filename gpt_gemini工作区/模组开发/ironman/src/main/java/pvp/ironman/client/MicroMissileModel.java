package pvp.ironman.client;

import net.minecraft.resources.ResourceLocation;
import pvp.ironman.IronManMod;
import pvp.ironman.entity.MicroMissile;
import software.bernie.geckolib.model.GeoModel;

/** 横置像素微型导弹的 Geckolib 模型。 */
public final class MicroMissileModel extends GeoModel<MicroMissile> {
    private static final ResourceLocation MODEL = IronManMod.rl("geo/entity/micro_missile.json");
    private static final ResourceLocation TEXTURE = IronManMod.rl("textures/entity/micro_missile.png");
    private static final ResourceLocation ANIM = IronManMod.rl("animations/entity/micro_missile.json");

    @Override public ResourceLocation getModelResource(MicroMissile a) { return MODEL; }
    @Override public ResourceLocation getTextureResource(MicroMissile a) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(MicroMissile a) { return ANIM; }
}
