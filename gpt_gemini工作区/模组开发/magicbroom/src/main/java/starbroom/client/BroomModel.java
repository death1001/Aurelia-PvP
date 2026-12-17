package starbroom.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import starbroom.MagicBroomEntity;

public final class BroomModel extends EntityModel<MagicBroomEntity> {
    private final ModelPart root;
    public BroomModel(){
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition base=mesh.getRoot();
        // Positive Z points along the handle towards the rider's destination.
        base.addOrReplaceChild("shaft",CubeListBuilder.create().texOffs(0,0)
            .addBox(-1,-1,-10,2,2,24),PartPose.ZERO);
        base.addOrReplaceChild("grip",CubeListBuilder.create().texOffs(0,0)
            .addBox(-1,-1,0,2,2,7),PartPose.offsetAndRotation(0,0,13,-.27f,0,0));
        for(int z:new int[]{-12,-9,9,13,19}){
            float r=z<0?2:1.5f;
            base.addOrReplaceChild("gold"+z,CubeListBuilder.create().texOffs(0,28)
                .addBox(-r,-r,-.5f,r*2,r*2,1),PartPose.offset(0,z==19?1.6f:0,z));
        }
        for(int i=0;i<12;i++){
            float a=i*(float)Math.PI/6;
            float len=10+i%3;
            base.addOrReplaceChild("plume"+i,CubeListBuilder.create().texOffs(i%2*30,40)
                .addBox(-1,-1,-len,2,2,len),PartPose.offsetAndRotation(1.45f*(float)Math.sin(a),
                    1.45f*(float)Math.cos(a),-11,.19f*(float)Math.cos(a),-.19f*(float)Math.sin(a),a));
        }
        base.addOrReplaceChild("heart",CubeListBuilder.create().texOffs(30,40)
            .addBox(-2,-2,-23,4,4,11),PartPose.ZERO);
        base.addOrReplaceChild("crystal",CubeListBuilder.create().texOffs(22,28)
            .addBox(-1.5f,-1.5f,-1.5f,3,3,3),PartPose.offsetAndRotation(0,2,21,.78f,0,.78f));
        base.addOrReplaceChild("gem",CubeListBuilder.create().texOffs(22,28)
            .addBox(-2,-2,-1,4,4,2),PartPose.offsetAndRotation(0,0,-10.5f,0,0,.78f));
        root=LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    @Override public void setupAnim(MagicBroomEntity entity,float stride,float speed,float age,float yaw,float pitch){
        root.getChild("gem").zRot=age*.065f;
    }
    @Override public void renderToBuffer(PoseStack stack,VertexConsumer vertices,int light,int overlay,float r,float g,float b,float a){
        for(String name:new String[]{"gem","crystal"})root.getChild(name).visible=false;
        root.render(stack,vertices,light,overlay,r,g,b,a);
        for(String name:new String[]{"gem","crystal"}){
            ModelPart part=root.getChild(name);
            part.visible=true;
            part.render(stack,vertices,15728880,overlay,r,g,b,a);
        }
    }
}