package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pvp.crescentbow.*;

@Mod.EventBusSubscriber(modid="crescentbow",value=Dist.CLIENT)
public final class ArcherHands {
    private static PlayerModel<AbstractClientPlayer> normal,slim;

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void draw(RenderHandEvent e){
        var player=Minecraft.getInstance().player;
        if(e.getHand()!=InteractionHand.MAIN_HAND || !BowHand.active(player)
            || !e.getItemStack().is(CrescentBowMod.CRESCENT_BOW.get()))return;
        var f=Motion.frame(player);
        if(f==null)f=new Motion.Frame(0,0,0,0,0,0,0);
        var state=MoonFx.state(player.getMainHandItem());
        boolean left=player.getMainArm()==HumanoidArm.LEFT;
        int s=left?-1:1;
        var p=e.getPoseStack();
        var buffers=e.getMultiBufferSource();
        double t=MoonFx.time();
        float aim=Math.min(1,f.pull()*1.7f+f.follow()+f.fan()+Math.abs(f.bank())+f.cast());
        float size=.042f;
        p.pushPose();
        p.translate(s*(.273-.168*aim),-.264+.151*aim+.062*f.cast()+.006*Math.sin(t*.15)-.24*e.getEquipProgress(),
            -.59-.107*aim+.026*f.recoil());
        Quaternionf facing=new Quaternionf().rotateX(.67f*f.cast()-.055f*f.leap())
            .rotateZ(s*(.32f-.23f*aim+f.roll())).rotateY((float)(-Math.PI/2-s*(.49-.23*aim)));
        if(!player.isInvisible()){
            arm(player,p,buffers,e.getPackedLight(),left,0,-.059f,0);
            if(player.getOffhandItem().isEmpty() && (state.phase()!=0 || aim>0)){
                float distance=(float)(size*MoonRig.nock(state.phase(),state.pull(),t));
                var anchor=facing.transform(new Vector3f(distance+.21f*f.follow()+.12f*f.fan()+.17f*Math.abs(f.bank()),0,0));
                arm(player,p,buffers,e.getPackedLight(),!left,anchor.x-.042f*s,anchor.y-.05f-.13f*f.cast(),anchor.z);
            }
        }
        p.mulPose(facing);
        p.scale(size,size,size);
        MoonRig.body(new MoonMesh(p,buffers.getBuffer(RenderType.entityCutoutNoCull(MoonMesh.WHITE))),
            e.getPackedLight(),state.phase(),state.pull(),t);
        p.popPose();
        e.setCanceled(true);
    }

    private static void arm(AbstractClientPlayer p,PoseStack ps,MultiBufferSource buffers,int light,
                            boolean left,float x,float y,float z){
        var set=Minecraft.getInstance().getEntityModels();
        if(normal==null) normal=new PlayerModel<>(set.bakeLayer(ModelLayers.PLAYER),false);
        if(slim==null) slim=new PlayerModel<>(set.bakeLayer(ModelLayers.PLAYER_SLIM),true);
        var model="slim".equals(p.getModelName())?slim:normal;
        var arm=left?model.leftArm:model.rightArm;
        var sleeve=left?model.leftSleeve:model.rightSleeve;
        int s=left?-1:1;
        ps.pushPose();
        ps.translate(x,y,z);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0,1,0),new Vector3f(-.36f*s,.68f,-.92f).normalize()));
        ps.scale(.69f,.91f,.69f);
        ps.translate(s*.067,-.625,0);
        arm.setPos(0,0,0); arm.setRotation(0,0,0);
        sleeve.copyFrom(arm);
        arm.render(ps,buffers.getBuffer(RenderType.entitySolid(p.getSkinTextureLocation())),light,OverlayTexture.NO_OVERLAY);
        if(p.isModelPartShown(left?net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE:net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE))
            sleeve.render(ps,buffers.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())),light,OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
