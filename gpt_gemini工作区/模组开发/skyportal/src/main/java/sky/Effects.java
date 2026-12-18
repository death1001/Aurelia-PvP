package sky;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid="skyportal",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public class Effects implements BlockEntityRenderer<Node> {
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerBlockEntityRenderer(Sky.NODE.get(),c->new Effects());}
 static final Map<BlockPos,Long> pulses=new HashMap<>();
 static void flash(Net.Flash m){
  long time=System.nanoTime();pulses.values().removeIf(t->time-Math.abs(t)>3000000000L);pulses.put(m.pos(),-time);
 }
 static class Motion {double last,angle;float charge;}
 final Map<Node,Motion> motions=new WeakHashMap<>();
 static void point(VertexConsumer v,PoseStack.Pose p,float x,float y,float z,float u,float w,int c,float a){
  v.vertex(p.pose(),x,y,z).color(c>>16&255,c>>8&255,c&255,(int)(Math.min(1,a)*255)).uv(u,w)
   .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(p.normal(),0,1,0).endVertex();
 }
 static void ring(PoseStack stack,MultiBufferSource buf,RenderType type,float y,float r,float angle,int c,float alpha){
  stack.pushPose();stack.mulPose(Axis.YP.rotation(angle));var v=buf.getBuffer(type);var p=stack.last();
  point(v,p,-r,y,-r,0,0,c,alpha);point(v,p,-r,y,r,0,1,c,alpha);
  point(v,p,r,y,r,1,1,c,alpha);point(v,p,r,y,-r,1,0,c,alpha);stack.popPose();
 }
 static void spark(PoseStack s,VertexConsumer v,float x,float y,float z,float r,int c,float a){
  s.pushPose();s.translate(x,y,z);s.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
  var p=s.last();point(v,p,-r,-r,0,0,1,c,a);point(v,p,r,-r,0,1,1,c,a);point(v,p,r,r,0,1,0,c,a);point(v,p,-r,r,0,0,0,c,a);s.popPose();
 }
 static void label(Font font,PoseStack p,MultiBufferSource b,String text,int y,int color){
  font.drawInBatch(text,-font.width(text)/2f,y,color,true,p.last().pose(),b,Font.DisplayMode.NORMAL,0x96071222,LightTexture.FULL_BRIGHT);
 }
 public int getViewDistance(){return 96;}
 public void render(Node n,float partial,PoseStack s,MultiBufferSource b,int packed,int overlay){
  var mc=Minecraft.getInstance();var cam=mc.gameRenderer.getMainCamera();
  double d=n.getBlockPos().distToCenterSqr(cam.getPosition());
  var m=motions.computeIfAbsent(n,k->new Motion());double t=n.getLevel().getGameTime()+partial;
  double delta=Math.max(0,Math.min(2,t-m.last));m.last=t;
  m.charge+=(float)(((n.charging?1:0)-m.charge)*(1-Math.exp(-delta*.45)));
  m.angle=(m.angle+delta*(.009+.118*m.charge))%(Math.PI*200);
  float a=(float)m.angle,q=m.charge;
  boolean on=n.target!=null;
  int c= !on?0xb4bbc4:n.violet?0xb96bff:0x38e8ff,k=!on?0xe6e6e6:n.violet?0x7ce8ff:0xffd86b;
  float l=on?.76f+.24f*q:.32f;
  s.pushPose();s.translate(.5,0,.5);
  ring(s,b,Glow.OUT,.03f,2,-a,c,l);ring(s,b,Glow.IN,.08f,1.53f,a*1.6f,k,l);
  if(q>.025){
   ring(s,b,Glow.OUT,.045f,2,-a,c,q*.65f);
   var v=b.getBuffer(Glow.BEAM);
   for(int i=0;i<16;i++){
    double angle=i*Math.PI/8+a;float x=(float)Math.cos(angle),z=(float)Math.sin(angle);
    s.pushPose();s.translate(1.35*x,.05,1.35*z);s.mulPose(Axis.YP.rotation((float)-angle));
    var p=s.last();float h=3.5f*q;
    point(v,p,0,0,-.42f,0,1,c,.65f*q);point(v,p,0,0,.42f,1,1,c,.65f*q);
    point(v,p,-.98f,h,.2f,1,0,k,q);point(v,p,-.98f,h,-.2f,0,0,k,q);s.popPose();
   }
  }
  if(d<2304){
   var v=b.getBuffer(Glow.STAR);
   for(int i=0;i<(q>.05?52:16);i++){
    boolean spiral=i>=16;float f=(float)((t*(spiral?.04:.012)+i*.618)%1);
    double theta=spiral?a*2+f*7+i%2*Math.PI:i*2.4-a;
    float r=spiral?1.6f-f:1.74f;
    spark(s,v,r*(float)Math.cos(theta),.08f+f*(spiral?3:.95f),r*(float)Math.sin(theta),.055f+.055f*f,i%2==0?c:k,(float)Math.sin(f*Math.PI)*(spiral?q:l));
   }
  }
  Long start=pulses.get(n.getBlockPos());
  if(start!=null){
   if(start<0){if(System.nanoTime()+start>3000000000L){pulses.remove(n.getBlockPos());start=1L;}else{start=System.nanoTime();pulses.put(n.getBlockPos(),start);}}
   float f=(System.nanoTime()-start)/900000000f;
   if(f<1){ring(s,b,Glow.OUT,.12f+f*.4f,1+2*f,a,k,1-f);ring(s,b,Glow.IN,.2f+f,2.7f*f,-a,c,1-f);}
   else pulses.remove(n.getBlockPos());
  }
  if(d<=484){
   s.translate(0,2.36,0);s.mulPose(cam.rotation());s.scale(-.021f,-.021f,.021f);
   label(mc.font,s,b,"✦ "+n.name+" ✦",-11,0xff000000|c);
   label(mc.font,s,b,on?"⇄ 通往："+n.dest:"⚠ 尚未链接目标",1,0xffedf4ff);
  }
  s.popPose();
 }
}
