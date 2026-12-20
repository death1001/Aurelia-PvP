package sky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="skyportal", value=Dist.CLIENT)
public class Wayfinder {
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
  Minecraft mc=Minecraft.getInstance();
  if(mc.level==null||mc.player==null||mc.options.hideGui)return;
  var s=e.getPoseStack();var cam=e.getCamera();var eye=cam.getPosition();
  var buffers=mc.renderBuffers().bufferSource();boolean drawn=false;
  for(Node n:Node.nearby){
   if(n.isRemoved()||n.getLevel()!=mc.level)continue;
   Vec3 center=Vec3.atBottomCenterOf(n.getBlockPos());
   double dist=center.distanceTo(eye);
   if(dist>32||dist<2)continue;
   boolean hidden=mc.level.clip(new ClipContext(eye,center.add(0,.22,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player)).getType()==HitResult.Type.BLOCK;
   int tint=n.target==null?0xcad2de:n.violet?0xc389ff:0x38e8ff;
   float fade=(float)Math.min(1,(32-dist)/5);
   if(fade<.09)continue;
   Vec3 v=center.subtract(eye);s.pushPose();s.translate(v.x,v.y,v.z);
   if(hidden)Effects.ring(s,buffers,Glow.TRACE,.06f,2f,-(mc.level.getGameTime()%3600+e.getPartialTick())*.01f,tint,.68f*fade);
   s.translate(0,3.12,0);s.mulPose(cam.rotation());
   float scale=(float)Math.max(.024,dist*.0018);s.scale(-scale,-scale,scale);
   String text=(hidden||dist>21)?"◆ "+n.name+" → "+(n.target==null?"未链接":n.dest):"◆";
   mc.font.drawInBatch(text,-mc.font.width(text)/2f,-5,(int)(235*fade)<<24|tint,false,s.last().pose(),buffers,Font.DisplayMode.SEE_THROUGH,hidden?0x80071423:0,LightTexture.FULL_BRIGHT);
   s.popPose();drawn=true;
  }
  if(drawn)buffers.endBatch();
 }
}
