package pvp.guandao.client;

import java.io.*;
import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;

/** Shared EF pose tracks, in block units. No entity or renderer dependency. */
final class General {
    static final int DARK=0x092939,SILK=0x107762,ARMOR=0x12565b,BRONZE=0xb07a36,SKIN=0xa63c32;
    static final V[][][] pose=load();
    static V[][][] load(){
        V[][][] data=new V[3][][];
        try(var in=new DataInputStream(General.class.getResourceAsStream("joints.bin"))){
            for(int i=0;i<3;i++){
                int n=in.readInt();
                if(n<1||n>100)throw new IOException("Invalid track length");
                data[i]=new V[n][32];
                for(V[] row:data[i])for(int k=0;k<32;k++)row[k]=new V(in.readFloat(),in.readFloat(),in.readFloat());
            }
            if(in.read()!=-1)throw new IOException("Unexpected rig data");
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        return data;
    }
    final Mesh m;
    final double t;
    final int quality;
    final boolean strong;
    final Frame[] bones=new Frame[8];
    General(Mesh m,int clip,double t,int quality,boolean strong){
        this.m=m;this.t=t;this.quality=quality;this.strong=strong;
        V[][] keys=pose[clip];
        double ix=max(0,min(keys.length-1,t*2));
        int j=(int)ix;
        V[] row=new V[32];
        for(int k=0;k<32;k++)row[k]=keys[j][k].mix(keys[min(j+1,keys.length-1)][k],ix-j);
        for(int i=0;i<8;i++)bones[i]=new Frame(row[i*4+3],row[i*4],row[i*4+1],row[i*4+2],1);
    }
    static void draw(Ink.Canvas c,double age,int q,boolean strong,double end){
        if(age<5||age>=end)return;
        double size=strong?5.04:4.61;
        double fade=1-smooth((age-end+12)/12),rise=smooth((age-5)/10);
        V base=new V(0,0,-3.85);
        Mesh spirit=(a,b,d,e,col)->{
            double h=(a.y()+b.y()+d.y()+e.y())*.25;
            double k=smooth((3.52*rise-h)*5)*fade;
            if(k<.01)return;
            boolean rim=col==GOLD||col==MINT||col==PALE;
            double alpha=(rim?.91:strong?.72:.53)*k*smooth((h+.04)*2);
            if(!rim)alpha*=smooth((age-6)*.22);
            if(q==1)col=rim?GOLD:0x138071;
            c.quad(a.mul(size).add(base),b.mul(size).add(base),d.mul(size).add(base),e.mul(size).add(base),col,alpha,0);
        };
        new General(spirit,0,min(29,age),q,strong).draw();
        for(int i=0;i<q*5;i++){
            double u=Ink.seed(i);
            V p=Ink.polar(i*2.4+age*.024,1.35+.95*u,.4+u*1.74).add(base);
            c.stamp(p,X.mul(.94),UP.mul(.75),i%2==0?DARK:MINT,.4*rise*fade,6);
        }
    }
    static void echo(Ink.Canvas c,int clip,double tick,double alpha){
        Mesh m=(a,b,d,e,col)->c.quad(a,b,d,e,col==GOLD?PALE:MINT,alpha,0);
        new General(m,clip,tick,1,false).draw();
    }
    void box(Frame f,int rgb,double x,double y,double z,double w,double h,double depth){
        V[] pts=new V[8];
        for(int i=0;i<8;i++)pts[i]=f.at(x+((i&1)-.5)*w,y+(((i>>1)&1)-.5)*h,z+(((i>>2)&1)-.5)*depth);
        for(int[] face:FACES)m.face(pts[face[0]],pts[face[1]],pts[face[2]],pts[face[3]],face[0]==4?rgb:tint(rgb,.78));
    }
    static final int[][] FACES={{4,5,7,6},{0,2,3,1},{0,4,6,2},{1,3,7,5},{2,6,7,3},{0,1,5,4}};
    void draw(){
        Frame f=bones[0],h=bones[1];
        if(quality==1){
            box(f,ARMOR,0,.31,0,.56,.62,.33);
            box(h,SILK,0,.22,0,.44,.46,.43);
            box(h,GOLD,0,.25,.225,.35,.025,.025);
            beam(m,h,DARK,.146,.009,0,.11,.21,0,-.37,.26);
            for(int i:new int[]{2,5}){
                rod(m,bones[i].o(),bones[i+1].o(),.154,.096,SILK);
                rod(m,bones[i+1].o(),bones[i+2].o(),.104,.081,BRONZE);
            }
            m.face(cloth(f,-1,0),cloth(f,1,0),cloth(f,1,5),cloth(f,-1,5),SILK);
            rod(m,tool(0,-1.41,0),tool(0,.6,0),.047,.047,GOLD);
            m.face(tool(0,.53,0),tool(.28,.91,0),tool(-.31,1.49,0),tool(-.10,1,0),ICE);
            return;
        }
        box(f,ARMOR,0,.309,0,.54,.62,.32);
        box(f,BRONZE,0,.1,0,.625,.107,.38);
        box(f,GOLD,0,.105,.212,.16,.126,.053);
        box(f,MINT,0,.105,.247,.085,.081,.036);
        box(h,SKIN,0,.202,0,.426,.393,.397);
        box(h,SILK,0,.414,-.012,.48,.146,.45);
        box(h,GOLD,0,.352,.217,.478,.028,.019);
        box(h,MINT,0,.385,.229,.067,.071,.03);
        box(h,BRONZE,0,.177,.216,.062,.108,.06);
        for(int side:new int[]{-1,1}){
            int arm=side==1?2:5;
            V shoulder=bones[arm].o(),elbow=bones[arm+1].o(),wrist=bones[arm+2].o();
            rod(m,shoulder,elbow,.138,.119,ARMOR);
            rod(m,elbow,wrist,.124,.089,SILK);
            rod(m,elbow.mix(wrist,.22),elbow.mix(wrist,.85),.131,.114,BRONZE);
            rod(m,elbow.mix(wrist,.69),elbow.mix(wrist,.79),.126,.126,GOLD);
            rod(m,wrist,wrist.add(bones[arm+2].f().mul(-.09)),.095,.091,DARK);
            box(f,BRONZE,.379*side,.569,0,.285,.21,.41);
            box(f,GOLD,.394*side,.468,.006,.298,.039,.41);
            beam(m,h,DARK,.037,.017,side*.026,.264,.217,side*.211,.317,.207);
            beam(m,h,t>=12?PALE:DARK,.014,.008,side*.046,.231,.211,side*.155,.247,.211);
            beam(m,h,DARK,.036,.008,side*.022,.13,.233,side*.248,.048,.23);
            if(quality==3){
                // Dragon-mask pauldrons, ridged breastplate and engraved gorget.
                double x=.375*side;
                box(f,ARMOR,x,.573,.222,.193,.146,.096);
                box(f,BRONZE,x,.516,.275,.136,.081,.113);
                for(int sign:new int[]{-1,1}){
                    beam(m,f,GOLD,.026,.002,x+sign*.07,.631,.193,x+sign*.115,.76,.057);
                    beam(m,f,PALE,.015,.009,x+sign*.034,.561,.274,x+sign*.085,.586,.269);
                    beam(m,f,ICE,.013,.002,x+sign*.047,.51,.326,x+sign*.059,.45,.315);
                }
                for(int i=0;i<3;i++){
                    beam(m,f,i==1?BRONZE:SILK,.053,.044,side*(.5+.022*i),.611-i*.068,.15,side*(.582+.02*i),.561-i*.068,-.104);
                }
                for(int r=0;r<5;r++)for(int k=0;k<3;k++){
                    double y=.19+r*.073,p=side*(.05+k*.083);
                    box(f,(k+r)%2==0?SILK:ARMOR,p,y,.169,.078,.071,.021);
                    beam(m,f,strong?GOLD:BRONZE,.006,.006,p-.039,y-.019,.184,p+.039,y-.035,.184);
                }
                beam(m,f,GOLD,.022,.015,side*.255,.583,.174,0,.378,.207);
                for(int i=0;i<6;i++){
                    double k=i/6.,wave=.06*sin(t*.44-i*.86);
                    V a=h.at(side*(.19+k*.32),.44-.19*k,-.16-k*.64+wave);
                    V b=h.at(side*(.19+(k+.167)*.32),.44-.19*(k+.167),-.16-(k+.167)*.64+.06*sin(t*.44-(i+1)*.86));
                    rod(m,a,b,.041,.035,SILK);
                }
            }
        }
        // Beard locks and cloth lag the downstroke.
        for(int i=-3;i<=3;i++){
            double x=i*.051;
            V a=h.at(x,.105,.201),b=h.at(x*1.05,-.092,.26);
            V tip=b.add(new V(.052*sin(t*.33+i*.3)-x*.57,-.37+.041*abs(i),.071+.068*sin(t*.4+i*.27)));
            rod(m,a,b,.038,.043,DARK);rod(m,b,tip,.046,.005,i%2==0?0x0f3840:INK);
        }
        int panels=quality==1?3:9;
        for(int i=0;i<panels;i++)for(int k=0;k<5;k++){
            double a=2.*i/panels-1,b=2.*(i+1)/panels-1;
            m.face(cloth(f,a,k),cloth(f,b,k),cloth(f,b,k+1),cloth(f,a,k+1),i==0||i==panels-1?BRONZE:i%2==0?SILK:ARMOR);
        }
        for(int i=-3;i<=3;i++){
            V a=f.at(i*.083,.04,.048),b=a.add(new V(i*.053,-.72+.07*abs(i),.057*cos(t*.2+i)));
            rod(m,a,b,.083,.028,i%2==0?SILK:DARK);
        }
        blade();
    }
    V cloth(Frame f,double x,int k){
        double u=k*.2;
        return f.at(.37*x,.59,-.18).add(new V(.32*u*x+.12*u*sin(t*.4-u*4),
            -1.12*u+.108*u*cos(t*.25+3*x),-u*(.65+.26*sin(t*.29-u*4+x*2))));
    }
    V tool(double x,double y,double z){return bones[4].at(-z*1.09,x*1.09,-y*1.09-.1925);}
    void blade(){
        rod(m,tool(0,-1.29,0),tool(0,.61,0),.045,.045,ARMOR);
        for(double y:new double[]{-1.27,-.94,-.41,.23,.4,.5})rod(m,tool(0,y,0),tool(0,y+.048,0),.066,.066,GOLD);
        rod(m,tool(0,-1.55,0),tool(0,-1.27,0),.002,.043,ICE);
        rod(m,tool(0,.413,0),tool(0,.59,0),.076,.15,BRONZE);
        V[] edge=Profile.EDGE;
        int step=quality==2?4:2;
        for(int i=0;i<edge.length-1;i+=step){
            V a=edge[i],b=edge[min(i+step,edge.length-1)];
            double r=spine(a),s=spine(b);
            for(int side:new int[]{-1,1}){
                V aa=tool(a.x(),a.y(),0),bb=tool(b.x(),b.y(),0);
                V l=tool(r,a.y(),side*.036),u=tool(s,b.y(),side*.036);
                V m0=l.mix(aa,.71),m1=u.mix(bb,.71);
                m.face(l,u,m1,m0,strong?JADE:SILK);
                m.face(m0,m1,bb,aa,ICE);
                rod(m,l,u,.011,.011,GOLD);
            }
        }
        if(quality==3)for(int i=1;i<Profile.RUNE.length;i++){
            V a=Profile.RUNE[i-1],b=Profile.RUNE[i];
            for(int s:new int[]{-1,1}){
                V u=tool(a.x(),a.y(),s*.04),v=tool(b.x(),b.y(),s*.04);
                V width=bones[4].up().mul(.013);
                m.face(u.sub(width),u.add(width),v.add(width),v.sub(width),GOLD);
            }
        }
    }
    static double spine(V a){double k=(a.y()-.51)/.98;return min(a.x()-.013,-.065-.238*pow(k,4));}
}

