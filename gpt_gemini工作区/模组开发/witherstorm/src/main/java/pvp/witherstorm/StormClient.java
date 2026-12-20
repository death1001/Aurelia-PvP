package pvp.witherstorm;

import java.util.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SkullModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import static pvp.witherstorm.StormSkills.*;
import static pvp.witherstorm.StormFx.*;

@Mod.EventBusSubscriber(modid="witherstorm",value=Dist.CLIENT)
public final class StormClient {
    @Mod.EventBusSubscriber(modid="witherstorm",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(WitherStormMod.BOMB.get(),BombRenderer::new);
        }
    }
    private static class BombRenderer extends EntityRenderer<WitherBombEntity> {
        private final SkullModel model;
        private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("minecraft","textures/entity/wither/wither.png");
        BombRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            model=new SkullModel(ctx.bakeLayer(ModelLayers.WITHER_SKULL));
        }
        @Override public ResourceLocation getTextureLocation(WitherBombEntity b) { return TEXTURE; }
        @Override public void render(WitherBombEntity b,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
            pose.pushPose();
            pose.scale(-1,-1,1);
            model.setupAnim(0,yaw,b.getXRot());
            model.renderToBuffer(pose,buffers.getBuffer(model.renderType(TEXTURE)),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,1);
            pose.popPose();
        }
    }

    private record Entry(StormFx fx,long start,int duration) {}
    private static final List<Entry> effects=new ArrayList<>();
    static void receive(StormFx fx) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (fx.type()==CLEAR) {
            effects.removeIf(e->e.fx.owner().equals(fx.owner()));
            return;
        }
        int duration=switch(fx.type()) {
            case FIELD -> WARNING;
            case BEAM -> AIM+FADE;
            default -> 12;
        };
        effects.add(new Entry(fx,level.getGameTime(),duration));
    }
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) effects.clear();
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || effects.isEmpty()) return;
        Minecraft mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        double time=mc.level.getGameTime()+event.getPartialTick();
        effects.removeIf(e->time-e.start>=e.duration);
        var camera=event.getCamera();
        boolean first=mc.options.getCameraType().isFirstPerson();
        StormDraw d=new StormDraw(event.getPoseStack(),camera,first);
        for (Entry e:effects) {
            StormFx f=e.fx;
            Vec3 a=f.a();
            if (!d.near(a)) continue;
            d.local=first && f.owner().equals(mc.player.getUUID());
            double age=time-e.start, t=age/e.duration;
            switch(f.type()) {
                case FIELD -> {
                    d.floor(0,a,0,FIELD_RADIUS,t*1.7,0xcc66ff,1);
                    d.floor(1,a,1,FIELD_RADIUS*.85,-t*3,0x9e42ff,.85);
                    d.floor(0,a,2,FIELD_RADIUS*(1-t),t*6,0xffbaff,1);
                }
                case BEAM -> {
                    Vec3 b=f.b();
                    // Split at the exit from the 1.6 m camera sphere.
                    Vec3 u=b.subtract(a).normalize(), offset=camera.getPosition().subtract(a);
                    double x=u.dot(offset), h=2.56-offset.lengthSqr()+x*x;
                    if (d.local && h>0) {
                        double len=a.distanceTo(b);
                        Vec3 l=a.add(u.scale(Math.min(len,Math.max(0,x-Math.sqrt(h)))));
                        Vec3 r=a.add(u.scale(Math.min(len,Math.max(0,x+Math.sqrt(h)))));
                        beam(d,a,l,age,1);
                        beam(d,l,r,age,.2);
                        beam(d,r,b,age,1);
                    } else beam(d,a,b,age,1);
                }
                default -> {
                    double r=f.type()==PULSE?FIELD_RADIUS*(1-t):BOMB_RADIUS*t;
                    d.floor(0,a,1,r,t,0xde73ff,1-t);
                    d.spark(2,a,r*.65+1,0xff65ed,1-t);
                    d.spark(2,a,r*.3+.4,0xffffff,1-t);
                }
            }
        }
        d.finish();
    }
    private static void beam(StormDraw d,Vec3 a,Vec3 b,double age,double opacity) {
        if (a.distanceToSqr(b)<.0001) return;
        if (age<AIM) d.ray(a,b,.023,0xe578ff,.65*opacity);
        else {
            double fade=opacity*(1-(age-AIM)/FADE);
            d.ray(a,b,WIDTH,0x240339,.48*fade);
            d.ray(a,b,.32,0xb32aff,.65*fade);
            d.ray(a,b,.13,0xffcfff,fade);
        }
    }
}
