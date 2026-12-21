package pvp.guandao.client;

import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;

/** Red Hare. All positions are relative to the moving rider's feet, forward +Z. */
public final class RedHare {
    static final int WINE=0x530d25,RED=0xbe2634,FIRE=0xff5639,EMBER=0xff9343,
        BRONZE=0x99612e,PLATE=0x184548,EDGE=0xf7b953,LIGHT=0xffe990;
    static final double CYCLE=6.4;
    static final double[] CONTACT={.00,.15,.36,.53};
    final Mesh out;
    final double time,phase,rear,bob,pitch;
    final boolean detail;
    RedHare(Mesh m,double t,double lift,boolean high){
        out=m;time=t;phase=t*2*PI/CYCLE;rear=lift;
        bob=.055*cos(phase+.72)+.09*lift;
        pitch=.057*sin(phase-.38)+.49*lift;
        detail=high;
    }
    V trunk(double x,double y,double z){
        return new V(x,1.06+bob+(y-1.06)*cos(pitch)+z*sin(pitch),
            z*cos(pitch)-(y-1.06)*sin(pitch)-rear*.12);
    }
    void part(int c,V a,V b,double start,double end){rod(out,a,b,start,end,c);}
    // Varying elliptical sections for the barrel, neck and muzzle.
    void section(Frame f,double[] z,double[] rx,double[] ry,int[] palette){
        int n=detail?12:8;
        V[] last=null;
        for(int i=0;i<z.length;i++){
            V[] ring=new V[n];
            for(int j=0;j<n;j++){
                double a=(j+.5)*2*PI/n;
                ring[j]=f.at(cos(a)*rx[i],sin(a)*ry[i],z[i]);
            }
            if(i>0)for(int j=0;j<n;j++){
                int k=(j+1)%n;
                double light=.8+.19*sin((j+1)*2*PI/n);
                out.face(last[j],last[k],ring[k],ring[j],tint(palette[i-1],light));
            }
            if(i==0||i==z.length-1)for(int j=0;j<n;j+=2){
                out.face(f.at(0,0,z[i]),ring[j],ring[j+1],ring[(j+2)%n],i==0?WINE:palette[i-1]);
            }
            last=ring;
        }
    }
    void body(){
        Frame back=frame(trunk(0,1.03,0),trunk(0,1.03,1).sub(trunk(0,1.03,0)),UP,1);
        section(back,new double[]{-.94,-.82,-.55,-.23,.08,.48,.72,.86},
            new double[]{.14,.29,.35,.30,.33,.36,.30,.14},new double[]{.2,.32,.37,.33,.34,.39,.32,.18},
            new int[]{WINE,RED,RED,0xa3182d,RED,0xd72d35,WINE});
        part(PLATE,trunk(0,1.26,-.4),trunk(0,1.26,.21),.23,.23);
        for(int s:new int[]{-1,1}){
            part(BRONZE,trunk(s*.28,1.24,-.35),trunk(s*.33,.81,-.1),.042,.036);
            part(EDGE,trunk(s*.32,1.25,.28),trunk(s*.32,.86,.71),.055,.035);
            for(int i=0;i<(detail?5:2);i++){
                double z=-.81+i*.16;
                V a=trunk(s*.31,1.25,z),b=trunk(s*.36,1.01+.04*cos(i),z-.05);
                part(i%2==0?PLATE:BRONZE,a,b,.09,.074);
                part(EDGE,b,b.add(new V(0,-.06,0)),.081,.045);
            }
            for(int i=0;i<3;i++){
                V a=trunk(s*(.34-i*.039),1.31-i*.09,.41+i*.12);
                V b=trunk(s*(.36-i*.025),1.12-i*.11,.61+i*.09);
                part(PLATE,a,b,.126,.093);
                part(EDGE,b,b.add(new V(0,-.067,.028)),.108,.061);
            }
            part(EDGE,trunk(s*.313,1.12,.36),trunk(s*.445,1.14,.51),.103,.078);
            part(MINT,trunk(s*.43,1.14,.49),trunk(s*.48,1.14,.52),.068,.033);
        }
        part(EDGE,trunk(0,1.18,.81),trunk(0,.86,.94),.14,.012);
    }
    void head(){
        double nod=sin(phase-.91)*.065;
        V base=trunk(0,1.19,.56),poll=trunk(0,1.79+nod+.12*rear,1.045-.18*rear);
        Frame neck=frame(base,poll.sub(base),UP,1);
        section(neck,new double[]{-.19,.11,.38,poll.sub(base).len()},
            new double[]{.27,.267,.20,.144},new double[]{.31,.32,.235,.15},new int[]{RED,RED,0xd93135});
        V nose=trunk(0,1.415+nod*1.7+.16*rear,1.5-.19*rear);
        Frame head=frame(poll,nose.sub(poll),UP,1);
        double len=poll.sub(nose).len();
        section(head,new double[]{-.14,.045,.18,len-.14,len},
            new double[]{.085,.169,.159,.114,.118},new double[]{.12,.216,.166,.104,.107},
            new int[]{WINE,RED,0xc52231,WINE});
        beam(out,head,BRONZE,.094,.059,0,.188,.008,0,.116,len-.09);
        beam(out,head,EDGE,.036,.011,0,.263,.01,0,.165,len-.075);
        for(int s:new int[]{-1,1}){
            beam(out,head,WINE,.063,.011,s*.103,.12,-.082,s*.152,.30,-.24);
            beam(out,head,FIRE,.033,.003,s*.107,.16,-.052,s*.147,.299,-.206);
            beam(out,head,INK,.045,.033,s*.156,.051,.091,s*.157,.039,.21);
            beam(out,head,LIGHT,.026,.014,s*.181,.068,.104,s*.177,.045,.193);
            beam(out,head,GOLD,.045,.015,s*.138,.113,.18,s*.204,.124,-.088);
            beam(out,head,INK,.027,.022,s*.082,.046,len-.056,s*.084,.052,len+.009);
            beam(out,head,BRONZE,.025,.018,s*.177,-.048,.015,s*.127,-.014,len-.091);
            beam(out,head,GOLD,.025,.023,s*.112,.094,len-.1,s*.125,-.085,len-.1);
            part(BRONZE,head.at(s*.133,-.053,len-.12),trunk(s*.25,1.32,.07),.014,.013);
        }
        for(int i=0;i<(detail?13:6);i++){
            double k=i/(detail?13.:6),flow=time*.92-i*.72;
            V root=poll.mix(base,k).add(new V(0,.064,-.09));
            V mid=root.add(new V(.046*sin(flow),.13+.054*cos(flow),-.245));
            V tip=mid.add(new V(.071*sin(flow-.9),.092*sin(flow-1.2)-.08,-.25-.12*cos(flow)));
            part(i%2==0?RED:FIRE,root,mid,.096,.062);
            part(i%3==0?EMBER:FIRE,mid,tip,.066,.002);
        }
    }
    void tail(){
        for(int strand=-1;strand<=1;strand++){
            V last=trunk(.055*strand,1.22,-.78);
            for(int i=1;i<=9;i++){
                double u=i/9.,a=phase-3.5*u+strand*.63;
                V v=trunk(strand*.14*u+.12*u*sin(a),1.22-.46*u*u+.2*u*cos(a),-.78-u*(1.01-.12*strand));
                part(strand==0?EMBER:i>5?FIRE:RED,last,v,.103*(1.09-u+.08),.103*(1.01-u));last=v;
            }
        }
    }
    // Four staggered hoof cycles. During stance the hoof travels backwards at a
    // constant rate; flight folds the carpus forward and the hock backwards.
    record Leg(V hip,V bend,V joint,V hoof,double contact){}
    Leg solve(int index){
        double s=index%2==0?-1:1;
        boolean front=index>=2;
        double u=time/CYCLE-CONTACT[index];u-=floor(u);
        // A 1.08-block stroke at 1.5 blocks/tick holds the planted hoof stationary.
        double stance=1.08/(1.5*CYCLE),k=sat((u-stance)/(1-stance));
        double travel=u<stance?.54-1.08*u/stance:-.54+1.08*smooth(k)-.24*sin(2*PI*k);
        double lift=pow(max(0,sin(PI*k)),1.22)*(.36+.09*cos(PI*k));
        double z=front?.57:-.58;
        V hip=trunk(s*.214,1.08,z);
        V hoof=new V(s*.218,.082+lift,z+travel);
        if(front)hoof=hoof.mix(trunk(s*.22,.54+.09*s,.99+.08*s),rear);
        else hoof=hoof.mix(new V(s*.22,.082,-.57+.13*s),rear);
        V joint=hoof.add(new V(0,.155,-.068-.11*lift));
        double a=front?.56:.57,b=.554;
        V line=joint.sub(hip);
        double dist=line.len();
        if(dist>a+b-.002){
            joint=hip.add(line.unit().mul(a+b-.002));
            hoof=hoof.add(joint.sub(hip.add(line)));
            dist=a+b-.002;
        }
        double along=(a*a-b*b+dist*dist)/(2*dist);
        V pole=new V(0,line.z(),-line.y()).unit().mul(front?1:-1);
        V bend=hip.add(line.unit().mul(along)).add(pole.mul(sqrt(max(0,a*a-along*along))));
        return new Leg(hip,bend,joint,hoof,u<stance?1:0);
    }
    void leg(int i){
        Leg l=solve(i);
        part(RED,l.hip,l.bend,i<2?.168:.14,.081);
        part(BRONZE,l.bend,l.joint,.086,.052);
        part(GOLD,l.bend,l.bend.mix(l.joint,.16),.10,.091);
        part(WINE,l.joint,l.hoof,.071,.079);
        part(EDGE,l.hoof.add(new V(0,.026,-.083)),l.hoof.add(new V(0,-.004,.125)),.082,.09);
        if(detail)for(int k=-1;k<=1;k++){
            V a=l.hoof.add(new V(k*.05,0,.02));
            part(k==0?LIGHT:EMBER,a,a.add(new V(k*.054,.14+.07*sin(time*2+k+i),-.28-.11*cos(k+time))),.037,.003);
        }
    }
    void draw(){body();head();tail();for(int i=0;i<4;i++)leg(i);}
}

