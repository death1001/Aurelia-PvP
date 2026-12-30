package pvp.eclipseking.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.KingSync;
import pvp.eclipseking.Totality;
import static pvp.eclipseking.client.RegaliaArt.*;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class TotalityFX {
 static double sat(double x){return RegaliaArt.sat(x);}
 static float[] sphere(double r,double a,double lat){
  return polar(r*Math.cos(lat),a,r*Math.sin(lat));
 }
 // The projected boundary follows the spherical damage test, including changes in elevation.
 static float[] edge(Court g,double radius,double a,double inset,double lift){
  double h=g.height(radius*Math.sin(a),radius*Math.cos(a));
  return polar(Math.sqrt(Math.max(0,radius*radius-h*h))-inset,a,h+lift);
 }
 static void tier(RegaliaArt art,double r,double t,double gain){
  int n=art.lod==0?72:144;
  var g=art.ground;
  double width=.18+.24*gain;
  for(int i=0;i<n;i++){
   double a=i*TAU/n,b=(i+1)*TAU/n;
   var p=edge(g,r,a,0,.083);var q=edge(g,r,b,0,.083);
   art.face(p,q,edge(g,r,b,width+.1,.083),edge(g,r,a,width+.1,.083),0x280e1b,230);
   art.face(edge(g,r,a,.03,.108),edge(g,r,b,.03,.108),edge(g,r,b,width,.108),edge(g,r,a,width,.108),
     t>=100?IVORY:r==8?RED:GOLD,235);
   if(i%3==0)art.tri(p,q,edge(g,r,(a+b)*.5,width+.45+gain,.135),i%6==0?GOLD:RED,212);
  }
 }
 static void sun(RegaliaArt art,double t){
  var p=art.p;
  double rise=Radiance.smooth((t-9)/24),shrink=Radiance.smooth((t-94)/6);
  double r=(4.9+.12*Math.sin(t*.19))*rise*(1-.66*shrink);
  if(r<.01)return;
  double y=12.8+1.4*rise-.92*shrink;
  p.pushPose();p.translate(0,y,0);
  int n=art.lod==2?48:art.lod==1?32:20,m=n/2;
  for(int j=0;j<m;j++){
   double v=j/(double)m,w=(j+1.)/m,l=PI*(v-.5),h=PI*(w-.5);
   for(int i=0;i<n;i++){
    double u=i/(double)n,z=(i+1.)/n,a=u*TAU+t*.021,b=z*TAU+t*.021;
    Radiance.quad(p,"rift",false,sphere(r,a,l),sphere(r,b,l),sphere(r,b,h),sphere(r,a,h),
      u,v,z,w,0xffffff,1);
   }
  }
  p.pushPose();
  var normal=art.ground.anchor.add(0,y,0).subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
  if(normal.lengthSqr()>.01)p.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)-normal.x,(float)-normal.y,(float)-normal.z));
  Radiance.plate(p,"diadem",false,0,0,0,r*1.74,t*.019,0xffffff,.98,false);
  Radiance.plate(p,"diadem",true,0,0,0,r*1.85,-t*.011,0xffb16a,.38+shrink*.44,false);
  p.popPose();
  for(int side:new int[]{1,-1}){
   p.pushPose();p.mulPose(Axis.ZP.rotationDegrees(32*side));
   p.mulPose(Axis.XP.rotationDegrees(side>0?27:-41));
   double rad=r*(side>0?1.26:1.53);
   for(int k=0;k<12;k++){
    double a=k*PI/6+t*(side>0?.016:-.009);
    art.ring(rad,r*.023,0,a,.461,0x331622,255);
    art.ring(rad+.013,r*.011,.029,a,.461,k%3==0?IVORY:GOLD,255);
    art.tri(polar(rad,a-.039,0),polar(rad,a+.039,0),polar(rad+r*(k%3==0?.24:.1),a,.02),GOLD,249);
    if(art.lod>0)art.gem(rad*Math.sin(a),0,rad*Math.cos(a),r*.026,r*.079,r*.026,4,RED,241);
   }
   p.popPose();
  }
  p.popPose();
 }
 static void pillars(RegaliaArt art,double yaw,double t){
  var p=art.p;
  for(int i=0;i<8;i++){
   double age=t-70-i*3,a=yaw+PI/8+i*PI/4;
   if(age<0)break;
   double f=Radiance.smooth((age+.65)/4),fade=sat((111-t)/11);
   double x=-13*Math.sin(a),z=13*Math.cos(a),y=art.ground.height(x,z);
   p.pushPose();p.translate(x,y,z);p.mulPose(Axis.YP.rotation((float)-a));
   Radiance.plate(p,"crest_r",false,0,.09,0,1.7,t*.025,0xffffff,.92*fade,true);
   p.scale(1,(float)f,1);
   Court.mesh(p,"obelisk",fade,t>=100);
   Radiance.tube(p,"spire_r",false,0,0,0,.345,9.2,t*.019,0xffffff,.95*fade,10,1);
   Radiance.tube(p,"spire_r",true,0,0,0,.52,10.3,-t*.024,GOLD,.41*fade,8,1);
   if(art.lod>0)art.goldwork((u,k)->polar(.84+.08*k,u*TAU*1.45+t*.083,.42+7.3*u+.088*k),28,(int)(191*fade),GOLD);
   p.popPose();
   if(t<100&&art.lod>0&&age>3){
    double reach=sat((age-3)/5);
    art.goldwork((u,k)->{
     double w=u*reach;
     return xyz(x*(1-w)+.083*k*Math.cos(a),y+9.2+(5-y)*w+1.32*wave(w),z*(1-w)+.083*k*Math.sin(a));
    },16,173,RED);
   }
  }
 }
 static void cast(RegaliaArt art,KingSync.SkillView v){
  var p=art.p;double t=art.t,yaw=Math.toRadians(v.yaw());
  // Domain opens at impact with age 40. The server already sends this receipt.
  if(t>=Totality.IMPACT&&KingSync.skills().stream().noneMatch(d->d.kind()==12&&d.actor().equals(v.actor())&&d.start()==v.start()+Totality.IMPACT-40&&RoyalVisuals.current(d)))t=99.99;
  if(t<108){
   double gain=t<94?.1:t<100?.38+.51*sat((t-94)/6)+.09*wave(t%1):sat((108-t)/7);
   art.ground.stamp("crest_r",7.9,.063,0xffffff,(.62+.36*gain)*sat((108-t)/7));
   if(t>=100){
    // Draw three nested, terrain-clipped disks. Never span an elevation change with a radial triangle.
    art.ground.cap(30,.042,0xffb02c,.39*gain);
    art.ground.cap(20,.055,0xfb5815,.39*gain);
    art.ground.cap(8,.077,0xc20f0e,.58*gain);
   }
   tier(art,8,t,gain);tier(art,20,t,gain);tier(art,Totality.RADIUS,t,gain);
   if(t>=94&&t<100)for(int i=0;i<6-(int)(t-94);i++){
    double a=yaw+i*PI/3;
    art.gem(6*Math.sin(a),1.54+.24*wave(t%1),6*Math.cos(a),.38,.96,.38,6,IVORY,245);
    art.tri(polar(18.9,a-.048,.18),polar(18.9,a+.048,.18),polar(16.1,a,.18),0x3e121e,246);
    art.tri(polar(18.7,a-.034,.204),polar(18.7,a+.034,.204),polar(16.54,a,.204),RED,255);
   }
  }
  if(t<100){
   sun(art,t);
   if(!art.first){
    var actor=Minecraft.getInstance().level.getPlayerByUUID(v.actor());
    if(actor!=null&&!actor.isInvisible()&&!actor.isSpectator()){
    double y=actor.getY()-v.origin().y;
    p.pushPose();p.mulPose(Axis.YP.rotation((float)-yaw));
    Radiance.plate(p,"crest_r",false,0,y+1.64,-1.17,2.38,t*.017,0xffffff,.82*sat(t/9),false);
    p.popPose();
    }
   }
   for(int i=0;i<(art.lod==0?8:21);i++){
    double f=(t*.019+i*.618)%1,a=yaw+i*2.4+f*1.91,r=2.4+(i%7+1)*wave(f);
    if(art.first&&f<.58)continue;
    double opacity=art.first?sat((f-.58)/.16):1;
    art.gem(r*Math.sin(a),.3+f*13,r*Math.cos(a),.13,.36,.13,4,i%3==0?RED:GOLD,(int)(227*wave(f)*opacity));
   }
  }
  if(t>=70&&t<111)pillars(art,yaw,t);
  if(t<100)return;
  double u=sat((t-100)/24);
  if(u<1){
   for(int i=0;i<(art.lod==0?12:32);i++){
    double a=i*2.4,lat=Math.asin(1-2*((i*.618+.04)%1));
    double r=1.66*Math.cos(lat)+u*(9+i%11),y=13.2+1.66*Math.sin(lat)+u*(i%13)-21*u*u;
    if(y<=0)continue;
    p.pushPose();p.translate(r*Math.sin(a),y,r*Math.cos(a));
    p.mulPose(Axis.YP.rotation((float)(a+u*5)));
    p.mulPose(Axis.XP.rotation((float)(-lat+u*7)));
    if(art.lod==0)art.gem(0,0,0,.33,1,.33,4,IRON,(int)(249*(1-u)));
    else{
     // Dark fragments with a narrow glowing fracture face, oriented along the old shell.
     float[] l=xyz(-.58,-.41,-.11),b=xyz(.41,-.58,-.14),h=xyz(.26,.72,-.17),o=xyz(0,0,.15),k=xyz(.09,.12,-.33);
     int op=(int)(252*(1-u));
     art.tri(l,b,o,0x1b0d18,op);art.tri(b,h,o,0x3e1520,op);art.tri(h,l,o,0x100c19,op);
     art.tri(l,b,k,RED,op);art.tri(b,h,k,i%3==0?IVORY:GOLD,op);art.tri(h,l,k,0xa42a0d,op);
    }
    p.popPose();
   }
   if(t<104){
    double f=(104-t)/4;
    for(int j=0;j<18;j++){
     double a=TAU*j/18,y=13.2+Math.sin(j*1.73)*1.72;
     float[] root=polar(.5,a,13.2),tip=polar(2+f*(j%3==0?7:4),a,y);
     float[] l=polar(1.84,a-.15,y),r=polar(1.84,a+.15,y);
     art.face(root,l,tip,r,j%3==0?IVORY:GOLD,(int)(244*f));
     art.tri(l,polar(1.84,a,y+.36),tip,RED,(int)(209*f));
    }
    for(int i=0;i<24;i++){
     double a=i*PI/12;
     art.tri(polar(29.8,a-.056,.17),polar(29.8,a+.056,.17),polar(29.92,a,2+f*(i%5+2)),i%2==0?IRON:GOLD,(int)(242*f));
    }
   }
   if(t>=101){
    double r=30*Math.sin(PI*u*.5);
    art.ring(r,.21,.27,0,TAU,GOLD,(int)(155*(1-u)));
    for(int j=1;j<=3;j++){
     double lat=j*PI/8;
     art.ring(r*Math.cos(lat),.074,r*Math.sin(lat),0,TAU,IVORY,(int)(102*(1-u)));
    }
    art.rockwake(r,art.lod==0?8:22,u,(int)(177*(1-u)));
    for(int i=0;i<12;i++){
     double a=i*PI/6;
     for(int k=0;k<12;k++){
      double l=k*PI/24,h=l+PI/24;
      art.face(sphere(r,a-.006,l),sphere(r,a+.006,l),sphere(r,a+.006,h),sphere(r,a-.006,h),GOLD,(int)(100*(1-u)));
     }
    }
   }
  }
  if(t>=122){
   double f=(t-122)/18;
   art.ground.stamp("crest_r",2+3*f,.119,0xffffff,.85*(1-f));
   art.rockwake(3+2*f,12,f,(int)(158*(1-f)));
  }
 }
 static void domain(RegaliaArt art,KingSync.SkillView v){
  double t=art.t;if(t<40)return;
  var g=art.ground;var p=art.p;
  double end=sat((300-t)/20),f=sat((t-40)/9)*end;
  g.rim(24,.22,.119,GOLD,(int)(232*end),0,1);
  g.rim(23.46,.36,.092,RED,(int)(226*f),48,1);
  g.stamp("crest_r",4.76,.058,0xff9852,.66*f);
  if(t>=280)g.rim(24*end,.23,.128,RED,(int)(198*end),0,1);
  for(int j=0;j<16;j++){
   double a=j*PI/8,x=23.72*Math.sin(a),z=23.72*Math.cos(a),y=g.height(x,z);
   p.pushPose();p.translate(x,y,z);p.mulPose(Axis.YP.rotation((float)a));
   double h=(j%2==0?2.44:1.17)*f;
   if(j%2==0&&art.lod>0){
    p.pushPose();p.scale(.61f,(float)(h*.113),.61f);Court.mesh(p,"obelisk",f,false);p.popPose();
   }else art.gem(0,h*.58,0,.25,h*.57,.19,5,RED,(int)(228*f));
   if(art.lod>0)Radiance.plate(p,"crest_r",false,0,h+.1,0,.71,-t*.016,0xffb65c,.8*f,false);
   p.popPose();
  }
  var pulse=KingSync.pulseOf(v.id());
  if(pulse==null)return;
  double u=(t+v.start()-pulse.start())/20;
  if(u<0||u>=1)return;
  g.rim(24-2.6*u,.16,.14,RED,(int)(188*(1-u)),0,1);
  for(Vec3 hit:pulse.points()){
   var q=hit.subtract(v.origin());p.pushPose();p.translate(q.x,q.y,q.z);
   Radiance.plate(p,"crest_r",false,0,.086,0,1.13,t*.055,0xff733c,1-u,true);
   Radiance.tube(p,"spire_r",false,0,.04,0,.48+.16*u,2.76*wave(.18+.82*u),-u,0xff984b,.72*(1-u),10,1);
   for(int i=0;i<6;i++)art.gem(.51*Math.sin(i*2.4),.3+u*(2+i%3),.51*Math.cos(i*2.4),.046,.23,.046,4,GOLD,(int)(232*(1-u)));
   p.popPose();
  }
 }
 static float dark(){
  var mc=Minecraft.getInstance();if(mc.level==null)return 0;
  float best=0;var cam=mc.gameRenderer.getMainCamera().getPosition();
  for(var v:KingSync.skills())if(v.kind()==11&&RoyalVisuals.current(v)){
   double age=RoyalVisuals.age(v);
   best=Math.max(best,(float)(sat((96-cam.distanceTo(v.origin()))/32)*sat(age/19)*sat((134-age)/29)));
  }
  return best;
 }
 @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor e){
  float a=dark();if(a<=0)return;
  e.setRed(e.getRed()*(1-.42f*a));e.setGreen(e.getGreen()*(1-.61f*a));e.setBlue(e.getBlue()*(1-.49f*a));
 }
}
