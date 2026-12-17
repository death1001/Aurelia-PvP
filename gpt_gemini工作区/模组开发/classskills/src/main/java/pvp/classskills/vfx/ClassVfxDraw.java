package pvp.classskills.vfx;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static java.lang.Math.*;

final class ClassVfxDraw {
    static final int IRON=0, HEX=1, FAULT=2, BLADE=3, SNOW=4, VORTEX=5, ZODIAC=6, ARROWS=7,
        RING=8, STAR=9, GEM=10, COLUMN=11, BEAM=12, THORN=13, GLOW=14, EYE=15,
        DASH=16, SHIELD=17, CORE=18, WINGS=19;
    static final int GOLD=0xffbb42, WHITE=0xffffff, FIRE=0xff5721, RED=0xff183b,
        ICE=0x78edff, BLUE=0x459aff, PURPLE=0xb474ff, GREEN=0x35ffa6;
    static final Vec3 Y=new Vec3(0,1,0);
    static double unit(double x) { return max(0,min(1,x)); }
    static double ease(double x) { return 1-pow(1-unit(x),3); }
    static Vec3 side(Vec3 n) {
        return abs(n.y)>.999 ? new Vec3(1,0,0) : n.cross(Y).normalize();
    }
    static final double TAU=2*PI;
    private static final class Layer extends RenderType {
        private Layer() {
            super("classes", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
        }
        static final RenderType FX = create("classskills_classes", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath("classskills","textures/vfx/classes.png"),true,false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                .createCompositeState(false));
    }

    private static final MultiBufferSource.BufferSource BUFFERS =
        MultiBufferSource.immediate(new BufferBuilder(262144));
    private final Matrix4f matrix;
    private final VertexConsumer out;
    private final Vec3 eye, right, up;
    private final boolean first;
    private boolean local, ground;
    private int remaining=4096;

    ClassVfxDraw(PoseStack pose, Camera camera, boolean first) {
        matrix=pose.last().pose();
        eye=camera.getPosition();
        right=new Vec3(new Vector3f(1,0,0).rotate(camera.rotation()));
        up=new Vec3(new Vector3f(0,1,0).rotate(camera.rotation()));
        this.first=first;
        out=BUFFERS.getBuffer(Layer.FX);
    }

    void target(net.minecraft.world.entity.Entity entity) {
        local=first && entity!=null && entity==net.minecraft.client.Minecraft.getInstance().player;
    }

    void finish() { BUFFERS.endBatch(Layer.FX); }
    boolean near(Vec3 p) { return remaining>0 && eye.distanceToSqr(p)<3.246*96; }
    boolean close(Vec3 p) { return first && eye.distanceToSqr(p)<3.24; }

    private void vertex(Vec3 p,float u,float v,int rgb,int alpha) {
        out.vertex(matrix,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).uv(u,v)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(0,1,0).endVertex();
    }

    // Half-texel margins prevent bilinear sampling from neighbouring sprites.
    private void quad(int tile,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double opacity) {
        if (remaining<=0 || opacity<.004) return;
        remaining--;
        if (!ground && first && (local || close(a) || close(b) || close(c) || close(d))) opacity*=.2;
        float u=((tile%4)*512+.5f)/2048, v=((tile/4)*512+.5f)/2560, s=511f/2048, h=511f/2560;
        int alpha=(int)(255*min(1,opacity));
        vertex(a,u,v,color,alpha);
        vertex(b,u+s,v,color,alpha);
        vertex(c,u+s,v+h,color,alpha);
        vertex(d,u,v+h,color,alpha);
    }

    void plane(int tile,Vec3 p,Vec3 x,Vec3 y,int color,double alpha) {
        boolean saved=local;
        local |= close(p);
        quad(tile,p.subtract(x).add(y),p.add(x).add(y),p.add(x).subtract(y),
            p.subtract(x).subtract(y),color,alpha);
        local=saved;
    }

    void floor(int tile,Vec3 p,int layer,double r,double angle,int color,double alpha) {
        if (alpha<=0 || r<.01) return;
        double size=r*255.5/251.5;
        ground=true;
        plane(tile,p.add(0,.030+layer*.015,0),radial(angle,size),radial(angle+PI/2,size),color,alpha);
        ground=false;
    }

    static Vec3 radial(double angle,double r) { return new Vec3(r*cos(angle),0,r*sin(angle)); }

    void billboard(int tile,Vec3 p,double size,double angle,int color,double alpha) {
        Vec3 x=right.scale(size*cos(angle)).add(up.scale(size*sin(angle)));
        Vec3 y=up.scale(size*cos(angle)).subtract(right.scale(size*sin(angle)));
        plane(tile,p,x,y,color,alpha);
    }

    void spark(int tile,Vec3 p,double size,int color,double alpha) {

        plane(tile,p,right.scale(size),up.scale(size),color,alpha);
    }

    void column(Vec3 p,double radius,double height,int color,double alpha) {
        if (alpha<.01) return;

        Vec3 a=p.add(radius,0,0);
        for (int i=1;i<=20;i++) {
            Vec3 b=p.add(radial(i*TAU/20,radius));
            boolean saved=local;
            local |= close(a.add(0,max(0,min(height,eye.y-a.y)),0));
            quad(COLUMN,a.add(0,height,0),b.add(0,height,0),b,a,color,alpha);
            local=saved;
            a=b;
        }
    }

    void strip(int tile,Vec3 a,Vec3 b,double width,int color,double alpha) {
        Vec3 axis=b.subtract(a);
        if (axis.lengthSqr()<1e-9) return;
        Vec3 offset=eye.subtract(a);
        Vec3 side=axis.cross(offset).normalize().scale(width);
        if (side.lengthSqr()<1e-12) side=right.scale(width);
        boolean saved=local;
        local |= close(a.add(axis.scale(unit(offset.dot(axis)/axis.lengthSqr()))));

        quad(tile,a.add(side),b.add(side),b.subtract(side),a.subtract(side),color,alpha);
        local=saved;
    }

    void flash(Vec3 p,double size,int color,double alpha) {
        spark(GLOW,p,size*1.6,color,alpha);
        spark(STAR,p,size,WHITE,alpha);
    }

    void burst(Vec3 p,double u,double radius,int n,int color) {
        if (u<0 || u>=1) return;
        for (int i=0;i<n;i++) {
            double f=(i*.618034)%1;
            Vec3 q=p.add(radial(i*2.4,radius*ease(u)*(.45+.55*f)))
                .add(0,.14+sin(PI*u)*(.65+1.8*f),0);
            spark(i%3==0?STAR:GEM,q,.08+.16*f,color,1-u*u);
        }
    }

    void orbit(int tile,Vec3 p,double r,double angle,double tilt,int color,double alpha) {
        Vec3 a=radial(angle,r), b=radial(angle+PI/2,r*cos(tilt)).add(0,r*sin(tilt),0);
        plane(tile,p,a,b,color,alpha);
    }

    void trail(ClassVfxRenderer.ActiveVfx v,Vec3 pos,float pt,Vec3 offset,int color,int edge) {
        Vec3 prev=pos.add(offset);
        for (int i=0;i+1<v.history.size();i++) {
            Vec3 q=v.history.get(i+1).lerp(v.history.get(i),pt).add(offset);
            double w=1-i/8.0, speed=q.distanceTo(prev);
            if (speed>.12 && speed<4) {
                strip(BEAM,prev,q,.29*w,color,w);
                strip(BEAM,prev.add(0,.055,0),q.add(0,.055,0),.07*w,edge,w);
                spark(GLOW,q,.32,color,.6*w);
            }
            prev=q;
        }
    }
}
