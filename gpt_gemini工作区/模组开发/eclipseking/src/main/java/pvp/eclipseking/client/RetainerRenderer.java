package pvp.eclipseking.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;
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
            @Override protected void renderStackForBone(PoseStack pose,GeoBone bone,ItemStack stack,RoyalRetainer unit,MultiBufferSource buffers,float dt,int light,int overlay){
                if(unit.isInvisible()||stack.isEmpty())return;
                pose.pushPose();
                // The blade and the sampled edge use exactly the same item_main transform.
                pose.mulPose(Axis.XP.rotationDegrees(-98));
                pose.mulPose(Axis.YP.rotationDegrees(82));
                Court.mesh(pose,"falchion",1,false);
                sweep(pose,unit,dt);
                pose.popPose();
            }
            @Override protected ItemStack getStackForBone(GeoBone bone,RoyalRetainer entity){return bone.getName().equals("item_main")?entity.getMainHandItem():null;}
            @Override protected ItemDisplayContext getTransformTypeForStack(GeoBone bone,ItemStack stack,RoyalRetainer entity){return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;}
        });
    }
    private record Sample(float tick,float[] tip,float[] base){}
    private final Map<RoyalRetainer,Deque<Sample>> cuts=new WeakHashMap<>();
    private void sweep(PoseStack pose,RoyalRetainer unit,float dt){
        float age=unit.bladeAge()+dt;
        if(age<1||age>11||unit.isInvisible()){cuts.remove(unit);return;}
        var history=cuts.computeIfAbsent(unit,k->new ArrayDeque<>());
        if(!history.isEmpty()&&age<=history.getLast().tick){
            if(age==history.getLast().tick)return;
            history.clear();
        }
        var local=new Matrix4f(entityRenderTranslations).invertAffine().mul(pose.last().pose());
        var tip=local.transformPosition(new Vector3f(.097f,1.27f,0));
        var heel=local.transformPosition(new Vector3f(.012f,.45f,0));
        if(!tip.isFinite()||!heel.isFinite())return;
        while(!history.isEmpty()&&(age-history.getFirst().tick>2||history.size()>=12))history.removeFirst();
        history.add(new Sample(age,RoyalVisuals.pt(tip.x,tip.y,tip.z),RoyalVisuals.pt(heel.x,heel.y,heel.z)));
        var root=new PoseStack();root.last().pose().set(entityRenderTranslations);
        Sample prev=null;
        for(var q:history){
            if(prev!=null){
                double fade=.89*(1-(age-q.tick)/2);
                Radiance.quad(root,"ormolu",false,prev.base,prev.tip,q.tip,q.base,0,0,1,1,0xa96635,fade);
                Radiance.quad(root,Radiance.SLASH,true,prev.base,prev.tip,q.tip,q.base,0,0,1,1,0xffae45,.46*fade);
            }
            prev=q;
        }
    }
    static final class Cinder extends EntityRenderer<RoyalBolt>{
        Cinder(EntityRendererProvider.Context ctx){super(ctx);}
        @Override public ResourceLocation getTextureLocation(RoyalBolt e){return id("textures/fx/radiance/ember.png");}
        @Override public void render(RoyalBolt e,float yaw,float dt,PoseStack p,MultiBufferSource out,int light){
            var v=e.getDeltaMovement().normalize();
            p.pushPose();
            if(v.lengthSqr()>.5)p.mulPose(new org.joml.Quaternionf().rotationTo(0,1,0,(float)v.x,(float)v.y,(float)v.z));
            p.mulPose(com.mojang.math.Axis.YP.rotation((e.tickCount+dt)*.51f));
            Court.mesh(p,"cinder",1,false);
            for(int i=0;i<4;i++){
                p.mulPose(Axis.YP.rotationDegrees(90));
                var b=Radiance.batch.getBuffer(Radiance.BODY.get("ember"));
                Radiance.vertex(p,b,RoyalVisuals.pt(-.075,-.14,.15),0,0,0xffbd6a,.96);
                Radiance.vertex(p,b,RoyalVisuals.pt(.075,-.14,.15),1,0,0xffbd6a,.96);
                Radiance.vertex(p,b,RoyalVisuals.pt(.085,-1.42,.04),1,1,0x8e1029,0);
                Radiance.vertex(p,b,RoyalVisuals.pt(.052,-1.42,.04),0,1,0x8e1029,0);
            }
            Radiance.cross(p,Radiance.HALO,0,0,0,.35,0,Radiance.FIRE,.12);
            p.popPose();
        }
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(EclipseKing.RETAINER.get(),RetainerRenderer::new);
        e.registerEntityRenderer(EclipseKing.RETAINER_BOLT.get(),Cinder::new);
    }
}
