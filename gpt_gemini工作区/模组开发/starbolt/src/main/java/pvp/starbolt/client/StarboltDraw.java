package pvp.starbolt.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import pvp.starbolt.StarboltMod;

final class StarboltDraw {
    static final int JADE=0x4df7d4, GOLD=0xffe066, LILAC=0xa573ff, WHITE=0xffffff;
    static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
    static final ResourceLocation BOLT=new ResourceLocation(StarboltMod.ID,"textures/entity/starbolt_arrow.png");
    private static final class Surface extends RenderType {
        private Surface(){
            super("starbolt_radiance",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});
        }
        static RenderType translucent(ResourceLocation texture){
            return create("starbolt_radiance",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,16384,false,false,
                CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                    .setTextureState(new TextureStateShard(texture,true,false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL)
                    .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(false));
        }
    }
    enum Layer {
        HALO,PLUME,NOVA0,NOVA1,NOVA2,NOVA3,NOVA4,NOVA5,RING,TETHER,BURST,SHARD,TRAIL,WING,ARROW;
        final RenderType type,shaderType;
        final BufferBuilder builder=new BufferBuilder(8192);
        final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(builder);
        Layer(){
            ResourceLocation tex=name().equals("ARROW") ? BOLT :
                new ResourceLocation(StarboltMod.ID,"textures/effect/"+name().toLowerCase(java.util.Locale.ROOT)+".png");
            type=Surface.translucent(tex);
            shaderType=RenderType.entityTranslucent(tex,false);
        }
    }
    final Vec3 eye,look;
    final Matrix4f matrix;
    final boolean first;
    double opacity=1;
    final boolean shaders=StarboltVfxRenderer.SHADERS.getAsBoolean();
    StarboltDraw(PoseStack pose,Vec3 camera,Vec3 direction){
        matrix=pose.last().pose();
        eye=camera;
        look=direction;
        first=Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }
    void finish(){
        for(Layer layer:Layer.values()) layer.batch.endBatch();
    }
    void vertex(VertexConsumer v,Vec3 p,float u,float t,int color,double alpha){
        if(shaders) {
            double k=.32+.48*Math.max(0,Math.min(1,alpha*opacity));
            color=((int)((color>>16)*k)<<16)|((int)(((color>>8)&255)*k)<<8)|(int)((color&255)*k);
        }
        v.vertex(matrix,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .color(color>>16,(color>>8)&255,color&255,(int)(255*Math.min(1,Math.max(0,alpha))*opacity))
            .uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }
    void quad(Layer layer,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double start,double end){
        if(Math.max(start,end)<=0) return;
        VertexConsumer out=layer.batch.getBuffer(shaders?layer.shaderType:layer.type);
        vertex(out,a,0,0,color,start);
        vertex(out,b,1,0,color,end);
        vertex(out,c,1,1,color,end);
        vertex(out,d,0,1,color,start);
    }
    static Vec3 side(Vec3 axis){
        return (Math.abs(axis.y)>.97 ? X : UP).cross(axis).normalize();
    }
    static Vec3 radial(Vec3 axis,double angle){
        Vec3 u=side(axis);
        return u.scale(Math.cos(angle)).add(axis.cross(u).scale(Math.sin(angle)));
    }
    void panel(Layer l,Vec3 p,Vec3 u,Vec3 v,int color,double alpha){
        quad(l,p.subtract(u).add(v),p.add(u).add(v),p.add(u).subtract(v),p.subtract(u).subtract(v),color,alpha,alpha);
    }
    void disc(Layer l,Vec3 p,Vec3 axis,double r,double spin,int color,double alpha){
        if(alpha<=0 || r<=0) return;
        Vec3 u=radial(axis,spin).scale(r);
        panel(l,p,u,axis.cross(u),color,alpha);
    }
    void floor(Layer l,Vec3 p,int height,double radius,double angle,int color,double alpha){
        disc(l,p.add(0,.030+.015*height,0),UP,radius,angle,color,alpha);
    }
    void beam(Vec3 a,Vec3 b,double width,int color,double start,double end){
        Vec3 normal=b.subtract(a).cross(eye.subtract(a)).normalize().scale(width);
        quad(Layer.TRAIL,a.add(normal),b.add(normal),b.subtract(normal),a.subtract(normal),color,start,end);
    }
    // A shared four-sided bipyramid for the point, break fragments and magnetic spindle.
    void gem(Vec3 p,Vec3 axis,double length,double radius,double spin,int color,double alpha){
        Vec3 top=p.add(axis.scale(length)), bottom=p.subtract(axis.scale(length));
        Vec3 a=radial(axis,spin).scale(radius),b=axis.cross(a);
        for(int i=0;i<4;i++){
            VertexConsumer face=Layer.TRAIL.batch.getBuffer(shaders?Layer.TRAIL.shaderType:Layer.TRAIL.type);
            int tint=i%2==0?color:((color>>1)&0x7f7f7f);
            vertex(face,top,0,.5f,WHITE,alpha);
            vertex(face,p.add(a),1,.5f,tint,alpha);
            vertex(face,bottom,1,.5f,color,alpha);
            vertex(face,p.add(b),0,.5f,tint,alpha);
            Vec3 tmp=a; a=b; b=tmp.scale(-1);
        }
    }

    // Sample tick starts, then append the current interpolated head at render time.
    static final class Path {
        final java.util.ArrayDeque<Vec3> points=new java.util.ArrayDeque<>(8);
        void sample(Vec3 p){
            if(!points.isEmpty() && points.peekFirst().distanceToSqr(p)>100) points.clear();
            if(points.size()==8) points.removeLast();
            points.addFirst(p);
        }
        void render(StarboltDraw d,Vec3 head,Vec3 offset,double width,int color,double alpha,double pt){
            Vec3 prev=head.add(offset), edge=null;
            double last=alpha;
            int i=0;
            for(Vec3 sample:points){
                Vec3 next=sample.add(offset);
                double fade=alpha*Math.max(0,1-(i++ + pt)/7);
                if(prev.distanceToSqr(next)<1e-8) continue;
                Vec3 normal=next.subtract(prev).cross(d.eye.subtract(prev)).normalize().scale(width);
                if(edge==null) edge=normal;
                if(edge.dot(normal)<0) normal=normal.scale(-1);
                d.quad(Layer.TRAIL,prev.add(edge),next.add(normal),next.subtract(normal),prev.subtract(edge),color,last,fade);
                prev=next;
                edge=normal;
                last=fade;
            }
        }
    }
}





