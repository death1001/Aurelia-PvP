package arcane.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import arcane.GrappleHookEntity;

public final class ClawModel extends EntityModel<GrappleHookEntity> {
    private final ModelPart root;
    public ClawModel(){
        var mesh=new MeshDefinition();
        var base=mesh.getRoot();
        base.addOrReplaceChild("core",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-6,4,4,7)
            .texOffs(0,17).addBox(-2.5f,-2.5f,-5,5,5,1)
            .texOffs(0,32).addBox(-2.2f,-2.2f,-2,4.4f,4.4f,1),PartPose.ZERO);
        for(int i=0;i<3;i++){
            var arm=base.addOrReplaceChild("arm"+i,CubeListBuilder.create().texOffs(0,16)
                .addBox(-1,1,-4,2,4,2),PartPose.rotation(0,0,i*2.094395f));
            arm.addOrReplaceChild("blade",CubeListBuilder.create().texOffs(0,48)
                .addBox(-.72f,-.7f,0,1.44f,1.4f,6),PartPose.offsetAndRotation(0,4.8f,-3,.45f,0,0));
        }
        root=LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    @Override public void setupAnim(GrappleHookEntity hook,float swing,float amount,float age,float yaw,float pitch){
        root.zRot=age*.32f;
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        root.render(pose,out,light,overlay,r,g,b,a);
    }
}