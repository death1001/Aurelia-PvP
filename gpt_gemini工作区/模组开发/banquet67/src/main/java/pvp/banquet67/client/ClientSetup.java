package pvp.banquet67.client;

import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import pvp.banquet67.entity.MjCloneEntity;
import software.bernie.geckolib.core.object.Color;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.banquet67.Banquet67Mod;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = Banquet67Mod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    private static <T extends net.minecraft.world.entity.Entity & software.bernie.geckolib.animatable.GeoEntity>
    GeoEntityRenderer<T> lit(GeoEntityRenderer<T> renderer) {
        return renderer.addRenderLayer(new AutoGlowingGeoLayer<>(renderer));
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Banquet67Mod.BANQUET_CORE.get(), ctx -> lit(new GeoEntityRenderer<>(ctx, new BanquetCoreModel())));
        event.registerEntityRenderer(Banquet67Mod.MJ_ENTITY.get(),
                ctx -> lit(new GeoEntityRenderer<>(ctx, new MjMasterModel())));
        event.registerEntityRenderer(Banquet67Mod.CLOWN_67_ENTITY.get(),
                ctx -> lit(new GeoEntityRenderer<>(ctx, new Clown67MasterModel())));
        event.registerEntityRenderer(Banquet67Mod.MJ_CLONE.get(),
                ctx -> lit(new GeoEntityRenderer<MjCloneEntity>(ctx, new MjCloneModel()) {
                    @Override
                    public RenderType getRenderType(MjCloneEntity entity, ResourceLocation texture,
                                                    MultiBufferSource buffers, float partialTick) {
                        return RenderType.entityTranslucent(texture);
                    }

                    @Override
                    public Color getRenderColor(MjCloneEntity entity, float partialTick, int light) {
                        double distance = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera()
                                .getPosition().distanceTo(entity.position().add(0,1,0));
                        int alpha = (int) net.minecraft.util.Mth.clamp(36 + (distance-.7)*79, 36, 200);
                        return Color.ofRGBA(235, 219, 255, alpha);
                    }
                }));
        event.registerEntityRenderer(Banquet67Mod.MILK_PROJECTILE.get(),
                ctx -> new DishRenderer<>(ctx, .56F, 9));
        event.registerEntityRenderer(Banquet67Mod.SAUSAGE_PROJECTILE.get(),
                ctx -> new DishRenderer<>(ctx, .67F, 26));
        event.registerEntityRenderer(Banquet67Mod.ARCTIC_SHELL_PROJECTILE.get(),
                ctx -> new DishRenderer<>(ctx, .58F, 14));
    }
}
