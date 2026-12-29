package pvp.thanos.client;

import static java.lang.Math.*;

/** Geometry measured in blocks, rendered in local XY with +Z toward the aim point.
 * No Minecraft dependency: the offline art proof uses these same vertices. */
public final class PlayerGemMesh {
    public interface Sink { void vertex(double x,double y,double z,int rgb,double alpha); default void material(int tile,boolean additive){} }
    private final Sink sink; void mat(int tile,boolean glow){sink.material(tile,glow);}
    private PlayerGemMesh(Sink s){sink=s;}
    private static final double TAU=2*PI;
    static final int GOLD=0xffb932, IVORY=0xfff4cc, VIOLET=0x9b39ea, BLUE=0x2279ff, ICE=0x9cf3ff, MINT=0x5bf99b, JADE=0x088872, RED=0xe12850;
    static final int[] SIX={VIOLET,BLUE,0xffdc45,RED,MINT,0xff792b};
    record P(double x,double y,double z){}
    static P p(double x,double y,double z){return new P(x,y,z);}
    static P polar(double r,double a,double z){return p(r*cos(a),r*sin(a),z);}
    void quad(P a,P b,P c,P d,int color,double alpha){if(alpha<=0)return; for(P v:new P[]{a,b,c,d})sink.vertex(v.x,v.y,v.z,color,min(1,alpha));}
    void band(double r,double w,double z,double z2,double a,double arc,int n,int col,double alpha){
        for(int i=0;i<n;i++){double t=a+arc*i/n,u=a+arc*(i+1)/n;quad(polar(r,t,z),polar(r,u,z),polar(r+w,u,z2),polar(r+w,t,z2),col,alpha);}
    }
    void glyphs(double r,double angle,int n,int col,double a){
        for(int i=0;i<n;i++){double t=angle+TAU*i/n;double h=i%3==0?.18:.10;
            quad(polar(r,t-.036,0),polar(r*(1+h),t,-.03),polar(r,t+.036,0),polar(r*(1+h*.32),t,.018),col,a);
            if(i%3==0)band(r*.94,r*.026,0,.02,t-.09,.18,3,col,a);}
    }
    void jewel(double x,double y,double z,double r,double h,double rot,int col,double alpha){
        int n=5; P top=p(x,y,z+h),bot=p(x,y,z-h*.64);
        for(int i=0;i<n;i++){double t=rot+i*TAU/n,u=t+TAU/n;P a=p(x+r*cos(t),y+r*sin(t),z),b=p(x+r*cos(u),y+r*sin(u),z);
            quad(a,b,top,top,(i==1?IVORY:col),alpha*(.65+.075*i));quad(b,a,bot,bot,col,alpha*.48);}
    }
    void tube(double r,double endR,double z,double z2,int n,int col,double a){
        for(int i=0;i<n;i++){double t=TAU*i/n,u=TAU*(i+1)/n;quad(polar(r,t,z),polar(r,u,z),polar(endR,u,z2),polar(endR,t,z2),col,a*(.8+.19*cos(t)));}
    }
    void coil(double r,double r2,double z1,double z2,double turns,double angle,double w,int n,int col,double alpha){
        for(int i=0;i<n;i++){double f=(double)i/n,g=(i+1.)/n;double a=angle+TAU*f*turns,b=angle+TAU*g*turns;
          double ra=r+(r2-r)*f,rb=r+(r2-r)*g,z=z1+(z2-z1)*f,zz=z1+(z2-z1)*g;
          quad(polar(ra-w,a,z),polar(ra+w,a,z),polar(rb+w,b,zz),polar(rb-w,b,zz),col,alpha);
          quad(polar(ra,a-.055,z),polar(ra,a+.055,z),polar(rb,b+.055,zz),polar(rb,b-.055,zz),col,alpha*.8);}
    }
    void disc(double x,double y,double z,double r,double a,int tile,int col,double alpha,boolean glow){
        mat(tile,glow);double c=cos(a),s=sin(a);
        quad(p(x+r*(-c+s),y+r*(-s-c),z),p(x+r*(c+s),y+r*(s-c),z),p(x+r*(c-s),y+r*(s+c),z),p(x+r*(-c-s),y+r*(-s+c),z),col,alpha);
        mat(0,false);
    }
    void flare(double x,double y,double z,double r,int col,double alpha){
        disc(x,y,z,r,0,4,col,alpha,true);mat(4,true);
        quad(p(x-r,y,z-r),p(x+r,y,z-r),p(x+r,y,z+r),p(x-r,y,z+r),col,alpha*.8);
        mat(0,false);
    }
    void sparks(double radius,double z,int count,double phase,double scale,int col,double alpha){
        for(int i=0;i<count;i++){
            double a=i*2.399963+phase,r=radius*(.55+.45*(.5+.5*sin(i*11.71+phase)));
            flare(r*cos(a),r*sin(a),z+.15*sin(i*2.4),scale*(.6+.4*abs(sin(i))),col,alpha);
        }
    }
    public static void draw(Sink s,int k,double age,double duration,double len,boolean far,double clock){
        new PlayerGemMesh(s).draw(k,age,duration,len,far,clock);}
    private void draw(int k,double age,double duration,double len,boolean far,double clock){
        double t=max(0,min(.9999,age/max(1,duration))),f=1-t,fade=min(1,f*3),rot=age*.15;
        int n=far?20:40;
        if(k==0 || k==1){
            double r=k==0?.75-.48*t:.28+2.0*(1-f*f), z=k==0?0:min(5.6,len)*(1-f*f);
            band(r,.16,z,z-.27,rot,TAU,n,VIOLET,.86*fade);band(r*.94,.055,z+.05,z+.09,rot,TAU,n,GOLD,fade);
            for(int i=0;i<(far?5:9);i++){double a=i*TAU/(far?5:9)+.26; double d=r*(1.03+.19*sin(2*i));jewel(d*cos(a),d*sin(a),z-.2-.23*(i%3),.08+.07*f,.2+.28*f,a,VIOLET,fade);}
                        if(k==1){
                mat(5,false);tube(.16,r,z-1.4*f,z,n,VIOLET,.62*fade);mat(0,false);
                disc(0,0,z-.22,r*1.24,rot*.6,1,0xb653ff,.75*fade,true);
                disc(0,0,z-.03,r*1.15,-rot*.25,8,GOLD,.85*fade,true);
                flare(0,0,z,.55*fade,IVORY,.9*fade);
                sparks(r,z-.12,far?6:18,-rot,.14+f*.18,GOLD,.9*fade);
            }else{flare(0,0,0,.65,0xffcf68,.7);disc(0,0,.04,.8,-rot,1,VIOLET,.9,true);}
        }else if(k==2||k==3){
            double radius=k==2?1.22*(1-t*t):1.18*(1-pow(f,3));radius=max(.08,radius);
            for(int i=0;i<3;i++){double a=rot*(i%2==0?1:-1)+TAU*i/3;band(radius,.13,0,-.22,a,TAU*.27,n/3,BLUE,fade);band(radius*.91,.045,-.03,.02,a+.07,TAU*.22,n/3,ICE,fade);}
                        disc(0,0,-.17,radius*1.18,-rot*.4,2,BLUE,.93*fade,true);
            disc(0,0,.025,radius*1.03,rot*.67,1,ICE,.92*fade,true);
            mat(5,false);tube(radius*.79,radius,-.65,0,n,BLUE,.45*fade);mat(0,false);
            glyphs(radius,rot*.5,12,ICE,fade);coil(radius*.77,.14,-.08,-.76,-1.3,rot,.035,n,BLUE,.85*fade);
            sparks(radius*1.2,.04,far?6:15,rot,.17,ICE,.78*fade);
        }else if(k==4||k==5){
            double r=k==4?.89+.08*sin(rot):.55+1.55*(1-f*f);band(r,.057,0,.04,-rot,TAU,n,MINT,fade);
            band(r*.81,.08,.015,-.035,-rot,TAU,6,JADE,fade);glyphs(r,-rot*.37,18,MINT,fade);
                        disc(0,0,.065,r*1.15,rot*.35,3,MINT,fade,true);
            disc(0,0,-.045,r*.88,-rot*.65,1,0x60f5b8,.68*fade,true);
            if(k==5){mat(5,true);tube(r*.72,r,-.3,.3,n,JADE,.55*fade);mat(0,false);sparks(r,.16,far?5:12,rot,.14,MINT,fade);}
            for(int i=0;i<3;i++)band(.2+r*.4,.09,.035,.08,-rot*1.8+i*TAU/3,.65,n/8,IVORY,fade);
        }else if(k==6||k==7){
            int count=far?5:9;for(int i=0;i<count;i++){double angle=i*TAU/count+.34;double rr=k==6?1.32*f+.22:.32+1.45*(1-f*f);
                jewel(rr*cos(angle),rr*sin(angle),.28*sin(i*1.44)-.4*t,.13+.09*(i%2),.48-.13*(i%3),rot+i,RED,fade);}
                        band(.5+t*.65,.045,0,.03,rot,TAU,5,RED,fade);
            disc(0,0,-.15,1.1+t*.6,rot*.17,6,0xff244b,.92*fade,true);
            disc(0,0,.03,.85+t*.7,-rot*.2,8,0xff7971,.8*fade,true);
            sparks(1.25+t*.7,.08,far?6:14,rot,.14,0xff759f,.83*fade);
        }else if(k==8||k==9){
            if(k==8){for(int i=0;i<6;i++)coil(.68*f+.2,.1,-.18,.2,.38,rot+TAU*i/6,.04,7,SIX[i],fade);return;}
            // Signed server endpoints define the actual reach; no continuation beyond an occluder.
            double l=max(0,min(48,len));if(l<.05)return;
            double tip=min(.8,l*.30),rad=.36+.06*sin(clock*.8);
            int sides=far?10:16;
            mat(5,false);
            tube(.09,rad,0,tip,sides,IVORY,.98);
            int pieces=far?4:8;
            for(int j=0;j<pieces;j++){
                double a=tip+(l-2*tip)*j/pieces,b=tip+(l-2*tip)*(j+1)/pieces;
                tube(rad*(1+.12*sin(clock*.7+j)),rad*(1+.12*sin(clock*.7+j+1)),a,b,sides,0xffebad,.98);
            }
            tube(rad,.025,l-tip,l,sides,IVORY,.96);
            mat(7,true);tube(.14,.72,0,tip,sides,GOLD,.78);tube(.72,.72,tip,l-tip,sides,0xffb82a,.44);tube(.72,.30,l-tip,l,sides,GOLD,.65);
            mat(0,true);
            for(int i=0;i<6;i++)coil(.49,.57,0,l,l*.115,clock*.28+i*TAU/6,.065,far?14:32,SIX[i],.93);
            mat(0,false);
            for(int j=1;j<=3;j++){
                double fz=((j*.25+clock*.035)%1)*l;disc(0,0,fz,.96,clock*.03,8,IVORY,.72,true);
            }
            disc(0,0,min(.21,l*.12),.98,-clock*.04,1,GOLD,.9,true);
            disc(0,0,l,min(1,l*.5),clock*.11,4,IVORY,.9,true);
            disc(0,0,l,.9,clock*.09,8,0xffbe40,.92,true);
            for(int j=0;j<(far?5:14);j++){
                double z=l*(.06+.88*((j*.317+clock*.04)%1)),a=j*2.4+clock*.15;
                double r=.67+.19*sin(j*4.2);flare(r*cos(a),r*sin(a),z,min(.14,min(z,l-z)),GOLD,.82);
            }        }else if(k==10){
            for(int i=0;i<6;i++)coil(1.45*f+.23,.06,-.08,.12,.53,rot+TAU*i/6,.042,far?9:17,SIX[i],.92);
                        jewel(0,0,0,.15+.22*t,.31,rot,IVORY,1);
            flare(0,0,0,.38+.58*t,IVORY,.9);
            disc(0,0,0,1.38-.68*t,rot,1,GOLD,.85,true);
        }else if(k==12){
                        disc(0,0,.035,14,-rot*.02,1,0xffa53e,.35+t*.40,true);
            disc(0,0,.045,8.6,rot*.08,2,IVORY,.38+t*.4,true);
            for(int i=0;i<12;i++){double a=i*TAU/12;band(13.93,.07,.065,.09,a,.12+.35*t,4,GOLD,.35+.45*t);}
        }else if(k==11){
            // The authoritative damage occurs immediately at t=0 throughout radius 14;
            // the outer warning seam already marks the full boundary on the impact frame.
            double R=14,d=.6+(R-.6)*(1-pow(f,3));
                        disc(0,0,.045,R,-rot*.01,1,GOLD,.93*fade,true);
            disc(0,0,.055,R*.63,rot*.025,2,IVORY,.86*fade,true);
            disc(0,0,.065,R*.33,-rot*.045,3,GOLD,.82*fade,true);
            disc(0,0,.09,1.4+3*t,rot*.16,4,IVORY,.72*fade,true);
            mat(7,true);tube(max(.05,d-.6),d,.06,1.3*f+.11,n,GOLD,.75*fade);mat(0,false);
            band(R-.10,.10,.07,.10,0,TAU,n,GOLD,.86*fade);
            sparks(d*.96,.18,far?12:30,rot,.25+.22*f,GOLD,fade);
            for(int i=0;i<6;i++){
                double a=TAU*i/6,rr=d*.94;
                flare(rr*cos(a),rr*sin(a),.24+.75*f,.67,SIX[i],.75*fade);
            }
            band(d-.23,.23,.04,.38*f+.06,0,TAU,n,IVORY,.93*fade);
            band(d*.95,.23,.07,.38*f,0,TAU,n,GOLD,.7*fade);
            glyphs(d*.965,-.14+rot*.08,far?12:24,GOLD,.88*fade);
            for(int i=0;i<6;i++){double a=TAU*i/6+.13;
                for(int j=0;j<(far?6:12);j++){double m=far?6:12,v=j/m,w=(j+1)/m;
                    double az=a+.68*v,bz=a+.68*w,h=.08+sin(v*PI)*1.8*f,hh=.08+sin(w*PI)*1.8*f;
                    quad(polar(d*.89,az,h),polar(d*.89+.16,az,h+.04),polar(d*.89+.16,bz,hh+.04),polar(d*.89,bz,hh),SIX[i],fade*.84);}
            }
        }
    }
}