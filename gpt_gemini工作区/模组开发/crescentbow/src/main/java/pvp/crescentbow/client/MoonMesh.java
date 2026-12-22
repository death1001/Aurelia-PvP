package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

final class MoonMesh {
    static final ResourceLocation WHITE = new ResourceLocation("crescentbow","textures/white.png");
    int light=15728880, alpha=255;
    final PoseStack pose;
    final VertexConsumer out;
    MoonMesh(PoseStack pose, VertexConsumer out) { this.pose = pose; this.out = out; }

    void vertex(double x,double y,double z,int color,float u,float v) {
        out.vertex(pose.last().pose(),(float)x,(float)y,(float)z)
            .color(color >> 16 & 255,color >> 8 & 255,color & 255,alpha)
            .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
            .normal(pose.last().normal(),0,0,1).endVertex();
    }

    void point(Vec3 v,int color){
        vertex(v.x,v.y,v.z,color,0,0);
    }

    // Closed tapered prism with contrasting edge faces.
    void blade(double x,double y,double u,double v,double root,double tip,double depth,int face,int rim){
        double len=Math.hypot(u-x,v-y);
        if(len<1e-5)return;
        pose.pushPose();
        pose.translate(x,y,0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(v-y,u-x)));
        for(int side=0;side<2;side++){
            vertex(0,-root,-depth,face,0,0);
            vertex(len,-tip,-depth,face,1,0);
            vertex(len,tip,-depth,face,1,1);
            vertex(0,root,-depth,face,0,1);
            vertex(0,root,-depth,rim,0,0);
            vertex(len,tip,-depth,rim,1,0);
            vertex(len,tip,depth,rim,1,1);
            vertex(0,root,depth,rim,0,1);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        }
        for(int i=0;i<2;i++){
            double a=i==0?root:tip,b=i*len;
            vertex(b,-a,-depth,rim,0,0);
            vertex(b,a,-depth,rim,1,0);
            vertex(b,a,depth,rim,1,1);
            vertex(b,-a,depth,rim,0,1);
        }
        pose.popPose();
    }

    void quad(double x,double y,double w,double h,int c) {
        vertex(x,y,0,c,0,1);
        vertex(x+w,y,0,c,1,1);
        vertex(x+w,y+h,0,c,1,0);
        vertex(x,y+h,0,c,0,0);
    }

    void rod(Vec3 a,Vec3 b,double width,int c) {
        Vec3 delta=b.subtract(a);
        float length=(float)delta.length();
        if(length<0.0001f)return;
        pose.pushPose();
        pose.translate(a.x,a.y,a.z);
        pose.mulPose(new Quaternionf().rotationTo(1,0,0,(float)delta.x/length,(float)delta.y/length,(float)delta.z/length));
        for(int i=0;i<4;i++){
            pose.pushPose();
            pose.translate(0,0,width/2);
            int shade = i==0 ? c : (c & 0xfefefe)/2 + (c & 0xfcfcfc)/4;
            quad(0,-width/2,length,width,shade);
            pose.popPose();
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
        }
        pose.popPose();
    }

    void line(double x,double y,double u,double v,double width,int c){
        rod(new Vec3(x,y,0),new Vec3(u,v,0),width,c);
    }

    void band(double r,double a,double span,int n,double width,int color){
        for(int i=0;i<n;i++){
            double u=a+span*i/n,v=a+span*(i+1)/n;
            vertex(r*Math.cos(u),r*Math.sin(u),0,color,0,0);
            vertex(r*Math.cos(v),r*Math.sin(v),0,color,1,0);
            vertex((r+width)*Math.cos(v),(r+width)*Math.sin(v),0,color,1,1);
            vertex((r+width)*Math.cos(u),(r+width)*Math.sin(u),0,color,0,1);
        }
    }

    void arc(double r,double from,double span,int count,double width,int c){
        for(int i=0;i<count;i++){
            double a=from+span*i/count,b=from+span*(i+1)/count;
            line(r*java.lang.Math.cos(a),r*java.lang.Math.sin(a),r*java.lang.Math.cos(b),r*java.lang.Math.sin(b),width,c);
        }
    }
}

