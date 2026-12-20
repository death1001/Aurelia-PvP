package pvp.starbolt.client;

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
import pvp.starbolt.StarboltMod;
import static pvp.starbolt.client.StarboltDraw.*;
import java.util.*;

@Mod.EventBusSubscriber(modid="starbolt",value=Dist.CLIENT)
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
    @Mod.EventBusSubscriber(modid="starbolt",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Assets {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event){
            normal=slim=null;
            for(String suffix:new String[]{"","_overdrive"}){
                for(String key:"frame core sled bolt root0 root1 tip0 tip1 line0 line1 vent0 vent1 rail0 rail1 pip0 pip1 pip2 pip3 pip4 pip5".split(" ")){
                    ResourceLocation id=new ResourceLocation("starbolt","rig/"+key+suffix);
                    models.put(key+suffix,id);
                    event.register(id);
                }
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void first(RenderHandEvent e){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null || !Motion.active(p) || e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND
           || !e.getItemStack().is(StarboltMod.STARBOLT_CROSSBOW.get()) || !ready()) return;
        var pose=e.getPoseStack();
        boolean left=p.getMainArm()==HumanoidArm.LEFT;
        int s=left?-1:1;
        Motion.Frame f=Motion.frame(p,e.getPartialTick());
        pose.pushPose();
        float low=1-f.aim(), kick=f.recoil();
        pose.translate(s*(.202+.096*low-.06*f.cast()),-.237-.075*low+.011*kick+f.breath()-.07*f.slide()*(1-f.aim()),
            -.54+.018*kick+.067*f.cast());
        pose.mulPose(Axis.YP.rotation(s*.115f));
        pose.mulPose(Axis.XP.rotation(.026f*kick-.116f*low));
        pose.mulPose(Axis.ZP.rotation(s*f.tilt()));
        if(!p.isInvisible()){
            arm(p,pose,e.getMultiBufferSource(),e.getPackedLight(),left,0,0,0);
            if(p.getOffhandItem().isEmpty())
                arm(p,pose,e.getMultiBufferSource(),e.getPackedLight(),!left,-s*(.047f+.034f*f.cast()),-.076f+.079f*f.cast(),-.246f+.098f*f.cast());
        }
        pose.scale(.62f,.62f,.62f);
        new Rig(e.getItemStack(),pose,e.getMultiBufferSource(),e.getPackedLight(),f,p).draw();
        if(f.shot()<4){
            double k=1-f.shot()/4;
            StarboltDraw local=new StarboltDraw(pose,net.minecraft.world.phys.Vec3.ZERO,new net.minecraft.world.phys.Vec3(0,0,-1));
            local.opacity=.2;
            var tip=new net.minecraft.world.phys.Vec3(0,.19,-.86);
            local.disc(Layer.BURST,tip,local.look,.32*k,.2,f.tether()?LILAC:f.gold()?GOLD:JADE,k);
            local.disc(Layer.RING,tip,local.look,.12+.15*k,.15*f.shot(),WHITE,k);
            local.finish();
        }
        pose.popPose();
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
    private static boolean ready(){
        var mm=Minecraft.getInstance().getModelManager();
        return !models.isEmpty() && mm.getModel(models.get("frame"))!=mm.getMissingModel();
    }
    public static boolean hand(LivingEntity entity,ItemStack stack,ItemDisplayContext ctx,boolean left,
                               PoseStack pose,MultiBufferSource buffers,int light){
        if(!(entity instanceof Player p) || !stack.is(StarboltMod.STARBOLT_CROSSBOW.get())
           || !Motion.active(p) || (ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND && ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
           || !ready()) return false;
        Motion.Frame f=Motion.frame(p,Minecraft.getInstance().getFrameTime());
        pose.pushPose();
        // Keep Tool_R translation. Solve the muzzle orientation in world space after EF wrist corrections.
        if(capturing){
            var world=new org.joml.Matrix4f(inverse).mul(pose.last().pose());
            Quaternionf grip=world.getUnnormalizedRotation(new Quaternionf()).normalize();
            float pt=Minecraft.getInstance().getFrameTime();
            float yaw=(float)Math.toRadians(p.getViewYRot(pt));
            float pitch=(float)Math.toRadians(p.getViewXRot(pt));
            float low=(1-f.aim())*(p.isSprinting()?.55f:.25f);
            Quaternionf aim=new Quaternionf().rotationYXZ((float)Math.PI-yaw,
                -pitch-low+.033f*f.recoil()+f.breath(),(left?-1:1)*f.tilt());
            if(grip.isFinite() && world.determinant3x3()>0) pose.mulPose(grip.invert().mul(aim));
        }
        pose.translate(0,0,.012*f.recoil());
        pose.scale(.8f,.8f,.8f);
        if(capturing){
            Vector3f nozzle=pose.last().pose().transformPosition(new Vector3f(0,.192f,-.85f));
            inverse.transformPosition(nozzle);
            var cam=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var point=cam.add(nozzle.x,nozzle.y,nozzle.z);
            if(point.distanceToSqr(p.getEyePosition())<3.24) muzzles.put(p.getId(),point);
        }
        new Rig(stack,pose,buffers,light,f,p).draw();
        pose.popPose();
        return true;
    }

    private final ItemStack stack;
    private final PoseStack ps;
    private final MultiBufferSource buffers;
    private final int light,rounds;
    private final Motion.Frame f;
    private final Minecraft mc=Minecraft.getInstance();
    private Rig(ItemStack stack,PoseStack ps,MultiBufferSource buffers,int light,Motion.Frame frame,Player owner){
        this.stack=stack;this.ps=ps;this.buffers=buffers;this.light=light;f=frame;
        rounds=owner==mc.player?StarboltHud.rounds():6;
    }
    private void part(String id,boolean bright){
        var model=mc.getModelManager().getModel(models.get(id+(f.gold()?"_overdrive":"")));
        mc.getItemRenderer().render(stack,ItemDisplayContext.NONE,false,ps,buffers,
            bright?LightTexture.FULL_BRIGHT:light,OverlayTexture.NO_OVERLAY,model);
    }
    private void pivot(float x,float y,float z,Quaternionf rot){
        ps.translate(x/16,y/16,z/16);ps.mulPose(rot);ps.translate(-x/16,-y/16,-z/16);
    }
    private void draw(){
        ps.translate(0,2/16f,-2.5f/16);
        part("frame",false);
        ps.pushPose();
        pivot(0,-1.72f,-2,Axis.XP.rotation(f.open()*.73f+f.draw()*.48f));
        part("core",rounds>0);
        ps.popPose();
        for(int i=0;i<6;i++) if(i<rounds) part("pip"+i,true);
        float latch=.32f-6.85f*f.draw();
        ps.pushPose();
        ps.translate(0,0,(latch-.32)/16);
        part("sled",false);
        ps.popPose();
        if(rounds>0 && f.draw()<.37f) part("bolt",true);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            part("rail"+i,true);
            ps.pushPose();
            ps.translate(s*.036*f.open(),0,0);
            pivot(s*1.72f,0,-.54f,Axis.ZP.rotation(-s*.62f*f.open()));
            part("vent"+i,false);
            ps.popPose();
            float root=s*(f.draw()*.115f+f.open()*.042f),tip=s*(.19f*f.draw()-.13f*f.open());
            ps.pushPose();
            pivot(s*2.25f,0,-6.3f,Axis.YP.rotation(root));
            part("root"+i,false);
            pivot(s*7.58f,0,-7.72f,Axis.YP.rotation(tip));
            part("tip"+i,false);
            ps.popPose();
            Vector3f end=new Vector3f(s*3.42f,0,4.08f).rotateY(tip).add(s*5.33f,0,-1.42f)
                .rotateY(root).add(s*2.25f,1.59f,-6.3f);
            Vector3f mid=new Vector3f(0,1.59f,latch);
            Vector3f delta=end.sub(mid,new Vector3f());
            ps.pushPose();
            ps.translate(mid.x/16,mid.y/16,mid.z/16);
            ps.mulPose(new Quaternionf().rotationTo(new Vector3f(1,0,0),delta.normalize(new Vector3f())));
            ps.scale(delta.length()/16,1,1);
            ps.translate(.5,0,0);
            part("line"+i,true);
            ps.popPose();
        }
    }
}




