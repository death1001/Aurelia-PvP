package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import pvp.crescentbow.CrescentArrowEntity;
import static pvp.crescentbow.CrescentArrowEntity.*;

public final class CrescentArrowRenderer extends EntityRenderer<CrescentArrowEntity> {
    private static final int[] COLOR={0x639dff,0x59ecff,0xffbf38,0x79ffdf,0xb379ff,0xffdf92};
    private static final int WHITE=0xfffbe8;

    public CrescentArrowRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(CrescentArrowEntity e){return MoonMesh.WHITE;}

    @Override public void render(CrescentArrowEntity e,float yaw,float partial,PoseStack p,
                                 MultiBufferSource buffers,int light){
        int kind=e.getKind();
        if(kind<0 || kind>=COLOR.length)kind=0;
        int color=COLOR[kind];
        Vec3 dir=e.getDeltaMovement().normalize();
        if(dir.lengthSqr()<.5)return;
        Vec3 head=e.getPosition(partial);
        Vec3 eye=entityRenderDispatcher.camera.getPosition().subtract(head);
        boolean perfect=kind==KIND_PERFECT;
        double width=perfect?.125:kind==KIND_STARFALL?.085:.058;
        MoonMesh m=new MoonMesh(p,buffers.getBuffer(RenderType.entityCutoutNoCull(MoonMesh.WHITE)));
        p.pushPose();
        p.mulPose(new Quaternionf().rotationTo(1,0,0,(float)dir.x,(float)dir.y,(float)dir.z));
        p.mulPose(Axis.XP.rotation((e.tickCount+partial)*.31f));
        float size=perfect?1.25f:kind==KIND_FAN?.71f:1;
        p.scale(size,size,size);
        m.line(-.96,0,0,0,.043,color);
        int fins=kind==KIND_RICOCHET?3:kind==KIND_QUICK?2:4;
        for(int i=0;i<fins;i++){
            double span=perfect?.16:kind==KIND_STARFALL?.115:.08;
            m.blade(0,0,-.31,span,.008,.045,.018,WHITE,color);
            m.blade(-.16,.01,-.39,span,.055,.003,.015,color,WHITE);
            m.blade(-.68,0,-1,.095,.04,.008,.012,color,WHITE);
            if(perfect)m.blade(-.36,0,-.57,.14,.036,.001,.013,WHITE,color);
            p.mulPose(Axis.XP.rotationDegrees(360f/fins));
        }
        p.popPose();
        MoonMesh trail=new MoonMesh(p,buffers.getBuffer(RenderType.entityTranslucent(MoonMesh.WHITE)));
        Vec3 a=Vec3.ZERO, lastSide=null;
        int count=perfect?e.historySize():kind==KIND_STARFALL?4:3;
        if(eye.lengthSqr()>48*48)count=2;
        for(int i=0;i<count;i++){
            Vec3 sample=e.previousPoint(i);
            if(sample==null)break;
            Vec3 b=sample.subtract(head);
            Vec3 delta=b.subtract(a);
            if(delta.lengthSqr()>32*32)break;
            if(delta.lengthSqr()<1e-8)continue;
            Vec3 side=delta.cross(eye.subtract(a)).normalize();
            if(side.lengthSqr()<.5)side=delta.cross(Math.abs(delta.normalize().y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            if(lastSide!=null && side.dot(lastSide)<0)side=side.scale(-1);
            double k=1.0-i/(double)count;
            Vec3 start=lastSide==null?side.scale(width):lastSide;
            Vec3 end=side.scale(width*(count-i-1)/count);
            if(kind==KIND_RICOCHET && eye.lengthSqr()<32*32){
                Vec3 axis=delta.normalize();
                Vec3 up=axis.cross(side);
                Vec3 last=a.add(side.scale(.087*Math.cos((e.tickCount-i)*3.14))).add(up.scale(.087*Math.sin((e.tickCount-i)*3.14)));
                for(int j=1;j<=6;j++){
                    double u=j/6.0,angle=(e.tickCount-i-u)*3.14;
                    Vec3 point=a.lerp(b,u).add(side.scale(.087*Math.cos(angle))).add(up.scale(.087*Math.sin(angle)));
                    trail.alpha=(int)(210*k);
                    trail.rod(last,point,.016,color);
                    last=point;
                }
            }
            if(eye.lengthSqr()<32*32 && i<3)
                strip(trail,a,b,start.scale(2.45),end.scale(2.45),color,(int)(39*k));
            strip(trail,a,b,start,end,color,(int)(140*k));
            strip(trail,a,b,start.scale(.29),end.scale(.29),WHITE,(int)(245*k));
            a=b;
            lastSide=end;
        }
    }

    private static void strip(MoonMesh m,Vec3 a,Vec3 b,Vec3 x,Vec3 y,int color,int opacity){
        m.alpha=opacity;
        m.point(a.add(x),color);
        m.point(a.subtract(x),color);
        m.point(b.subtract(y),color);
        m.point(b.add(y),color);
    }
}
