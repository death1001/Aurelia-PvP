package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.KingSync;
import pvp.eclipseking.Totality;

/** All coordinates are derived from one server origin, start tick and yaw. No world mutations. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class TotalityFX {
 static final int MINT=0x9de2ff,WHITE=0xffefd0,GOLD=0xffab41,RED=0xc94a36,BLACK=0x130e14;static final double PI=Math.PI;
 static double sat(double x){return Math.min(1,Math.max(0,x));}
 static float[] at(double r,double a,double y){return RoyalVisuals.pt(-r*Math.sin(a),y,r*Math.cos(a));}
 static void face(PoseStack s,VertexConsumer b,float[] a,float[] c,float[] d,float[] e,int rgb,int alpha){RoyalVisuals.face(s,b,a,c,d,e,rgb,Math.min(255,Math.max(0,alpha)));}
 static void band(PoseStack s,VertexConsumer b,double r,double w,double y,double from,double to,int n,int color,int alpha){
  for(int i=0;i<n;i++){double a=from+(to-from)*i/n,z=from+(to-from)*(i+1)/n;face(s,b,at(r-w,a,y),at(r-w,z,y),at(r+w,z,y),at(r+w,a,y),color,alpha);}
 }
 static void surface(PoseStack s,VertexConsumer b,double r,double y,double lat0,double lat1,int n,int m,int rgb,int alpha){
  for(int j=0;j<m;j++){double a=lat0+(lat1-lat0)*j/m,z=lat0+(lat1-lat0)*(j+1)/m;
   for(int i=0;i<n;i++){double u=2*PI*i/n,v=2*PI*(i+1)/n;face(s,b,at(r*Math.cos(a),u,y+r*Math.sin(a)),at(r*Math.cos(a),v,y+r*Math.sin(a)),at(r*Math.cos(z),v,y+r*Math.sin(z)),at(r*Math.cos(z),u,y+r*Math.sin(z)),rgb,alpha);}
  }
 }
 static void spike(PoseStack s,VertexConsumer b,double x,double y,double z,double radius,double height,int rgb,int alpha){
  for(int i=0;i<4;i++){double a=PI*i/2,z0=a+PI/2;
   float[] l=RoyalVisuals.pt(x+Math.sin(a)*radius,y,z+Math.cos(a)*radius),r=RoyalVisuals.pt(x+Math.sin(z0)*radius,y,z+Math.cos(z0)*radius);
   RoyalVisuals.tri(s,b,l,r,RoyalVisuals.pt(x,y+height,z),rgb,alpha);RoyalVisuals.tri(s,b,r,l,RoyalVisuals.pt(x,y-height*.43,z),rgb,alpha);}
 }
 static void pillar(PoseStack s,VertexConsumer b,double x,double z,double w,double h,int rgb,int alpha){
  for(int j=0;j<8;j++){double a=j*PI/4,c=a+PI/4;
   float[] l=RoyalVisuals.pt(x+Math.cos(a)*w,0,z+Math.sin(a)*w),r=RoyalVisuals.pt(x+Math.cos(c)*w,0,z+Math.sin(c)*w);
   face(s,b,l,r,RoyalVisuals.pt(r[0],h,r[2]),RoyalVisuals.pt(l[0],h,l[2]),rgb,alpha);}
 }
 static void draw(PoseStack s,VertexConsumer b,KingSync.SkillView v,double t,double dist,boolean local){
  boolean fancy=Minecraft.getInstance().options.graphicsMode().get()!=GraphicsStatus.FAST;
  int lod=dist>64?0:dist>32||!fancy?1:2;double yaw=Math.toRadians(v.yaw()),end=sat((140-t)/18);
  if(t<101){
   // Danger and refuge are separate meshes; never thin or rotate refuge according to decorative LOD.
   int bright=t>=70?230:155;for(int i=0;i<4;i++){
    double a=yaw+i*PI/2,w=Math.toRadians(Totality.HALF_WEDGE);
    // Fill only the exact server-safe wedge. Never rotate with the sun.
    for(int j=0;j<8;j++){
     double l=a-w+2*w*j/8,h=l+2*w/8;
     face(s,b,at(.65,l,.067),at(30,l,.067),at(30,h,.067),at(.65,h,.067),0x77bbfa,76);
    }
    for(int j=0;j<5;j++){double r0=2.0+5.45*j;band(s,b,r0,.10,.095,a-w,a+w,8,MINT,bright);}
    for(int sign:new int[]{-1,1}){double q=a+sign*w*.92;face(s,b,at(.65,q-.004,.095),at(30,q-.004,.095),at(30,q+.004,.095),at(.65,q+.004,.095),MINT,bright);}
    for(int j=0;j<6;j++){double lo=a-w+2*w*j/6,hi=lo+2*w/6;face(s,b,at(28.8,lo,.055),at(30,lo,.055),at(30,hi,.055),at(28.8,hi,.055),MINT,t>=70?102:72);}
    for(int sign:new int[]{-1,1}){double q=a+sign*w;face(s,b,at(.5,q-.005,.1),at(30,q-.005,.1),at(30,q+.005,.1),at(.5,q+.005,.1),WHITE,bright);}
    for(int k=0;k<3;k++){double r=5+k*9;face(s,b,at(r-1,a-.065,.14),at(r+1,a,.14),at(r-1,a+.065,.14),at(r-.35,a,.14),MINT,bright);}
    band(s,b,30,.14,.12,a-w,a+w,8,MINT,bright);
    band(s,b,30,.10,.11,a+w,a+PI/2-w,12,RED,bright);
   }
   for(double r:new double[]{8,20,29.6})band(s,b,r,.075,.16,0,PI*2,48,GOLD,96);
   for(int spun=0;spun<(lod==0?1:3);spun++){double h=.3+spun*.38,r=4.4+spun*1.15;
    for(int j=0;j<8;j++){double a=j*PI/4+t*.014*(spun%2==0?1:-1);band(s,b,r,.09,h,a,a+.48,4,GOLD,140);}}
  }
  double form=sat((t-13)/20)*sat((101-t)/8);
  double sy=13.5+1.5*Math.sin(t*.028),sr=4.65*form;
  if(t<44){for(int i=0;i<8;i++){double f=sat((t-5-i*.48)/32),a=yaw+i*PI/4+f*1.8;
   double rr=1.2+3*Math.sin(f*PI)-f*.5;spike(s,b,-rr*Math.sin(a),2.35+(sy-2.35)*f,rr*Math.cos(a),.16+.3*f,.8,GOLD,(int)(230*sat((44-t)/8)));}}
  if(form>0){surface(s,b,sr,sy,-PI/2,PI/2,lod>0?24:16,lod>0?12:7,BLACK,255);
   // The local ritual focus is a separate arena object, not the skybox sun. A broken
   // astrolabe rotates around its photosphere; near-side geometry occludes the back.
   s.pushPose();s.translate(0,sy,0);s.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(18));s.mulPose(com.mojang.math.Axis.XP.rotationDegrees(24));
   int count=lod==0?8:16;
   for(int j=0;j<count;j++){
    double a=j*PI*2/count+t*.014,c=a+PI*1.52/count, w=sr*(1.17+.035*Math.sin(j*.816+t*.05));
    band(s,b,w,sr*.051,0,a,c,5,j%4==0?WHITE:GOLD,250);
    band(s,b,w+sr*.085,sr*.012,.05,a,c,5,WHITE,220);
    for(int k=0;k<4;k++){double u=a+(c-a)*k/4,vv=a+(c-a)*(k+1)/4;face(s,b,at(w-sr*.045,u,0),at(w-sr*.045,vv,0),at(w-sr*.045,vv,-sr*.085),at(w-sr*.045,u,-sr*.085),RED,244);}
    double rad=w+sr*.11,q=a+(c-a)*.5;
    RoyalVisuals.tri(s,b,at(rad,q-.035,0),at(rad,q+.035,0),at(rad+sr*(j%4==0?.43:.19),q,.11),j%4==0?WHITE:GOLD,242);
   }
   s.popPose();
   for(int m=0;m<(lod==0?3:8);m++){double az=m*2.399+t*.013,el=.33*Math.sin(m*1.4),siz=(.11+.09*Math.sin(m*1.9)*Math.sin(m*1.9))*sr;
    spike(s,b,sr*1.47*Math.cos(az),sy+sr*el,sr*1.47*Math.sin(az),siz*.48,siz*1.46,m%3==0?WHITE:GOLD,218);}

   for(int ribbon=0;ribbon<(lod==2?5:3);ribbon++){int n=lod==0?30:48;for(int j=0;j<n;j++){double a=j*2*PI/n,c=(j+1)*2*PI/n;
    double y1=sy+sr*(.68*Math.sin(a+ribbon*.85)+.15*Math.sin(5*a-t*.10)),y2=sy+sr*(.68*Math.sin(c+ribbon*.85)+.15*Math.sin(5*c-t*.10));
    double rr=sr*(1.1+.14*Math.sin(ribbon+t*.08));face(s,b,at(rr,a,y1),at(rr,c,y2),at(rr+.21*form,c,y2+.18),at(rr+.21*form,a,y1+.18),ribbon%2==0?GOLD:RED,225);}}
  }
  if(t>3&&t<100&&lod>0){for(int j=0;j<(lod==2?36:16);j++){double f=(j*.618+t*.017)%1,a=j*2.399+t*.012,r=(3+((j*7)%18))*(1-.72*f);spike(s,b,-r*Math.sin(a),.28+f*f*(4+j%8),r*Math.cos(a),j%3==0?.17:.08,j%3==0?.35:.16,j%3==0?0x9c8477:GOLD,(int)(190*Math.sin(f*PI)));}}
  if(t>=94&&t<109){double f=sat((t-94)/6)*sat((109-t)/9);pillar(s,b,0,0,1.15*f,48,GOLD,local?55:150);pillar(s,b,0,0,.42*f,58,WHITE,local?75:185);}
  if(t>=100&&t<126){double f=sat((t-100)/22),r=.4+29.6*Math.sin(f*PI/2);int a=(int)(190*(1-f));band(s,b,r,.33,.25,0,PI*2,64,WHITE,a);
   for(int j=1;j<4;j++){double u=j*PI/9;band(s,b,r*Math.cos(u),.065,r*.46*Math.sin(u),0,PI*2,48,GOLD,a/2);}
  }
 }
 static float dark(){var mc=Minecraft.getInstance();if(mc.level==null)return 0;float best=0;var cam=mc.gameRenderer.getMainCamera().getPosition();
  for(var v:KingSync.skills())if(v.kind()==11&&RoyalVisuals.current(v)){double dist=cam.distanceTo(v.origin()),age=RoyalVisuals.age(v);
   best=Math.max(best,(float)(sat((96-dist)/32)*sat(age/27)*sat((126-age)/26)));}return best;}
 @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor e){float a=dark();if(a<=0)return;e.setRed(e.getRed()*(1-.42f*a));e.setGreen(e.getGreen()*(1-.61f*a));e.setBlue(e.getBlue()*(1-.49f*a));}
 }