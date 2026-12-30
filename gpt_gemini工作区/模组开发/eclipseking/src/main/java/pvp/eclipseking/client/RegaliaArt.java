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
  if(flash){
   Radiance.ring(p,1.14,.09,.10,frame,GOLD,first?.18:.74,28);
   Radiance.cross(p,Radiance.STAR,1.45,1.49,1.65,.67,frame*.08,GOLD,first?.12:.34);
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
   // One readable arc, with broken red-gold accents along the inner bevel.
   for(int i=0;i<7;i++)ring(r-.32,.026,1.40+.032*i,-1.04+i*.31,.08,RED,op*2/3);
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
   edge(r,-PI/3,PI/3,.58,.06,.46,op);
   Radiance.ring(p,.54+1.7*f,.10,.12,age,GOLD,life*.58,lod>0?24:12);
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
 Court ground;
 // Only simplify overlapping ground stamps. Preserve each origin, radius and hit frame.
 private static boolean crowded(KingSync.SkillView self){
  int nearby=0;
  for(var other:KingSync.skills()){
   if(other.kind()==6&&RoyalVisuals.current(other)&&self.origin().distanceToSqr(other.origin())<=18*18&&++nearby>=4)return true;
  }
  return false;
 }
 void stomp(KingSync.SkillView v){
  boolean packed=crowded(v);
  double fade=sat((24-t)/2);
  ground.stamp("crest_z",packed?1.36:2.98,.045,0xffffff,sat(t/6)*fade);
  for(int i=0;i<3;i++){
   double r=3+i*3,age=t-9-i*3;
   boolean blood=v.form()>=2&&age>=8;
   if(blood)age-=8;
   if(packed){
    // A dark bevel with a gold or crimson lip. Flash for two ticks after each wave.
    double pulse=age>=0&&age<2?1-age*.5:0;
    int opacity=(int)(fade*(age<0?130:176+76*pulse));
    ground.rim(r,.145+.095*pulse,.061,IRON,opacity,0,1);
    ground.rim(r,.069+.061*pulse,.081,blood?RED:GOLD,opacity,blood?16:0,1);
    if(pulse>0)for(int k=0;k<8;k++){
     double a=TAU*k/8+i*.33;
     var q=ground.at(r-.28,a,.12+.24*pulse);
     gem(q[0],q[1],q[2],.11,.24,.11,4,blood?RED:GOLD,opacity);
    }
    continue;
   }
   if(i>0)ground.stamp("band_z",r,.042,blood?0xff4c24:0xffffff,(age<0?.61:.96)*fade);
   ground.rim(r,.115,.078,blood?RED:GOLD,(int)(fade*(age<0?145:250)),blood?24:0,1);
   int count=12+i*8;
   for(int j=0;j<count;j++){
    double a=j*TAU/count,w=.32/r;
    int op=(int)(fade*(age<0?140:242));
    face(ground.at(r-.21,a-w,.09),ground.at(r-.12,a,.09),ground.at(r-.21,a+w,.09),
         ground.at(r-.78,a,.11),blood?RED:IRON,op);
    tri(ground.at(r-.21,a-w*.65,.13),ground.at(r-.21,a+w*.65,.13),
        ground.at(r-.62,a,.14),blood?GOLD:IVORY,op);
   }
   if(age<0||age>=8)continue;
   double u=age/8;
   int op=(int)(245*fade*sat((8-age)/4));
   for(int j=0;j<(lod==0?8:16);j++){
    double a=TAU*j/(lod==0?8:16)+i*.17;
    for(int k=0;k<4;k++){
     double len=r-2.88+k*.67,bend=.23*Math.sin(j*71+k*4);
     double x=Math.sin(a)*len+Math.cos(a)*bend,z=Math.cos(a)*len-Math.sin(a)*bend;
     double bend2=.23*Math.sin(j*71+(k+1)*4);
     double X=Math.sin(a)*(len+.67)+Math.cos(a)*bend2,Z=Math.cos(a)*(len+.67)-Math.sin(a)*bend2;
     double h=ground.height(x,z),H=ground.height(X,Z);
     for(int layer=0;layer<2;layer++){
      double width=(layer==0?.145:.055)*(1-.16*k),dx=width*Math.cos(a),dz=-width*Math.sin(a),y=.07+.029*layer;
      face(xyz(x-dx,h+y,z-dz),xyz(x+dx,h+y,z+dz),xyz(X+dx,H+y,Z+dz),xyz(X-dx,H+y,Z-dz),
          layer==0?0x170e1d:blood?RED:GOLD,op);
     }
    }
    double lift=(.25+wave(u)*(.56+j%3*.29))*(first?.30:1);
    var q=ground.at(r-.48,a,lift);
    gem(q[0],q[1],q[2],.21,.14+lift*.27,.18,4,blood?0x702022:0x403444,op);
    tri(ground.at(r-.94,a-.26/r,.06),ground.at(r-.94,a+.26/r,.06),ground.at(r-.11,a,.26+lift*.6),blood?RED:GOLD,op);
   }
   Radiance.ring(p,r-.26,.22,.18+.28*wave(u),t,blood?RED:GOLD,op/480.,lod==2?56:28);
  }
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
 void charge(KingSync.SkillView v,Vec3 center){
  boolean braking=v.end()>=0;
  double f=braking?sat((t-v.end())/9):0;
  int op=(int)(246*(1-f));
  if(!braking){
   p.pushPose();p.mulPose(Axis.YP.rotationDegrees(-v.yaw()));
   if(!first){
    p.pushPose();float k=(float)(.48+.30*sat(t/11));
    p.translate(0,1.01,2.30);p.scale(k,k,k);
    double clarity=Radiance.smooth((Radiance.location(p,0,.12,-.24).length()/k-1.6)/1.15);
    if(clarity>.03){
    lion(t*.77,(int)(234*clarity));
    for(int side:new int[]{-1,1})for(int j=0;j<3;j++){
     p.pushPose();p.translate(side*(.91-j*.09),.17,-.16-j*.51);
     p.mulPose(Axis.YP.rotationDegrees(side*78));
     p.scale(.94f,.96f,.94f);Court.mesh(p,"mantle",.98*clarity,false);p.popPose();
    }
    for(int i=-2;i<=2;i++){
     double h=1.74-.14*Math.abs(i);
     gem(i*.31,h,1.12,.135,.38,.15,5,i==0?RED:GOLD,(int)(242*clarity));
    }
    }
    p.popPose();
   }
   if(t<11)for(double x:new double[]{-1.5,1.5}){
    Vec3 a=Vec3.directionFromRotation(0,v.yaw());
    for(int z=0;z<24;z++){
     double y=ground.height(a.x*z+a.z*x,a.z*z-a.x*x)+.06;
     double h=ground.height(a.x*(z+1)+a.z*x,a.z*(z+1)-a.x*x)+.06;
     face(xyz(x-.04,y,z),xyz(x+.04,y,z),xyz(x+.04,h,z+1),xyz(x-.04,h,z+1),GOLD,190);
    }
   }
   p.popPose();
  }
  if(!braking||v.form()>=2)tracks(v,center,braking);
  if(braking){
   Radiance.flash(p,0,.95,0,2.2,t,GOLD,(1-f)*(first?.06:.18));
   ground.stamp("crest_x",4,.045,0xffffff,1-f);
   ground.rim(4,.19,.09,GOLD,op,0,1);
   rockwake(4,lod==2?14:6,f,op);
   for(int i=0;i<14;i++){double a=i*TAU/14;
    tri(polar(1,a-.15,.14),polar(1,a+.15,.14),ground.at(3.85,a,.45+wave(f)*(.7+i%3)),i%2==0?GOLD:IVORY,op);}
  }
 }
 // Offset the sampled polyline using shared miters. Zero length wall samples have no footprint.
 void tracks(KingSync.SkillView v,Vec3 center,boolean ash){
  double width=ash?1.3:1.5;
  int alpha=ash?(int)(210*(v.kind()==13?sat((v.end()-t)/5):1)):246;
  Vec3 last=null;
  for(int i=1;i<v.points().size();i++){
   Vec3 a=v.points().get(i-1),b=v.points().get(i);
   Vec3 n=normal(a,b);if(n.lengthSqr()<.5)continue;
   Vec3 next=i+1<v.points().size()?normal(b,v.points().get(i+1)):n;
   Vec3 left=last==null?n.scale(width):last;
   Vec3 right=next.lengthSqr()<.5?n.scale(width):n.add(next).scale(width/Math.max(1,1+n.dot(next)));
   for(int side:new int[]{-1,1}){
    Vec3 x=a.subtract(center).add(left.scale(side)).add(0,.08,0);
    Vec3 y=b.subtract(center).add(right.scale(side)).add(0,.08,0);
    x=new Vec3(x.x,ground.height(x.x,x.z)+.07,x.z);
    y=new Vec3(y.x,ground.height(y.x,y.z)+.07,y.z);
    double high=ash?.46:.92;
    Radiance.quad(p,Radiance.STREAM,false,pt(x),pt(y),pt(y.add(0,high,0)),pt(x.add(0,high,0)),
        i*.37-t*.09,0,(i+1)*.37-t*.09,1,ash?RED:GOLD,alpha/275.);
    face(x,y,y.add(0,.09,0),x.add(0,.09,0),ash?RED:GOLD,alpha);
    Vec3 inset=n.scale(-side*.15);
    Vec3 inner=n.scale(-side*(ash?.5:.41));
    face(x.add(0,-.017,0),x.add(inner).add(0,-.017,0),y.add(inner).add(0,-.017,0),y.add(0,-.017,0),0x24131f,alpha*4/5);
    Radiance.quad(p,ash?"ember":"platinum",false,pt(x.add(inset)),pt(x.add(inner)),pt(y.add(inner)),pt(y.add(inset)),
        0,i*.5-t*.08,1,(i+1)*.5-t*.08,ash?0xff9144:0xffca82,alpha/310.);
    face(x,x.add(inset),y.add(inset),y,ash?GOLD:IVORY,alpha);
    if(lod>0)for(int h=0;h<3;h++){
     Vec3 base=x.lerp(y,h/3d);
     Vec3 tip=base.lerp(y,.56).add(0,.47+.23*Math.sin(t*.66+i+h),0);
     tri(base,base.add(inner),tip,ash?RED:GOLD,alpha);
     tri(base,base.add(inset),tip,ash?GOLD:IVORY,alpha);
    }
   }
   last=right;
  }
 }
 static float[] pt(Vec3 v){return xyz(v.x,v.y,v.z);}
 void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){face(pt(a),pt(b),pt(c),pt(d),color,alpha);}
 void tri(Vec3 a,Vec3 b,Vec3 c,int color,int alpha){tri(pt(a),pt(b),pt(c),color,alpha);}
 static Vec3 normal(Vec3 a,Vec3 b){return new Vec3(b.z-a.z,0,a.x-b.x).normalize();}
 void lances(KingSync.SkillView v,Vec3 center){
  int n=v.points().size();
  double yaw=Math.toRadians(-v.yaw()),show=sat((t+2)/10)*sat(((n==0?35:62)-t)/8);
  p.pushPose();p.mulPose(Axis.YP.rotation((float)yaw));p.translate(0,4.7,-1.3);
  Radiance.plate(p,"crest_c",false,0,0,0,3.35,-t*.021,0xffffff,.82*show,false);
  Radiance.plate(p,Radiance.HALO,true,0,0,.04,3.7,0,GOLD,.26*show,false);
  for(int i=-2;i<=2;i++){
   double y=3.24-.09*i*i;
   gem(i*.63,y,0,.27,.48+(2-Math.abs(i))*.18,.24,5,i==0?RED:GOLD,(int)(242*show));
  }
  p.popPose();
  // A single tip transform through reveal, orbit, transport, plunge and recovery.
  for(int i=0;i<8;i++){
   double age=t-40-4*i;
   if(age>=4||n==0&&show<=0)continue;
   boolean last=i==7&&v.form()>=2;
   double u=n==0?0:sat((age+10)/6),s=Radiance.smooth(u);
   double a=i*PI/4+.037*Math.min(t,30+i*4);
   Vec3 start=new Vec3(4.04*Math.sin(a),3.85+2.98*Math.cos(a),-.92).yRot((float)yaw);
   Vec3 target=n==0?start:v.points().get(i%n).subtract(center);
   double fall=sat((age+4)/4);
   Vec3 tip=start.lerp(target,s).add(0,6*s*(1-fall*fall)+1.3*Math.sin(PI*u),0);
   double opacity=n==0?show:sat((4-age)/3)*sat((t+2)/8);
   float k=(float)((.62+.13*sat(t/14))*(1-s)+s*(last?1.36:1.02));
   p.pushPose();p.translate(tip.x,tip.y,tip.z);
   p.mulPose(Axis.YP.rotation((float)(yaw+.06*t)));
   p.mulPose(Axis.ZP.rotation((float)(.38*Math.sin(a)*(1-s))));
   p.scale(k,k,k);Court.mesh(p,"verdict",opacity,last);
   if(age<0&&age>-5)Radiance.spire(p,0,.54,0,.17,3.7,t,last?RED:BRONZE,.165,lod);
   if(last)for(int j=0;j<3;j++)gem(.42*Math.sin(j*TAU/3),2.9,.42*Math.cos(j*TAU/3),.12,.41,.12,4,RED,(int)(240*opacity));
   p.popPose();
  }
  for(int i=0;i<n;i++){
   Vec3 site=v.points().get(i);
   if(v.points().indexOf(site)!=i)continue;
   int next=-1,hit=-1;
   for(int j=0;j<8;j++)if(v.points().get(j%n).equals(site)){
    if(t>=40+4*j)hit=j;else if(next<0)next=j;
   }
   double age=t-40-4*hit;
   boolean impact=hit>=0&&age<3;
   int index=impact?hit:next;if(index<0)continue;
   boolean last=index==7&&v.form()>=2;
   double r=last?3.5:2.8;
   Vec3 q=site.subtract(center);p.pushPose();p.translate(q.x,q.y,q.z);
   Court g=new Court(p,site);
   g.stamp("crest_c",r,.032,last?0xff7952:0xffffff,impact?.92:.61);
   g.rim(r,.14,.072,last?RED:GOLD,250,0,1);
   if(next>=0){
    double remain=40+4*next-t,frac=sat(remain/(hit<0?16+4*i:4*n));
    g.rim(.46+(r-.72)*frac,.13,.113,next==7&&v.form()>=2?RED:GOLD,246,16,1);
    g.rim(r-.2,.11,.128,IVORY,255,0,frac);
   }
   if(impact){
    for(int j=0;j<12;j++){
     double a=j*TAU/12;
     tri(g.at(.47,a-.28,.08),g.at(.47,a+.28,.08),g.at(r*.72,a,.4+wave(age/3)*(j%3+.4)),j%2==0?GOLD:last?RED:IVORY,(int)(240*(1-age/3)));
    }
    Radiance.cross(p,Radiance.HALO,0,.43,0,r*.56,t,last?RED:GOLD,.39*(1-age/3));
   }
   p.popPose();
  }
 }
 void vortex(KingSync.SkillView v){
  double max=v.form()>=2?19:16;
  boolean burst=v.end()==64;
  double f=burst?sat((t-64)/12):0,left=sat((64-t)/50);
  int op=(int)(246*(1-f));
  if(!burst){
   ground.stamp("band_b",max,.033,0xffca80,.93);
   ground.rim(max,.24,.074,0xbf8c58,236,48,1);
   ground.rim(max-.32,.09,.07,GOLD,201,48,1);
   for(int i=0;i<(lod==0?16:32);i++){
    double a=i*TAU/(lod==0?16:32);
    double u=(t*.026+i%3/3.)%1,r=max-.67-(max-7.6)*u;
    double w=.84/r;
    var l=ground.at(r,a-w,.11);var h=ground.at(r,a+w,.11);
    var m=ground.at(r-1.12,a,.11);
    face(ground.at(r+.2,a-w*1.22,.081),ground.at(r-1.4,a,.081),ground.at(r+.2,a+w*1.22,.081),ground.at(r-.22,a,.081),0x251927,244);
    tri(ground.at(r+.31,a-.57*w,.095),ground.at(r+.31,a+.57*w,.095),ground.at(r-.54,a,.095),0x391525,245);
    face(l,m,h,ground.at(r-.71,a,.13),GOLD,223);
    tri(ground.at(r+.16,a,.11),ground.at(r-.19,a-.36*w,.11),ground.at(r-.19,a+.36*w,.11),IVORY,220);
    if(t>=14){
     double b=a+.57;
     Radiance.quad(p,Radiance.STREAM,false,ground.at(r,a-w,.15),ground.at(r,a+w,.15),
       ground.at(6.1,b+.037,.28),ground.at(6.1,b-.037,.28),0,0,1,1,0xe69341,.68);
    }
   }
  }
  ground.stamp("crest_b",6,.044,burst?0xffbd83:0xff6750,burst?1-f:.84);
  ground.rim(6,.21,.084,GOLD,op,0,1);
  if(!burst){
   ground.rim(5.65,.31,.1,RED,251,32,left);
   for(int i=0;i<12;i++){
    double a=i*TAU/12;
    var q=ground.at(4.85,a,.14);
    gem(q[0],q[1],q[2],.24,.1,.24,4,i<12*left?0xffdf87:0x260f18,255);
   }
   ground.rim(5.39,.11,.11,GOLD,255,0,left);
   for(int i=0;i<12;i++){
    double a=i*TAU/12;
    var q=ground.at(5.78,a,.17+.6*left);
    gem(q[0],q[1],q[2],.16,.28,.16,5,i<12*left?IVORY:RED,231);
   }
  }else{
   ground.rim(6,6,.058,0xff5828,(int)(165*(1-f)),0,1);
   Radiance.ring(p,5.77,.43,.33+wave(f),t,GOLD,.58*(1-f),64);
   for(int i=0;i<24;i++){
    double a=i*TAU/24;
    tri(ground.at(5.31,a-.05,.07),ground.at(5.31,a+.05,.07),
        ground.at(5.85,a,.26+(1-f)*(1.34+i%3)),i%2==0?RED:GOLD,op);
   }
  }
 }
 void court(KingSync.SkillView v,Vec3 center){
  double f=sat((t+1)/12),fade=sat((40-t)/20);
  // Only taper the local first-person ornaments. Keep the actual summons and footprint intact.
  Vec3 eye=first?Minecraft.getInstance().gameRenderer.getMainCamera().getPosition():null;
  ground.stamp("crest_v",2.6+f*1.3,.035,0xffffff,.96*fade);
  ground.rim(2.6+f*1.3,.14,.07,GOLD,(int)(250*fade),0,1);
  for(int i=0;i<12;i++){
   double a=i*TAU/12;
   var q=ground.at(3.78,a,.15);
   p.pushPose();p.translate(q[0],q[1]+.29*f*fade,q[2]);p.mulPose(Axis.YP.rotation((float)a));
   float outer=first?.74f:1;
   p.scale(.68f*outer,(float)(.76*f*fade*outer),.68f*outer);Court.mesh(p,"mantle",fade*outer,false);p.popPose();
  }
  if(t<12||t>=27)return;
  for(Vec3 site:v.points()){
   double u=(t-12)/15;Vec3 q=site.subtract(center);
   double near=first?1-Radiance.smooth((eye.distanceTo(site.add(0,1.25,0))-1.4)/2.8):0;
   float size=(float)(1-.44*near);
   p.pushPose();p.translate(q.x,q.y,q.z);
   Court g=new Court(p,site);
   g.stamp("crest_v",.88,.104,0xffffff,1-u*u);
   g.rim(.91,.09,.132,GOLD,(int)(245*(1-u)),0,1);
   for(int i=0;i<6;i++){
    double a=TAU*i/6+.42*u;
    p.pushPose();p.translate(.59*Math.sin(a),.55+u*1.74,.59*Math.cos(a));
    p.mulPose(Axis.YP.rotation((float)a));p.scale(.45f*size,.61f*size,.42f*size);
    Court.mesh(p,"mantle",.96*(1-u*u)*(1-.54*near),false);p.popPose();
   }
   Radiance.tube(p,Radiance.STREAM,true,0,.05,0,.65,2.22,t*.06,GOLD,.34*(1-u)*(1-.68*near),12,1);
   p.popPose();
  }
 }
 void skill(KingSync.SkillView v,Vec3 center){
  ground=new Court(p,center);
  switch(v.kind()){
   case 6 -> stomp(v);
   case 7 -> charge(v,center);
   case 8 -> lances(v,center);
   case 9 -> vortex(v);
   case 10 -> court(v,center);
   case 13 -> tracks(v,center,true);
   case 12 -> TotalityFX.domain(this,v);
   case 11 -> TotalityFX.cast(this,v);
  }
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;var mc=Minecraft.getInstance();if(mc.level==null)return;
  boolean depth=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
  try {renderSkills(e,mc);} finally {
   if(depth)com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
   else com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
  }
 }
 private static void renderSkills(RenderLevelStageEvent e,Minecraft mc){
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
  Court.begin();int count=0;for(var v:KingSync.skills()){if(!RoyalVisuals.current(v)||count>=24)continue;Vec3 center=v.origin();if(v.kind()==7){var a=mc.level.getPlayerByUUID(v.actor());center=a==null||v.end()>=0?v.position():a.getPosition(dt);}double d=center.distanceTo(cam);if(d>(v.kind()==11?128:100))continue;count++;
   if(out==null)out=src.getBuffer(RoyalVisuals.SOLID);boolean first=mc.player!=null&&mc.player.getUUID().equals(v.actor())&&mc.getCameraEntity()==mc.player&&mc.options.getCameraType().isFirstPerson();
   int lod=d>54?0:d>27||mc.options.graphicsMode().get()==GraphicsStatus.FAST?1:2;
   // Isolate large charge and eclipse meshes from shared entity batches.
   var physical=v.kind()==7||v.kind()==13||v.kind()==11||v.kind()==12?Radiance.batch.getBuffer(Radiance.BODY.get("charge_body")):out;
   var art=new RegaliaArt(s,physical,lod,first,RoyalVisuals.age(v)+dt);s.pushPose();try{Vec3 q=center.subtract(cam);s.translate(q.x,q.y,q.z);art.skill(v,center);}finally{s.popPose();}}
  if(out!=null)src.endBatch(RoyalVisuals.SOLID);
  Radiance.end();
 }
}
