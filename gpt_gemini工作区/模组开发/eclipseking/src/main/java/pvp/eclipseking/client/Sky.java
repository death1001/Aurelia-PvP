package pvp.eclipseking.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.io.IOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

// Client only. One cached unit sphere; the sky shader operates in world direction,
// never screen coordinates. AFTER_SKY is before opaque terrain and entities.
final class Sky {
    private static final ResourceLocation NOISE=ResourceLocation.fromNamespaceAndPath("eclipseking","textures/fx/sky_noise.png");
    private static ShaderInstance shader;
    private static VertexBuffer dome;
    static boolean available(){return shader!=null;}
    static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath("eclipseking","eclipse_sky"),DefaultVertexFormat.POSITION),s->shader=s);
    }
    private static void vertex(BufferBuilder b,double lon,double lat) {
        double r=Math.cos(lat);
        b.vertex(r*Math.sin(lon),Math.sin(lat),r*Math.cos(lon)).endVertex();
    }
    private static VertexBuffer mesh() {
        if(dome!=null)return dome;
        var b=new BufferBuilder(98304);
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION);
        final int rows=20,cols=48;
        for(int j=0;j<rows;j++) for(int i=0;i<cols;i++){
            double u=2*Math.PI*i/cols,v=2*Math.PI*(i+1)/cols;
            double a=Math.PI*(j/(double)rows-.5),d=Math.PI*((j+1)/(double)rows-.5);
            if(j!=0){vertex(b,u,a);vertex(b,v,a);vertex(b,v,d);}
            if(j!=rows-1){vertex(b,u,a);vertex(b,v,d);vertex(b,u,d);}
        }
        var vb=new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();vb.upload(b.end());VertexBuffer.unbind();dome=vb;return vb;
    }
    static void draw(RenderLevelStageEvent e,float age,float alpha,float seconds,boolean late) {
        if(shader==null||alpha<=0||e.getCamera().getFluidInCamera()!=FogType.NONE)return;
        var previous=RenderSystem.getShader(); int tex=RenderSystem.getShaderTexture(0),depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),
            depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int sr=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dr=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
            sa=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),da=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        try{
            // Ignore camera translation ONLY; preserve yaw, pitch, roll, view-bob and projection.
            var view=late?new Matrix4f().set(new org.joml.Matrix3f(RenderSystem.getInverseViewRotationMatrix()).invert())
                         :new Matrix4f(e.getPoseStack().last().pose()).setTranslation(0,0,0);
            RenderSystem.disableCull(); RenderSystem.depthMask(false);
            // Iris/Photon writes its own sky in deferred composition. After its final pass
            // accept only far-plane pixels (the sky). Opaque geometry retains its depth.
            if(late){RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);}
            else RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            shader.safeGetUniform("SkyTime").set(seconds);
            shader.safeGetUniform("CastAge").set(age);
            shader.safeGetUniform("SkyMix").set(alpha);
            RenderSystem.setShaderTexture(0,NOISE);
            shader.setSampler("Sampler0",RenderSystem.getShaderTexture(0));
            var vb=mesh();vb.bind();vb.drawWithShader(view,e.getProjectionMatrix(),shader);
        }finally{
            VertexBuffer.unbind();RenderSystem.depthMask(write);RenderSystem.depthFunc(depthFunc);
            if(depth)RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            if(cull)RenderSystem.enableCull();else RenderSystem.disableCull();
            RenderSystem.blendFuncSeparate(sr,dr,sa,da);
            if(blend)RenderSystem.enableBlend();else RenderSystem.disableBlend();
            RenderSystem.setShaderTexture(0,tex);RenderSystem.setShader(()->previous);
        }
    }
}
