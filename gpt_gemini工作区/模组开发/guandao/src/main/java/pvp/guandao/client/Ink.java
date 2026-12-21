package pvp.guandao.client;

import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;

/** Atlas quads used in model space, camera-relative world space and offline previews. */
public final class Ink {
    public static final int DARK=0x062d32,JADE=0x00a88f,MINT=0x36e8b9,ICE=0xc8fff3,GOLD=0xffd36a,BLACK=0x101a20;
    static final double TAU=2*PI;
    static final V Z=new V(0,0,1);
    static final Dragon wyrm=new Dragon(7,0,false);
    public interface Canvas {
        void quad(V a,V b,V c,V d,int rgb,double alpha,int tile);
        default Mesh mesh(double alpha){return (a,b,c,d,rgb)->quad(a,b,c,d,rgb,alpha,0);}
        default void stamp(V p,V u,V v,int color,double opacity,int tile){
            quad(p.sub(u).sub(v),p.add(u).sub(v),p.add(u).add(v),p.sub(u).add(v),color,opacity,tile);
        }
        default void line(V a,V b,V width,int color,double alpha,int tile){
            quad(a.sub(width),b.sub(width),b.add(width),a.add(width),color,alpha,tile);
        }
    }
    static V polar(double a,double r,double y){return new V(sin(a)*r,y,cos(a)*r);}
    static double seed(int i){double v=sin(i*13.1274)*4471.128;return v-floor(v);}
    static void ring(Canvas c,double start,double extent,double r,double width,double y,double wave,int n,int rgb,double opacity,int tile){
        V last=null,inner=null;
        for(int i=0;i<=n;i++){
            double u=(double)i/n,a=start+extent*u;
            double h=y+wave*sin(2*a);
            V outer=polar(a,r,h),in=polar(a,r-width,h-width*.11);
            if(i>0)c.quad(inner,in,outer,last,rgb,opacity*(abs(extent)>=6.28?1:smooth(u*3)),tile);
            last=outer;inner=in;
        }
    }
    static void charge(Canvas c,double t,int quality){
        double k=sat(t/5);
        ring(c,t*.5,TAU*(.1+.7*k),1.05+k,.12,.06,0,32,MINT,.7,2);
        for(int i=0;i<quality*5;i++){
            double a=i*2.4+t*.27,u=(k+seed(i))%1;
            V p=polar(a,2.8*(1-u)+.36,.28+.79*u);
            c.line(p,p.add(polar(a+.46,.27,.04)),UP.mul(.024),GOLD,u,5);
            c.line(p,p.add(polar(a+.46,.27,.04)),X.mul(.019),GOLD,u,5);
        }
    }
    /** Time zero is an authoritative Z impact, never a client damage timer. */
    static void sweep(Canvas c,double t,boolean back,int quality){
        double u=sat(t/12),f=1-smooth((u-.22)/.78),pulse=1-smooth((t-1)/6);
        double r=back?5.5-4.83*smooth(t/8):5.5;
        double a=(back?-1:1)*t*.59;
        int n=quality*24;
        if(t<7){
            ring(c,a,TAU,r,1.65,1,.26,n,DARK,.66*pulse,3);
            ring(c,a,TAU,r-.04,.98,1.04,.26,n,back?GOLD:JADE,.84*pulse,2);
            ring(c,a,TAU,r,.084,1.07,.26,n,ICE,.99*pulse,0);
            if(quality>=2)ring(c,a,TAU,r-.21,.47,1.09,.26,n/3,GOLD,.8*pulse,8);
            for(int i=0;i<4;i++)
                ring(c,a+i*PI/2,.84,r+.035,.04,1.135,.26,n/6,GOLD,pulse,0);
            // Vertical ribbon keeps the moving cut legible at eye height.
            for(int i=0;i<n;i++){
                V p=polar(a+TAU*i/n,r,1+.26*sin(2*(a+TAU*i/n)));
                V q=polar(a+TAU*(i+1)/n,r,1+.26*sin(2*(a+TAU*(i+1)/n)));
                c.line(p,q,UP.mul(.23),back?GOLD:MINT,pulse*.76,2);
            }
        }
        double floor=back?r:1+4.5*smooth(t/6);
        ring(c,a*.1,TAU,floor,.76,.064,0,n,BLACK,.84*f,11);
        ring(c,-a*.12,TAU,floor-.1,.16,.075,0,n,MINT,.64*f,2);
        if(back){
            c.stamp(UP.mul(.082),polar(-a*.07,4.75,0),polar(-a*.07+PI/2,4.75,0),GOLD,.39*f,12);
            ring(c,a*.08,TAU,4.61,.31,.098,0,36,GOLD,.78*f,8);
            ring(c,-a*.08,TAU,4.66,.047,.11,0,64,MINT,.87*f,0);
            for(int i=0;i<4;i++){
                double h=i*PI/2-a*.07;
                c.stamp(polar(h,3.6,.093),polar(h,.61,0),polar(h+PI/2,.61,0),MINT,f,13);
            }
        }
        for(int i=1;i<=quality*22;i++){
            double k=seed(i),b=2.4*i+a*.21;
            double y=.12+sin(PI*u)*(.48+k*1.68);
            V p=polar(b,back?max(.3,5.5-4*u-k):3.54+1.45*k+u*.94,y);
            V lateral=polar(b+PI/2,.043+.071*k,0);
            if(i%4==0){
                V stone=p.add(UP.mul(-.12));
                rod(c.mesh(.84*f),stone,stone.add(lateral),.055+.04*k,.054,i%8==0?0x776f62:0x576163);
            }else if(i%4==1){
                c.stamp(p,polar(b+PI/2,.49,0),UP.mul(.4),0xada18d,.55*f,6);
            }else{
                c.stamp(p,lateral,UP.mul(.08),i%3==0?GOLD:MINT,f,4);
                c.line(p,p.add(lateral.mul(4)),UP.mul(.04),ICE,f*.71,5);
            }
        }
    }
    static void awakening(Canvas c,double age){
        double k=sat(age/15),f=1-smooth((age-7)/8);
        ring(c,0,TAU,.6+3.67*smooth(k),.36,.1,.05,48,MINT,f,2);
        for(int s:new int[]{-1,1}){
            V at=new V(s*.86,2.12+.38*k,-.91);
            c.stamp(at,X.mul(s*1.15),UP.mul(.67),JADE,f*.72,1);
            c.stamp(at,X.mul(s*.78),UP.mul(.51),GOLD,f,10);
            c.stamp(at,X.mul(s*.69),UP.mul(.088),ICE,f*.87,5);
        }
        for(int i=0;i<24;i++){
            V at=polar(i*2.4+k,1.08+.5*seed(i),k*(1.43+seed(i)*1.55));
            c.stamp(at,polar(2.4*i,.075,0),UP.mul(.119),i%2==0?MINT:GOLD,f,4);
        }
    }
    static void cloud(Canvas c,double t){
        for(int i=0;i<3;i++){
            double a=i*TAU/3+t*.043;
            V at=polar(a,.75,.09+.05*cos(a*2));
            c.stamp(at,polar(a+PI/2,.44,0),UP.mul(.24),MINT,.27+.21*sin(2*a),9);
        }
    }
    static void impact(Canvas c,double t,boolean heavy,int quality){
        double k=sat(t/8),f=1-k;
        double size=heavy?1.19:.84;
        V center=new V(0,0,0);
        c.stamp(center,X.mul(size),UP.mul(size),MINT,.98*f*f,1);
        for(int i=-1;i<=1;i+=2)
            c.stamp(center,new V(i*size,size*.67,0),new V(-i*.065,.105,0),ICE,f*f,5);
        c.stamp(Z.mul(.1),new V(1.27,.48,.52),new V(-.08,.22,.02),JADE,f,11);
        for(int i=1;i<=quality*11;i++){
            double a=seed(i)*TAU;
            V v=new V(.83+cos(a)*1.27,sin(a)+.36,seed(i+91)-.31).mul(.56+seed(i+13));
            V p=v.mul(k*size).sub(UP.mul(k*k*.82));
            c.line(p,p.add(v.mul(.31)),UP.mul(.029),i%4==0?ICE:GOLD,f,5);
            if(i%3==0)c.stamp(p,X.mul(.064),UP.mul(.088),DARK,f,14);
        }
    }
    static void blade(Canvas c,double t,int stacks,double since,int quality){
        double wake=stacks==3&&since<9?sat(since/8):-1;
        double phase=t*.19;
        for(int i=0;i<Profile.EDGE.length-1;i++){
            V p=Profile.EDGE[i],q=Profile.EDGE[i+1];
            double u=(double)i/Profile.EDGE.length,flash=pow(.5+.5*cos(phase-6*u),9);
            V width=q.sub(p).cross(Z).unit().mul(.009+.004*stacks);
            for(int s=-1;s<=1;s+=2){
                V offset=Z.mul(s*.012);
                c.line(p.add(offset),q.add(offset),width,stacks<2?MINT:ICE,.25+.2*stacks+.15*flash,0);
                if(stacks>=2)c.line(p.add(offset),q.add(offset),width.mul(4+flash*2),MINT,.51,2);
            }
        }
        for(int s=-1;s<=1;s+=2){
            V eye=new V(.053,.474,.086*s);
            if(stacks>0)c.stamp(eye,X.mul(.062),UP.mul(.051),stacks==3?GOLD:ICE,.89,1);
            for(V p:Profile.RUNE){
                double u=.5+.5*sin(phase-p.y()*9);
                c.stamp(new V(p.x(),p.y(),p.z()*s),X.mul(.024),UP.mul(.019),GOLD,stacks>=2?.74+.25*u:pow(u,12)*.69,4);
            }
        }
        if(stacks>0){
            double h=-1.36+2.86*(wake>=0?wake:t*.032-floor(t*.032));
            for(int i=0;i<3;i++)c.stamp(polar(i*TAU/3,.049,h),polar(i*TAU/3+PI/2,.067,0),UP.mul(.18),wake>=0?GOLD:ICE,.83,1);
        }
        if(stacks<2)return;
        for(int j=0;j<2;j++){
            V last=null;
            for(int i=0;i<=28;i++){
                double a=phase+j*PI+i*.47;
                V p=polar(a,.079+.013*sin(i*.3),-1.22+i*.061);
                if(i>0)c.line(last,p,polar(a,.012,0),j==0?MINT:GOLD,.77,2);
                last=p;
            }
        }
        for(int i=0;i<7;i++){
            double k=(t*.032+seed(i))%1;
            c.stamp(polar(i*2.4+phase*.3,.17+.18*k,1.17-.8*k),X.mul(.029),UP.mul(.045),GOLD,1-k,4);
        }
        if(stacks==3&&quality>1)wyrm.body(c.mesh(.87),t,false,false);
    }
    static void trail(Canvas c,V p,V q,V nextP,V nextQ,double f,int stacks,int quality){
        c.quad(p,q,nextQ,nextP,JADE,f*(.47+.11*stacks),2);
        c.quad(p.mix(q,.926),q,nextQ,nextP.mix(nextQ,.926),ICE,f,0);
        if(quality>=2)c.quad(p.mix(q,.42),p.mix(q,.8),nextP.mix(nextQ,.8),nextP.mix(nextQ,.42),GOLD,f*.82,8);
        if(quality>=3)c.quad(p.mix(q,-.3),p.mix(q,.43),nextP.mix(nextQ,.43),nextP.mix(nextQ,-.3),BLACK,f*.69,3);
    }
}

