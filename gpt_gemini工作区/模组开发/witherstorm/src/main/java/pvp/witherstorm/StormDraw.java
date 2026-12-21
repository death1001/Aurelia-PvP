package pvp.witherstorm;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static java.lang.Math.*;

final class StormDraw {
    static final double TAU=2*PI;
    private static final class Layer extends RenderType {
        private Layer() {
            super("witherstorm", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
        }
        static final RenderType FX = create("witherstorm_fx", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath("witherstorm","textures/vfx/wither_storm.png"),true,false))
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
    boolean local;
    private int remaining=4096;

    StormDraw(PoseStack pose, Camera camera, boolean first) {
        matrix=pose.last().pose();
        eye=camera.getPosition();
        right=new Vec3(new Vector3f(1,0,0).rotate(camera.rotation()));
        up=new Vec3(new Vector3f(0,1,0).rotate(camera.rotation()));
        this.first=first;
        out=BUFFERS.getBuffer(Layer.FX);
    }

    void finish() { BUFFERS.endBatch(Layer.FX); }
    boolean near(Vec3 p) { return remaining>0 && eye.distanceToSqr(p)<96*96; }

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
        float u=((tile%4)*512+.5f)/2048, v=((tile/4)*512+.5f)/2048, s=511f/2048;
        int alpha=(int)(255*min(1,opacity));
        vertex(a,u,v,color,alpha);
        vertex(b,u+s,v,color,alpha);
        vertex(c,u+s,v+s,color,alpha);
        vertex(d,u,v+s,color,alpha);
    }

    private void plane(int tile,Vec3 p,Vec3 x,Vec3 y,int color,double alpha) {
        quad(tile,p.subtract(x).add(y),p.add(x).add(y),p.add(x).subtract(y),
            p.subtract(x).subtract(y),color,alpha);
    }

    void floor(int tile,Vec3 p,int layer,double r,double angle,int color,double alpha) {
        if (alpha<=0 || r<.01) return;
        double size=r*255.5/251.5;
        plane(tile,p.add(0,.030+layer*.015,0),radial(angle,size),radial(angle+PI/2,size),color,alpha);
    }

    static Vec3 radial(double angle,double r) { return new Vec3(r*cos(angle),0,r*sin(angle)); }

    void spark(int tile,Vec3 p,double size,int color,double alpha) {
        if (local && eye.distanceToSqr(p)<2.56) alpha*=.18;
        plane(tile,p,right.scale(size),up.scale(size),color,alpha);
    }

    boolean detail(Vec3 p) { return remaining>128 && eye.distanceToSqr(p)<32*32; }

    void ring(int tile,Vec3 p,double size,double angle,double squash,int rgb,double alpha) {
        Vec3 x=right.scale(cos(angle)).add(up.scale(sin(angle))).scale(size);
        Vec3 y=up.scale(cos(angle)).subtract(right.scale(sin(angle))).scale(size*squash);
        plane(tile,p,x,y,rgb,alpha);
    }

    void arc(Vec3 a,Vec3 b,double width,int rgb,double opacity,double phase,int count) {
        Vec3 axis=b.subtract(a), side=axis.cross(eye.subtract(a)).normalize();
        if (side.lengthSqr()<.01) side=right;
        Vec3 tangent=side.cross(axis).normalize();
        Vec3 prev=a;
        for (int i=1;i<=count;i++) {
            double t=i/(double)count, theta=phase+i*2.41;
            Vec3 next=a.add(axis.scale(t)).add(side.scale(sin(theta)*width*sin(PI*t)))
                .add(tangent.scale(cos(3*theta)*width*.7*sin(PI*t)));
            Vec3 w=side.scale(.028);
            quad(3,prev.add(w),next.add(w),next.subtract(w),prev.subtract(w),rgb,opacity);
            prev=next;
        }
    }

    void ray(Vec3 a,Vec3 b,double radius,int color,double alpha) {
        Vec3 axis=b.subtract(a).normalize();
        Vec3 side=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=axis.cross(side);
        Vec3 prev=side.scale(radius);
        int sides=detail(a)?10:5;
        for (int i=1;i<=sides;i++) {
            double theta=TAU*i/sides;
            Vec3 v=side.scale(radius*cos(theta)).add(up.scale(radius*sin(theta)));
            quad(3,a.add(prev),b.add(prev),b.add(v),a.add(v),color,alpha);
            prev=v;
        }
    }
}
