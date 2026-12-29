package pvp.thanos.client;
import java.awt.*;import java.awt.geom.*;import java.awt.image.BufferedImage;import java.io.File;import javax.imageio.ImageIO;import static java.lang.Math.*;
/** 4x4 atlas. Each tile is an original transparent linear brush; multiply by runtime gem tint. */
public final class GemAtlas{
 static final int N=256;static Graphics2D g;
 static void col(int a,float w){g.setColor(new Color(255,255,255,a));g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));}
 static void ring(double r,int a,float w){col(a,w);g.draw(new Ellipse2D.Double(128-r,128-r,2*r,2*r));}
 static void line(double r,double a,double s,double b,int alpha,float w){col(alpha,w);g.draw(new Line2D.Double(128+r*cos(a),128+r*sin(a),128+s*cos(b),128+s*sin(b)));}
 static void polygon(double r,double angle,int n,int step,int a,float w){for(int i=0;i<n;i++)line(r,angle+i*2*PI/n,r,angle+(i+step)*2*PI/n,a,w);}
 static void dials(int k){
  ring(119,255,2.1f);ring(114,155,1);ring(98,220,1.55f);ring(89,240,1.2f);ring(85,140,.8f);ring(57,200,1.3f);
  if(k==1){polygon(83,PI/6,6,2,155,1.55f);polygon(83,PI/6,6,1,130,.9f);polygon(58,0,12,5,70,1);polygon(31,PI/6,6,2,150,2);}
  if(k==2){polygon(89,PI/8,8,3,152,1.4f);ring(72,150,1.2f);polygon(56,PI/5,5,2,180,1.4f);}
  if(k==3){ring(45,125,1.4f);for(int i=0;i<3;i++){double a=i*2*PI/3;line(10,a,79,a,240,2.7f);line(79,a,67,a-.14,230,1.3f);line(79,a,67,a+.14,230,1.3f);}}
  for(int i=0;i<60;i++){double a=i*2*PI/60;line(112,a,i%5==0?100:107,a,i%5==0?250:125,i%5==0?1.7f:.8f);}
  for(int i=0;i<24;i++){
   double a=i*2*PI/24;double cx=128+106*cos(a),cy=128+106*sin(a);
   AffineTransform old=g.getTransform();g.translate(cx,cy);g.rotate(a+PI/2);col(235,1.2f);
   Path2D rune=new Path2D.Double();rune.moveTo(-3,4);rune.lineTo(-2,-4);rune.lineTo(3,-2);rune.lineTo(-1,1);rune.lineTo(3,4);g.draw(rune);
   if(i%2==0)g.draw(new Line2D.Double(-4,0,3,0));g.setTransform(old);
  }
  for(int i=0;i<12;i++){double a=i*PI/6;line(61,a,86,a+.08,145,1.0f);line(61,a,86,a-.08,145,1.0f);}
 }
 static void mainTex(BufferedImage b,int type){for(int y=2;y<254;y++)for(int x=2;x<254;x++){
  double u=(x-128)/126.,v=(y-128)/126.,r=hypot(u,v),f=0,bright=1;
  switch(type){
  case 0 -> {f=.82+.18*cos(v*PI/2);bright=.78+.22*exp(-pow((v+.61)/.17,2));}
  case 4 -> {f=(.72*exp(-r*r*13)+.34*exp(-abs(u)*25-abs(v)*4)+.34*exp(-abs(v)*25-abs(u)*4))*max(0,1-r); }
  case 5 -> {f=.92;bright=.72+.28*abs(sin(8*v+2*sin(8*u)+2*sin(7*v+2*u))); }
  case 7 -> {double ripple=.35+.65*pow(abs(sin(14*v+3*sin(4*u)+.9*sin(16*u))),2);f=ripple*pow(max(0,1-abs(u)),.9)*pow(max(0,1-abs(v)),.3);}
  }
  int a=(int)(255*min(1,f)),s=(int)(255*min(1,bright));b.setRGB(x,y,(a<<24)|(s<<16)|(s<<8)|s);
 }}
 public static void main(String[] args)throws Exception{
  BufferedImage atlas=new BufferedImage(N*4,N*4,BufferedImage.TYPE_INT_ARGB);
  for(int tile=0;tile<=8;tile++){
   BufferedImage b=new BufferedImage(N,N,BufferedImage.TYPE_INT_ARGB);g=b.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   if(tile==0||tile==4||tile==5||tile==7)mainTex(b,tile);
   if(tile>=1&&tile<=3)dials(tile);
   if(tile==6){
    ring(106,95,1.4f);for(int i=0;i<9;i++){double a=i*2.399963,r=112-13*(i%3);line(19,a+.2,r,a,235,2.3f);line(39,a+.1,65,a+.5,170,1.5f);line(72,a+.03,r,a+.34,190,1.4f);line(r,a,r,a+.34,115,.7f);}
    polygon(50,.15,5,2,195,1.6f);
   }
   if(tile==8){ring(112,240,3.0f);ring(100,100,1.3f);for(int i=0;i<12;i++){double a=i*PI/6;line(80,a,112,a+.067,215,1.8f);line(80,a,112,a-.067,215,1.8f);line(92,a,117,a,115,4);}}
   g.dispose();Graphics2D ag=atlas.createGraphics();ag.drawImage(b,tile%4*N,tile/4*N,null);ag.dispose();
  }
  ImageIO.write(atlas,"PNG",new File("src/main/resources/assets/thanos/textures/effect/player_gem_atlas.png"));
 }
}