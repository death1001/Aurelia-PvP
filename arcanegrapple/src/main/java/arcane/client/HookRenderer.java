package arcane.client;

import arcane.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

public final class HookRenderer extends EntityRenderer<GrappleHookEntity> {
    private static final ResourceLocation CLAW=Arcane.id("textures/entity/grapple_claw.png");
    private static final RenderType CHAIN=RenderType.eyes(Arcane.id("textures/fx/grapple_chain.png"));
    private static final ClawModel model=new ClawModel();
    public HookRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(GrappleHookEntity h){return CLAW;}
    @Override public boolean shouldRender(GrappleHookEntity h,Frustum f,double x,double y,double z){return true;}
    @Override public void render(GrappleHookEntity h,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var c=GrappleClient.cables.get(h.getEntityData().get(GrappleHookEntity.OWNER));
        if(c!=null&&c.data.hook()==h.getId())draw(c,h,h.getPosition(partial),partial,pose,buffers);
    }
    // Owner tracking can outlive vanilla tracking of the distant anchor chunk.
    static void fallback(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var buffers=mc.renderBuffers().bufferSource();
        boolean any=false;
        for(var c:GrappleClient.cables.values()){
            if(mc.level.getEntity(c.data.hook()) instanceof GrappleHookEntity)continue;
            draw(c,null,e.getCamera().getPosition(),e.getPartialTick(),e.getPoseStack(),buffers);
            any=true;
        }
        if(any){buffers.endBatch(CHAIN);buffers.endBatch(RenderType.entityCutoutNoCull(CLAW));}
    }
    private static void draw(GrappleClient.Cable c,GrappleHookEntity hook,Vec3 origin,float partial,PoseStack pose,MultiBufferSource buffers){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(c.data.owner()) instanceof LivingEntity owner))return;
        var camera=mc.gameRenderer.getMainCamera();
        boolean first=owner==mc.player&&mc.options.getCameraType().isFirstPerson();
        int hand=(owner.getMainArm()==HumanoidArm.RIGHT?1:-1)*(c.data.off()?-1:1);
        Vec3 forward=owner.getViewVector(partial);
        Vec3 right=Vec3.directionFromRotation(0,owner.getViewYRot(partial)+90);
        Vec3 start=first?camera.getPosition().add(forward.scale(.66)).add(right.scale(.28*hand))
            .add(right.cross(forward).scale(-.19)):
            owner.getEyePosition(partial).add(right.scale(hand*.36)).add(0,-.38,0).add(forward.scale(.46));
        Vec3 tip=c.tip(partial),d=c.data.direction();
        Vec3 line=tip.subtract(start);
        double length=line.length();
        float age=owner.tickCount+partial;
        if(length>.12){
            Vec3 width=line.cross(camera.getPosition().subtract(start)).normalize();
            if(width.lengthSqr()<.01)width=right;
            var out=buffers.getBuffer(CHAIN);
            float scroll=c.data.state()==S2CCablePacket.State.PULLING?age*.82f:age*.14f;
            Vec3 a=start.subtract(origin),b=tip.subtract(origin);
            ribbon(out,pose,a,b,width.scale(.068),scroll,(float)length,0x18caff);
            ribbon(out,pose,a,b,width.scale(.021),scroll,(float)length,0xffffff);
        }
        pose.pushPose();
        Vec3 at=tip.subtract(origin).subtract(d.scale(.13));
        pose.translate(at.x,at.y,at.z);
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(d.x,d.z)));
        pose.mulPose(Axis.XP.rotation((float)-Math.asin(Math.max(-1,Math.min(1,d.y)))));
        model.setupAnim(hook,0,0,c.data.state()==S2CCablePacket.State.EXTENDING?age:0,0,0);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(CLAW)),15728880,OverlayTexture.NO_OVERLAY,1,1,1,1);
        pose.popPose();
    }
    private static void ribbon(VertexConsumer out,PoseStack p,Vec3 a,Vec3 b,Vec3 w,float scroll,float length,int rgb){
        for(int i=0;i<4;i++){
            Vec3 v=(i<2?a:b).add(i==0||i==3?w.scale(-1):w);
            out.vertex(p.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                .color(rgb>>16,(rgb>>8)&255,rgb&255,255).uv(i==0||i==3?0:1,scroll+(i<2?0:length*2))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(p.last().normal(),0,1,0).endVertex();
        }
    }
}