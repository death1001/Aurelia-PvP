package pvp.eclipseking.client;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
/** The Insignia of Totality. Visible silhouettes are faceted, depth-tested geometry. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RegaliaArt {
 static final int IRON=0x281f35,BRONZE=0xa6572c,GOLD=0xffbd4a,IVORY=0xffedbb,RED=0xee5836,BLUE=0x577cb7,ICE=0xabecff,MINT=0x87ffdf;
 static final double PI=Math.PI,TAU=2*PI;
 final PoseStack p;final VertexConsumer b;final int lod;final boolean first;final double t;
 RegaliaArt(PoseStack p,VertexConsumer b,int lod,boolean first,double t){this.p=p;this.b=b;this.lod=lod;this.first=first;this.t=t;}
 static double sat(double x){return Math.max(0,Math.min(1,x));}
 static double wave(double x){return Math.sin(PI*sat(x));}
 static float[] xyz(double x,double y,double z){return RoyalVisuals.pt(x,y,z);}
 static float[] polar(double r,double a,double h){return xyz(r*Math.sin(a),h,r*Math.cos(a));}
 void face(float[] a,float[] c,float[] d,float[] e,int col,int op){if(op>0)RoyalVisuals.face(p,b,a,c,d,e,col,Math.min(255,op));}
 void tri(float[] a,float[] c,float[] d,int col,int op){face(a,c,d,d,col,op);}
 void ring(double r,double w,double h,double a,double sweep,int col,int op){int n=Math.max(3,(int)((lod==2?64:lod==1?44:28)*Math.abs(sweep)/TAU));for(int i=0;i<n;i++){double q=a+sweep*i/n,z=q+sweep/n;face(polar(r-w,q,h),polar(r-w,z,h),polar(r+w,z,h),polar(r+w,q,h),col,op);}}
 void gem(double x,double y,double z,double rx,double ry,double rz,int n,int col,int op){
  for(int j=0;j<n;j++){double a=j*TAU/n,c=a+TAU/n;float[] l=xyz(x+rx*Math.cos(a),y,z+rz*Math.sin(a)),r=xyz(x+rx*Math.cos(c),y,z+rz*Math.sin(c));
   tri(l,r,xyz(x,y+ry,z),j%3==0?col:j%3==1?shade(col,.71):shade(col,.90),op);tri(r,l,xyz(x,y-ry*.82,z),shade(col,j%2==0?.47:.60),op);}
 }
 static int shade(int c,double k){return ((int)(((c>>16)&255)*k)<<16)|((int)(((c>>8)&255)*k)<<8)|(int)((c&255)*k);}
 void temple(double radius,double h,double a,int count,int op,int base,int high){
  ring(radius,.11,h,0,TAU,base,op);ring(radius*.88,.045,h+.024,0,TAU,high,op);
  for(int j=0;j<count;j++){double q=a+j*TAU/count;
   tri(polar(radius*.9,q-.105,h+.04),polar(radius*.9,q+.105,h+.04),polar(radius*.70,q,h+.04),base,op);
   face(polar(radius*1.02,q-.024,h),polar(radius*1.02,q+.024,h),polar(radius*1.10,q+.011,h+.12),polar(radius*1.10,q-.011,h+.12),high,op);
   if(lod>0)ring(radius*.79,.035,h+.07,q+.13,.17,high,op);}
 }
 void rockwake(double r,int n,double f,int op){for(int i=0;i<n;i++){double a=i*2.399,rr=r*(.70+.29*((i*17%23)/23.0)),s=.18+.23*(i*13%11)/11.;gem(rr*Math.cos(a),.14+wave(f)*(.8+(i%6)*.24),rr*Math.sin(a),s,s*(1.5+i%3*.45),s*.66,4,i%4==0?GOLD:i%3==0?0x706775:0x473e4e,op);}}
 // Each strip uses a dark fuller, engraved lozenges and a narrow ivory bevel.
 // The same profile follows a blade, a vortex streamline or an ascending helix.
 interface Path {float[] point(double u,double cross);}
 void strip(Path curve,double u,double v,double l,double h,int col,int op){
  face(curve.point(u,l),curve.point(v,l),curve.point(v,h),curve.point(u,h),col,op);
 }
 void goldwork(Path path,int n,int op,int accent){
  if(op<4)return;
  for(int j=0;j<n;j++){
   double u=(double)j/n,v=(j+1.)/n;
   strip(path,u,v,-1,.45,0x492812,op*4/5);
   strip(path,u,v,-1,-.88,accent,op);
   strip(path,u,v,.45,.78,accent,op);
   strip(path,u,v,.78,1,0xfff5cd,op);
   strip(path,u,v,1,1.31,GOLD,op/3);
   if(lod>0){
    strip(path,u,v,1.31,1.75,GOLD,op/8);
    if(j%6<4)strip(path,u,v,-.26,-.18,GOLD,op);
    else{
     double l=j%6==4?0:1;
     for(int k=-1;k<=1;k+=2){
      double a=-.22+l*.49*k,z=-.22+(1-l)*.49*k;
      face(path.point(u,a-.065),path.point(v,z-.065),path.point(v,z+.065),path.point(u,a+.065),IVORY,op);
     }
    }
   }
  }
 }
 void edge(double radius,double from,double to,double y,double rise,double width,int op){
  Path path=(u,x)->{
   double w=width*Math.pow(Math.max(0,Math.sin(PI*u)),.65);
   return polar(radius+w*x,from+(to-from)*u,y+rise*(u-.5)-w*x*.29);
  };
  goldwork(path,lod>0?42:18,op,GOLD);
  if(lod>0)for(int j=0;j<18;j++){
   double u=(j*.618+t*.025)%1;
   float[] a=path.point(u,1.8+j%5*.3);
   gem(a[0],a[1]+.06*(j%4),a[2],.026,.065,.027,4,j%3==0?IVORY:GOLD,(int)(op*wave(u)));
  }
 }
 void ward(double frame,double fade,boolean flash){
  int op=(int)(240*fade);
  double extent=Math.toRadians(80),r=2.18;
  for(int j=0;j<14;j++){
   double a=extent*(j/7.-1)+.008,z=a+extent/7-.016;
   double l=(2.14+.94*Math.pow(a/extent,4))*fade,h=(2.14+.94*Math.pow(z/extent,4))*fade;
   boolean wing=j<2||j>=12;
   int alpha=first?24:wing?166:53;
   gloss(polar(r,a,.09),polar(r,z,.09),polar(r,z,h),polar(r,a,l),GOLD,GOLD,wing?IRON:IVORY,wing?IRON:IVORY,(int)(alpha*fade));
   for(double y:new double[]{0,.16,.84,1}){
    double L=.085+(l-.085)*y,H=.085+(h-.085)*y,w=y==0||y==1?.06:.016;
    face(polar(r+.01,a,L),polar(r+.01,z,H),polar(r+.01,z,H+w),polar(r+.01,a,L+w),y==1?IVORY:GOLD,op);
   }
   if(j>0)face(polar(r,a,.09),polar(r,a+.012,.09),polar(r,a+.012,l),polar(r,a,l),GOLD,op/2);
   if(wing||j==3||j==10){
    double m=(a+z)/2;
    face(polar(r+.02,a,.51*l),polar(r+.02,m,.1*l),polar(r+.02,z,.51*l),polar(r+.02,m,1.09*l),GOLD,op);
    face(polar(r+.04,a+.025,.51*l),polar(r+.04,m,.18*l),polar(r+.04,z-.025,.51*l),polar(r+.04,m,1.01*l),wing?IRON:BRONZE,op);
   }
  }
  ring(r,.046,.08,-extent,2*extent,GOLD,op);
  p.pushPose();p.translate(first?.85:0,1.18*fade,r);float k=first?.26f:.58f;p.scale(k,k,k);
  lionFace(op);
  p.pushPose();p.mulPose(Axis.XP.rotationDegrees(90));temple(1.46,0,0,8,op,BRONZE,GOLD);p.popPose();p.popPose();
  if(flash){Radiance.cross(p,Radiance.STAR,1.45,1.49,1.65,.67,frame*.08,GOLD,first?.12:.34);
   for(int i=0;i<10;i++){double a=i*TAU/10;tri(xyz(1.41,1.49,1.70),xyz(1.49,1.56,1.68),xyz(1.45+.6*Math.cos(a),1.49+.66*Math.sin(a),1.71-.50*Math.cos(a)),IVORY,op);}}
 }
 void fissure(double x,double z,double X,double Z,double w,int op){
  double dx=Z-z,dz=x-X,k=w/Math.max(.01,Math.hypot(dx,dz));dx*=k;dz*=k;
  for(int i=0;i<3;i++){
   double h=.052+i*.009;
   face(xyz(x-dx,h,z-dz),xyz(x+dx,h,z+dz),xyz(X+dx*.56,h,Z+dz*.56),xyz(X-dx*.56,h,Z-dz*.56),i==0?0x2e1b13:i==1?GOLD:IVORY,op);
   dx*=.48;dz*=.48;
  }
 }
 void melee(int move,double age){
  double f=sat(age/(move==3?11.:8.)),life=sat((1-f)*3);int op=(int)(250*life);
  if(move==1){
   double r=4.61+.28*f;
   edge(r,-1.222,1.222,1.44,.32,.53,op);
   Radiance.slash(p,r,.48,1.49,.32,-1.22,1.22,0,GOLD,life*.68,lod>0?36:18);
   edge(r-.75,-1.12,.84,1.56,.19,.08,op/2);
  }else if(move==2){
   // A rising diagonal with its root above the floor throughout the cut.
   double lift=.48*f;
   Path path=(u,x)->{
    double w=.49*Math.sin(PI*u),a=-.79+1.69*u;
    return xyz((u-.5)*4.5+x*w*.74,.14+lift+5.10*u+x*w*.23,1.32+2.86*Math.cos(a)+x*w);
   };
   goldwork(path,lod>0?36:18,op,GOLD);
   for(int j=0;j<24;j++)strip(path,j/24.,(j+1)/24.,-1.62,-1.33,ICE,op*2/3);
   for(int j=0;j<14;j++){float[] pt=path.point((j*.38+f)%1,1.5+j%3);gem(pt[0],pt[1],pt[2],.042,.17,.04,4,IVORY,op);}
  }else if(move==3){
   double end=Math.min(8,2.4+age*2.8);
   for(int j=0;j<16;j++){
    double z=.39+j*.47;if(z>end)break;
    double x=.37*Math.sin(j*2.4),X=.37*Math.sin((j+1)*2.4),side=j%2==0?1:-1;
    fissure(x,z,X,z+.47,.21,op);
    fissure(x,z,side*.93,z+.43,.115,op);
    fissure(side*.93,z+.43,side*1.72,z+.24,.074,op);
    if(lod>0)gem(side*(1.12+.39*Math.sin(j)),.15+wave(f)*(.46+.27*(j%4)),z,.14,.19,.14,4,0x79624d,op);
   }
   Radiance.flash(p,0,.36,1.96,1.36,age,GOLD,life*.32);
   if(age>=3)edge(end-.47,-.21,.21,.17,.02,.32,op/2);
  }else if(move==5){
   double r=1.75+7.25*Math.sin(f*PI*.5);
   for(int j=0;j<3;j++)edge(r*(1-j*.23),-PI/3,PI/3,.28+j*.34,.06,j==0?.47:.21,op*(5-j)/5);
   for(int i=-4;i<=4;i++){double a=i*.215;
    tri(polar(r*.72,a-.04,.21),polar(r*.72,a+.04,.21),polar(r+.19,a,.69),GOLD,op);
    tri(polar(r*.35,a,.11),polar(r*.87,a+.012,.15),polar(r*.87,a-.012,.15),IVORY,op);}
   if(!first){p.pushPose();p.translate(0,.81,r*.64);p.scale(.57f,.57f,.57f);lionFace(op);p.popPose();}
  }
 }
 void lionFace(int op){
  if(lod>0&&Radiance.lion(p,b,op)){
   Radiance.cross(p,Radiance.HALO,0,.27,1.02,.75,t*.05,Radiance.FIRE,op/255.*.33);return;
  }
  RoyalVisuals.lion(p,b,op);
  // A recessed nose bridge, projecting paired muzzle, whisker pads, brows and teeth.
  // The dark recess has geometry, so the expression holds in profile as well as head on.
  for(int k:new int[]{-1,1}){
   gem(k*.34,-.43,1.09,.32,.27,.25,6,0xc18b54,op);
   gem(k*.42,-.68,1.10,.075,.20,.07,4,IVORY,op);
   float[] a=xyz(k*.10,.28,1.09),c=xyz(k*.59,.47,.83),d=xyz(k*.50,.09,.95),e=xyz(k*.18,.10,1.10);
   face(a,c,d,e,IRON,op);
   tri(xyz(k*.18,.24,1.105),xyz(k*.52,.37,.91),xyz(k*.33,.155,1.063),0xff6743,op);
   gem(k*.33,.25,1.05,.045,.105,.044,4,IVORY,op);
   tri(xyz(k*.14,.32,1.09),xyz(k*.65,.51,.81),xyz(k*.55,.57,.72),GOLD,op);
   tri(xyz(k*.58,.68,.41),xyz(k*.86,1.12,.19),xyz(k*.71,.67,.49),IRON,op);
   for(int j=0;j<3;j++)gem(k*(.23+j*.10),-.44+.042*(j%2),1.30-.04*j,.025,.025,.022,4,IRON,op);
  }
  gem(0,-.25,1.28,.21,.16,.14,5,IRON,op);
  tri(xyz(-.20,-.69,1.03),xyz(.20,-.69,1.03),xyz(0,-.95,.93),BRONZE,op);
 }
 void lion(double speed,int op){ // Full heraldic quadruped, with an actual flank silhouette and galloping legs.
  // A close third-person camera can cross the charge's giant shoulder/head.
  // Suppress only the sculptural body when the viewer enters it, retain distant trails.
  double distance=Radiance.location(p,0,.12,-.24).length()/Math.max(.001,Radiance.scale(p));
  double clarity=Radiance.smooth((distance-1.60)/1.15);op=(int)(op*clarity);if(op<8)return;
  gem(0,-.1,-.70,.78,.70,1.12,8,IRON,op);gem(0,.06,-.15,.89,.78,.85,8,BRONZE,op);
  gem(0,-.18,-1.53,.55,.54,.75,6,IRON,op);
  for(int side:new int[]{-1,1}){for(int j=0;j<3;j++){double z=-.23-j*.5;
    tri(xyz(side*.6,.4,z+.3),xyz(side*.80,.08,z-.05),xyz(side*.51,.04,z-.81),j%2==0?GOLD:RED,op);}
   for(int j=0;j<2;j++){p.pushPose();p.translate(side*(j==0?.55:.45),-.45,j==0?-.10:-1.51);
    p.mulPose(Axis.XP.rotationDegrees((float)(-25+33*Math.sin(speed+j*PI+side*.65))));gem(0,-.28,.001,.22,.47,.25,5,BRONZE,op);gem(0,-.67,.18,.23,.23,.35,5,GOLD,op);p.popPose();}}
  p.pushPose();p.translate(0,.47,.55);lionFace(op);p.popPose();
  Radiance.cross(p,Radiance.HALO,0,.22,-.18,1.38,speed*.1,Radiance.FIRE,op/255.*.49);
  for(int m=0;m<(lod==0?4:8);m++){double a=m*TAU/8,c=Math.cos(a),S=Math.sin(a),w=.19;double z=-2.9-.25*Math.sin(speed+m);
   Radiance.quad(p,Radiance.STREAM,true,xyz(c*.82-w*S,.48+S*.85+w*c,.62),xyz(c*.82+w*S,.48+S*.85-w*c,.62),xyz(c*1.16+w*S,.46+S*1.08-w*c,z),xyz(c*1.16-w*S,.46+S*1.08+w*c,z),0,0,1,1,m%2==0?Radiance.GOLD:Radiance.FIRE,op/255.*.9);}
  for(int j=0;j<(lod>0?11:6);j++){double a=j*TAU/(lod>0?11:6),x=Math.cos(a),y=Math.sin(a);float[] prev=xyz(.87*x,.42+.88*y,.51);for(int h=0;h<5;h++){
   float[] next=xyz(x*(1.1+.06*h)+.074*Math.sin(speed+1.5*h+j),.45+y*(1.06+.07*h)+.17*Math.sin(h*.8+speed+j),-.24-.56*h);
   double w=.14*(1-h*.18);face(xyz(prev[0]-w*y,prev[1]+w*x,prev[2]),xyz(prev[0]+w*y,prev[1]-w*x,prev[2]),next,next,j%3==0?IVORY:j%3==1?RED:GOLD,op*(6-h)/7);prev=next;}}
 }
 void gloss(float[] a,float[] c,float[] d,float[] e,int A,int C,int D,int E,int op){
  RoyalVisuals.tinted(p,b,a,A,op);RoyalVisuals.tinted(p,b,c,C,op);RoyalVisuals.tinted(p,b,d,D,op);RoyalVisuals.tinted(p,b,e,E,op);
 }
 void lance(double h,double k,int which,int op){
  int light=0xffefc3,mid=0xe7a545,deep=0x3a241c;
  p.pushPose();p.translate(0,h,0);p.scale((float)k,(float)k,(float)k);
  // Forged double-edged leaf with continuous metallic value ramps, a central fuller,
  // swept crescent lugs, ivory cutting edges and a faceted pommel. Tip is downward.
  double[] ys={-2.20,-.32,.36,.63,.89,1.51,1.75},rs={.012,.30,.39,.22,.085,.077,.16};
  for(int c=0;c<6;c++){double a=c*TAU/6,z=(c+1)*TAU/6;
   for(int j=0;j<ys.length-1;j++){float[] v0=polar(rs[j],a,ys[j]),v1=polar(rs[j],z,ys[j]),v2=polar(rs[j+1],z,ys[j+1]),v3=polar(rs[j+1],a,ys[j+1]);
    int L=(c%3==0)?light:(c%3==1)?mid:deep,R=(c%3==0)?mid:(c%3==1)?deep:light;
    gloss(v0,v1,v2,v3,j==0?light:L,j==0?light:R,R,L,op);}
   if(c%2==0){double az=a+.11;
    gloss(polar(.024,a,-2.06),polar(.025,az,-2.06),polar(.419,az,.35),polar(.419,a,.35),light,light,light,IVORY,op);
    float[] a0=polar(.07,a,.46),b0=polar(.25,a,.30),c0=polar(.63,a,.82),d0=polar(.54,a,.78);
    gloss(a0,b0,c0,d0,BRONZE,GOLD,light,IVORY,op);
    tri(c0,polar(.53,a+.05,.76),polar(.42,a,1.02),GOLD,op);}
  }
  Radiance.spire(p,0,-2.0,0,.42,3.72,t,Radiance.GOLD,.22*op/255.,lod);
  for(int j=0;j<3;j++)ring(.12-j*.013,.024,.89+j*.16,0,TAU,j==1?light:GOLD,op);
  gem(0,1.78,0,.14,.29,.14,5,GOLD,op);p.popPose();
 }
 void dial(double r,double y,int count,int op){
  ring(r-.25,.25,y,0,TAU,0x392419,op*2/3);
  ring(r-.48,.033,y+.016,0,TAU,GOLD,op);
  ring(r,.051,y+.016,0,TAU,IVORY,op);
  for(int i=0;i<count;i++){
   double a=TAU*i/count,w=.33/r;
   face(polar(r-.25,a-w,y+.03),polar(r-.08,a,y+.03),polar(r-.25,a+w,y+.03),polar(r-.42,a,y+.03),GOLD,op);
   if(lod>0)ring(r-.25,.021,y+.04,a+w,TAU/count-2*w,BRONZE,op);
  }
 }
 void stomp(KingSync.SkillView v){
  if(t<16){
   double f=sat((t+1)/7)*sat((16-t)/5);
   p.pushPose();p.mulPose(Axis.YP.rotationDegrees(-v.yaw()));
   p.translate(0,3.15+1.65*f,-.48);float size=(float)(1.58*f);p.scale(size,size,size);
   if(!first){lionFace((int)(213*f));Radiance.cross(p,Radiance.HALO,0,0,0,1.72,t*.04,GOLD,.72*f);}
   p.popPose();
  }
  if(t>8)Radiance.flash(p,0,.27,0,2.05,t,GOLD,sat((16-t)/6));
  for(int i=1;i<=3;i++){
   double f=t-(6+i*3),r=i*3;
   ring(r,.036,.077,0,TAU,GOLD,(int)(155*sat((24-t)/4)));
   if(f< -2||f>=10)continue;
   r*=.72+.28*sat((f+2)/2);
   int op=(int)(237*sat((f+2)/2)*sat((10-f)/7));
   dial(r,.10,8*i,op);
   for(int j=0;j<16;j++){
    double a=TAU*j/16;
    tri(polar(r-.12,a-.055,.14),polar(r-.12,a+.055,.14),polar(r+.36,a,.33+.39*wave(f/9)),i==2?GOLD:IVORY,op);
   }
   Radiance.ring(p,r,.21,.32,t,GOLD,op/380.,lod==2?56:28);
   if(!first&&lod>0)rockwake(r,9,sat(f/9),op);
  }
  if(v.form()>=2&&t>=17)ring(Math.min(9,(t-16)*1.35),.14,.22,0,TAU,RED,(int)(204*sat((24-t)/3)));
 }
 void charge(KingSync.SkillView v,Vec3 center){
  p.mulPose(Axis.YP.rotationDegrees(-v.yaw()));
  boolean braking=v.end()>=0;
  double f=braking?sat((t-v.end())/9):0,length=Math.min(24,center.subtract(v.origin()).horizontalDistance());
  int op=(int)(246*(1-f));
  if(!braking&&!first){
   p.pushPose();float k=(float)(.64+.42*sat(t/11));
   p.translate(0,1.23,1.44);p.scale(k,k,k);lion(t*.77,218);p.popPose();
  }
  for(int side:new int[]{-1,1}){
   double x=side*1.44;
   if(t<11){face(xyz(x-.05,.08,0),xyz(x+.05,.08,0),xyz(x+.05,.08,24),xyz(x-.05,.08,24),GOLD,190);continue;}
   if(length<.03)continue;
   // A raised, continuous filament keeps both tracks visible at grazing angles.
   goldwork((u,h)->xyz(x+.15*h,.13+.073*h,-length*u),lod==2?24:12,op,GOLD);
   for(int j=0;j<2;j++){
    double y=.07+j*.075;
    face(xyz(x,y,0),xyz(x,y+.076,0),xyz(x,y+.076,-length),xyz(x,y,-length),j==0?0xdf651d:IVORY,op);
   }
   for(int i=0;i<Math.min(24,length*1.66);i++){
    double z=-.6*i,h=.1+.39*(1+Math.sin(t*.71+i*4.2))*.5;
    tri(xyz(x-.09,.12,z),xyz(x+.09,.12,z),xyz(x+side*.12,h,z-.64),i%3==0?IVORY:RED,op);
   }
  }
  if(braking){
   Radiance.flash(p,0,.95,0,3.34,t,GOLD,(1-f)*(first?.23:.89));
   dial(1+3*Math.sin(f*PI/2),.11,12,op);rockwake(4,lod==2?18:8,f,op);
   for(int i=0;i<14;i++){double a=i*TAU/14;
    tri(polar(1,a-.15,.14),polar(1,a+.15,.14),polar(3.6,a,1+wave(f)*(1+i%3)),i%2==0?GOLD:IVORY,op);}
  }
 }
 void lances(KingSync.SkillView v,Vec3 center){
  for(int i=0;i<8;i++){
   double launch=30+i*4;
   if(t>=launch)continue;
   double a=i*PI/4+.06*Math.min(t,24);
   p.pushPose();p.mulPose(Axis.YP.rotationDegrees(-v.yaw()));
   p.translate(3.33*Math.sin(a),4.5+2.25*Math.cos(a),-.9);
   p.mulPose(Axis.ZP.rotation((float)(PI-a)));
   double f=sat(t/16);lance(0,.20+.44*f,i,(int)(240*sat((launch-t)/3)));p.popPose();
  }
  for(int i=0;i<v.points().size();i++){
   Vec3 q=v.points().get(i).subtract(center);p.pushPose();p.translate(q.x,q.y,q.z);
   for(int j=i;j<8;j+=v.points().size()){
    double f=t-40-j*4,r=v.form()>=2&&j==7?3.5:2.8;
    if(f<0){
     ring(r,.06,.078,0,TAU,j==7?RED:GOLD,230);
     if(f>=-10){
      dial(1.02,.09,8,220);lance(2.56-1.16*f,1.16,j,250);
      Radiance.spire(p,0,.1-1.16*f,0,.33,6,t,GOLD,.5,lod);
     }
    }else if(f<10){
     double u=f/10;int op=(int)(245*(1-u));
     if(f<5)lance(2.56,1.16,j,(int)(244*(1-f/5)));
     Radiance.flash(p,0,.55,0,1.45,t,GOLD,.40*(1-u));
     ring(r,.08,.12,0,TAU,IVORY,op);dial(.66+(r-.66)*u,.17,8,op);
     for(int n=0;n<9;n++){double a=n*TAU/9+j;
      tri(polar(.36,a-.27,.09),polar(.36,a+.27,.09),polar(1.42,a,.33+wave(u)*(1+n%3)),n%2==0?IVORY:GOLD,op);}
    }
   }
   p.popPose();
  }
 }
 void vortex(KingSync.SkillView v){
  double max=v.form()>=2?19:16;
  int op=(int)(229*sat((76-t)/12));
  dial(max,.08,lod==2?80:40,op);dial(6,.11,32,op);
  Radiance.seal(p,0,.15,0,4.8,t,GOLD,.74*op/255.);
  if(t>=14&&t<64){
   // Smoky circular ground, with a clear break at the central blast radius.
   ring((max+6)*.5,(max-6)*.5,.047,0,TAU,0x251620,73);
   ring(3.0,2.94,.045,0,TAU,0x442510,84);
   ring(5.47,.032,.12,0,TAU,GOLD,175);
   int arms=lod==0?4:8;
   for(int j=0;j<arms;j++){
    double az=j*TAU/arms-t*.046,head=(1-(t*.036+j*.275)%1);
    Path flow=(u,h)->{
     double r=1.2+(max-1.9)*u,a=az+2.64*(1-u)*(1-u);
     double w=(.29+.65*Math.exp(-42*(u-head)*(u-head)))*wave(u);
     return polar(r+h*w*.48,a+w*h/r,.14+.73*(1-u)*(1-u)+.16*w*h);
    };
    goldwork(flow,lod==2?30:12,op,GOLD);
    float[] pos=flow.point(head,0);
    gem(pos[0],pos[1]+.22,pos[2],.18,.31,.18,5,IVORY,op);
   }
   Radiance.ring(p,1.9,.32,.42,t,GOLD,.66,lod==0?24:48);
  }
  if(t>=64){
   double f=sat((t-64)/12);
   Radiance.flash(p,0,1.03,0,4.8,t,GOLD,(first?.23:1)*(1-f));
   rockwake(6,20,f,op);ring(.4+5.6*f,.37,.45,0,TAU,IVORY,op);
  }
 }
 void domain(KingSync.SkillView v,Vec3 center){
  int op=(int)(237*sat((300-t)/20));double f=sat(t/40);
  dial(3.8,.10,24,op);ring(24,.065,.12,0,TAU,GOLD,op);
  if(t<40){Radiance.seal(p,0,.17,0,1+f*3,t,GOLD,f);ring(3+21*f,.15,.12,0,TAU,IVORY,op);return;}
  dial(24,.18,64,op);ring(23,.07,.087,0,TAU,GOLD,op);
  for(int j=0;j<32;j++){
   double a=TAU*j/32;
   ring(23.74,.34,.23,a-.012,.024,GOLD,op);
   if(j%4!=0)continue;
   for(int m=0;m<2;m++){
    double r=24.5+.57*m+.2*Math.sin(t*.17);
    for(int i:new int[]{-1,1})
     face(polar(r,a+i*.045,.17),polar(r+.21,a+i*.045,.17),polar(r+.88,a,.22),polar(r+.56,a,.22),m==0?IVORY:GOLD,op);
   }
   face(polar(1,a-.018,.11),polar(1,a+.018,.11),polar(7,a+.004,.11),polar(7,a-.004,.11),GOLD,op);
   tri(polar(7,a-.041,.12),polar(7,a+.041,.12),polar(7.72,a,.12),IVORY,op);
  }
  if(t>=60&&t<300){
   double u=(t-v.end())/20;
   if(u<0||u>=1)return;
   for(Vec3 hit:v.points()){
    Vec3 x=hit.subtract(center);p.pushPose();p.translate(x.x,x.y,x.z);
    ring(.68,.073,.09,0,TAU,RED,(int)(op*(1-u)));
    Radiance.plate(p,Radiance.CORONA,true,0,.11,0,1.1,t*.04,RED,(1-u)*.6,true);
    for(int i=0;i<6;i++){
     double a=i*TAU/6;
     gem(.57*Math.sin(a),.29+u*(2+i%3),.57*Math.cos(a),.044,.16,.044,4,i%2==0?RED:GOLD,(int)(op*(1-u)));
    }
    for(int j=0;j<3;j++){
     double a=j*TAU/3+t*.12;
     for(int i=0;i<10;i++){
      double y=i*.27+u*.52,r=.32+i*.031,b=a+i*.29;
      face(polar(r,b,y),polar(r+.16,b,y),polar(r+.14,b+.29,y+.27),polar(r,b+.29,y+.27),i%3==0?GOLD:RED,(int)(op*(1-u)*(1-i*.076)));
     }
    }
    p.popPose();
   }
  }
 }
 void eclipse(KingSync.SkillView v){
  double yaw=Math.toRadians(v.yaw());
  if(t<34){
   int op=(int)(218*sat(t/6)*sat((34-t)/9));
   for(int i=0;i<4;i++){
    double a=yaw+i*PI/2+t*.092;
    goldwork((u,h)->polar(2.3+2.1*u+.24*h*wave(u),a+2.72*u,.12+4.3*u+.39*h*wave(u)),lod==0?12:24,op,GOLD);
   }
  }
  if(t>=67&&t<116){
   for(int j=0;j<8;j++){
    double a=yaw+Math.toRadians(22.5+j*45),u=t-(70+j*3);
    int op=(int)(236*sat((u+3)/3)*sat((116-t)/16));
    if(op==0)continue;
    p.pushPose();p.translate(-13*Math.sin(a),0,13*Math.cos(a));
    dial(1.52,.12,8,op);
    if(u>=0){
     double h=(8.6+.43*(j%2))*sat((u+1)/4);
     Radiance.spire(p,0,0,0,.65,h,t,GOLD,.61*op/255.,lod);
     for(int i=0;i<6;i++){
      double b=i*TAU/6,r=.38;
      gloss(polar(r,b,.05),polar(r,b+TAU/6,.05),polar(r,b+TAU/6,h),polar(r,b,h),IVORY,GOLD,0x945022,IRON,op);
      face(polar(r+.02,b,.09),polar(r+.02,b+.15,.09),polar(r+.02,b+.15,h),polar(r+.02,b,h),IVORY,op);
      tri(polar(r,b,h),polar(r,b+TAU/6,h),xyz(0,h+.96,0),i%2==0?GOLD:IVORY,op);
     }
     gem(0,h+1.13,0,.24,.45,.24,4,IVORY,op);
     goldwork((l,k)->polar(.92+.09*k,l*TAU*1.45+t*.12,(.12+.82*l)*h+.08*k),lod==0?12:30,op,GOLD);
    }
    p.popPose();
   }
  }
  if(t>=100&&t<125){
   double u=sat((t-100)/25),r=.8+29.2*Math.sin(PI*u/2);
   int op=(int)(218*(1-u));
   Radiance.ring(p,r,.23,.63,t,GOLD,1-u,lod==2?80:40);
   rockwake(r,lod==2?32:12,u,op);
   for(int j=0;j<4;j++){
    double el=.18+j*.31;
    ring(r*Math.cos(el),.115,r*.46*Math.sin(el),0,TAU,IVORY,op/2);
   }
   for(int i=0;i<16;i++){
    double a=i*PI/8;
    for(int j=0;j<14;j++){
     double el=j*PI/28,en=el+PI/28,w=.005+.004*Math.sin(el);
     face(polar(r*Math.cos(el),a-w,r*.46*Math.sin(el)),polar(r*Math.cos(en),a-w,r*.46*Math.sin(en)),polar(r*Math.cos(en),a+w,r*.46*Math.sin(en)),polar(r*Math.cos(el),a+w,r*.46*Math.sin(el)),i%2==0?IVORY:GOLD,op);
    }
   }
   Radiance.cross(p,Radiance.STAR,0,r*.46,0,3.6,t*.012,IVORY,1-u);
  }
 }
 void skill(KingSync.SkillView v,Vec3 center){
  switch(v.kind()){
   case 6 -> stomp(v);
   case 7 -> charge(v,center);
   case 8 -> lances(v,center);
   case 9 -> vortex(v);
   case 10 -> {
    double f=sat((t+1)/12),fade=sat((40-t)/20);
    Radiance.seal(p,0,.12,0,2.1+f*.9,t,GOLD,fade);
    Radiance.ring(p,2.6+f*1.2,.10,.16,t,GOLD,fade,lod==2?48:24);
    if(t>=12&&t<27)Radiance.ash(p,3.1,2.2,t,Radiance.FIRE,fade,lod);
   }
   case 12 -> domain(v,center);
   case 11 -> {
    TotalityFX.draw(p,b,v,t,Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(center),first);
    eclipse(v);
   }
  }
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;var mc=Minecraft.getInstance();if(mc.level==null)return;
  var cam=e.getCamera().getPosition();var src=mc.renderBuffers().bufferSource();var s=e.getPoseStack();VertexConsumer out=null;float dt=e.getPartialTick();
  for(var player:mc.level.players()){var state=KingSync.get(player.getUUID());double d=cam.distanceTo(player.position());if(state==null||player.isSpectator()||player.isInvisible()||d>58)continue;
   int m=state.melee();double fade=mc.level.getGameTime()-state.shieldFade()+dt;double phase=state.shiftStart()<0?-1:mc.level.getGameTime()-state.shiftStart()+dt;
   if(m==0&&(fade<0||fade>=4)&&(phase<0||phase>=30))continue;
   if(out==null)out=src.getBuffer(RoyalVisuals.SOLID);double frame=state.meleeFrame((float)(mc.level.getGameTime()-state.meleeStart())+dt);
   var art=new RegaliaArt(s,out,d>32?0:2,player==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson(),frame);
   Vec3 pos=player.getPosition(dt).subtract(cam);s.pushPose();try{s.translate(pos.x,pos.y,pos.z);
    if(phase>=0&&phase<30){double u=sat(phase/30.),r=1.15+1.18*wave(u);
     Radiance.seal(s,0,.16,0,r*1.1,phase,state.formGoal()==3?Radiance.FIRE:Radiance.GOLD,wave(u)*.9);
     Radiance.ring(s,r,.82+wave(u)*1.6,.34,phase,Radiance.GOLD,wave(u)*.9,d>32?24:48);
     Radiance.ash(s,r,3.3,phase,Radiance.FIRE,wave(u)*.87,d>32?0:2);for(int j=0;j<(d>32?6:16);j++){double a=j*2.399+u*TAU,h=.38+((j*.237+u*.57)%1)*3.3;
     art.gem(r*Math.sin(a),h,r*Math.cos(a),.095,.18+.18*wave(u),.08,5,j%3==0?IVORY:state.formGoal()==3?RED:GOLD,(int)(242*wave(u)));}
     if(phase>9)art.temple(.7+(phase-9)*.15,.15,u,8,(int)(225*(1-u)),BRONZE,GOLD);}
    int release=m==1?5:m==2?7:m==3?13:5;
    float yaw=m==4||m==0||frame<release?Mth.rotLerp(dt,player.yRotO,player.getYRot()):state.meleeYaw();s.mulPose(Axis.YP.rotationDegrees(-yaw));
    if(m==4||m==0&&fade>=0&&fade<4){double opacity=m==4?sat((frame+1)/4):1-fade/4;long flash=mc.level.getGameTime()-state.flash();art.ward(frame,opacity,flash>=0&&flash<4);}
    else if(m>0&&frame>=release&&frame<release+(m==3?11:8))art.melee(m,frame-release);
   }finally{s.popPose();}
  }
  int count=0;for(var v:KingSync.skills()){if(!RoyalVisuals.current(v)||count>=24)continue;Vec3 center=v.origin();if(v.kind()==7){var a=mc.level.getPlayerByUUID(v.actor());center=a==null||v.end()>=0?v.position():a.getPosition(dt);}double d=center.distanceTo(cam);if(d>(v.kind()==11?128:100))continue;count++;
   if(out==null)out=src.getBuffer(RoyalVisuals.SOLID);boolean first=mc.player!=null&&mc.player.getUUID().equals(v.actor())&&mc.getCameraEntity()==mc.player&&mc.options.getCameraType().isFirstPerson();
   int lod=d>54?0:d>27||mc.options.graphicsMode().get()==GraphicsStatus.FAST?1:2;
   var art=new RegaliaArt(s,out,lod,first,RoyalVisuals.age(v)+dt);s.pushPose();try{Vec3 q=center.subtract(cam);s.translate(q.x,q.y,q.z);art.skill(v,center);}finally{s.popPose();}}
  if(out!=null)src.endBatch(RoyalVisuals.SOLID);
  Radiance.end();
 }
}
