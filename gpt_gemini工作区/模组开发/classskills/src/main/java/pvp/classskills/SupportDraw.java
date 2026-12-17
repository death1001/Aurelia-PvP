package pvp.classskills;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static java.lang.Math.*;

final class SupportDraw {
    static final int SUN=0, AEGIS=1, SKY=2, COMPASS=3, LIFE=4, SEAL=5, FANG=6, RAGE=7,
        RING=8, STAR=9, GEM=10, COLUMN=11, BEAM=12, LINK=13, GLOW=14, HALO=15;
    static final double TAU=2*PI;
    private static final class Layer extends RenderType {
        private Layer() {
            super("support", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
        }
        static final RenderType FX = create("classskills_support", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath("classskills","textures/vfx/support.png"),true,false))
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
    private boolean local;
    private int remaining=4096;

    SupportDraw(PoseStack pose, Camera camera, boolean first) {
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
    boolean near(Vec3 p) { return remaining>0 && eye.distanceToSqr(p)<96*96; }
    boolean close(Vec3 p) { return first && eye.distanceToSqr(p)<9; }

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
        if (local || (first && eye.distanceToSqr(p)<1.6)) alpha*=.18;
        plane(tile,p,right.scale(size),up.scale(size),color,alpha);
    }

    void column(Vec3 p,double radius,double height,int color,double alpha) {
        if (alpha<.01) return;
        if (local || close(p)) alpha*=.18;
        Vec3 a=p.add(radius,0,0);
        for (int i=1;i<=20;i++) {
            Vec3 b=p.add(radial(i*TAU/20,radius));
            quad(COLUMN,a.add(0,height,0),b.add(0,height,0),b,a,color,alpha);
            a=b;
        }
    }

    void strip(int tile,Vec3 a,Vec3 b,double width,int color,double alpha) {
        Vec3 side=b.subtract(a).cross(eye.subtract(a)).normalize().scale(width);
        if (local || first && (eye.distanceToSqr(a)<2 || eye.distanceToSqr(b)<2)) alpha*=.2;
        quad(tile,a.add(side),b.add(side),b.subtract(side),a.subtract(side),color,alpha);
    }
}
