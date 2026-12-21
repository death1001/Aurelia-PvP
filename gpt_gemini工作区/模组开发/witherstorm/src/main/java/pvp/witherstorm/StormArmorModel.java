package pvp.witherstorm;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** All ornaments are children of the vanilla animated bones. Coordinates are model pixels. */
final class StormArmorModel extends HumanoidModel<LivingEntity> {
    static final class Extension implements IClientItemExtensions {
        private StormArmorModel cached;
        @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer,ItemStack stack,
                EquipmentSlot slot,HumanoidModel<?> base) {
            if (cached==null) cached=new StormArmorModel(slot);
            cached.stormAge=StormAura.age(wearer.getUUID());
            return cached;
        }
    }

    private double stormAge=-1;
    private final EquipmentSlot slot;
    private StormArmorModel(EquipmentSlot slot) {
        super(bake(slot));
        this.slot=slot;
    }

    // The fixed cube net allows slender bevels and large plates to share the same palette.
    private static void facet(PartDefinition bone,String id,int tone,float x,float y,float z,
                              float w,float h,float d,float pitch,float roll) {
        var scale=new CubeDeformation(w/2-1,h/2-1,d/2-1);
        var cube=CubeListBuilder.create().texOffs(32+8*(tone%4),8*(tone/4))
            .addBox(-1,-1,-1,2,2,2,scale);
        bone.addOrReplaceChild(id,cube,PartPose.offsetAndRotation(x,y,z,pitch,0,roll));
    }

    private static ModelPart bake(EquipmentSlot slot) {
        var mesh=HumanoidModel.createMesh(new CubeDeformation(slot==EquipmentSlot.LEGS?.43f:.82f),0);
        var root=mesh.getRoot();
        root.addOrReplaceChild("hat",CubeListBuilder.create(),PartPose.ZERO);
        var head=root.getChild("head");
        var body=root.getChild("body");
        for (int s:new int[]{-1,1}) {
            String side=s<0?"right":"left";
            var arm=root.getChild(side+"_arm");
            var leg=root.getChild(side+"_leg");
            switch(slot) {
                case HEAD -> {
                    // Twin swept horns, recessed amethyst visor and articulated cheek guards.
                    facet(head,"temple"+s,2,4.65f*s,-5,0,1.4f,4,3.8f,0,0);
                    facet(head,"horn"+s,1,5.45f*s,-8,.5f,1.65f,5,2,.25f,.37f*s);
                    facet(head,"tip"+s,3,6.12f*s,-11,1.55f,.87f,2.7f,1,.49f,-.13f*s);
                    facet(head,"rune"+s,5,5.48f*s,-8,-.51f,.38f,3.9f,.25f,.25f,.37f*s);
                    facet(head,"brow"+s,2,2.36f*s,-5.24f,-5,4.65f,1.15f,.85f,0,-.24f*s);
                    facet(head,"eye"+s,6,2.17f*s,-4.18f,-4.95f,2.52f,.48f,.38f,0,-.24f*s);
                    facet(head,"flare"+s,7,2.17f*s,-4.18f,-5.16f,1.96f,.23f,.12f,0,-.24f*s);
                    facet(head,"fang"+s,1,3.85f*s,-1.95f,-4.72f,1.16f,4.2f,1.1f,-.11f,.18f*s);
                }
                case CHEST -> {
                    // Overlapping pauldrons pivot around the shoulder during combat.
                    facet(arm,"mantle",1,1.36f*s,-1.55f,0,6.55f,3.4f,6.35f,0,.16f*s);
                    facet(arm,"rim",3,1.42f*s,-.2f,0,6.65f,.46f,6.52f,0,.16f*s);
                    facet(arm,"inlay",5,1.45f*s,-.94f,0,6.67f,.32f,6.47f,0,.16f*s);
                    for (int i=0;i<3;i++) {
                        float z=(i-1)*1.94f;
                        facet(arm,"spine"+i,2,4.2f*s,-3,z,1.52f,i==1?5:3.4f,1.45f,-.18f,.68f*s);
                        facet(arm,"shard"+i,5,4.98f*s,-4.04f,z-.06f,.65f,i==1?3.7f:2.4f,.73f,-.18f,.68f*s);
                    }
                    facet(arm,"bracer",2,1*s,7,0,5.96f,2.75f,5.96f,0,0);
                    facet(arm,"band",5,1*s,7.85f,0,6,.29f,6,0,0);
                    facet(arm,"vane",3,1.1f*s,6.32f,-3.02f,2.02f,2.02f,.31f,0,.7854f);
                    facet(arm,"seal",4,1.1f*s,6.32f,-3.22f,1.5f,1.5f,.18f,0,.7854f);
                    facet(arm,"spark",6,1.1f*s,6.32f,-3.36f,.43f,1.36f,.18f,0,0);
                    for (int i=0;i<3;i++)
                        facet(body,"rib"+s+"_"+i,i==0?3:2,2.65f*s,4+i*2,-2.91f,4.1f,1.15f,.82f,0,-.43f*s);
                    for (int i=0;i<3;i++)
                        facet(body,"wing"+s+"_"+i,i==0?3:2,2.18f*s,3.2f+i*2,3.43f,4.2f,.69f,.63f,0,-.56f*s);
                    facet(body,"back"+s,2,2.4f*s,4,2.93f,1.5f,9,.8f,0,.35f*s);
                }
                case LEGS -> {
                    facet(body,"hip"+s,2,4.3f*s,10,0,1,4,5.1f,0,-.16f*s);
                    facet(leg,"cuirass",1,.9f*s,2.2f,-2.53f,3.2f,3,.72f,0,.18f*s);
                    facet(leg,"knee",3,0,5.85f,-2.7f,3.2f,3.2f,1,0,.7854f);
                    facet(leg,"onyx",0,0,5.85f,-3.19f,2.6f,2.6f,.46f,0,.7854f);
                    facet(leg,"gem",5,0,5.85f,-3.45f,1.65f,1.65f,.32f,0,.7854f);
                }
                case FEET -> {
                    facet(leg,"greave",2,0,9,-2.83f,3.6f,2.4f,.56f,.14f,0);
                    facet(leg,"carve",3,0,9.15f,-3.19f,1.72f,1.72f,.45f,0,.7854f);
                    facet(leg,"sigil",5,0,9.15f,-3.46f,1.22f,1.22f,.26f,0,.7854f);
                    facet(leg,"cap",2,0,10.73f,-3.61f,3.85f,.57f,.48f,-.12f,0);
                    facet(leg,"toe",1,0,11,-2.74f,5.28f,2.1f,1.82f,-.12f,0);
                    facet(leg,"heel",2,2.55f*s,9.3f,2,.8f,3.85f,1.4f,-.43f,.17f*s);
                    facet(leg,"edge",5,0,11.85f,-.38f,5.8f,.31f,6.75f,0,0);
                    facet(leg,"sole",0,0,12.3f,-.38f,5.88f,.61f,6.8f,0,0);
                }
                default -> {}
            }
        }
        if (slot==EquipmentSlot.HEAD) {
            facet(head,"diadem",3,0,-7,-4.92f,2.24f,2.24f,1,0,.7854f);
            facet(head,"jewel",5,0,-7,-5.51f,1.54f,1.54f,.44f,0,.7854f);
        }
        if (slot==EquipmentSlot.CHEST) {
            facet(body,"spine",0,0,5.74f,3.55f,1.61f,10.1f,.72f,0,0);
            for (int i=0;i<5;i++)
                facet(body,"vertebra"+i,i==1?6:5,0,2+i*1.86f,4,1.1f,1.1f,.46f,0,.7854f);
            facet(body,"socket",0,0,4.85f,-3.44f,4.45f,4.45f,.94f,0,.7854f);
            facet(body,"bezel",4,0,4.85f,-3.92f,3.75f,3.75f,.6f,0,.7854f);
            facet(body,"crystal",5,0,4.85f,-4.27f,2.88f,2.88f,.52f,0,.7854f);
            facet(body,"iris",6,0,4.85f,-4.6f,1.93f,1.93f,.44f,0,.7854f);
            facet(body,"heart",7,0,4.85f,-4.88f,.65f,1.97f,.37f,0,0);
        }
        return LayerDefinition.create(mesh,64,32).bakeRoot();
    }

    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,
                                         float r,float g,float b,float alpha) {
        if (slot==EquipmentSlot.HEAD) {
            head.getChild("flare-1").visible=head.getChild("flare1").visible=false;
        }
        if (slot==EquipmentSlot.HEAD && stormAge>=0 && head.visible && !young) {
            super.renderToBuffer(pose,out,light,overlay,r,g,b,alpha);
            pose.pushPose();
            head.translateAndRotate(pose);
            for(int side:new int[]{-1,1}) {
                ModelPart eye=head.getChild("eye"+side);
                eye.render(pose,out,LightTexture.FULL_BRIGHT,overlay,1,1,1,alpha);
                ModelPart flare=head.getChild("flare"+side);
                flare.visible=true;
                flare.render(pose,out,LightTexture.FULL_BRIGHT,overlay,1,1,1,alpha);
                flare.visible=false;
            }
            pose.popPose();
            return;
        }
        if (slot!=EquipmentSlot.CHEST || !body.visible || young) {
            super.renderToBuffer(pose,out,light,overlay,r,g,b,alpha);
            return;
        }
        ModelPart iris=body.getChild("iris"), heart=body.getChild("heart");
        iris.visible=heart.visible=false;
        try {
            super.renderToBuffer(pose,out,light,overlay,r,g,b,alpha);
        } finally {
            iris.visible=heart.visible=true;
        }
        pose.pushPose();
        body.translateAndRotate(pose);
        if (stormAge>=0) {
            for(int i=0;i<5;i++) {
                if ((stormAge/2+5-i)%5<2)
                    body.getChild("vertebra"+i).render(pose,out,LightTexture.FULL_BRIGHT,overlay,r,g,b,alpha);
            }
            float pulse=(float)(1.14+.13*Math.sin(stormAge));
            pose.translate(0,4.85/16,0);
            pose.scale(pulse,pulse,1);
            pose.translate(0,-4.85/16,0);
        }
        iris.render(pose,out,LightTexture.FULL_BRIGHT,overlay,r,g,b,alpha);
        heart.render(pose,out,LightTexture.FULL_BRIGHT,overlay,r,g,b,alpha);
        pose.popPose();
    }
}
