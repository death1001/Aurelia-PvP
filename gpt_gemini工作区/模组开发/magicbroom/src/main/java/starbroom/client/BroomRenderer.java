package starbroom.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import starbroom.*;

public final class BroomRenderer extends EntityRenderer<MagicBroomEntity> {
    private static final ResourceLocation WOOD=MagicBroom.id("textures/entity/magic_broom.png");
    private static final RenderType SPARK=RenderType.eyes(MagicBroom.id("textures/fx/broom_spark.png"));
    private final BroomModel model=new BroomModel();
    public BroomRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.32f;}
    @Override public ResourceLocation getTextureLocation(MagicBroomEntity b){return WOOD;}
    @Override public void render(MagicBroomEntity b,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float time=b.tickCount+partial;
        float heading=Mth.rotLerp(partial,b.yRotO,b.getYRot());
        float pitch=Mth.lerp(partial,b.xRotO,b.getXRot());
        float bank=Mth.lerp(partial,b.previousBank,b.bank);
        pose.pushPose();
        pose.translate(0,.59+.014*Math.sin(time*.12),0);
        pose.mulPose(Axis.YP.rotationDegrees(-heading));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(-bank));
        model.setupAnim(b,0,0,time,0,0);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(WOOD)),light,OverlayTexture.NO_OVERLAY,1,1,1,1);
        var lines=buffers.getBuffer(RenderType.lightning());
        for(int i=0;i<40;i++){
            float a=i*Mth.TWO_PI/40+time*.055f,c=a+Mth.TWO_PI/40;
            if(i%10>7)continue;
            var matrix=pose.last().pose();
            for(int j=0;j<4;j++){
                float angle=j==0||j==3?a:c,radius=j<2?.214f:.226f;
                lines.vertex(matrix,Mth.cos(angle)*radius,Mth.sin(angle)*radius,-.68f).color(88,233,255,160).endVertex();
            }
        }
        pose.popPose();
        Vec3 tail=BroomClient.tail(heading,pitch);
        Vec3 origin=b.getPosition(partial);
        var history=BroomClient.TRAILS.get(b);
        if(history!=null&&history.size()>1){
            for(int strand=0;strand<3;strand++){
                Vec3 previous=tail,offset=Vec3.ZERO;
                int n=0;
                for(Vec3 point:history){
                    if(n++==0)continue;
                    Vec3 next=point.subtract(origin);
                    if(next.distanceToSqr(previous)>16)break;
                    float fade=1-n/13f;
                    float phase=time*.29f-n*.73f+strand*Mth.TWO_PI/3;
                    Vec3 across=Vec3.directionFromRotation(0,heading+90);
                    Vec3 shift=across.scale(.087*Mth.cos(phase)).add(0,.087*Mth.sin(phase),0);
                    Vec3 width=across.add(0,1,0).scale(.022*fade);
                    int rgb=strand==0?0x51faff:strand==1?0xb365ff:0xffc765;
                    if(next.distanceToSqr(previous)>.002){
                        Vec3 start=previous.add(offset),end=next.add(shift);
                        for(Vec3 v:new Vec3[]{start.subtract(width),start.add(width),end.add(width),end.subtract(width)})
                            lines.vertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                                .color(rgb>>16,(rgb>>8)&255,rgb&255,(int)(fade*155)).endVertex();
                    }
                    previous=next;offset=shift;
                }
            }
        }
        var spark=buffers.getBuffer(SPARK);
        star(pose,spark,tail,.19f+.035f*Mth.cos(time*.28f),time*2);
        for(int i=0;i<3;i++){
            float angle=time*.08f+i*Mth.TWO_PI/3;
            Vec3 v=new Vec3(.22*Mth.cos(angle),.22*Mth.sin(angle),-.68)
                .xRot(-pitch*Mth.DEG_TO_RAD).yRot(-heading*Mth.DEG_TO_RAD).add(0,.59,0);
            star(pose,spark,v,.077f,-time*3);
        }
        super.render(b,yaw,partial,pose,buffers,light);
    }
    private void star(PoseStack pose,VertexConsumer out,Vec3 pos,float r,float angle){
        pose.pushPose();
        pose.translate(pos.x,pos.y,pos.z);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        for(int i=0;i<4;i++){
            int u=i>1?1:0,v=i==0||i==3?0:1;
            out.vertex(pose.last().pose(),(2*u-1)*r,(1-2*v)*r,0).color(255,255,255,255).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(pose.last().normal(),0,1,0).endVertex();
        }
        pose.popPose();
    }
}