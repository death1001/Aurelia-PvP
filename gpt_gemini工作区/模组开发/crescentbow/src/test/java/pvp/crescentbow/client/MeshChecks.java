package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import java.io.*;
import java.util.*;

public class MeshChecks implements VertexConsumer {
    private float x,y,z;
    private int color,count,alpha;
    private PrintWriter output;
    public VertexConsumer vertex(double x,double y,double z){
        if(!Double.isFinite(x+y+z)||Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))>3)
            throw new AssertionError("Invalid vertex");
        this.x=(float)x; this.y=(float)y; this.z=(float)z;
        return this;
    }
    public VertexConsumer color(int r,int g,int b,int a){alpha=a;color=r*65536+g*256+b;return this;}
    public VertexConsumer uv(float u,float v){return this;}
    public VertexConsumer overlayCoords(int u,int v){return this;}
    public VertexConsumer uv2(int u,int v){return this;}
    public VertexConsumer normal(float x,float y,float z){return this;}
    public void defaultColor(int r,int g,int b,int a){}
    public void unsetDefaultColor(){}
    public void endVertex(){
        if(output!=null)output.println(x+" "+y+" "+z+" "+color+" "+alpha);
        count++;
    }
    public static void verify() throws Exception {
        for(var view:List.of(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,ItemDisplayContext.FIXED,ItemDisplayContext.GROUND)){
            for(int phase=0;phase<=4;phase++){
                MeshChecks data=new MeshChecks();
                PoseStack pose=new PoseStack();
                if(view==ItemDisplayContext.FIXED){
                    data.output=new PrintWriter("build/rig"+phase+".txt");
                    pose.mulPose(Axis.YP.rotationDegrees(19));
                    pose.mulPose(Axis.ZP.rotationDegrees(45));
                }
                MoonRig.draw(new MoonMesh(pose,data),view,15728880,phase,new double[]{0,.2,.7,1,1}[phase],0,18);
                if(data.output!=null)data.output.close();
                if(!pose.clear() || data.count<100 || data.count%4!=0)throw new AssertionError("Unbalanced mesh");
            }
        }
        System.out.println("25 bow meshes passed");
        for(int i=0;i<=100;i++){
            double q=i*.01,d=MoonRig.nock(3,q,0);
            if(Math.abs(MoonRig.halfLength(d,MoonRig.flexion(d))-MoonRig.halfLength(3.6,0))>.002)
                throw new AssertionError("bowstring length "+d);
            for(int kind:new int[]{1,11,12,13,14}){
                float value=LunarMotion.sample(kind,q);
                if(!Float.isFinite(value)||Math.abs(value)>1.001 || (i==100 && Math.abs(value)>.001))
                    throw new AssertionError("bad joint sample "+kind);
                if(kind<12)continue;
                PoseStack pose=new PoseStack();
                pose.scale(.15f,.15f,.15f);
                MeshChecks data=new MeshChecks();
                SkyArt.salvo(new MoonMesh(pose,data),kind,3,new net.minecraft.world.phys.Vec3(0,1,0),q,i%3);
                if(!pose.clear() || data.count%4!=0 || data.count==0)throw new AssertionError("salvo");
            }
        }
        System.out.println("101 string lengths, 505 keyframes and 303 shot effects passed");
        int samples=0;
        for(int lod=0;lod<=2;lod++){
            if(SkyArt.quality(2-lod,10,1)!=lod || SkyArt.quality(2-lod,2600,1)!=0)throw new AssertionError();
            for(int stage=0;stage<=5;stage++)for(int i=0;i<=10;i++){
                double q=i*.1;
                PoseStack pose=new PoseStack();
                pose.scale(.08f,.08f,.08f);
                MeshChecks data=new MeshChecks();
                MoonMesh mesh=new MoonMesh(pose,data);
                boolean sample=lod==2 && i==5;
                if(sample)data.output=new PrintWriter("build/sky"+stage+".txt");
                SkyArt.sky(mesh,stage,11,q,10+i,lod);
                if(sample){
                    data.output.close();
                    data.output=new PrintWriter("build/mirror.txt");
                }
                SkyArt.mirror(mesh,q,i%2==0,lod);
                if(sample){
                    data.output.close();
                    data.output=new PrintWriter("build/wings.txt");
                }
                SkyArt.wings(mesh,q,10+i,.2,q,1-q,lod);
                if(sample)data.output.close();
                if(!pose.clear() || data.count%4!=0 || data.count<100 || data.count>5000)
                    throw new AssertionError("VFX mesh "+data.count);
                samples++;
            }
        }
        System.out.println(samples+" VFX samples passed");
        int previous=0;
        for(int quality=0;quality<3;quality++){
            int peak=0;
            for(int frame=0;frame<90;frame++){
                PoseStack pose=new PoseStack();
                pose.scale(.075f,.075f,.075f);
                MeshChecks data=new MeshChecks();
                MoonMesh m=new MoonMesh(pose,data);
                for(int player=0;player<12;player++){
                    double t=frame+player,q=(t%15)/15.0;
                    SkyArt.wings(m,q,t,player,.8,.2,quality);
                    m.alpha=255;
                    SkyArt.mirror(m,q,player%2==0,quality);
                    m.alpha=255;
                    SkyArt.sky(m,(frame/15)%6,11,q,t,quality);
                }
                if(!pose.clear())throw new AssertionError("pose stack leak");
                peak=Math.max(peak,data.count);
            }
            if(peak<=previous)throw new AssertionError("LOD does not reduce vertex count");
            previous=peak;
            System.out.println("12 sets of wings, mirrors and sky disks, LOD "+quality+" peak vertices "+peak);
        }
    }
}
