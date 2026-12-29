package pvp.eclipseking.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

@Mod.EventBusSubscriber(modid=EclipseKing.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RetainerRenderer extends GeoEntityRenderer<RoyalRetainer> {
    private static ResourceLocation id(String s){return new ResourceLocation(EclipseKing.ID,s);}
    private static final class Model extends GeoModel<RoyalRetainer>{
        public ResourceLocation getModelResource(RoyalRetainer e){return id("geo/cinder_warden.geo.json");}
        public ResourceLocation getTextureResource(RoyalRetainer e){return id("textures/entity/cinder_warden.png");}
        public ResourceLocation getAnimationResource(RoyalRetainer e){return id("animations/cinder_warden.animation.json");}
    }
    public RetainerRenderer(EntityRendererProvider.Context ctx){
        super(ctx,new Model());shadowRadius=.35f;
        addRenderLayer(new BlockAndItemGeoLayer<RoyalRetainer>(this){
            @Override protected ItemStack getStackForBone(GeoBone bone,RoyalRetainer entity){return bone.getName().equals("item_main")?entity.getMainHandItem():null;}
            @Override protected ItemDisplayContext getTransformTypeForStack(GeoBone bone,ItemStack stack,RoyalRetainer entity){return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;}
        });
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(EclipseKing.RETAINER.get(),RetainerRenderer::new);
        e.registerEntityRenderer(EclipseKing.RETAINER_BOLT.get(),c->new ThrownItemRenderer<>(c,1.0f,true));
    }
}
