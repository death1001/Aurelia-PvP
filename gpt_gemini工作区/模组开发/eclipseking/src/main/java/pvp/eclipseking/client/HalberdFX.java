package pvp.eclipseking.client;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.KingSync;

/** One short ribbon shell per action; no per-tick entities, no framebuffer, no broad particle spam. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class HalberdFX {
    static RenderType layer(String path){return RenderType.entityTranslucent(new ResourceLocation("eclipseking","textures/fx/"+path+".png"));}
    static final RenderType EDGE=layer("halberd_edge"),LION=layer("lion_ward");
    static void v(PoseStack s,VertexConsumer b,float x,float y,float z,float u,float v,int a){
        b.vertex(s.last().pose(),x,y,z).color(255,255,255,a).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
          .uv2(LightTexture.FULL_BRIGHT).normal(s.last().normal(),0,1,0).endVertex();
    }
    static void quad(PoseStack s,VertexConsumer b,float[] a,float[] c,float[] d,float[] e,int alpha){
        v(s,b,a[0],a[1],a[2],0,0,alpha);v(s,b,c[0],c[1],c[2],1,0,alpha);
        v(s,b,d[0],d[1],d[2],1,1,alpha);v(s,b,e[0],e[1],e[2],0,1,alpha);
    }
    static float[] p(double x,double y,double z){return new float[]{(float)x,(float)y,(float)z};}
    static float[] arc(double a,double r,double y){return p(Math.sin(a)*r,y,Math.cos(a)*r);}
    static void ring(PoseStack s,VertexConsumer b,double lo,double hi,double r,double thick,double base,double tilt,int alpha){
        int n=32;
        for(int i=0;i<n;i++){
            double u=i/(double)n,w=(i+1)/(double)n,a=Math.toRadians(lo+(hi-lo)*u),z=Math.toRadians(lo+(hi-lo)*w);
            double l=base+tilt*(u-.5),h=base+tilt*(w-.5);
            double wa=thick*(.14+.86*Math.sin(Math.PI*u)),wb=thick*(.14+.86*Math.sin(Math.PI*w));
            quad(s,b,arc(a,r-wa,l+wa*.45),arc(z,r-wb,h+wb*.45),arc(z,r+wb,h-wb*.45),arc(a,r+wa,l-wa*.45),alpha);
        }
    }
    static void crack(PoseStack s,VertexConsumer b,double x,double z,double X,double Z,double w,int a){
        double h=.075;
        quad(s,b,p(x-w,h,z),p(X-w*.3,h,Z),p(X+w*.3,h,Z),p(x+w,h,z),a);
    }
    static float clamp(float f){return Mth.clamp(f,0,1);}
    
}