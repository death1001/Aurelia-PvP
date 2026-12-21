package pvp.guandao.client;

import static pvp.guandao.client.Dragon.*;
import static java.lang.Math.*;

/** All coordinates are local to the cast. Height returns NaN over void. */
final class Finale {
    interface Floor {double at(double z);}
    static final V Z=Ink.Z;
    static double progress(double range,double tick){
        return min(range,2*max(0,tick+1));
    }
    static void charge(Ink.Canvas c,double t,boolean strong,int q,double end){
        double fade=smooth(t/7)*(1-smooth((t-25)/min(19,end-25)));
        int n=q*24;
        if(fade>0){
            Ink.ring(c,t*.016,2*PI,5.85,.51,.053,0,n,Ink.BLACK,.87*fade,11);
            Ink.ring(c,-t*.014,2*PI,5.55,.068,.092,0,n,GOLD,.88*fade,0);
            Ink.ring(c,t*.013,2*PI,4.93,.072,.098,0,n,MINT,fade,0);
            if(q>=2)for(int i=0;i<20;i++){
                double a=i*PI/10+t*.025;
                c.stamp(Ink.polar(a,5.22,.113),Ink.polar(a+PI/2,.6,0),Ink.polar(a,.32,0),GOLD,.9*fade,9);
            }
            if(q==3)for(int i=0;i<4;i++){
                double a=i*PI/2;
                c.stamp(Ink.polar(a,3.85,.124),Ink.polar(a+PI/2,.88,0),Ink.polar(a,.88,0),strong?GOLD:MINT,fade,13);
            }
            if(q>1)for(int i=0;i<36;i++){
                double a=i*PI/18-t*.031;
                V radial=Ink.polar(a,.25,0),across=Ink.polar(a+PI/2,.105,0);
                V p=Ink.polar(a,2.52,.12);
                c.line(p.sub(radial),p.add(radial),across.mul(.17),PALE,fade,0);
                for(int k=-1;k<=1;k++){
                    V z=p.add(radial.mul(k*.66));
                    c.line(z.sub(across),z.add(across.mul((i+k)%3==0?.2:1)),radial.mul(.057),GOLD,fade,0);
                }
            }
            c.stamp(UP.mul(.13),Ink.polar(t*.037,2.24,0),Ink.polar(t*.037+PI/2,2.24,0),MINT,.68*fade,13);
            Ink.ring(c,0,2*PI,2.1,.052,.124,0,n,GOLD,fade,0);
        }
        General.draw(c,t,q,strong,end);
        for(int i=1;i<=q*18;i++){
            double u=Ink.seed(i),a=i*2.4+t*.031,r=1.4+3.8*u;
            if(t<24){
                double k=(.073*t+u)%1;
                V v=Ink.polar(a,r*(1-k),.14+2.15*k);
                c.line(v,v.add(Ink.polar(a+.45,.73,-.13)),UP.mul(.046),i%4==0?GOLD:MINT,sin(PI*k),5);
                if(i%3==1){
                    V rock=Ink.polar(a,r,.11+(.28+.98*u)*smooth(t/18)+.072*sin(i+t*.4));
                    rod(c.mesh(.79),rock,rock.add(Ink.polar(a,.17,.12)),.078,.15,0x726859);
                }
            }else{
                double k=sat((t-24)/(end-24));
                V v=Ink.polar(a+2*k,r+.21*sin(t+i),.1+k*(3+5*u)).add(Z.mul(-2.7));
                c.stamp(v,Ink.polar(a,.092,0),UP.mul(.156),i%3==0?MINT:GOLD,sin(PI*k),4);
            }
        }
    }
    static void rift(Ink.Canvas c,double t,double range,boolean strong,int q,Floor floor){
        int steps=max(1,(int)ceil(range*.5));
        double age=t-24;
        if(age<0)return;
        double hit=1-smooth(age/8);
        if(hit>0&&range>.55){
            double radius=min(range,.6+5.4*smooth(age/8));
            Ink.ring(c,0,PI*2,radius,.57,.21,.074,32,MINT,hit,2);
            Ink.ring(c,.2,PI*2,radius-.08,.15,.27,0,32,GOLD,hit,2);
            double reach=min(progress(range,age),6);
            if(reach>.03){
                for(int s:new int[]{-1,1}){
                    V base=Z.mul(reach).add(UP.mul(.08));
                    c.line(UP.mul(9),base,new V(.54,s*.38,0),JADE,.87*hit,11);
                    c.line(UP.mul(9),base,new V(.18,s*.13,0),ICE,hit,2);
                }
                c.stamp(UP.add(Z.mul(min(reach,1.35))),X.mul(3.7),UP.mul(2.95),PALE,.82*hit,1);
            }
        }
        double front=progress(range,age);
        for(int i=0;i<ceil(front);i++){
            double z=min(i+1.,front),mid=(i+z)*.5;
            double since=age-i/2;
            double back=age-(steps*2-1-i/2);
            boolean returning=strong&&back>=0;
            if(returning)since=back;
            if(since<0||since>=14)continue;
            double y=floor.at(mid);
            if(!Double.isFinite(y))continue;
            double light=1-smooth((since-3)/11);
            V a=new V((Ink.seed(i)-.5)*.66,y+.07,i);
            V b=new V((Ink.seed(i+1)-.5)*.66,y+.07,z);
            c.line(a,b,X.mul(1.28),Ink.BLACK,light,11);
            c.line(a,b,X.mul(.85),returning?GOLD:JADE,light,2);
            c.line(a,b,X.mul(.16),returning?PALE:ICE,light,0);
            for(int s:new int[]{-1,1}){
                double k=Ink.seed(i*8+s);
                V branch=new V(s*(1.16+k),y+.086,min(front,mid+.51*k));
                c.line(a,branch,Z.mul(.072),GOLD,light,2);
                if(q>=2&&since<8){
                    double u=since/8;
                    V p=new V(s*(.76+1.81*u),y+.11+sin(u*PI)*(1.08+k),mid);
                    c.stamp(p,X.mul(.73),UP.mul(.48),0xa68e70,.51*(1-u),6);
                    rod(c.mesh(1-u),p,p.add(new V(s*.25,.19*cos(since),0)),.18,.107,0x63564a);
                    if(q==3)for(int j=0;j<3;j++){
                        V g=p.add(new V(s*j*.21,.47*sin(j+since),0));
                        c.line(g,g.add(new V(s*.25,.48,0)),X.mul(.032),j==0?ICE:GOLD,1-u,5);
                    }
                }
            }
        }
    }
    static void lift(Ink.Canvas c,double t,int q){
        double u=sat(t/10),fade=1-smooth(u);
        for(int i=0;i<=q*5;i++){
            double a=(i/(q*5.)-.5)*2.5;
            V d=Ink.polar(a,1,0),p=d.mul(.52);
            V end=d.mul(1.8+.57*cos(a)).add(UP.mul(1.5+3.1*u));
            c.line(p,end,Ink.polar(a+PI/2,.18,0),i%3==0?GOLD:MINT,fade,2);
            c.line(p.add(UP.mul(.04)),d.mul(3.17).add(UP.mul(.04)),Ink.polar(a+PI/2,.071,0),GOLD,fade,11);
            c.stamp(end.mul(.72),X.mul(.146),UP.mul(.29),i%2==0?MINT:GOLD,fade,4);
        }
        Ink.ring(c,0,2*PI,.6+u*2.86,.24,.11,0,32,ICE,fade,2);
    }
    static void cut(Ink.Canvas c,double age,boolean strong,int q){
        double u=age-3;
        if(u<0||u>=9)return;
        double fade=1-smooth(u/9),centre=strong?min(7.85,1.32+u*1.13):2.2+u*.13;
        int n=12*q;
        for(int i=0;i<n;i++){
            double a=(2.*i/n-1)*1.39,b=(2.*(i+1)/n-1)*1.39;
            V p=new V(3.31*sin(a),1.42-1.56*sin(a),centre-1.26*(1-cos(a)));
            V r=new V(3.31*sin(b),1.42-1.56*sin(b),centre-1.26*(1-cos(b)));
            V w=new V(.21,.61,-.69).mul(cos(a)*.99);
            c.quad(p,r,r.sub(w.mul(1.4)),p.sub(w.mul(1.4)),Ink.BLACK,.74*fade,3);
            c.quad(p,r,r.sub(w),p.sub(w),MINT,fade,2);
            c.line(p,r,w.mul(.065),ICE,fade,0);
            if(i%3==0)c.line(p,p.add(Z.mul(-.98)),UP.mul(.043),GOLD,fade,5);
        }
        c.stamp(new V(0,1.52,centre),new V(.78,-.39,0),new V(.39,.78,0),GOLD,fade,13);
    }
}


