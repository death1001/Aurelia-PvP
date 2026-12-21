package pvp.guandao.client;

import static java.lang.Math.*;

/** Local space, +Z is the locked cast direction. The same mesh drives the offline turntable. */
public final class Dragon {
    public record V(double x,double y,double z) {
        V add(V v){return new V(x+v.x,y+v.y,z+v.z);}
        V sub(V v){return new V(x-v.x,y-v.y,z-v.z);}
        V mul(double n){return new V(x*n,y*n,z*n);}
        double dot(V v){return x*v.x+y*v.y+z*v.z;}
        V cross(V v){return new V(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
        double len(){return sqrt(dot(this));}
        V unit(){return mul(1/max(1e-9,len()));}
        V mix(V v,double k){return mul(1-k).add(v.mul(k));}
    }
    public interface Mesh {void face(V a,V b,V c,V d,int color);}
    static final V UP=new V(0,1,0),X=new V(1,0,0);
    static final int INK=0x082136,DEEP=0x074052,JADE=0x068975,MINT=0x36e8b9,
        ICE=0xadfff1,GOLD=0xffbc48,PALE=0xffefaa,IVORY=0xfff9df,RED=0x782034;
    final int kind;
    final double range;
    final boolean strong;
    final int travel;
    public Dragon(int kind,double range,boolean strong){
        this.kind=kind;this.range=range;this.strong=strong;
        travel=max(1,(int)ceil(range*.5));
    }
    public double end(){
        return switch(kind){
            case 1 -> strong?20:12;
            case 4 -> 10;
            case 5 -> 12;
            case 3 -> 27;
            default -> 24+travel*(strong?2:1)+10;
        };
    }
    static double sat(double v){return min(1,max(0,v));}
    static double smooth(double v){v=sat(v);return v*v*(3-2*v);}
    V coil(double t){
        double a=(t-17)*.325;
        return new V(-2.25*sin(a),.24+.31*t,-2.25*cos(a));
    }
    V path(double t,boolean reverse){
        if(kind==7){
            double angle=t*.27;
            return new V(.152*cos(angle),.18+.57*sin(t*.071),.152*sin(angle));
        }
        if(kind==1){
            double a=(t-5)*.76*(reverse?-1:1);
            double radius=reverse?3.22:4.36;
            return new V(radius*sin(a),(reverse?1.55:1.1)+.45*sin(2*a),radius*cos(a));
        }
        if(kind==5)return new V(.64*sin(t*.46),.24+t*.56,1.25+1.1*sin(t*.34));
        if(kind==4)return new V(.46*sin(t*.7),1.43+.39*cos(t*.63),t*1.13-2);
        if(t<=17)return coil(t);
        if(t<24){
            double u=(t-17)/7,v=1-u;
            return coil(17).mul(v*v*v).add(new V(-1.8,6.24,-2.25).mul(3*u*v*v))
                .add(new V(-1.35,1.04,-2.1).mul(3*u*u*v)).add(new V(0,1.04,0).mul(u*u*u));
        }
        double elapsed=t-24,finish=travel*(strong?2:1);
        if(elapsed>finish){
            double u=elapsed-finish,sign=strong?-1:1;
            return new V(-1.8*sin(u*.46),1.04+.38*u+.113*u*u,(strong?0:range)-sign*(1-cos(u*.36))*1.45);
        }
        double z=(elapsed>travel?2*travel-elapsed:elapsed)*range/travel;
        double phase=PI*elapsed/travel;
        // Bank around the end of the ray inside its clipped length.
        double bank=strong?max(0,1-abs(elapsed-travel)/min(1.6,travel)):0;
        return new V(.78*sin(2*phase)+1.12*sin(bank*PI)*(elapsed<travel?1:-1),
            1.04+.36*sin(3*phase)+1.18*smooth(bank),z-.38*min(1,range)*bank*bank);
    }
    record Frame(V o,V right,V up,V f,double size){
        V at(double x,double y,double z){return o.add(right.mul(x*size)).add(up.mul(y*size)).add(f.mul(z*size));}
        V ring(double a,double r){return at(cos(a)*r,sin(a)*r,0);}
    }
    static Frame frame(V o,V dir,V hint,double scale){
        V f=dir.unit(),r=hint.cross(f);
        if(r.len()<.001)r=X.cross(f);
        r=r.unit();
        return new Frame(o,r,f.cross(r),f,scale);
    }
    static int tint(int c,double light){
        return (int)(((c>>16)&255)*light)<<16|(int)(((c>>8)&255)*light)<<8|(int)((c&255)*light);
    }
    // Faceted tapered limb, fang, antler or whisker. End caps keep the silhouette solid.
    static void rod(Mesh m,V a,V b,double r,double end,int col){
        Frame f=frame(a,b.sub(a),UP,1);
        V d=b.sub(a);
        V[] u=new V[4],v=new V[4];
        for(int i=0;i<4;i++){
            double phi=PI*(.25+.5*i);
            u[i]=f.ring(phi,r*1.28);v[i]=f.ring(phi,end*1.28).add(d);
        }
        for(int i=0;i<4;i++){
            int k=(i+1)%4;
            m.face(u[i],u[k],v[k],v[i],tint(col,i==0?1:i==2?.59:.83));
        }
        m.face(u[3],u[2],u[1],u[0],tint(col,.7));m.face(v[0],v[1],v[2],v[3],col);
    }
    static void beam(Mesh m,Frame f,int c,double r,double tip,double x,double y,double z,double a,double b,double d){
        rod(m,f.at(x,y,z),f.at(a,b,d),r*f.size,tip*f.size,c);
    }
    void head(Mesh m,Frame f,double t,boolean full){
        double open=.15+.24*(.5+.5*sin(t*.52))+.32*smooth((t-18)/5);
        beam(m,f,DEEP,1.35,1.03,0,0,-1.22,0,.16,.95);
        beam(m,f,JADE,1.05,.72,0,.48,-.98,0,.48,1.36);
        beam(m,f,JADE,.85,.68,0,.15,.72,0,.04,2.38);
        beam(m,f,INK,.72,.76,0,.08,2.16,0,.11,2.56);
        beam(m,f,RED,.77,.56,0,-.45,.48,0,-.57-open,2.13);
        beam(m,f,GOLD,.72,.39,0,-.74,.41,0,-1.09-open,2.26);
        beam(m,f,PALE,.62,.39,0,-.94,.6,0,-1.22-open,2.24);
        beam(m,f,GOLD,.38,.08,0,1.2,.82,0,1.64,-1.74);
        beam(m,f,ICE,.22,.19,0,1.09,.89,0,1.36,1.02);
        for(int s:new int[]{-1,1}){
            beam(m,f,INK,.36,.23,.94*s,.5,.38,.8*s,.46,1.32);
            beam(m,f,PALE,.21,.12,1.19*s,.56,.59,.9*s,.42,1.3);
            beam(m,f,IVORY,.13,.09,1.21*s,.56,.81,1.05*s,.47,1.18);
            beam(m,f,INK,.067,.052,1.24*s,.71,.92,1.25*s,.37,.92);
            beam(m,f,GOLD,.26,.07,.67*s,.72,1.38,1.61*s,1.29,-.8);
            beam(m,f,MINT,.18,.04,.55*s,.79,1.37,1.26*s,1.4,-.82);
            beam(m,f,GOLD,.19,.12,.42*s,.57,2.23,.48*s,.6,2.55);
            beam(m,f,INK,.12,.09,.42*s,.61,2.45,.43*s,.64,2.61);
            beam(m,f,IVORY,.17,.015,.57*s,-.34,2.05,.6*s,-.98,1.9);
            beam(m,f,IVORY,.11,.01,.54*s,-.75-open,1.6,.55*s,-.43-open,1.78);
            // Forked antlers and flame-shaped cheek fins.
            beam(m,f,GOLD,.24,.17,.67*s,1,-.38,1.19*s,1.82,-1.54);
            beam(m,f,PALE,.18,.014,1.19*s,1.82,-1.54,1.32*s,2.35,-2.57);
            beam(m,f,PALE,.13,.01,1.04*s,1.58,-1.22,.93*s,2.41,-1.52);
            beam(m,f,GOLD,.11,.01,1.2*s,1.84,-1.58,1.82*s,2.08,-1.92);
            for(int i=0;i<5;i++){
                double y=1.1-i*.44;
                beam(m,f,i%2==0?MINT:JADE,.37,.015,.91*s,y*.75,.32,
                    (1.7+.38*sin(i))*s,y*1.65,-2.28-.22*sin(t*.55+i));
            }
            beam(m,f,ICE,.23,.025,.49*s,-.87-open,1.72,.27*s,-2.01-open,.4);
            if(!full)continue;
            V prev=f.at(.58*s,-.12,2.2);
            for(int i=1;i<=12;i++){
                double u=i/12.;
                V v=f.at(s*(.58+2.18*sin(u*2.4)+u*.44*sin(7*u-.51*t)),
                    -.12-1.13*u+u*.63*sin(8*u-t*.45),2.2-5.1*u*u);
                rod(m,prev,v,f.size*(.092-.066*u),f.size*(.085-.065*u),i<5?GOLD:PALE);
                prev=v;
            }
        }
    }
    void legs(Mesh m,Frame f,double t,boolean rear){
        for(int s:new int[]{-1,1}){
            double flex=sin(t*.37+s*.87+(rear?2.7:0)),sweep=rear?-1.18:.56;
            V elbow=f.at(1.67*s,-.98,-.95+flex*.38);
            V paw=f.at((1.95+.27*flex)*s,-2.09+flex*.39,sweep);
            rod(m,f.at(.66*s,0,0),elbow,.51*f.size,.36*f.size,JADE);
            rod(m,elbow,paw,.38*f.size,.25*f.size,MINT);
            rod(m,paw,f.at(2*s,-2.23+flex*.39,sweep+.52),.34*f.size,.31*f.size,GOLD);
            for(int i=-1;i<=1;i++)beam(m,f,IVORY,.125,.01,(2+.18*i)*s,-2.23+flex*.39,sweep+.44,
                (2+.36*i)*s,-2.52+flex*.39,sweep+1.05-.12*abs(i));
        }
    }
    void silhouette(Mesh m,double t){
        if(t>=end())return;
        boolean reverse=kind==1&&strong&&t>=10;
        if(reverse)t-=8;
        double r=kind>=3&&kind!=5&&kind!=4?.44:.22;
        V last=path(t,reverse);
        for(int k=1;k<=11;k++){
            V b=path(t-k*(kind==1?.2:.37),reverse);
            rod(m,last,b,r*(12-k)/11,r*(11-k)/11,k==1||k%4==0?GOLD:JADE);
            last=b;
        }
    }
    public void draw(Mesh m,double age,boolean full){
        if(age<0||age>=end())return;
        if(kind==1&&strong&&age>8)body(m,age-8,true,full);
        if(kind!=1||age<(strong?18:12))body(m,age,false,full);
    }
    void body(Mesh m,double t,boolean reverse,boolean full){
        if(reverse){
            Mesh parent=m;
            m=(a,b,c,d,rgb)->parent.face(a,b,c,d,rgb==MINT?GOLD:rgb==JADE?0x26aa8e:rgb==GOLD?PALE:rgb==ICE?0xfff4b0:rgb);
        }
        double life=kind==1?(strong&&!reverse?18:12):kind==3?32:end();
        double scale=(kind==1?.29:kind==5?.265:kind==4?.24:.51)*(strong?1.17:1);
        scale*=.04+.96*smooth(t/2)*smooth((life-t)/4);
        if(kind==7)scale=.034;
        if(scale<.018)return;
        int count=kind==7?21:32,sides=full?10:6;
        Frame[] bones=new Frame[count+1];
        double cursor=t;
        V pos=path(t,reverse);
        // Vertical ascent needs a stable reference perpendicular to the climb.
        V hint=kind==5?new V(0,0,-1):UP;
        for(int i=0;i<=count;i++){
            // Walk backwards by arc length, keeping the spine intact through speed changes.
            double remain=scale*.88;
            V next=pos;
            for(int k=0;k<32&&remain>1e-6;k++){
                V behind=path(cursor-.12,reverse);
                double dist=behind.sub(next).len();
                double frac=min(1,remain/max(dist,.00001));
                next=next.mix(behind,frac);cursor-=.12*frac;remain-=dist*frac;
            }
            double r=(.94+.19*sin(PI*i/count))*(1-.94*pow(i/(double)count,2.45));
            Frame b=frame(pos,pos.sub(next),hint,scale*r);
            bones[i]=b;
            hint=b.up.mix(UP,.075);pos=next;
        }
        head(m,bones[0],t,full);
        int visible=kind==6?max(0,count-(int)(count*smooth((t-end()+8)/8))):count;
        for(int i=1;i<=visible;i++){
            Frame a=bones[i-1],b=bones[i];
            for(int k=0;k<sides;k++){
                double start=k*2*PI/sides,step=2*PI/sides,mid=start+step*.5;
                double h=sin(mid);
                int color=h<-.71?(i%2==0?PALE:GOLD):h<-.28?MINT:h>.7?DEEP:(i+k)%2==0?JADE:0x0aa28a;
                V p=a.ring(start,1),q=a.ring(start+step,1),u=b.ring(start+step,1),v=b.ring(start,1);
                m.face(p,q,u,v,color);
                if(full&&i<29&&abs(h)<.75){
                    V crest=b.ring(mid,1.075).sub(b.f.mul(.19*b.size));
                    m.face(p.mix(q,.5),q.mix(u,.58),crest,p.mix(v,.58),h<-.28?ICE:(i%4==0?GOLD:MINT));
                }
            }
            if(i%2==0&&i<30)beam(m,b,i%4==0?GOLD:MINT,.36,.012,0,.77,.12,0,1.67,-1.06);
            if(i==5||i==17)legs(m,b,t-i*.31,i==17);
        }
        if(visible<count){
            Frame last=bones[visible];
            for(int k=0;k<6;k++){
                V a=last.ring(k*PI/3,1+k*.35);
                rod(m,a,a.add(last.up.mul(.17)),.05,.008,k%2==0?GOLD:MINT);
            }
            return;
        }
        Frame tail=bones[count-4];
        for(int i=-2;i<=2;i++)beam(m,tail,i%2==0?MINT:GOLD,.71,.01,0,0,0,
            i*1.36,1.32*sin(t*.49+i),-16+abs(i)*2);
    }
}


