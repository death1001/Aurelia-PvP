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
    static void status(StormFx.Status s) {
        pvp.classskills.ClassSkillsClient.stormStatus(s.charges(),MAX,s.refill(),RECHARGE,s.remaining(),DURATION);
    }
    @SubscribeEvent public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase==net.minecraftforge.event.TickEvent.Phase.END && !Minecraft.getInstance().isPaused())
            StormAura.update();
    }
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.isPaused()) return;
        double age=StormAura.age(mc.player.getUUID());
        if (age>=0 && age<7) {
            double t=age+e.getPartialTick();
            e.setRoll(e.getRoll()+(float)(.52*Math.sin(t*2.2)*(1-t/7)*mc.options.screenEffectScale().get()));
        }
    }
    static void receive(StormFx fx) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (fx.type()==OPEN) StormAura.open(fx.owner());
        if (fx.type()==FINISH || fx.type()==CLEAR) StormAura.clear(fx.owner());
        if (fx.type()==CLEAR) {
            effects.removeIf(e->e.fx.owner().equals(fx.owner()));
            return;
        }
        int duration=switch(fx.type()) {
            case FIELD -> WARNING;
            case BEAM -> AIM+FADE;
            default -> 12;
        };
        if (effects.size()>=256) effects.remove(0);
        effects.add(new Entry(fx,level.getGameTime(),duration));
    }
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) { effects.clear(); StormAura.reset(); }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || effects.isEmpty() && !StormAura.any()) return;
        double time=(double)mc.level.getGameTime()+event.getPartialTick();
        effects.removeIf(e->time-e.start>=e.duration);
        var camera=event.getCamera();
        boolean first=mc.options.getCameraType().isFirstPerson();
        StormDraw d=new StormDraw(event.getPoseStack(),camera,first);
        StormAura.render(d,time,event.getPartialTick(),first);
        for (Entry e:effects) {
            StormFx f=e.fx;
            Vec3 a=f.a();
            if (!d.near(a)) continue;
            d.local=first && f.owner().equals(mc.player.getUUID());
            double age=time-e.start, t=age/e.duration;
            switch(f.type()) {
                case OPEN -> {
                    d.floor(6,a,1,4*Math.min(1,age/8),0,0xcd58ff,1-t);
                    d.spark(7,a.add(0,1.2,0),2.2,0xffabff,1-t);
                    if (d.detail(a)) for(int i=0;i<32;i++) {
                        Vec3 dust=a.add(StormDraw.radial(i*2.4+t,.6+i%9*.22)).add(0,t*(2+i%4),0);
                        d.spark(i%2==0?2:4,dust,.14,i%2==0?0xdb61ff:0x160925,1-t);
                    }
                }
                case FINISH -> {
                    Vec3 c=a.add(0,1.55,0);
                    double r=Math.max(0,1-1.8*t);
                    if (!d.local && r>0) {
                        d.ring(1,c,2.5*r,age*.4,1,0xdb84ff,1);
                        d.ring(4,c,.8*r,0,1,0x0a0315,1);
                        for(int i=0;i<16;i++)
                            d.spark(2,c.add(StormDraw.radial(i*2.4,3*r)).add(0,r*Math.sin(i)*2,0),.22,0xfbcaff,1);
                    }
                    if (t>.45) {
                        d.spark(6,c,(t-.45)*6,0xb941ff,1-t);
                        d.spark(2,c,2.6,0xffcaff,1-t);
                        d.floor(6,a,1,(t-.45)*8,0,0xac43ff,1-t);
                    }
                }
                case ROCK,REND -> {
                    Vec3 c=a.add(f.b().subtract(a).normalize().scale(.08));
                    d.spark(6,c,.2+t*1.8,0xc957ff,1-t);
                    d.spark(2,c,1.7-t,0xffc2ff,1-t);
                    if (d.detail(c)) for(int i=0;i<10;i++) {
                        Vec3 dust=c.add(StormDraw.radial(i*2.4,t*1.45)).add(0,t*Math.sin(i)*2,0);
                        d.spark(f.type()==ROCK?4:2,dust,.11,f.type()==ROCK?0x421955:0xfcaaff,1-t);
                    }
                }
                case FIELD -> {
                    d.floor(0,a,0,FIELD_RADIUS,t*1.7,0xcc66ff,1);
                    d.floor(1,a,1,FIELD_RADIUS*.85,-t*3,0x9e42ff,.85);
                    d.floor(0,a,2,FIELD_RADIUS*(1-t),t*6,0xffbaff,1);
                }
                case BEAM -> {
                    Vec3 b=f.b();
                    if (age>=AIM) d.spark(2,a,.95,0xffbaff,1-(age-AIM)/FADE);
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
        Vec3 delta=b.subtract(a);
        if (age<AIM) {
            double t=age/AIM;
            d.ray(a,b,.019+.014*t,t>.86?0xffffff:t>.45?0xff62f4:0x9b37e2,(.5+.4*t)*opacity);
            for(int i=0;i<3;i++) d.spark(2,a.add(delta.scale((t+i/3.)%1)),.18,0xffdbff,opacity);
            return;
        }
        double t=(age-AIM)/FADE, fade=opacity*(1-t), scale=1-t*t;
        d.ray(a,b,.7*scale,0xb342ff,.14*fade);
        d.ray(a,b,WIDTH*scale,0x170429,.64*fade);
        d.ray(a,b,.4*scale,0x6e10ba,.72*fade);
        d.ray(a,b,.225*scale,0xea37ec,.83*fade);
        d.ray(a,b,.09*scale,0xffedff,fade);
        if (!d.detail(a)) return;
        d.arc(a,b,.72*scale,0xff9bff,fade,Math.floor(age*2),16);
        Vec3 fork=a.add(delta.scale(.56));
        d.arc(fork,fork.add(delta.scale(.16)).add(0,1,0),.46,0xa24aff,fade,age*3,7);
        for(int i=0;i<4;i++)
            d.spark(6,a.add(delta.scale((t*1.5+i*.25)%1)),.53*scale,0xffceff,.77*fade);
    }
}
