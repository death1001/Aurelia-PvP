package pvp.crescentbow.client;

import com.mojang.math.Axis;
import static java.lang.Math.*;

final class SkyArt {
    static final int ICE=0x76edff,GOLD=0xffcb61,VIOLET=0xb286ff,WHITE=0xfff7de;
    static int quality(int particles,double distance2,int load){
        return max(0,2-particles-(distance2>48*48?2:distance2>24*24?1:0)-(load>32?1:0));
    }
    static void star(MoonMesh m,double x,double y,double size,int color){
        m.vertex(x-size,y,0,color,0,0);
        m.vertex(x,y-size*1.65,0,color,1,0);
        m.vertex(x+size,y,0,color,1,1);
        m.vertex(x,y+size*1.65,0,WHITE,0,1);
    }

    // Soft radial falloff drawn with vertex alpha, independent of shader bloom.
    static void halo(MoonMesh m,double x,double y,double r,int c,int opacity){
        int saved=m.alpha;
        for(int i=0;i<8;i++){
            double a=i*PI/4,b=a+PI/4;
            m.alpha=opacity;
            m.vertex(x,y,0,c,0,0);
            m.alpha=0;
            m.vertex(x+r*cos(a),y+r*sin(a),0,c,1,0);
            m.vertex(x+r*cos(b),y+r*sin(b),0,c,1,1);
            m.alpha=opacity;
            m.vertex(x,y,0,c,0,1);
        }
        m.alpha=saved;
    }

    static void salvo(MoonMesh m,int kind,int count,net.minecraft.world.phys.Vec3 axis,double q,int lod){
        var p=m.pose;
        p.pushPose();
        double yaw=atan2(axis.x,axis.z),pitch=atan2(axis.y,hypot(axis.x,axis.z));
        p.mulPose(Axis.YP.rotation((float)yaw));
        p.mulPose(Axis.XP.rotation((float)-pitch));
        p.translate(0,0,.25+q*1.6);
        int c=kind==13?VIOLET:kind==12?0x79ffdf:ICE;
        double r=.12+sqrt(q)*(kind==12?.94:.55);
        m.alpha=(int)(225*(1-q));
        if(kind==12){
            for(int i=0;i<2;i++)m.band(r,i*PI+.38,PI-.76,20,.048,c);
        }else{
            for(int i=0;i<3;i++)m.band(r,2*PI*i/3+q*3,1.68,12,.032,c);
        }
        int n=kind==12?min(7,max(1,count)):kind==13?2:1;
        for(int i=0;i<n;i++){
            double a=kind==13?q*7+i*PI:0;
            double x=kind==12?(i-(n-1)*.5)*r*.48:.8*r*cos(a),y=.8*r*sin(a);
            if(lod>0)halo(m,x,y,.32,c,(int)(132*(1-q)));
            star(m,x,y,.055,WHITE);
        }
        sparks(m,r,q,c,lod);
        m.alpha=255;
        p.popPose();
    }

    static void sparks(MoonMesh m,double r,double q,int c,int lod){
        int saved=m.alpha;
        m.alpha=(int)(220*(1-q));
        for(int i=0;i<lod*13;i++){
            double a=i*2.4+q*.6,d=r*(.7+.7*abs(sin(i*7.31)));
            double x=d*cos(a),y=d*sin(a);
            star(m,x,y,.014+.037*abs(cos(i)),i%3==0?WHITE:c);
            if(i%5==0)halo(m,x,y,r*.17,c,m.alpha/2);
        }
        m.alpha=saved;
    }

    static void wings(MoonMesh m,double q,double t,double yaw,double pull,double kick,int lod){
        var p=m.pose;
        p.pushPose();
        p.mulPose(Axis.YP.rotation((float)-yaw));
        p.translate(0,1.16,-.39);
        double open=min(1,min(q*6,(1-q)*7))*(1+.18*pull-.22*kick);
        if(open<.001){p.popPose();return;}
        p.scale((float)open,(float)open,1);
        m.band(.64,t*.07,PI*1.48,24,.042,ICE);
        m.band(.73,-t*.07,PI*1.22,24,.021,pull>.9?GOLD:WHITE);
        for(int sign:new int[]{-1,1}){
            p.pushPose();
            p.scale(sign,1,1);
            p.mulPose(Axis.YP.rotation((float)(.18+.13*sin(t*.27)+.32*kick)));
            if(q>.76 && lod>0){
                double drift=(q-.76)*4;
                for(int i=0;i<6;i++)
                    star(m,.6+.23*i,.28+.16*i+drift,.064*(1-drift),i%2==0?ICE:GOLD);
            }
            p.mulPose(Axis.ZP.rotation((float)(.12*sin(t*.36)+.23*kick)));
            for(int i=0;i<2+lod;i++){
                double x=1.86-i*.22,y=1.14-i*.43;
                if(lod>0){
                    halo(m,x,y,.35,ICE,120);
                    for(int j=1;j<=6;j++){
                        double u=j/7.;
                        star(m,x*u+.23,y*u+.13*sin(u*PI+t*.2),.022,WHITE);
                    }
                }
                m.alpha=158;
                m.blade(.28,-.13-i*.055,x,y,.14,.004,.016,i%2==0?ICE:0x507cdc,WHITE);
                m.alpha=245;
                m.line(.35,-.09-i*.055,x,y,.021,i==0?GOLD:WHITE);
                star(m,x+.09,y+.06,.047,GOLD);
            }
            p.popPose();
        }
        p.popPose();
    }

    static void mirror(MoonMesh m,double q,boolean second,int lod){
        var p=m.pose;
        double scatter=pow(max(0,(q-.36)/.64),2);
        int color=second?GOLD:VIOLET;
        sparks(m,.65+q,q,color,lod);
        if(lod>0)halo(m,0,0,1.09,color,(int)(180*(1-q)));
        m.band(.48+q,0,2*PI,24,.04*(1-q),color);
        for(int i=0;i<6;i++){
            p.pushPose();
            p.mulPose(Axis.ZP.rotation((float)(i*PI/3)));
            p.translate(scatter*(1+i%2*.45),0,scatter*(.4+i%3*.18));
            p.mulPose(Axis.YP.rotation((float)(scatter*(i%2==0?3:-3))));
            m.alpha=(int)(95*(1-scatter));
            m.vertex(.02,0,0,VIOLET,0,0);
            m.vertex(.57,-.33,0,0x5539ce,1,0);
            m.vertex(.57,.33,0,ICE,1,1);
            m.vertex(.02,0,0,VIOLET,0,1);
            m.alpha=(int)(245*(1-scatter));
            m.line(.57,-.33,.57,.33,.038,color);
            m.line(.02,0,.57,.33,.014,WHITE);
            if(lod>0)star(m,.67,0,.058,color);
            if(lod>1)m.line(.32,.18,.44,-.09,.012,ICE);
            p.popPose();
        }
    }

    // Coordinates lie in the horizontal plane, negative Z is up.
    static void sky(MoonMesh m,int stage,double r,double q,double t,int lod){
        var p=m.pose;
        int c=switch(stage){case 1->WHITE;case 2->ICE;case 3->VIOLET;case 4->GOLD;case 5->0xffecab;default->ICE;};
        boolean end=stage==5;
        if(end){
            m.alpha=(int)(220*(1-q));
            m.band(r*sqrt(q),0,2*PI,32,.12,c);
        }
        p.pushPose();
        p.translate(0,0,-13);
        double size=stage==0?.18+.82*sqrt(q):end?1+q*.52:1;
        p.scale((float)size,(float)size,1);
        m.alpha=end?(int)(255*(1-q)):223;
        int n=24+lod*8;
        int opacity=m.alpha;
        m.alpha=(int)(opacity*.78);
        m.band(r*.905,0,2*PI,n,.09*r,0x242150);
        m.band(r*.665,0,2*PI,n,.075*r,0x302264);
        m.alpha=opacity;
        p.translate(0,0,.045);
        if(lod>0){
            halo(m,0,0,r*1.21,c,(int)(m.alpha*.25));
            for(int i=0;i<12;i++){
                double a=i*PI/6-t*.023;
                double x=r*.55*cos(a),y=r*.55*sin(a);
                star(m,x,y,r*.019,WHITE);
                m.band(.56*r,a+.06,.38,5,.025,c);
                if(lod>1){
                    halo(m,x,y,r*.145,c,(int)(m.alpha*.33));
                    double h=(t*.055+i*.618)%1;
                    p.pushPose();
                    p.translate(0,0,h*3);
                    star(m,x*1.66,y*1.66,.09*(1-h),WHITE);
                    p.popPose();
                }
            }
        }
        if(end){
            for(int i=0;i<12;i++){
                double a=PI*i/6+t*.03;
                m.band(r*(.97+q*(i%3)*.13),a,.51*(1-q),4,.091,GOLD);
                star(m,r*cos(a)*(1+q*.45),r*sin(a)*(1+q*.45),.21*(1-q),WHITE);
            }
        }else m.band(r*.97,0,2*PI,n,.20,GOLD);
        m.band(r*.72,t*.064,PI*(stage==1?.65:stage==2?1.3:1.96),n,.19,c);
        for(int i=0;i<5;i++){
            double a=i*PI*.4+t*.036,b=a+PI*.8;
            double x=r*.82*cos(a),y=r*.82*sin(a);
            star(m,x,y,r*.052,i<stage?GOLD:c);
            if(lod>0){
                int saved=m.alpha;
                m.alpha=(int)(saved*.53);
                double reach=stage==0?12*q:12;
                for(int k=0;k<2;k++){
                    double z=reach*k/2;
                    m.alpha=(int)(saved*(.58-.32*k));
                    m.rod(new net.minecraft.world.phys.Vec3(x,y,z),
                          new net.minecraft.world.phys.Vec3(x,y,z+reach/2),.064-k*.011,c);
                }
                m.alpha=saved;
            }
            if(stage>=3 && lod>0)m.line(x,y,r*.82*cos(b),r*.82*sin(b),.085,c);
            if(lod>0)m.band(r*.89,a+.13,.92,6,.095,c);
            if(end)star(m,x*(1+q),y*(1+q),.14,c);
        }
        if(lod>0){
            for(int i=0;i<10*lod;i++){
                double a=i*PI/(5*lod)-t*.024;
                m.line(r*cos(a),r*sin(a),1.05*r*cos(a),1.05*r*sin(a),.045,GOLD);
            }
        }
        double moon=r*.28;
        p.translate(0,0,.23);
        m.band(.001,0,2*PI,n,moon,stage==4?0x170e32:stage==5?WHITE:0x253071);
        p.translate(0,0,.025);
        if(stage>=1 && stage<=3){
            double fill=stage==1?.21:stage==2?.52:.88;
            for(int i=0;i<n;i++){
                double u=PI*(i/(double)n-.5),v=PI*((i+1)/(double)n-.5);
                double x=moon*cos(u),y=moon*sin(u),xx=moon*cos(v),yy=moon*sin(v);
                m.vertex(x,y,0,c,0,0);
                m.vertex(xx,yy,0,c,1,0);
                m.vertex(xx*(1-2*fill),yy,0,WHITE,1,1);
                m.vertex(x*(1-2*fill),y,0,WHITE,0,1);
            }
        }
        m.band(moon,-t*.035,2*PI,n,stage==4?.16:.065,c);
        m.band(moon*.76,t*.045,PI*(.36+.29*stage),n,.105,WHITE);
        if(stage==4 || end)for(int i=0;i<12;i++){
            double a=i*PI/6+t*.045;
            star(m,moon*1.37*cos(a),moon*1.37*sin(a),.12+.05*sin(t+i),c);
        }
        p.popPose();
    }
}
