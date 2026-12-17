package abyss;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import static abyss.Client.smooth;

final class Sky {
    private static ResourceLocation fx(String file){
        return ResourceLocation.fromNamespaceAndPath("thegaze","textures/fx/gaze_"+file+".png");
    }
    private static final ResourceLocation HALO=fx("halo"),EYE=fx("eye_iris"),LID=fx("eyelid"),PUPIL=fx("pupil");
    private static final BufferBuilder b=Tesselator.getInstance().getBuilder();
    static void draw(RenderLevelStageEvent e,float t,float alpha){
        // AFTER_LEVEL supplies the projection stack in Forge 47.4.10.
        // Our sky is rotationally symmetric and the eye follows the viewer in yaw.
        PoseStack pose=new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(e.getCamera().getXRot()));
        var shader=RenderSystem.getShader();
        int tex=RenderSystem.getShaderTexture(0);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),
            test=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        pose.pushPose();
        try{
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            Matrix4f m=pose.last().pose();
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(int j=0;j<10;j++){
                float a=(j-1)*Mth.HALF_PI/9,d=j*Mth.HALF_PI/9;
                for(int i=0;i<48;i++){
                    float u=i*Mth.TWO_PI/48,v=(i+1)*Mth.TWO_PI/48;
                    dome(m,u,a,alpha);dome(m,u,d,alpha);dome(m,v,d,alpha);dome(m,v,a,alpha);
                }
            }
            flush();
            if(t<0)return;
            
            pose.mulPose(Axis.XP.rotationDegrees(36));
            pose.translate(0,0,-21);
            m=pose.last().pose();
            float open=smooth((t-15)/25)*smooth((112-t)/27);
            float fade=alpha*smooth(t/12)*smooth((115-t)/20);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            quad(m,HALO,0,0,24,19,fade);
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(t*.52f));
            quad(pose.last().pose(),HALO,0,0,21,21,fade*.44f);
            pose.popPose();
            RenderSystem.defaultBlendFunc();
            if(t>=15){
                float focus=smooth((t-37)/3);
                float jitter=focus*.085f*Mth.sin(t*2.8f);
                quad(m,EYE,jitter,0,13,10,fade);
                quad(m,PUPIL,jitter*2,jitter,3.1f-1.92f*focus,5.3f-focus,fade);
                float gap=.05f+open*7;
                quad(m,LID,0,gap+7,14,9,fade);
                quad(m,LID,0,-gap-7,14,-9,fade);
            }
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0,HALO);
            for(int i=0;i<87;i++){
                float x=(i*17.13f%52)-26,y=23-((i*31.77f+t*(.19f+i%5*.07f))%49);
                float w=.025f+i%3*.014f,h=.18f+i%6*.19f;
                vertex(m,x-w,y,0.48f,.41f,fade);vertex(m,x+w,y,.52f,.41f,fade);
                vertex(m,x+w,y-h,.52f,.59f,0);vertex(m,x-w,y-h,.48f,.59f,0);
            }
            flush();
        }finally{
            pose.popPose();
            RenderSystem.defaultBlendFunc();
            if(!blend)RenderSystem.disableBlend();
            if(cull)RenderSystem.enableCull();
            if(!test)RenderSystem.disableDepthTest();
            RenderSystem.depthMask(write);
            RenderSystem.setShaderTexture(0,tex);
            RenderSystem.setShader(()->shader);
        }
    }
    private static void dome(Matrix4f m,float u,float v,float alpha){
        float r=54*Mth.cos(v);
        b.vertex(m,r*Mth.cos(u),54*Mth.sin(v),r*Mth.sin(u)).color(0,0,0,(int)(alpha*255)).endVertex();
    }
    private static void quad(Matrix4f m,ResourceLocation tex,float x,float y,float w,float h,float alpha){
        RenderSystem.setShaderTexture(0,tex);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        vertex(m,x-w,y+h,0,0,alpha);vertex(m,x-w,y-h,0,1,alpha);
        vertex(m,x+w,y-h,1,1,alpha);vertex(m,x+w,y+h,1,0,alpha);
        flush();
    }
    private static void vertex(Matrix4f m,float x,float y,float u,float v,float a){
        b.vertex(m,x,y,0).uv(u,v).color(255,255,255,(int)(a*255)).endVertex();
    }
    private static void flush(){BufferUploader.drawWithShader(b.end());}
}

