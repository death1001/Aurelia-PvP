package pvp.ironman.client;

import net.minecraft.resources.ResourceLocation;
import pvp.ironman.IronManMod;
import pvp.ironman.entity.RepulsorBolt;
import software.bernie.geckolib.model.GeoModel;

/** 蓝色激光弹体的 Geckolib 模型：细长蓝色像素光束。 */
public final class RepulsorBoltModel extends GeoModel<RepulsorBolt> {
    private static final ResourceLocation MODEL = IronManMod.rl("geo/entity/laser_bolt.json");
    private static final ResourceLocation TEXTURE = IronManMod.rl("textures/entity/laser_bolt.png");
    private static final ResourceLocation ANIM = IronManMod.rl("animations/entity/laser_bolt.json");

    @Override public ResourceLocation getModelResource(RepulsorBolt a) { return MODEL; }
    @Override public ResourceLocation getTextureResource(RepulsorBolt a) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(RepulsorBolt a) { return ANIM; }
}
