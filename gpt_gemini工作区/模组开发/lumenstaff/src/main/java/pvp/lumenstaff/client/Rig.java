package pvp.lumenstaff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import pvp.lumenstaff.LumenStaff;
import net.minecraft.world.phys.Vec3;
import java.util.*;

@Mod.EventBusSubscriber(modid="lumenstaff",value=Dist.CLIENT)
public final class Rig {
    private static final Map<Integer,net.minecraft.world.phys.Vec3> muzzles=new HashMap<>();
    private static final org.joml.Matrix4f inverse=new org.joml.Matrix4f();
    private static boolean capturing;
    @SubscribeEvent public static void stage(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){
            muzzles.clear();
            inverse.set(e.getPoseStack().last().pose()).invert();
            capturing=true;
        }else if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES) capturing=false;
    }
    static net.minecraft.world.phys.Vec3 muzzle(int id){return muzzles.get(id);}
    private static final Map<String,ResourceLocation> models=new LinkedHashMap<>();
    private static PlayerModel<AbstractClientPlayer> normal,slim;
    @Mod.EventBusSubscriber(modid="lumenstaff",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Assets {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event){
            normal=slim=null;
            for(String key:"rod vein fin halo heart".split(" ")){
                var loc=new ResourceLocation("lumenstaff","rig/"+key);
                models.put(key,loc);event.register(loc);
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void first(RenderHandEvent e){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null || !Motion.active(p) || e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND
           || !e.getItemStack().is(LumenStaff.PIERCER.get()) || !ready()) return;
        var pose=e.getPoseStack();
        boolean left=p.getMainArm()==HumanoidArm.LEFT;
        int s=left?-1:1;
        Motion.Frame f=Motion.frame(p,e.getPartialTick());
        pose.pushPose();
        boolean guard=Motion.guarding(p);
        float aim=f.aim();
        pose.translate(s*(.32+.015*aim+.046*f.sweep()),-.32+.034*f.lift()-.06*f.lean()+f.breath(),
                       -.60+.014*f.kick()-.055*aim);
        Quaternionf orientation=new Quaternionf().rotationYXZ(
            s*(.12f-.08f*aim-.16f*f.sweep()),0,-s*(.12f*(1-aim)+.22f*f.sweep()))
            .rotateX(-.55f-.77f*aim+.20f*f.lift()+.025f*f.kick());
        if(guard){pose.translate(-s*.23,.035,-.025);orientation.rotationYXZ(s*.12f,-.14f,-s*1.14f);}
        if(!p.isInvisible()){
            arm(p,pose,e.getMultiBufferSource(),e.getPackedLight(),left,0,0,0);
            if(p.getOffhandItem().isEmpty() && (guard||f.open()>.01f)){
                Vector3f grip=orientation.transform(new Vector3f(0,.26f,0));
                arm(p,pose,e.getMultiBufferSource(),e.getPackedLight(),!left,
                    grip.x-s*(guard?.12f:(.68f*(1-f.open())+.23f*f.guide())),grip.y-(guard?.06f:.46f*(1-f.open())),grip.z);
            }
        }
        pose.mulPose(orientation);
        pose.scale(.69f,.69f,.69f);
        var rig=new Rig(e.getItemStack(),pose,e.getMultiBufferSource(),e.getPackedLight(),f);
        rig.draw();
        Vector3f tip=pose.last().pose().transformPosition(new Vector3f(0,rig.tip(),0));
        pose.popPose();
        LightRenderer.hand(tip,f.time());
        e.setCanceled(true);
    }

    // Detached first-person forearms, wrist ends anchored in weapon coordinates.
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
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0,1,0),new Vector3f(-.76f*s,.56f,-.80f).normalize()));
        ps.scale(.69f,.91f,.69f);
        ps.translate(s*.067,-.625,0);
        arm.setPos(0,0,0); arm.setRotation(0,0,0);
        sleeve.copyFrom(arm);
        arm.render(ps,buffers.getBuffer(RenderType.entitySolid(p.getSkinTextureLocation())),light,OverlayTexture.NO_OVERLAY);
        if(p.isModelPartShown(left?net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE:net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE))
            sleeve.render(ps,buffers.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())),light,OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
    private static boolean ready(){
        var mm=Minecraft.getInstance().getModelManager();
        return !models.isEmpty() && mm.getModel(models.get("rod"))!=mm.getMissingModel();
    }
    public static boolean hand(LivingEntity entity,ItemStack stack,ItemDisplayContext ctx,boolean left,
                               PoseStack pose,MultiBufferSource buffers,int light){
        if(!(entity instanceof Player p) || !stack.is(LumenStaff.PIERCER.get())
           || !Motion.active(p) || (ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND && ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
           || !ready()) return false;
        Motion.Frame f=Motion.frame(p,Minecraft.getInstance().getFrameTime());
        pose.pushPose();
        // Keep Tool_R translation. Solve the muzzle orientation in world space after EF wrist corrections.
        if(capturing&&!Motion.guarding(p)){
            var world=new org.joml.Matrix4f(inverse).mul(pose.last().pose());
            Quaternionf grip=world.getUnnormalizedRotation(new Quaternionf()).normalize();
            float pt=Minecraft.getInstance().getFrameTime();
            float yaw=(float)Math.toRadians(p.getViewYRot(pt));
            float pitch=(float)Math.toRadians(p.getViewXRot(pt));
            float tilt=.16f+f.aim()*(1.41f+pitch)+(p.isSprinting()?-.62f:0)*(1-f.aim())-.26f*f.lift();
            Quaternionf aim=new Quaternionf().rotationYXZ((float)Math.PI-yaw,-tilt+f.breath(),(left?-1:1)*(-.12f-.67f*f.sweep()));
            if(grip.isFinite() && world.determinant3x3()>0)pose.mulPose(grip.invert().mul(aim));
        }
        Rig rig=new Rig(stack,pose,buffers,light,f);
        rig.draw();
        if(capturing){
            Vector3f tip=pose.last().pose().transformPosition(new Vector3f(0,rig.tip(),0));
            inverse.transformPosition(tip);
            Vec3 point=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(tip.x,tip.y,tip.z);
            if(point.distanceToSqr(p.getEyePosition())<9) muzzles.put(p.getId(),point);
        }
        pose.popPose();
        return true;
    }
    private final ItemStack stack;
    private final PoseStack ps;
    private final MultiBufferSource buffers;
    private final int light;
    private final Motion.Frame f;
    private Rig(ItemStack stack,PoseStack ps,MultiBufferSource buffers,int light,Motion.Frame f){
        this.stack=stack;this.ps=ps;this.buffers=buffers;this.light=light;this.f=f;
    }
    private void part(String name,boolean bright){
        var mc=Minecraft.getInstance();
        mc.getItemRenderer().render(stack,ItemDisplayContext.NONE,false,ps,buffers,
            bright?LightTexture.FULL_BRIGHT:light,OverlayTexture.NO_OVERLAY,mc.getModelManager().getModel(models.get(name)));
    }
    private float floatY(){return .057f*f.open()+.013f*(float)Math.sin(f.time()*.13)*(1-f.open());}
    private float tip(){return 17.41f/16+floatY();}
    private void draw(){
        part("rod",false);part("vein",true);
        for(int i=0;i<3;i++){
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(30+i*120));
            ps.translate(.0625,.72,0);
            ps.mulPose(Axis.ZP.rotation(-.45f*f.open()));
            ps.translate(-.0625,-.72,0);
            part("fin",false);ps.popPose();
        }
        for(int sign:new int[]{-1,1}){
            ps.pushPose();ps.translate(0,.903+sign*.06*f.open(),0);
            ps.mulPose(Axis.YP.rotation(sign*f.time()*.065f));
            ps.mulPose(Axis.XP.rotation(sign*(.56f+.63f*f.open())));
            ps.translate(0,-.903,0);part("halo",true);ps.popPose();
        }
        ps.pushPose();ps.translate(0,floatY(),0);
        ps.mulPose(Axis.YP.rotation(f.time()*.047f));
        part("heart",true);ps.popPose();
    }
}
