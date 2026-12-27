package pvp.dodge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=Dodge.ID,value=Dist.CLIENT) public final class Echo{
 record Plate(HumanoidModel<AbstractClientPlayer> model,ResourceLocation tex,float r,float g,float b){}
 record Frame(Vec3 pos,float yaw,long born,ResourceLocation skin,PlayerModel<AbstractClientPlayer> body,List<Plate> plates){}
 static final List<Frame> frames=new ArrayList<>();static ClientLevel world;
 static void level(ClientLevel l){if(world!=l){frames.clear();world=l;}}
 static void spawn(Net.Trail t){var m=Minecraft.getInstance();level(m.level);if(world==null||!(world.getEntity(t.id()) instanceof AbstractClientPlayer p))return;
 boolean slim=p.getModelName().equals("slim");var models=m.getEntityModels();var body=new PlayerModel<AbstractClientPlayer>(models.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim);
 body.setupAnim(p,p.walkAnimation.position(),Math.max(.35f,p.walkAnimation.speed()),p.tickCount,0,p.getXRot());
 body.body.xRot+=.13f;body.leftArm.xRot-=.53f;body.rightArm.xRot-=.82f;body.leftLeg.xRot+=.45f;body.rightLeg.xRot-=.58f;
 body.jacket.copyFrom(body.body);body.leftSleeve.copyFrom(body.leftArm);body.rightSleeve.copyFrom(body.rightArm);body.leftPants.copyFrom(body.leftLeg);body.rightPants.copyFrom(body.rightLeg);
 List<Plate> plates=new ArrayList<>();for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}){
 var stack=p.getItemBySlot(slot);if(!(stack.getItem() instanceof ArmorItem a))continue;
 var name=new ResourceLocation(a.getMaterial().getName());String layer=slot==EquipmentSlot.LEGS?"2":"1";
 String vanilla=name.getNamespace()+":textures/models/armor/"+name.getPath()+"_layer_"+layer+".png";
 var texture=ResourceLocation.tryParse(ForgeHooksClient.getArmorTexture(p,stack,vanilla,slot,null));if(texture==null)continue;
 var model=new HumanoidModel<AbstractClientPlayer>(models.bakeLayer(slot==EquipmentSlot.LEGS?ModelLayers.PLAYER_INNER_ARMOR:ModelLayers.PLAYER_OUTER_ARMOR));body.copyPropertiesTo(model);model.setAllVisible(false);
 switch(slot){case HEAD -> {model.head.visible=true;model.hat.visible=true;}case CHEST -> {model.body.visible=true;model.leftArm.visible=true;model.rightArm.visible=true;}case LEGS -> {model.body.visible=true;model.leftLeg.visible=true;model.rightLeg.visible=true;}case FEET -> {model.leftLeg.visible=true;model.rightLeg.visible=true;}default->{}}
 int color=a instanceof DyeableLeatherItem leather?leather.getColor(stack):0xffffff;plates.add(new Plate(model,texture,(color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f));}
 if(frames.size()>=42)frames.remove(0);frames.add(new Frame(new Vec3(t.x(),t.y(),t.z()),t.yaw(),world.getGameTime(),p.getSkinTextureLocation(),body,plates));}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;level(Minecraft.getInstance().level);if(world!=null)frames.removeIf(v->world.getGameTime()-v.born>=12);}
 @SubscribeEvent public static void render(RenderLevelStageEvent e){if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)return;var mc=Minecraft.getInstance();level(mc.level);if(frames.isEmpty())return;
 var batches=mc.renderBuffers().bufferSource();Vec3 cam=e.getCamera().getPosition();PoseStack s=e.getPoseStack();Set<RenderType> flush=new LinkedHashSet<>();
 for(Frame f:frames){var p=f.pos.subtract(cam);if(p.horizontalDistanceSqr()<.30&&Math.abs(p.y)<2.2)continue;float alpha=(float)(.62*(1-(world.getGameTime()-f.born+e.getPartialTick())/12.0));if(alpha<=0)continue;
 s.pushPose();try{s.translate(p.x,p.y,p.z);s.mulPose(Axis.YP.rotationDegrees(180-f.yaw));s.scale(-.9375f,-.9375f,.9375f);s.translate(0,-1.501,0);
 RenderType rt=RenderType.entityTranslucent(f.skin);flush.add(rt);f.body.renderToBuffer(s,batches.getBuffer(rt),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.64f,.90f,1,alpha);
 for(Plate a:f.plates){rt=RenderType.entityTranslucent(a.tex);flush.add(rt);a.model.renderToBuffer(s,batches.getBuffer(rt),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,a.r*.64f,a.g*.90f,a.b,alpha);}
 }finally{s.popPose();}}flush.forEach(batches::endBatch);}
}